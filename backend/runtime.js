const crypto = require("node:crypto");
const {
    onDocumentCreated, onDocumentUpdated, onDocumentWritten
}
= require("firebase-functions/v2/firestore");
const {
    onSchedule
}
= require("firebase-functions/v2/scheduler");
const {
    getApps, initializeApp
}
= require("firebase-admin/app");
const {
    getFirestore, FieldValue, Timestamp
}
= require("firebase-admin/firestore");
const quality = require("./lib/quality");
const ingestion = require("./lib/ingestion");
const originality = require("./lib/originality");
const briefing = require("./lib/briefing");
const { discoveryKeys } = require("./lib/discovery");
const semanticEnrichment = require("./lib/enrichment");
const pipelinePolicy = require("./lib/pipeline-policy");
if (getApps().length === 0) initializeApp();
const db = getFirestore();
const PRIMARY_TYPES = new Set(["primary", "government", "research", "company_announcement"]);
// -----------------------------------------------------------------------------
// Article intelligence pipeline. It is deliberately sequential: normalize ->
// cluster -> insight -> timeline -> momentum. This removes the old clusterId
// race where timeline events could be written before clustering completed.
// -----------------------------------------------------------------------------
exports.shiftInViewArticlePipeline = onDocumentCreated("articles/{articleId}", async (event) => {

    if(!event.data)return;await executeArticlePipelineEvent(event,event.params.articleId,event.data.data()||{},null,"create",[]);
});
exports.shiftInViewArticleUpdatePipeline = onDocumentUpdated("articles/{articleId}", async (event) => {

    if(!event.data)return;const before=event.data.before.data()||{
    },after=event.data.after.data()||{
    };const changed=changedKeys(before,after);
    if(changed.includes("_shiftInViewInternalWrite"))return;
    const meaningful=changed.filter((k)=>MEANINGFUL_ARTICLE_FIELDS.has(k));if(!meaningful.length)return;
    const versionFields=meaningful.filter((field)=>field!=="pipelineRetryToken");
    await executeArticlePipelineEvent(event,event.params.articleId,after,before,"update",versionFields);
});

async function executeArticlePipelineEvent(event,articleId,raw,before,mode,changedFields){
    const eventKey=crypto.createHash("sha256").update(`${String(event?.id||"no-event")}|${articleId}|${mode}`).digest("hex");
    const receiptRef=db.doc(`pipelineReceipts/${eventKey}`);
    const articleRef=db.doc(`articles/${articleId}`);
    const nowMs=Date.now();
    const lease=await db.runTransaction(async(tx)=>{
        const snap=await tx.get(receiptRef);
        const prior=snap.exists?snap.data()||{}:{};
        if(!pipelinePolicy.shouldAcquireLease(prior,nowMs))return false;
        tx.set(receiptRef,{
            eventKey,articleId,mode,status:"processing",attempts:Number(prior.attempts||0)+1,
            startedAt:Timestamp.fromMillis(nowMs),updatedAt:FieldValue.serverTimestamp(),
            expiresAt:Timestamp.fromMillis(nowMs+7*24*60*60*1000)
        },{merge:true});
        return true;
    });
    if(!lease)return;

    await articleRef.set({
        pipelineState:"processing",pipelineStartedAt:FieldValue.serverTimestamp(),pipelineEventKey:eventKey,
        _shiftInViewInternalWrite:FieldValue.serverTimestamp()
    },{merge:true});
    try{
        if(mode==="update"&&before&&changedFields.length)await captureArticleVersion(articleId,before,changedFields);
        await runArticlePipeline(articleId,raw,before,mode);
        const batch=db.batch();
        batch.set(receiptRef,{status:"succeeded",finishedAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()},{merge:true});
        batch.set(articleRef,{pipelineState:"succeeded",pipelineSucceededAt:FieldValue.serverTimestamp(),pipelineErrorCode:null,pipelineErrorMessage:null,_shiftInViewInternalWrite:FieldValue.serverTimestamp()},{merge:true});
        await batch.commit();
    }catch(error){
        const safe=pipelinePolicy.safeError(error);
        const code=safe.code,message=safe.message;
        const batch=db.batch();
        batch.set(receiptRef,{status:"failed",errorCode:code,errorMessage:message,finishedAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()},{merge:true});
        batch.set(articleRef,{pipelineState:"failed",pipelineFailedAt:FieldValue.serverTimestamp(),pipelineErrorCode:code,pipelineErrorMessage:message,_shiftInViewInternalWrite:FieldValue.serverTimestamp()},{merge:true});
        await batch.commit();
        throw error;
    }
}

const MEANINGFUL_ARTICLE_FIELDS=new Set(["title","summary","description","url","sourceUrl","link","sourceName","source","publisher",
    "sourceType","publishedAt","createdAt","topics","entities","claims","factualClaims","disputedFields","stance","sourceStance",
    "eventType","importanceScore","signalScore","primarySource","isPrimary","companyAnnouncement","embedding","whyItMatters",
    "impact","implications","whatChanges","changeSummary","whatToWatchNext","watchNext","author","byline","syndicatedFromUrl",
    "originalSourceUrl","attributionUrl","upstreamSourceUrl","citedUrls","references","commitments","impactLinks","unresolvedQuestions",
    "resolvedQuestions","claimUpdates","supersededClaims","disputedClaims","staleClaims","framingTags","narrativeFrames",
    "perspectiveTags","hypotheses","alternativeExplanations","interpretations","sourceCountry","country","correctionOf","contentType",
    "expectedOutcome","observedOutcome","signalFlags","pipelineRetryToken"]);
async function runArticlePipeline(articleId,raw,before,mode){

    const oldClusterId=firstText(before?.clusterId,raw.clusterId);
    const oldSourceSlug=firstText(before?.sourceProfileSlug,raw.sourceProfileSlug);
    const enrichedRaw=semanticEnrichment.enrichArticle(raw);
    const normalized=await normalizeArticle(articleId,enrichedRaw);
    const clusterId=await clusterArticle(articleId,normalized);
    if(oldClusterId&&clusterId&&oldClusterId!==clusterId)await detachArticleFromCluster(oldClusterId,articleId);

    const clusterSnap=clusterId?await db.doc(`storyClusters/${clusterId}`).get():null;
    let cluster=clusterSnap?.exists?clusterSnap.data():null;
    const sourceIndependence=clusterId?await recordSourceIndependence(clusterId):null;
    if(clusterId)cluster=await enrichClusterIntelligence(clusterId,normalized,cluster,sourceIndependence);
    if(clusterId)await recordInformationDelta(articleId,normalized,clusterId);
    if(clusterId)await recordClaimEvolution(articleId,normalized,clusterId);
    if(clusterId)await recordKnowledgeFreshness(articleId,normalized,clusterId);
    if(clusterId)await recordConsensusSnapshot(clusterId,cluster);
    if(clusterId)await recordInformationYield(clusterId);
    if(clusterId)await recordCommitments(articleId,normalized,clusterId);
    if(clusterId)await recordImpactChain(articleId,normalized,clusterId);
    if(clusterId)await recordUnresolvedQuestions(articleId,normalized,clusterId);
    if(clusterId)await recordNarrativeEvolution(clusterId);
    if(clusterId)await recordSignalRoles(clusterId);
    if(clusterId)await recordAnalysisLenses(clusterId);
    if(clusterId)await recordEvidenceGaps(clusterId);
    if(clusterId)await recordSurpriseAudit(clusterId);
    if(clusterId)await recordLongitudinalConsistency(clusterId);
    if(clusterId)await recordAlternativeExplanations(clusterId);
    await buildEvidenceAwareInsight(articleId,normalized,clusterId,cluster,sourceIndependence);
    await updateTimelines(articleId,normalized,clusterId);
    if(clusterId)await updateClusterMomentum(clusterId,normalized,cluster);
    if(clusterId)await recordAttentionInformationGap(clusterId);
    if(clusterId)await recordAsOfSnapshot(clusterId,articleId,normalized);
    if(clusterId)await recordTrajectoryBreak(clusterId);
    if(clusterId)await recordEntityRelationships(articleId,normalized,clusterId);
    if(clusterId)await recordStructuredMarketContext(articleId,normalized,clusterId);
    if(clusterId)await recordMaterialChange(articleId,normalized,clusterId);
    await updateSourceProfile(articleId,normalized,oldSourceSlug);
    if(clusterId)await evaluateCustomAlerts(articleId,normalized,clusterId,cluster);
    await db.doc(`articles/${articleId}`).set({
        pipelineMode:mode,pipelineProcessedAt:FieldValue.serverTimestamp(),intelligenceVersion:"pipeline-1.0",_shiftInViewInternalWrite:FieldValue.serverTimestamp()
    },{
        merge:true
    });

}
async function captureArticleVersion(articleId,before,changed){
    const ref=db.collection(`articles/${articleId}/versions`).doc();
    await ref.set({
        title:firstText(before.title),summary:firstText(before.summary,before.description),sourceUrl:firstText(before.sourceUrl,
    before.url),topics:cleanStrings(before.topics),entities:cleanStrings(before.entities),eventType:firstText(before.eventType,
    "Development"),changedFields:changed,capturedAt:FieldValue.serverTimestamp()
    });
}
function changedKeys(a,b){
    return Array.from(new Set([...Object.keys(a||{
    }),...Object.keys(b||{
    })])).filter((k)=>stableJson(a?.[k])!==stableJson(b?.[k]));
}
function stableJson(v){
    try{
        return JSON.stringify(serialize(v));
    }
    catch{
        return String(v);
    }
}
async function normalizeArticle(articleId, raw) {

    const entities = await canonicalizeLabels(cleanStrings(raw.entities), "entityAliases");

    const topics = await canonicalizeLabels(cleanStrings(raw.topics), "topicAliases");

    const url = firstText(raw.sourceUrl, raw.url, raw.link);

    const sourceName = firstText(raw.sourceName, raw.source, raw.publisher, domainOf(url), "Unknown source");

    const sourceType = normalizeSourceType(raw.sourceType, url, raw);

    const publishedAt = raw.publishedAt || raw.createdAt || Timestamp.now();

    const eventType = firstText(raw.eventType, classifyEventType(raw));

    const qualityFlags=[];
    if(!firstText(raw.title))qualityFlags.push("missing_title");
    if(!url)qualityFlags.push("missing_source_url");
    if(!topics.length)qualityFlags.push("missing_topics");
    if(!entities.length)qualityFlags.push("missing_entities");
    if(firstText(raw.summary,raw.description).length<60)qualityFlags.push("thin_summary");
    if(timestampMs(publishedAt)>Date.now()+3600000)qualityFlags.push("future_timestamp");

    const patch = {

        entities, topics, sourceName, sourceUrl: url, canonicalUrl: canonicalizeUrl(url), sourceType, publishedAt, eventType,
        claims: cleanStrings(raw.claims).slice(0, 12),
        factualClaims: cleanStrings(raw.factualClaims).slice(0, 12),
        commitments: structuredObjects(raw.commitments).slice(0, 12),
        semanticEnrichment: raw.semanticEnrichment || null,
        semanticProvenance: raw.semanticProvenance || null,
    qualityFlags,
        normalizedAt: FieldValue.serverTimestamp(),_shiftInViewInternalWrite:FieldValue.serverTimestamp(),
    };

    await db.doc(`articles/${articleId}`).set(patch, {
        merge: true
    });

    return {
        ...raw, ...patch, publishedAt
    };

}
async function canonicalizeLabels(labels, aliasCollection) {

    const unique = Array.from(new Set(labels.map((x) => String(x).trim()).filter(Boolean))).slice(0, 12);

    if (!unique.length) return [];

    const refs = unique.map((label) => db.doc(`${aliasCollection}/${slugify(label)}`));

    const snaps = await db.getAll(...refs);

    return unique.map((label, i) => snaps[i].exists && snaps[i].data().canonical ? String(snaps[i].data().canonical) : canonicalFallback(label));

}
function canonicalFallback(label) {

    const key = slugify(label);

    const aliases = {
        "open-ai":"OpenAI", "nvidia-corporation":"NVIDIA", "nvidia":"NVIDIA", "google-deepmind":"Google DeepMind", "deep-mind":"Google DeepMind",
     "meta-ai":"Meta AI", "microsoft-openai":"OpenAI"
    };

    return aliases[key] || String(label).trim().replace(/\s+/g, " ");

}
function normalizeSourceType(value, url, raw) {

    const explicit = String(value || "").toLowerCase();

    if (["primary", "government", "research", "company_announcement", "secondary"].includes(explicit)) return explicit;

    if (raw.primarySource === true || raw.isPrimary === true) return "primary";

    const domain = domainOf(url);

    if (/\.gov(\.|$)|\.gov\.tr$|europa\.eu$/.test(domain)) return "government";

    if (/arxiv\.org$|doi\.org$|nature\.com$|science\.org$|acm\.org$|ieee\.org$/.test(domain)) return "research";

    if (/\/news(room)?\/|\/press\/|\/blog\//i.test(String(url || "")) && raw.companyAnnouncement === true) return "company_announcement";

    return "secondary";

}
async function clusterArticle(articleId, article) {

    const title = firstText(article.title, article.summary, "Untitled development");

    const titleTok = tokens(title);

    const summaryTok = tokens(firstText(article.summary, article.description, ""));

    const topics = cleanStrings(article.topics).map(normalizeText);

    const entities = cleanStrings(article.entities).map(normalizeText);

    const sourceName = firstText(article.sourceName, "Unknown source");

    const sourceDomain = domainOf(firstText(article.sourceUrl, article.url));

    const publishedMs = timestampMs(article.publishedAt || article.createdAt);

    const searchKeys=clusterSearchKeys(topics,entities);
    let recent;
    try{
        recent=searchKeys.length?await db.collection("storyClusters").where("searchKeys","array-contains-any",searchKeys.slice(0,
    20)).limit(180).get():await db.collection("storyClusters").orderBy("updatedAt","desc").limit(160).get();
    }
    catch(e){
        console.warn("cluster candidate query fallback",e.code||e);
        recent=await db.collection("storyClusters").orderBy("updatedAt","desc").limit(160).get();
    }

    let best = null, bestScore = 0;

    recent.docs.forEach((doc) => {

        const d = doc.data() || {
        };
        const ageHours = Math.abs(publishedMs - timestampMs(d.lastPublishedAt || d.createdAt)) / 3600000;
        if (ageHours > 168) return;
        const score = clusterScore({
            titleTok, summaryTok, topics, entities, sourceDomain, embedding: article.embedding
        }, d, ageHours);
        if (score > bestScore) {
            bestScore = score; best = doc;
        }

    });

    const candidateQuality = canonicalQuality(article);

    if (!best || bestScore < 0.62) {

        const ref = db.collection("storyClusters").doc();

        await ref.set({

            title, canonicalArticleId: articleId, canonicalQuality: candidateQuality, articleIds: [articleId], sourceNames: [sourceName],
     sourceDomains: sourceDomain ? [sourceDomain] : [],
            sourceCount: 1, primarySourceAvailable: PRIMARY_TYPES.has(article.sourceType), titleTokens: titleTok, summaryTokens: summaryTok,
    
            topics, entities, searchKeys, discoveryKeys: discoveryKeys({ title, topics, entities, sourceNames: [sourceName], eventType: article.eventType || "Development" }), eventType: article.eventType || "Development", embeddingCentroid: validEmbedding(article.embedding) ? article.embedding.map(Number) : null,
     embeddingCount: validEmbedding(article.embedding) ? 1 : 0,
            createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(), lastPublishedAt: article.publishedAt || article.createdAt || Timestamp.now(),
    
        });

        await db.doc(`articles/${articleId}`).set({
            clusterId: ref.id,_shiftInViewInternalWrite:FieldValue.serverTimestamp()
        }, {
            merge: true
        });

        return ref.id;

    }

    await db.runTransaction(async (tx) => {

        const fresh = await tx.get(best.ref); const d = fresh.data() || {
        };
        const articleIds = Array.from(new Set([...(d.articleIds || []), articleId]));
        const sourceNames = Array.from(new Set([...(d.sourceNames || []), sourceName]));
        const sourceDomains = Array.from(new Set([...(d.sourceDomains || []), ...(sourceDomain ? [sourceDomain] : [])]));
        const mergedTopics = Array.from(new Set([...(d.topics || []), ...topics]));
        const mergedEntities = Array.from(new Set([...(d.entities || []), ...entities]));
        const mergedEventType = article.eventType || d.eventType || "Development";
        const patch = {

            articleIds, sourceNames, sourceDomains, sourceCount: Math.max(sourceNames.length, sourceDomains.length),
            primarySourceAvailable: d.primarySourceAvailable === true || PRIMARY_TYPES.has(article.sourceType),
            topics: mergedTopics, entities: mergedEntities, searchKeys:Array.from(new Set([...(d.searchKeys||[]),...searchKeys])).slice(0,30),
            discoveryKeys: discoveryKeys({ title: candidateQuality > Number(d.canonicalQuality || 0) ? title : d.title, topics: mergedTopics, entities: mergedEntities, sourceNames, eventType: mergedEventType }),
            updatedAt: FieldValue.serverTimestamp(), lastPublishedAt: article.publishedAt || article.createdAt || Timestamp.now(),
    
        };
        if (validEmbedding(article.embedding)) {

            const oldCount = Number(d.embeddingCount || 0);
            patch.embeddingCentroid = mergeEmbedding(d.embeddingCentroid, oldCount, article.embedding);
            patch.embeddingCount = oldCount + 1;
        }

        if (candidateQuality > Number(d.canonicalQuality || 0)) {

            patch.canonicalArticleId = articleId; patch.canonicalQuality = candidateQuality; patch.title = title; patch.eventType = article.eventType || d.eventType || "Development";
        }

        tx.set(best.ref, patch, {
            merge: true
        });
    });

    await db.doc(`articles/${articleId}`).set({
        clusterId: best.id,_shiftInViewInternalWrite:FieldValue.serverTimestamp()
    }, {
        merge: true
    });

    return best.id;

}
function clusterSearchKeys(topics,entities){
    return Array.from(new Set([...entities.slice(0,10).map((x)=>`e:${slugify(x)}`),...topics.slice(0,10).map((x)=>`t:${slugify(x)}`)])).filter((x)=>x.length>2).slice(0,
    30);
}
async function detachArticleFromCluster(clusterId,articleId){
    const ref=db.doc(`storyClusters/${clusterId}`);
    await db.runTransaction(async(tx)=>{
        const s=await tx.get(ref);if(!s.exists)return;const d=s.data()||{
        };const ids=cleanStrings(d.articleIds).filter((x)=>x!==articleId);if(!ids.length){
            tx.delete(ref);return;
        }
        tx.set(ref,{
            articleIds:ids,sourceCount:Math.max(1,Number(d.sourceCount||1)-1),needsReview:true,updatedAt:FieldValue.serverTimestamp()
        },{
            merge:true
        });
    });
}
function clusterScore(a, d, ageHours) {

    const semantic = cosine(a.embedding, d.embeddingCentroid);

    return quality.clusterScore({

        titleScore:jaccard(a.titleTok, cleanStrings(d.titleTokens)),
        summaryScore:jaccard(a.summaryTok, cleanStrings(d.summaryTokens)),
        topicScore:setOverlap(a.topics, cleanStrings(d.topics)),
        entityScore:setOverlap(a.entities, cleanStrings(d.entities)),
        sameDomain:a.sourceDomain && cleanStrings(d.sourceDomains).includes(a.sourceDomain) ? 1 : 0,
        timeScore:Math.max(0, 1-ageHours/168),
        semantic,
    }, d);

}
function canonicalQuality(a) {

    const rank = {
        government: 5, research: 4.5, company_announcement: 4, primary: 3.8, secondary: 1
    }
    [a.sourceType] || 1;

    return rank * 10 + Number(a.importanceScore || a.signalScore || 0) + (a.originalSource === true ? 4 : 0);

}
async function buildEvidenceAwareInsight(articleId, article, clusterId, cluster, sourceIndependence = null) {

    const evidenceIds = Array.from(new Set([articleId, ...cleanStrings(cluster?.articleIds)])).slice(0, 12);

    const sourceCount = Number(cluster?.sourceCount || 1);
    const independentChains = Number(sourceIndependence?.independentChains || 0);
    const independenceConfidence = Number(sourceIndependence?.confidence || 0);

    const hasPrimary = cluster?.primarySourceAvailable === true || PRIMARY_TYPES.has(article.sourceType);

    const structured = Boolean(firstText(article.whyItMatters, article.impact, article.implications, article.whatChanges,
     article.whatToWatchNext));

    const whatHappened = firstText(article.summary, article.description, article.title, "A new development was published.");

    const corroborationFallback = independentChains >= 2
        ? `ShiftInView currently estimates ${independentChains} distinct reporting chains in the monitored evidence. That supports corroboration, but a specific impact claim still needs structured evidence.`
        : "There is not enough structured evidence yet for a specific impact claim. ShiftInView is tracking follow-up evidence instead of inventing one.";

    const whyItMatters = firstText(
        article.whyItMatters,
        article.impact,
        article.implications,
        corroborationFallback
    );

    const whatChanges = firstText(article.whatChanges, article.changeSummary,
    "No evidence-backed change statement is available yet. This section will update when a concrete product, research, market, policy, or adoption change is supported by the sources.");

    const relatedActors = cleanStrings(article.entities).slice(0, 3).join(", ") || "related actors";
    const primaryWatch = hasPrimary ? "follow-up primary-source detail, " : "primary-source confirmation, ";
    const watch = firstText(
        article.whatToWatchNext,
        article.watchNext,
        `Watch for ${primaryWatch}independent evidence, measurable adoption or benchmark changes, and reactions from ${relatedActors}.`
    );

    const confidence = Math.min(
        0.95,
        0.25 +
        Math.min(independentChains, 4) * 0.10 +
        (independenceConfidence >= 0.5 ? 0.10 : 0) +
        (hasPrimary ? 0.20 : 0) +
        (structured ? 0.15 : 0)
    );

    await db.doc(`articleInsights/${articleId}`).set({
        articleId, clusterId: clusterId || null, whatHappened, whyItMatters, whatChanges, whatToWatchNext: watch, evidenceArticleIds: evidenceIds,
     confidence, generatedBy: structured ? "structured_evidence" : "evidence_guardrail", updatedAt: FieldValue.serverTimestamp()
    }, {
        merge: true
    });

}
async function updateTimelines(articleId, article, clusterId) {

    const eventData = {
        articleId, clusterId: clusterId || null, title: firstText(article.title, "Untitled"), sourceName: firstText(article.sourceName,
     ""), sourceType: article.sourceType || "secondary", eventType: article.eventType || "Development", publishedAt: article.publishedAt || article.createdAt || Timestamp.now()
    };

    const pairs = [...cleanStrings(article.topics).slice(0, 8).map((label) => ["topic", label]), ...cleanStrings(article.entities).slice(0,
     8).map((label) => ["entity", label])];

    for (const [type, label] of pairs) {

        const id = `${type}_${slugify(label)}`;

        await db.doc(`timelines/${id}`).set({
            type, displayName: label, updatedAt: FieldValue.serverTimestamp()
        }, {
            merge: true
        });

        await db.doc(`timelines/${id}/events/${articleId}`).set(eventData, {
            merge: true
        });

    }

}
async function updateClusterMomentum(clusterId, article, cluster) {

    const topics = Array.from(new Set([...cleanStrings(article.topics), ...cleanStrings(cluster?.topics)])).slice(0, 8);

    const sourceNames = Array.from(new Set([...cleanStrings(cluster?.sourceNames), firstText(article.sourceName)].filter(Boolean)));

    const key = dateKey(new Date());

    for (const topic of topics) {

        const slug = slugify(topic);
        if (!slug) continue;

        const eventRef = db.doc(`trendClusterEvents/${clusterId}_${slug}`);

        try {

            await eventRef.create({
                clusterId, topicSlug: slug, displayName: topic, date: key, createdAt: FieldValue.serverTimestamp()
            });

        }
        catch (e) {

            if (String(e.code) === "6" || String(e.code).includes("already-exists")) continue;

            throw e;

        }

        const dayRef = db.doc(`trendCounters/${slug}/days/${key}`);

        await db.runTransaction(async (tx) => {

            const day = await tx.get(dayRef); const d = day.exists ? day.data() : {
            };
            tx.set(dayRef, {
                clusterCount: Number(d.clusterCount || 0) + 1, sourceNames: Array.from(new Set([...(d.sourceNames || []),
     ...sourceNames])), date: key
            }, {
                merge: true
            });
        });

        await db.doc(`trendCounters/${slug}`).set({
            displayName: topic, updatedAt: FieldValue.serverTimestamp()
        }, {
            merge: true
        });

        await recomputeTrend(slug, topic);

    }

}
async function recomputeTrend(slug, displayName) {

    const days = dateKeysBack(28);
    const snaps = await db.getAll(...days.map((d) => db.doc(`trendCounters/${slug}/days/${d}`)));

    const rows = snaps.map((s) => s.exists ? s.data() : {
    });
    const counts = rows.map((r) => Number(r.clusterCount || 0));

    const current7d = counts.slice(0,7).reduce((a,b)=>a+b,0);
    const previous7d = counts.slice(7,14).reduce((a,b)=>a+b,0);

    const momentum = (current7d - previous7d) / Math.max(previous7d, 1);

    const sourceDiversity = new Set(rows.slice(0,7).flatMap((r) => cleanStrings(r.sourceNames))).size;

    let status = "steady";
    if (current7d >= 4 && momentum >= 1) status = "rapidly rising";
    else if (momentum >= .25) status = "rising";
    else if (momentum <= -.25) status = "cooling";

    const pct = Math.round(momentum * 100);
    const explanation = `${current7d} unique developments in 7d vs ${previous7d} prior • ${sourceDiversity} source(s) • ${pct >= 0 ? "+" : ""}${pct}% momentum`;

    const weeklyCounts=[0,1,2,3].map((w)=>counts.slice(w*7,w*7+7).reduce((a,b)=>a+b,0));

    const weeklySourceDiversity=[0,1,2,3].map((w)=>new Set(rows.slice(w*7,w*7+7).flatMap((r)=>cleanStrings(r.sourceNames))).size);

    const persistence=originality.signalPersistence(weeklyCounts,weeklySourceDiversity);

    await db.doc(`trends/${slug}`).set({
        displayName, status, current7d, previous7d, momentum, sourceDiversity, explanation,persistenceStatus:persistence.status,
    persistenceScore:persistence.score,persistenceActiveWeeks:persistence.activeWeeks,persistenceExplanation:persistence.explanation,
    persistenceWeeklyCounts:persistence.weeklyCounts, updatedAt: FieldValue.serverTimestamp()
    }, {
        merge: true
    });

}
async function updateSourceProfile(articleId,article,oldSourceSlug) {

    const domain=domainOf(firstText(article.sourceUrl,article.url));
    if(!domain)return;
    const slug=slugify(domain);
    if(oldSourceSlug&&oldSourceSlug!==slug){
        await db.doc(`sourceProfiles/${oldSourceSlug}/contributions/${articleId}`).delete().catch(()=>{
        });
        await recomputeSourceProfile(oldSourceSlug);
    }

    const ref=db.doc(`sourceProfiles/${slug}/contributions/${articleId}`);
    const claims=cleanStrings(article.claims).concat(cleanStrings(article.factualClaims));
    const complete=[firstText(article.sourceUrl,article.url),article.publishedAt,firstText(article.author,article.byline),
    firstText(article.canonicalUrl),firstText(article.title)].filter(Boolean).length/5;

    await ref.set({
        articleId,displayName:firstText(article.sourceName,domain),domain,sourceType:article.sourceType||"secondary",isPrimary:PRIMARY_TYPES.has(article.sourceType),
    metadataCompleteness:complete,hasStructuredClaims:claims.length>0,updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });

    await db.doc(`articles/${articleId}`).set({
        sourceProfileSlug:slug,_shiftInViewInternalWrite:FieldValue.serverTimestamp()
    },{
        merge:true
    });
    await recomputeSourceProfile(slug);

}
async function recomputeSourceProfile(slug){
    if(!slug)return;
    const rows=await db.collection(`sourceProfiles/${slug}/contributions`).limit(500).get();
    if(rows.empty)return;
    const data=rows.docs.map((d)=>d.data()||{
    }),n=data.length;
    const primary=data.filter((x)=>x.isPrimary===true).length;
    const completeness=data.reduce((s,x)=>s+Number(x.metadataCompleteness||0),0)/n;
    const structured=data.filter((x)=>x.hasStructuredClaims===true).length/n;
    const primaryRatio=primary/n;
    const transparency=Math.round((completeness*.55+structured*.25+primaryRatio*.20)*1000)/10;
    const first=data[0];
    await db.doc(`sourceProfiles/${slug}`).set({
        displayName:firstText(first.displayName,first.domain,slug),domain:firstText(first.domain),sourceType:primaryRatio>=.5?"primary":"secondary",
    articleCount:n,primaryCount:primary,primaryRatio,metadataCompleteness:completeness,structuredClaimCoverage:structured,
    transparencyScore:transparency,updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
// -----------------------------------------------------------------------------
// Event classification, source agreement and explainable cluster signal.
// This only makes claims when structured fields support them; otherwise it
// explicitly reports insufficient data instead of fabricating consensus.
// -----------------------------------------------------------------------------
function classifyEventType(article) {

    const t = normalizeText(`${firstText(article.title)} ${firstText(article.summary, article.description)}`);

    const rules = [
    ["Security Incident", /breach|cyberattack|vulnerability|exploit|ransomware|security incident|data leak/],
    ["Acquisition", /acquire|acquisition|merger|merges with|buyout/],
    ["Funding", /funding|fundraise|raised|series [a-z]|valuation|venture round/],
    ["Regulation", /regulation|regulator|law|legislation|antitrust|compliance|ban|policy rule/],
    ["Benchmark", /benchmark|evaluation|leaderboard|score|test result/],
    ["Research", /research|paper|study|arxiv|peer reviewed|scientists|researchers/],
    ["Partnership", /partnership|partners with|collaboration|collaborates|alliance/],
    ["Leadership Change", /ceo|cto|chief .* officer|resigns|appointed|leadership|executive/],
    ["Product Launch", /launch|released|releases|unveils|announces .* model|introduces|ships|available now/],
    ];

    for (const [label, re] of rules) if (re.test(t)) return label;

    return "Development";

}
async function enrichClusterIntelligence(clusterId, article, current, sourceIndependence = null) {

    const ref = db.doc(`storyClusters/${clusterId}`);

    const snap = await ref.get();
    const cluster = snap.exists ? snap.data() : (current || {
    });

    const ids = cleanStrings(cluster.articleIds).slice(0, 20);

    const snaps = ids.length ? await db.getAll(...ids.map((id) => db.doc(`articles/${id}`))) : [];

    const articles = snaps.filter((s) => s.exists).map((s) => ({
        id:s.id, ...s.data()
    }));

    const agreement = agreementSummary(articles);

    const sourceCount = Math.max(Number(cluster.sourceCount || 0), new Set(articles.map((a)=>domainOf(firstText(a.sourceUrl,
    a.url))).filter(Boolean)).size);

    const primary = cluster.primarySourceAvailable === true || articles.some((a)=>PRIMARY_TYPES.has(a.sourceType));

    const canonical = articles.find((a)=>a.id===cluster.canonicalArticleId) || article;

    const importance = Number(canonical.importanceScore || canonical.signalScore || 0);

    const evidenceQuality = quality.structuredEvidenceWeight(articles);
    const structuredEvidence = evidenceQuality.weighted;

    const independentChains = Number(sourceIndependence?.independentChains || cluster.independentReportingChains || 0);
    const scored = quality.signalScore({
        importance,
        coverageCount:sourceCount,
        independentChains,
        primary,
        agreementStatus:quality.agreementStatusForScoring(agreement.status,agreement.confidence),
        structuredEvidence
    });

    const signalScore = scored.score;

    const eventType = firstText(cluster.eventType, canonical.eventType, article.eventType, "Development");

    const patch={
        agreementStatus:agreement.status,agreementNote:agreement.note,agreementConfidence:agreement.confidence,
        automaticClaimArticleCount:agreement.automaticClaimArticleCount,sourceCount,primarySourceAvailable:primary,signalScore,
        structuredEvidenceQuality:evidenceQuality,signalComponents:scored.components,signalModelVersion:scored.modelVersion,eventType,updatedAt:FieldValue.serverTimestamp()
    };

    await ref.set(patch,{
        merge:true
    });
    return {
        ...cluster,...patch
    };

}
function agreementSummary(articles) {

    const automaticClaimArticleCount=articles.filter((a)=>Number(a?.semanticEnrichment?.generatedClaimCount||0)>0).length;
    const confidence=automaticClaimArticleCount===0?"high":automaticClaimArticleCount===articles.length?"low":"medium";
    const meta={confidence,automaticClaimArticleCount};

    if (articles.length < 2) return {
        status:"insufficient data", note:"More coverage is needed before agreement can be assessed.",...meta
    };

    const explicitDispute = articles.flatMap((a)=>cleanStrings(a.disputedFields)).filter(Boolean);

    const stances = articles.map((a)=>normalizeText(a.stance||a.sourceStance||"")).filter(Boolean);

    if (explicitDispute.length || (stances.includes("support") && (stances.includes("contradict")||stances.includes("dispute")))) return {
        status:"mixed",note: explicitDispute.length ? `Conflicting detail: ${explicitDispute.slice(0,2).join(", ")}` : "Structured source stances conflict.",...meta
    };

    const claimSets=articles.map((a)=>cleanStrings(a.claims).concat(cleanStrings(a.factualClaims)).map(normalizeText).filter(Boolean)).filter((x)=>x.length);

    if (claimSets.length < 2) return {
        status:"insufficient data",note:"No structured claim comparison is available yet.",...meta
    };

    let pairs=0,total=0;
    for(let i=0;i<claimSets.length;i++)for(let j=i+1;j<claimSets.length;j++){
        pairs++;
        total+=setOverlap(claimSets[i],claimSets[j]);
    }

    const avg=pairs?total/pairs:0;

    if (avg>=.55)return {
        status:"broad agreement",note:`Structured claim overlap ${Math.round(avg*100)}%.`,...meta
    };

    if (avg<=.2)return {
        status:"mixed",note:"Structured claims differ materially across sources.",...meta
    };

    return {
        status:"partial agreement",note:`Structured claim overlap ${Math.round(avg*100)}%.`,...meta
    };

}
exports.shiftInViewAlertIndex = onDocumentWritten("users/{uid}/alerts/{alertId}",async(event)=>{
    const {
        uid,alertId
    }
    =event.params;const ref=db.doc(`alertSubscriptions/${uid}_${alertId}`);if(!event.data?.after?.exists){
        await ref.delete().catch(()=>{
        });return;
    }
    const a=event.data.after.data()||{
    };await ref.set({
        uid,alertId,type:a.type==="entity"?"entity":"topic",label:firstText(a.label),normalizedLabel:normalizeText(a.normalizedLabel||a.label),
    eventType:firstText(a.eventType),highSignalOnly:a.highSignalOnly===true,enabled:a.enabled!==false,updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
});
exports.shiftInViewAlertIndexBackfill = onSchedule({
    schedule:"every 24 hours",timeZone:"UTC"
},async()=>{
    const snap=await db.collectionGroup("alerts").limit(5000).get();const writer=db.bulkWriter();snap.docs.forEach((d)=>{
        const parts=d.ref.path.split("/"),uid=parts[1],alertId=d.id,a=d.data()||{
        };writer.set(db.doc(`alertSubscriptions/${uid}_${alertId}`),{
            uid,alertId,type:a.type==="entity"?"entity":"topic",label:firstText(a.label),normalizedLabel:normalizeText(a.normalizedLabel||a.label),
    eventType:firstText(a.eventType),highSignalOnly:a.highSignalOnly===true,enabled:a.enabled!==false,updatedAt:FieldValue.serverTimestamp()
        },{
            merge:true
        });
    });await writer.close();
});
async function evaluateCustomAlerts(articleId, article, clusterId, cluster) {

    const labels=[...cleanStrings(article.topics).map((x)=>["topic",normalizeText(x)]),...cleanStrings(article.entities).map((x)=>["entity",
    normalizeText(x)])].filter((x)=>x[1]);
    if(!labels.length)return;
    const eventType=firstText(article.eventType,cluster?.eventType,"Development"),signal=Number(cluster?.signalScore||0);
    const seen=new Set(),docs=[];

    for(const [type,label] of labels.slice(0,20)){
        const snap=await db.collection("alertSubscriptions").where("normalizedLabel","==",label).where("enabled","==",true).limit(200).get();
        snap.docs.forEach((d)=>{
            if(!seen.has(d.id)&&d.data().type===type){
                seen.add(d.id);docs.push(d);
            }
        });
    }

    const writes=[];
    docs.forEach((d)=>{
        const a=d.data()||{};
        if(a.eventType&&normalizeText(a.eventType)!==normalizeText(eventType))return;
        if(a.highSignalOnly===true&&signal<5)return;
        const uid=a.uid;
        if(!uid)return;
        const key=`alert_${a.alertId||d.id}_${clusterId}`;
        writes.push(db.doc(`users/${uid}/notifications/${key}`).set({
            type:"breaking",
            systemKind:"alert_match",
            alertLabel:a.label,
            eventType,
            title:`${a.label}: ${eventType}`,
            body:firstText(cluster?.title,article.title,"A watched signal changed."),
            articleId,
            clusterId,
            alertId:a.alertId||d.id,
            read:false,
            createdAt:FieldValue.serverTimestamp()
        },{
            merge:true
        }));
    });
    await Promise.all(writes);

}
// -----------------------------------------------------------------------------
// Evidence-balanced interpretation — narrative evolution, source roles,
// evidence gaps, analysis lenses, and hindsight-safe expectation review.
// -----------------------------------------------------------------------------
async function loadClusterArticlesFull(clusterId){

    const c=await db.doc(`storyClusters/${clusterId}`).get();
    if(!c.exists)return{
        cluster:null,articles:[]
    };
    const cluster={
        id:c.id,...c.data()
    };
    const ids=cleanStrings(cluster.articleIds).slice(0,80);
    const snaps=ids.length?await db.getAll(...ids.map(id=>db.doc(`articles/${id}`))):[];
    return{
        cluster,articles:snaps.filter(x=>x.exists).map(x=>({
            id:x.id,...x.data()
        }))
    };

}
async function recordNarrativeEvolution(clusterId){
    const {
        articles
    }
    =await loadClusterArticlesFull(clusterId);
    const result=originality.narrativeEvolution(articles);
    await db.doc(`storyClusters/${clusterId}/intelligence/narrativeEvolution`).set({
        ...result,modelVersion:"narrative-evolution-v1.0",updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
async function recordSignalRoles(clusterId){
    const {
        articles
    }
    =await loadClusterArticlesFull(clusterId);
    if(!articles.length)return;
    const [sourceSnap,deltaSnap]=await Promise.all([db.doc(`storyClusters/${clusterId}/intelligence/sourceIndependence`).get().catch(()=>null),
    db.collection(`storyClusters/${clusterId}/informationDeltas`).limit(100).get().catch(()=>null)]);
    const source=sourceSnap&&sourceSnap.exists?sourceSnap.data()||{
    }:{
    };
    const noveltyByArticle={
    };
    if(deltaSnap)deltaSnap.docs.forEach(d=>noveltyByArticle[d.id]=Number(d.get('noveltyScore')||0));
    const roles=originality.signalRoleLabels(articles,{
        chains:source.chains||[],noveltyByArticle
    });
    const w=db.bulkWriter();
    Object.entries(roles).forEach(([articleId,labels])=>w.set(db.doc(`storyClusters/${clusterId}/sourceRoles/${articleId}`),
    {
        articleId,labels,modelVersion:"signal-role-v1.0",updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    }));
    await w.close();
}
async function recordAnalysisLenses(clusterId){
    const {
        articles
    }
    =await loadClusterArticlesFull(clusterId);
    const result=originality.analysisLenses(articles);
    await db.doc(`storyClusters/${clusterId}/intelligence/analysisLenses`).set({
        ...result,modelVersion:"analysis-lens-v1.0",updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
async function recordEvidenceGaps(clusterId){
    const {
        cluster,articles
    }
    =await loadClusterArticlesFull(clusterId);
    if(!cluster)return;
    const [sourceSnap,narrativeSnap,gapSnap]=await Promise.all([db.doc(`storyClusters/${clusterId}/intelligence/sourceIndependence`).get().catch(()=>null),
    db.doc(`storyClusters/${clusterId}/intelligence/narrativeEvolution`).get().catch(()=>null),db.doc(`storyClusters/${clusterId}/intelligence/attentionInformationGap`).get().catch(()=>null)]);
    const source=sourceSnap&&sourceSnap.exists?sourceSnap.data()||{
    }:{
    };
    const narrative=narrativeSnap&&narrativeSnap.exists?narrativeSnap.data()||{
    }:{
    };
    const gap=gapSnap&&gapSnap.exists?gapSnap.data()||{
    }:{
    };
    const gaps=originality.evidenceGaps({
        sourceCount:Number(cluster.sourceCount||articles.length),primarySourceAvailable:cluster.primarySourceAvailable===true,
    independentChains:Number(source.independentChains||0),attributionCoverage:Number(source.explicitAttributionCoverage||0),
    agreementStatus:firstText(cluster.agreementStatus),disagreeingEvidenceCount:Number(cluster.disagreeingEvidenceCount||0),
    sourceTypes:articles.map(a=>a.sourceType),sourceCountries:articles.map(a=>firstText(a.sourceCountry,a.country)).filter(Boolean),
    frameCounts:narrative.frameCounts||{
        },attentionLabel:firstText(gap.label),eventType:firstText(cluster.eventType)
    });
    await db.doc(`storyClusters/${clusterId}/intelligence/evidenceGaps`).set({
        gaps,modelVersion:"evidence-gaps-v1.0",updatedAt:FieldValue.serverTimestamp(),caveat:"Evidence Gaps describe missing evidence dimensions inside ShiftInView's configured evidence set; they do not prove bias or falsity."
    },{
        merge:true
    });
}
async function recordSurpriseAudit(clusterId){
    const clusterRef=db.doc(`storyClusters/${clusterId}`),clusterSnap=await clusterRef.get();
    if(!clusterSnap.exists)return;
    const cluster=clusterSnap.data()||{
    };
    const [snapshots,refs]=await Promise.all([db.collection(`storyClusters/${clusterId}/asOfSnapshots`).orderBy('capturedAt',
    'desc').limit(2).get().catch(()=>null),db.collection(`storyClusters/${clusterId}/commitmentRefs`).limit(30).get().catch(()=>null)]);
    let expected='',observed=firstText(cluster.title),gapDirection='unknown',gapDays=null,asOfDate=null;
    const prior=snapshots&&snapshots.docs.length?snapshots.docs[snapshots.docs.length-1].data():null;
    if(prior){
        asOfDate=prior.capturedAt||prior.triggerArticlePublishedAt||null;
        expected=firstText(prior.title);
    }
    let bestCommitment=null;
    if(refs&&!refs.empty){
        const snaps=await db.getAll(...refs.docs.map(d=>db.doc(`commitments/${d.id}`)));
        bestCommitment=snaps.find(d=>d.exists&&firstText(d.get('previousTargetDate'),d.get('initialTargetDate')))||snaps.find(d=>d.exists);
        if(bestCommitment){
            const d=bestCommitment.data()||{
            };
            expected=firstText(d.statement,expected);
            const target=firstText(d.currentTargetDate);
            if(target)observed=`${observed} • current target ${target}`;
            gapDirection=firstText(d.direction,'unknown');
            gapDays=d.gapDays??null;
        }
    }

    const missing=[];
    if(cluster.primarySourceAvailable!==true)missing.push('Direct primary evidence');
    if(Number(cluster.independentReportingChains||0)<2)missing.push('A second independent reporting chain');
    if(cluster.needsReview===true)missing.push('Higher-confidence story grouping');
    const result=originality.surpriseAudit({
        expected,observed,gapDirection,gapDays,priorSignals:cleanStrings(cluster.signalFlags),missingEvidence:missing,asOfDate:serialize(asOfDate)
    });
    await db.doc(`storyClusters/${clusterId}/intelligence/surpriseAudit`).set({
        ...result,modelVersion:"surprise-audit-v1.0",updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
async function recordLongitudinalConsistency(clusterId){

    const {
        cluster,articles
    }
    =await loadClusterArticlesFull(clusterId);
    if(!cluster||!articles.length)return;

    const labels=[...cleanStrings(cluster.entities),...cleanStrings(cluster.topics)].slice(0,3);
    const currentClaims=articles.flatMap(a=>cleanStrings(a.claims).concat(cleanStrings(a.factualClaims))).slice(0,40);
    if(!labels.length||!currentClaims.length)return;

    const candidates=new Map();

    for(const label of labels){
        const kind=cleanStrings(cluster.entities).includes(label)?'entity':'topic';
        const timelineId=`${kind}_${slug(label)}`;
        const snap=await db.collection(`timelines/${timelineId}/events`).orderBy('publishedAt','desc').limit(60).get().catch(()=>null);
        if(!snap)continue;
        for(const d of snap.docs){
            const aid=firstText(d.get('articleId'),d.id),cid=firstText(d.get('clusterId'));
            if(!aid||cid===clusterId||candidates.has(aid))continue;
            candidates.set(aid,{
                clusterId:cid,publishedAt:serialize(d.get('publishedAt'))
            });
            if(candidates.size>=60)break;
        }
        if(candidates.size>=60)break;
    }

    const ids=[...candidates.keys()];
    const snaps=ids.length?await db.getAll(...ids.map(id=>db.doc(`articles/${id}`))):[];
    const historical=[];
    for(const a of snaps){
        if(!a.exists)continue;
        const ad=a.data()||{
        },meta=candidates.get(a.id)||{
        };
        for(const claim of cleanStrings(ad.claims).concat(cleanStrings(ad.factualClaims)).slice(0,10))historical.push({
            claim,articleId:a.id,clusterId:meta.clusterId||firstText(ad.clusterId),sourceName:firstText(ad.sourceName,ad.source),
    publishedAt:serialize(ad.publishedAt||ad.createdAt||meta.publishedAt)
        });
    }

    const result=originality.longitudinalConsistency(currentClaims,historical);
    await db.doc(`storyClusters/${clusterId}/intelligence/longitudinalConsistency`).set({
        ...result,modelVersion:'longitudinal-consistency-v1.0',updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });

}
async function recordAlternativeExplanations(clusterId){
    const {
        articles
    }
    =await loadClusterArticlesFull(clusterId);
    const items=[];
    for(const a of articles){
        for(const key of ['hypotheses','alternativeExplanations','interpretations'])for(const x of (Array.isArray(a[key])?a[key]:[]))items.push(x);
    }
    const result=originality.competingHypotheses(items);
    await db.doc(`storyClusters/${clusterId}/intelligence/alternativeExplanations`).set({
        ...result,modelVersion:'alternative-explanations-v1.0',updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
async function recordTrajectoryBreak(clusterId){
    const snap=await db.collection(`storyClusters/${clusterId}/asOfSnapshots`).orderBy('capturedAt','asc').limitToLast(12).get().catch(()=>null);
    const rows=snap?snap.docs.map(d=>({
        id:d.id,...d.data(),capturedAt:serialize(d.get('capturedAt')),triggerArticlePublishedAt:serialize(d.get('triggerArticlePublishedAt'))
    })):[];
    const result=originality.trajectoryBreak(rows);
    await db.doc(`storyClusters/${clusterId}/intelligence/trajectoryBreak`).set({
        ...result,modelVersion:'trajectory-break-v1.0',updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
// -----------------------------------------------------------------------------
// Digests: user-local delivery hour, timezone-aware, unique clusters.
// -----------------------------------------------------------------------------
exports.shiftInViewDigestDispatcher = onSchedule({
    schedule:"0 * * * *",timeZone:"UTC"
},async()=>{

    const subscribers=await db.collection("digestSubscribers").get();for(const sub of subscribers.docs){
        const p=sub.data()||{
        },tz=firstText(p.timeZone,"Europe/Istanbul"),parts=localParts(new Date(),tz),hour=Number(p.localHour??8);if(parts.hour!==hour)continue;if(p.dailyEnabled===true)await buildDigestForUser(sub.id,
    "daily",tz,parts.dateKey);if(p.weeklyEnabled===true&&parts.weekday===1)await buildDigestForUser(sub.id,"weekly",tz,parts.dateKey);
    }

});
async function buildDigestForUser(uid,kind,timeZone,localDateKey){
    const digestId=`${kind}_${localDateKey}`;
    const ref=db.doc(`users/${uid}/digests/${digestId}`);
    if((await ref.get()).exists)return;
    const windowMs=kind==="daily"?24*3600000:7*24*3600000,cutoff=Date.now()-windowMs;
    const clusterSnap=await db.collection("storyClusters").orderBy("updatedAt","desc").limit(kind==="daily"?220:600).get();
    const clusters=clusterSnap.docs.map((d)=>({
        id:d.id,...d.data()
    })).filter((c)=>timestampMs(c.lastPublishedAt||c.updatedAt||c.createdAt)>=cutoff&&!c.mergedInto);
    if(!clusters.length)return;
    const articleRefs=clusters.map((c)=>c.canonicalArticleId).filter(Boolean).map((id)=>db.doc(`articles/${id}`));
    const articleSnaps=articleRefs.length?await db.getAll(...articleRefs):[],articleById=new Map(articleSnaps.filter((x)=>x.exists).map((x)=>[x.id,
    {
        id:x.id,...x.data()
    }]));
    const state=await userDigestState(uid),candidates=clusters.map((c)=>({
        cluster:c,article:articleById.get(c.canonicalArticleId)
    })).filter((x)=>x.article).filter((x)=>!allSourcesHidden(x.cluster,state.hiddenSources));
    const briefingResult=briefing.selectBriefing(candidates,state,{sinceMs:cutoff,limit:kind==="daily"?7:10});
    const selected=briefingResult.selected;
    if(!selected.length)return;
    try{
        await ref.create({
            kind,title:kind==="daily"?"Daily Shift":"Weekly Shift",articleIds:selected.map((x)=>x.article.id),clusterIds:selected.map((x)=>x.cluster.id),
    createdAt:FieldValue.serverTimestamp(),windowHours:windowMs/3600000,timeZone,localDateKey
        });
    }
    catch(e){
        if(String(e.code)==="6"||String(e.code).includes("already-exists"))return;
        throw e;
    }
    await db.collection(`users/${uid}/notifications`).add({
        type:"digest",systemKind:"digest_ready",digestKind:kind,itemCount:selected.length,title:kind==="daily"?"Daily Shift":"Weekly Shift",
    body:`${selected.length} unique developments worth knowing are ready.`,digestId,articleId:selected[0].article.id,clusterId:selected[0].cluster.id,
    createdAt:FieldValue.serverTimestamp(),read:false
    });
}
async function userDigestState(uid) {
    const [interests,following,hidden,feedback,read,mutes]=await Promise.all([db.doc(`users/${uid}/preferences/interests`).get(),
    db.collection(`users/${uid}/following`).get(),db.collection(`users/${uid}/hiddenSources`).get(),db.collection(`users/${uid}/feedFeedback`).orderBy("createdAt",
    "desc").limit(200).get(),db.collection(`users/${uid}/readingEvents`).orderBy("createdAt","desc").limit(150).get(),
    db.collection(`users/${uid}/mutedTargets`).limit(100).get()]);
    const followed=following.docs.map((d)=>normalizeText(d.data().label||"")),weights={
    };
    feedback.docs.forEach((d)=>{
        for(const t of cleanStrings(d.data().topics).map(normalizeText))weights[t]=(weights[t]||0)+(d.data().action==="more"?1.2:d.data().action==="less"?-1.8:0);
    });
    return{
        interests:cleanStrings(interests.data()?.topics).map(normalizeText),followed,hiddenSources:hidden.docs.flatMap((d)=>[d.data().source,
    d.data().domain]).filter(Boolean).map(normalizeText),weights,read:new Set(read.docs.map((d)=>d.id)),
        mutes:mutes.docs.map((d)=>({type:firstText(d.get("type")),label:firstText(d.get("label")),untilMs:timestampMs(d.get("until"))}))
    };
}
function digestScore(article,cluster,state){
    const topics=cleanStrings(article.topics).map(normalizeText),entities=cleanStrings(article.entities).map(normalizeText),
    matches=topics.filter((t)=>state.interests.includes(t)||state.followed.includes(t)).length+entities.filter((e)=>state.followed.includes(e)).length,
    feedback=topics.reduce((s,t)=>s+(state.weights[t]||0),0),importance=Number(article.importanceScore||article.signalScore||0),
    ageH=Math.max(0,(Date.now()-timestampMs(article.publishedAt||article.createdAt))/3600000),freshness=Math.max(0,48-ageH)/16,
    primary=cluster.primarySourceAvailable===true?1.5:0,diversity=Math.min(Number(cluster.sourceCount||1),6)*.35,readPenalty=state.read.has(article.id)?-2:0,
    reviewPenalty=cluster.needsReview===true?-1:0;
    return matches*4+feedback+importance+freshness+primary+diversity+readPenalty+reviewPenalty;
}
function diversify(ranked,limit){
    const selected=[],topicCounts={
    },sourceCounts={
    };
    for(const item of ranked){
        const topics=cleanStrings(item.article.topics).map(normalizeText),main=topics[0]||"other",domain=domainOf(firstText(item.article.sourceUrl,
    item.article.url))||normalizeText(item.article.sourceName||"");
        if((topicCounts[main]||0)>=2)continue;
        if((sourceCounts[domain]||0)>=2&&ranked.length>limit)continue;
        selected.push(item);
        topicCounts[main]=(topicCounts[main]||0)+1;
        sourceCounts[domain]=(sourceCounts[domain]||0)+1;
        if(selected.length>=limit)break;
    }
    return selected;
}
function allSourcesHidden(cluster,hidden){
    const sources=[...cleanStrings(cluster.sourceNames),...cleanStrings(cluster.sourceDomains)].map(normalizeText);
    return sources.length>0&&sources.every((s)=>hidden.includes(s));
}
function localParts(date,timeZone){
    const parts=new Intl.DateTimeFormat("en-US",{
        timeZone,year:"numeric",month:"2-digit",day:"2-digit",hour:"2-digit",hourCycle:"h23",weekday:"short"
    }).formatToParts(date),m=Object.fromEntries(parts.map((p)=>[p.type,p.value])),weekday={
        Sun:0,Mon:1,Tue:2,Wed:3,Thu:4,Fri:5,Sat:6
    }
    [m.weekday]??0;
    return{
        hour:Number(m.hour),weekday,dateKey:`${m.year}-${m.month}-${m.day}`
    };
}
// -----------------------------------------------------------------------------
// Recent-cluster maintenance: compute cohesion, mark ambiguous groups and merge
// only very high-confidence duplicates. Aliases preserve old deep links.
// -----------------------------------------------------------------------------
exports.shiftInViewClusterMaintenance = onSchedule({
    schedule:"every 6 hours",timeZone:"UTC"
},async()=>{
    const snap=await db.collection("storyClusters").orderBy("updatedAt","desc").limit(240).get();const rows=snap.docs.map((d)=>({
        id:d.id,ref:d.ref,...d.data()
    })).filter((x)=>!x.mergedInto);for(const c of rows)await assessClusterCohesion(c);const merged=new Set();for(let i=0;i<rows.length;i++){
        if(merged.has(rows[i].id))continue;for(let j=i+1;j<rows.length;j++){
            if(merged.has(rows[j].id))continue;const score=clusterToClusterScore(rows[i],rows[j]);if(score>=.88){
                const winner=canonicalClusterWinner(rows[i],rows[j]),loser=winner.id===rows[i].id?rows[j]:rows[i];await mergeClusters(winner,
    loser);merged.add(loser.id);break;
            }
        }
    }
});
async function assessClusterCohesion(c){
    const ids=cleanStrings(c.articleIds).slice(0,12),searchKeys=clusterSearchKeys(cleanStrings(c.topics).map(normalizeText),
    cleanStrings(c.entities).map(normalizeText));
    if(ids.length<2){
        await c.ref.set({
            cohesionScore:1,needsReview:false,searchKeys
        },{
            merge:true
        });
        return;
    }
    const snaps=await db.getAll(...ids.map((id)=>db.doc(`articles/${id}`))),arts=snaps.filter((x)=>x.exists).map((x)=>x.data()),
    scores=[];
    for(const a of arts){
        const age=Math.abs(timestampMs(a.publishedAt)-timestampMs(c.lastPublishedAt||c.updatedAt))/3600000;
        scores.push(clusterScore({
            titleTok:tokens(firstText(a.title)),summaryTok:tokens(firstText(a.summary,a.description)),topics:cleanStrings(a.topics).map(normalizeText),
    entities:cleanStrings(a.entities).map(normalizeText),sourceDomain:domainOf(firstText(a.sourceUrl,a.url)),embedding:a.embedding
        },c,age));
    }
    const cohesion=scores.reduce((x,y)=>x+y,0)/Math.max(scores.length,1);
    await c.ref.set({
        cohesionScore:Math.round(cohesion*100)/100,needsReview:cohesion<.57,searchKeys,qualityCheckedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}
function clusterToClusterScore(a,b){
    const age=Math.abs(timestampMs(a.lastPublishedAt||a.updatedAt)-timestampMs(b.lastPublishedAt||b.updatedAt))/3600000;
    if(age>168)return 0;
    const title=jaccard(cleanStrings(a.titleTokens).length?cleanStrings(a.titleTokens):tokens(a.title),cleanStrings(b.titleTokens).length?cleanStrings(b.titleTokens):tokens(b.title)),
    topics=setOverlap(cleanStrings(a.topics),cleanStrings(b.topics)),entities=setOverlap(cleanStrings(a.entities),cleanStrings(b.entities)),
    semantic=cosine(a.embeddingCentroid,b.embeddingCentroid);
    return title*.46+topics*.14+entities*.22+Math.max(0,1-age/168)*.08+(semantic==null?0:semantic*.10);
}
function canonicalClusterWinner(a,b){
    return Number(a.canonicalQuality||0)>=Number(b.canonicalQuality||0)?a:b;
}
async function mergeClusters(winner,loser){
    const ids=Array.from(new Set([...cleanStrings(winner.articleIds),...cleanStrings(loser.articleIds)])),sourceNames=Array.from(new Set([...cleanStrings(winner.sourceNames),
    ...cleanStrings(loser.sourceNames)])),sourceDomains=Array.from(new Set([...cleanStrings(winner.sourceDomains),...cleanStrings(loser.sourceDomains)])),
    topics=Array.from(new Set([...cleanStrings(winner.topics),...cleanStrings(loser.topics)])),entities=Array.from(new Set([...cleanStrings(winner.entities),
    ...cleanStrings(loser.entities)]));
    await winner.ref.set({
        articleIds:ids,sourceNames,sourceDomains,sourceCount:Math.max(sourceNames.length,sourceDomains.length),topics,entities,
    searchKeys:clusterSearchKeys(topics.map(normalizeText),entities.map(normalizeText)),primarySourceAvailable:winner.primarySourceAvailable===true||loser.primarySourceAvailable===true,
    updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
    const writer=db.bulkWriter();
    ids.forEach((id)=>writer.set(db.doc(`articles/${id}`),{
        clusterId:winner.id,_shiftInViewInternalWrite:FieldValue.serverTimestamp()
    },{
        merge:true
    }));
    writer.set(db.doc(`clusterAliases/${loser.id}`),{
        targetClusterId:winner.id,mergedAt:FieldValue.serverTimestamp()
    });
    writer.delete(loser.ref);
    await writer.close();
}
// -----------------------------------------------------------------------------
// Helpers.
// -----------------------------------------------------------------------------
function cleanStrings(v){
    return Array.isArray(v)?v.map((x)=>String(x||"").trim()).filter(Boolean):[];
}
function firstText(...v){
    for(const x of v)if(typeof x==="string"&&x.trim())return x.trim();
    return "";
}
function normalizeText(v){
    return String(v||"").toLowerCase().trim().replace(/[^\p{L}\p{N}]+/gu," ").trim();
}
function slugify(v){
    return normalizeText(v).replace(/ /g,"-").replace(/^-+|-+$/g,"").slice(0,80);
}
function tokens(v){
    const stop=new Set(["the","and","for","with","from","that","this","into","new","says","after","will","are","was","has",
    "have","its","not"]);
    return normalizeText(v).split(/\s+/).filter((x)=>x.length>2&&!stop.has(x)).slice(0,40);
}
function jaccard(a,b){
    if(!a.length||!b.length)return 0;
    const A=new Set(a),B=new Set(b),inter=[...A].filter((x)=>B.has(x)).length,union=new Set([...A,...B]).size||1;
    return inter/union;
}
function setOverlap(a,b){
    if(!a.length||!b.length)return 0;
    const A=new Set(a.map(normalizeText)),B=new Set(b.map(normalizeText));
    const inter=[...A].filter((x)=>B.has(x)).length;
    return inter/Math.max(1,Math.min(A.size,B.size));
}
function validEmbedding(v){
    return Array.isArray(v)&&v.length>=2&&v.every((x)=>Number.isFinite(Number(x)));
}
function mergeEmbedding(oldValue, oldCount, next){
    if(!validEmbedding(next))return oldValue||null;
    if(!validEmbedding(oldValue)||oldValue.length!==next.length||oldCount<=0)return next.map(Number);
    return oldValue.map((x,i)=>(Number(x)*oldCount+Number(next[i]))/(oldCount+1));
}
function cosine(a,b){
    if(!validEmbedding(a)||!validEmbedding(b)||a.length!==b.length)return null;
    let dot=0,aa=0,bb=0;
    for(let i=0;i<a.length;i++){
        const x=Number(a[i]),y=Number(b[i]);
        dot+=x*y;
        aa+=x*x;
        bb+=y*y;
    }
    return aa&&bb?dot/(Math.sqrt(aa)*Math.sqrt(bb)):null;
}
function canonicalizeUrl(url){
    try{
        const u=new URL(String(url||""));
        [...u.searchParams.keys()].forEach((k)=>{
            if(/^utm_|^(ref|source|campaign|fbclid|gclid)$/i.test(k))u.searchParams.delete(k)
        });
        u.hash="";
        return u.toString();
    }
    catch{
        return String(url||"");
    }
}
function domainOf(url){
    try{
        return new URL(String(url||"")).hostname.toLowerCase().replace(/^www\./,"");
    }
    catch{
        return "";
    }
}
function timestampMs(v){
    if(!v)return 0;
    if(typeof v.toMillis==="function")return v.toMillis();
    if(v._seconds)return Number(v._seconds)*1000;
    const d=new Date(v);
    return Number.isNaN(d.getTime())?0:d.getTime();
}
function dateKey(date){
    const parts=new Intl.DateTimeFormat("en-CA",{
        timeZone:"Europe/Istanbul",year:"numeric",month:"2-digit",day:"2-digit"
    }).formatToParts(date);
    const m=Object.fromEntries(parts.map((p)=>[p.type,p.value]));
    return `${m.year}-${m.month}-${m.day}`;
}
function dateKeysBack(count){
    const out=[],now=new Date();
    for(let i=0;i<count;i++)out.push(dateKey(new Date(now.getTime()-i*86400000)));
    return out;
}
function chunkString(s,n){
    const out=[];
    for(let i=0;i<s.length;i+=n)out.push(s.slice(i,i+n));
    return out;
}
function serialize(v){
    if(v==null)return v;
    if(Array.isArray(v))return v.map(serialize);
    if(typeof v.toDate==="function")return v.toDate().toISOString();
    if(typeof v==="object"){
        const o={
        };
        for(const[k,x]of Object.entries(v))o[k]=serialize(x);
        return o;
    }
    return v;
}
// -----------------------------------------------------------------------------
// Consolidated originality layer: these systems are evidence-constrained. They only
// summarize observable attribution, structured commitments, explicit impact
// links and structured unresolved/resolved questions. Missing structure is
// reported as missing; it is never fabricated from generic prose.
// -----------------------------------------------------------------------------
async function recordSourceIndependence(clusterId){

    const c=await db.doc(`storyClusters/${clusterId}`).get();
    if(!c.exists)return null;
    const ids=cleanStrings(c.data().articleIds).slice(0,30);
    if(!ids.length)return null;

    const snaps=await db.getAll(...ids.map(id=>db.doc(`articles/${id}`)));
    const articles=snaps.filter(s=>s.exists).map(s=>({
        id:s.id,...s.data()
    }));

    const result=originality.sourceIndependence(articles);
    const chains=result.chains.map(x=>({
        rootDomain:x.rootDomain,members:x.members,memberCount:x.memberCount
    }));

    await db.doc(`storyClusters/${clusterId}/intelligence/sourceIndependence`).set({
        ...result,chains,method:"explicit attribution + syndication chain heuristic",modelVersion:"source-independence-v1.0",
    updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });

    await c.ref.set({
        independentReportingChains:result.independentChains,echoRatio:result.echoRatio,sourceIndependenceConfidence:result.confidence
    },{
        merge:true
    });

    return result;
}

function structuredObjects(v){
    return Array.isArray(v)?v.filter(x=>x&&typeof x==="object"&&!Array.isArray(x)):[];
}
function commitmentKey(x,article){
    const explicit=firstText(x.key,x.commitmentId);
    if(explicit)return slugify(explicit);
    const subject=firstText(x.subject,x.entity,cleanStrings(article.entities)[0],"unknown");
    const category=firstText(x.category,x.type,"commitment");
    const statement=firstText(x.statement,x.text,x.claim);
    return slugify(`${subject}-${category}-${statement.replace(/\b\d{4}-\d{2}-\d{2}\b/g,"")}`).slice(0,140);
}
async function recordCommitments(articleId,article,clusterId){

    for(const x of structuredObjects(article.commitments).slice(0,12)){

        const statement=firstText(x.statement,x.text,x.claim);
        if(!statement)continue;
        const key=commitmentKey(x,article);
        if(!key)continue;
        const ref=db.doc(`commitments/${key}`);
        const prev=await ref.get();
        const before=prev.exists?prev.data()||{
        }:{
        };
        const target=firstText(x.targetDate,x.expectedBy,x.deadline);
        const gap=originality.expectationGap(firstText(before.currentTargetDate,before.initialTargetDate),target,firstText(x.status,
    before.status,"open"));

        const subject=firstText(x.subject,x.entity,cleanStrings(article.entities)[0],"Unknown subject"),category=firstText(x.category,
    x.type,"Commitment");

        await ref.set({
            key,subject,category,statement,initialTargetDate:firstText(before.initialTargetDate,target),previousTargetDate:firstText(before.currentTargetDate),
    currentTargetDate:target||firstText(before.currentTargetDate),status:gap.status,gapDays:gap.gapDays,direction:gap.direction,
    lastArticleId:articleId,lastClusterId:clusterId,sourceName:firstText(article.sourceName),updatedAt:FieldValue.serverTimestamp(),
    createdAt:before.createdAt||FieldValue.serverTimestamp(),modelVersion:"commitment-v1.0"
        },{
            merge:true
        });

        await db.doc(`commitments/${key}/history/${articleId}`).set({
            articleId,clusterId,subject,category,statement,targetDate:target,status:firstText(x.status,"open"),sourceName:firstText(article.sourceName),
    sourceUrl:firstText(article.canonicalUrl,article.sourceUrl,article.url),observedAt:article.publishedAt||article.createdAt||Timestamp.now(),
    createdAt:FieldValue.serverTimestamp()
        },{
            merge:true
        });

        await db.doc(`storyClusters/${clusterId}/commitmentRefs/${key}`).set({
            commitmentId:key,subject,category,statement,updatedAt:FieldValue.serverTimestamp()
        },{
            merge:true
        });

    }

}
async function recordImpactChain(articleId,article,clusterId){

    const links=originality.normalizeImpactLinks(article.impactLinks,articleId);
    if(!links.length)return;

    for(const e of links){
        await db.doc(`storyClusters/${clusterId}/impactEdges/${e.key}`).set({
            ...e,sourceArticleIds:FieldValue.arrayUnion(articleId),updatedAt:FieldValue.serverTimestamp(),modelVersion:"impact-chain-v1.0"
        },{
            merge:true
        });
    }

}
async function recordUnresolvedQuestions(articleId,article,clusterId){

    const open=originality.normalizeQuestions(article.unresolvedQuestions),resolved=originality.normalizeQuestions(article.resolvedQuestions);

    for(const q of open){
        const ref=db.doc(`storyClusters/${clusterId}/unresolvedQuestions/${q.key}`);
        const old=await ref.get();
        if(old.exists&&old.get("status")==="resolved")continue;
        await ref.set({
            question:q.question,status:"open",firstSeenArticleId:old.exists?old.get("firstSeenArticleId")||articleId:articleId,
    lastSeenArticleId:articleId,evidenceArticleIds:FieldValue.arrayUnion(articleId,...q.evidenceArticleIds),firstSeenAt:old.exists?old.get("firstSeenAt")||FieldValue.serverTimestamp():FieldValue.serverTimestamp(),
    updatedAt:FieldValue.serverTimestamp(),modelVersion:"unresolved-v1.0"
        },{
            merge:true
        });
    }

    for(const q of resolved){
        const ref=db.doc(`storyClusters/${clusterId}/unresolvedQuestions/${q.key}`);
        await ref.set({
            question:q.question,status:"resolved",resolvedByArticleId:articleId,evidenceArticleIds:FieldValue.arrayUnion(articleId,
    ...q.evidenceArticleIds),resolvedAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp(),modelVersion:"unresolved-v1.0"
        },{
            merge:true
        });
    }

}
// -----------------------------------------------------------------------------
// Signature intelligence is grouped into four product systems.
// These derived records power Change Intelligence (claim evolution + knowledge
// freshness), Evidence Dynamics, Signal Quality (information yield), and
// Expectations & Impact. The backend remains evidence-constrained.
// -----------------------------------------------------------------------------
async function recordClaimEvolution(articleId,article,clusterId){

    const current=cleanStrings(article.claims).concat(cleanStrings(article.factualClaims));
    if(!current.length)return;

    const cluster=await db.doc(`storyClusters/${clusterId}`).get();
    if(!cluster.exists)return;
    const ids=cleanStrings(cluster.data().articleIds).filter(id=>id!==articleId).slice(0,24);

    const snaps=ids.length?await db.getAll(...ids.map(id=>db.doc(`articles/${id}`))):[];
    const prior=[];

    for(const snap of snaps){
        if(!snap.exists)continue;
        const d=snap.data()||{
        };
        for(const claim of cleanStrings(d.claims).concat(cleanStrings(d.factualClaims)))prior.push({
            claim,articleId:snap.id,sourceName:firstText(d.sourceName),publishedAt:serialize(d.publishedAt||d.createdAt)
        });
    }

    const events=originality.claimEvolution(current,prior).slice(0,16);
    const old=await db.collection(`storyClusters/${clusterId}/claimEvolution`).where("sourceArticleId","==",articleId).get().catch(()=>null);
    if(old&&!old.empty){
        const w=db.bulkWriter();
        old.docs.forEach(d=>w.delete(d.ref));
        await w.close();
    }

    for(let i=0;i<events.length;i++){
        const e=events[i];
        const id=`${articleId}-${String(i).padStart(2,"0")}-${e.key.slice(0,60)}`;
        await db.doc(`storyClusters/${clusterId}/claimEvolution/${id}`).set({
            ...e,sourceArticleId:articleId,sourceName:firstText(article.sourceName),sourcePublishedAt:article.publishedAt||article.createdAt||Timestamp.now(),
    modelVersion:"claim-evolution-v1.0",createdAt:FieldValue.serverTimestamp()
        },{
            merge:true
        });
    }

}
async function recordKnowledgeFreshness(articleId,article,clusterId){

    const claims=cleanStrings(article.claims).concat(cleanStrings(article.factualClaims));
    const explicit=originality.normalizeClaimUpdates(article);
    const observedAt=article.publishedAt||article.createdAt||Timestamp.now();

    const explicitByKey=new Map(explicit.map(x=>[x.key,x]));

    for(const claim of claims.slice(0,30)){
        const key=originality.slug(claim);
        if(!key)continue;
        const update=explicitByKey.get(key)||{
        };
        const ref=db.doc(`storyClusters/${clusterId}/knowledgeFreshness/${key}`);
        const old=await ref.get();
        const oldData=old.exists?old.data()||{
        }:{
        };
        const state=originality.knowledgeFreshness({
            explicitStatus:firstText(update.status,oldData.status,"current"),latestEvidenceAt:serialize(observedAt),validUntil:firstText(update.validUntil,
    oldData.validUntil),timeSensitive:update.timeSensitive===true||oldData.timeSensitive===true
        });
        await ref.set({
            claim,key,status:state.status,ageDaysAtUpdate:state.ageDays,freshnessScore:state.freshnessScore,timeSensitive:state.timeSensitive,
    validUntil:state.validUntil,lastEvidenceAt:observedAt,lastEvidenceArticleId:articleId,evidenceArticleIds:FieldValue.arrayUnion(articleId,
    ...cleanStrings(update.evidenceArticleIds)),updatedAt:FieldValue.serverTimestamp(),modelVersion:"knowledge-freshness-v1.0"
        },{
            merge:true
        });
    }

    for(const update of explicit){
        const key=update.key;
        if(!key)continue;
        const ref=db.doc(`storyClusters/${clusterId}/knowledgeFreshness/${key}`);
        const old=await ref.get();
        const oldData=old.exists?old.data()||{
        }:{
        };
        const state=originality.knowledgeFreshness({
            explicitStatus:update.status,latestEvidenceAt:serialize(observedAt),validUntil:update.validUntil,timeSensitive:update.timeSensitive
        });
        await ref.set({
            claim:update.claim,key,status:state.status,ageDaysAtUpdate:state.ageDays,freshnessScore:state.freshnessScore,
    timeSensitive:state.timeSensitive,validUntil:state.validUntil,lastEvidenceAt:observedAt,lastEvidenceArticleId:articleId,
    evidenceArticleIds:FieldValue.arrayUnion(articleId,...update.evidenceArticleIds),updatedAt:FieldValue.serverTimestamp(),
    modelVersion:"knowledge-freshness-v1.0"
        },{
            merge:true
        });
        if(update.replacesClaim){
            const replacedKey=originality.slug(update.replacesClaim);
            if(replacedKey)await db.doc(`storyClusters/${clusterId}/knowledgeFreshness/${replacedKey}`).set({
                claim:update.replacesClaim,status:"superseded",supersededByClaimKey:key,supersededByArticleId:articleId,updatedAt:FieldValue.serverTimestamp(),
    modelVersion:"knowledge-freshness-v1.0"
            },{
                merge:true
            });
        }
    }

}
async function recordInformationYield(clusterId){

    const clusterSnap=await db.doc(`storyClusters/${clusterId}`).get();
    if(!clusterSnap.exists)return;
    const articleIds=cleanStrings(clusterSnap.data().articleIds);
    if(!articleIds.length)return;

    const deltas=await db.collection(`storyClusters/${clusterId}/informationDeltas`).limit(80).get().catch(()=>null);
    let claimOccurrences=0;
    const novel=[];
    if(deltas)for(const d of deltas.docs){
        const x=d.data()||{
        };
        claimOccurrences+=Number(x.claimCount||0);
        novel.push(...cleanStrings(x.novelClaims));
    }

    const sourceDoc=await db.doc(`storyClusters/${clusterId}/intelligence/sourceIndependence`).get().catch(()=>null);
    const source=sourceDoc&&sourceDoc.exists?sourceDoc.data()||{
    }:{
    };
    const uniqueNovel=Array.from(new Set(novel.map(x=>normalizeText(x)).filter(Boolean)));

    const result=originality.informationYield({
        articleCount:articleIds.length,claimOccurrences,uniqueNovelClaims:uniqueNovel.length,independentChains:Number(source.independentChains||0),
    echoRatio:Number(source.echoRatio||0)
    });

    await db.doc(`storyClusters/${clusterId}/intelligence/informationYield`).set({
        ...result,method:"structured novelty + source-independence coverage efficiency",modelVersion:"information-yield-v1.0",
    updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
    await clusterSnap.ref.set({
        informationYieldScore:result.informationYieldScore,informationYieldLabel:result.informationYieldLabel,estimatedNoiseRatio:result.estimatedNoiseRatio
    },{
        merge:true
    });

}
async function recordAttentionInformationGap(clusterId){

    const ref=db.doc(`storyClusters/${clusterId}`),snap=await ref.get();
    if(!snap.exists)return;
    const c=snap.data()||{
    };

    const infoSnap=await db.doc(`storyClusters/${clusterId}/intelligence/informationYield`).get().catch(()=>null),sourceSnap=await db.doc(`storyClusters/${clusterId}/intelligence/sourceIndependence`).get().catch(()=>null);

    const info=infoSnap&&infoSnap.exists?infoSnap.data()||{
    }:{
    },source=sourceSnap&&sourceSnap.exists?sourceSnap.data()||{
    }:{
    };

    const label=cleanStrings(c.topics)[0]||cleanStrings(c.entities)[0]||"";
    let persistence={
    };
    if(label){
        const t=await db.doc(`trends/${slugify(label)}`).get().catch(()=>null);
        if(t&&t.exists)persistence={
            score:Number(t.get("persistenceScore")||0),status:firstText(t.get("persistenceStatus"))
        };
    }

    const result=originality.attentionInformationGap({
        articleCount:cleanStrings(c.articleIds).length,informationYieldScore:Number(info.informationYieldScore||0),independentChains:Number(source.independentChains||0),
    signalScore:Number(c.signalScore||0),persistenceScore:Number(persistence.score||0),primarySourceAvailable:c.primarySourceAvailable===true
    });

    await db.doc(`storyClusters/${clusterId}/intelligence/attentionInformationGap`).set({
        ...result,method:"coverage volume vs structured information/evidence density",modelVersion:"attention-information-gap-v1.0",
    updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });

    await ref.set({
        attentionInformationGap:result.gap,attentionInformationLabel:result.label,_shiftInViewInternalWrite:FieldValue.serverTimestamp()
    },{
        merge:true
    });

}
async function recordAsOfSnapshot(clusterId,articleId,article){

    const clusterSnap=await db.doc(`storyClusters/${clusterId}`).get();
    if(!clusterSnap.exists)return;
    const cluster=clusterSnap.data()||{
    };

    const [sourceSnap,yieldSnap,gapSnap,freshSnap,questionSnap,commitRefSnap]=await Promise.all([
    db.doc(`storyClusters/${clusterId}/intelligence/sourceIndependence`).get().catch(()=>null),db.doc(`storyClusters/${clusterId}/intelligence/informationYield`).get().catch(()=>null),
    db.doc(`storyClusters/${clusterId}/intelligence/attentionInformationGap`).get().catch(()=>null),db.collection(`storyClusters/${clusterId}/knowledgeFreshness`).limit(100).get().catch(()=>null),
    db.collection(`storyClusters/${clusterId}/unresolvedQuestions`).limit(100).get().catch(()=>null),db.collection(`storyClusters/${clusterId}/commitmentRefs`).limit(50).get().catch(()=>null)
    ]);

    const source=sourceSnap&&sourceSnap.exists?sourceSnap.data()||{
    }:{
    },yieldData=yieldSnap&&yieldSnap.exists?yieldSnap.data()||{
    }:{
    },gap=gapSnap&&gapSnap.exists?gapSnap.data()||{
    }:{
    };

    const freshnessCounts={
        current:0,aging:0,superseded:0,disputed:0,stale:0
    };
    if(freshSnap)freshSnap.docs.forEach(d=>{
        const x=firstText(d.get("status"),"current");freshnessCounts[x]=(freshnessCounts[x]||0)+1;
    });

    const openQuestions=questionSnap?questionSnap.docs.filter(d=>firstText(d.get("status"),"open")!=="resolved").length:0;

    const commitmentCounts={
        open:0,delayed:0,overdue:0,met:0
    };
    if(commitRefSnap&&!commitRefSnap.empty){
        const refs=commitRefSnap.docs.map(d=>db.doc(`commitments/${d.id}`));
        const cs=refs.length?await db.getAll(...refs):[];
        cs.filter(x=>x.exists).forEach(d=>{
            const status=firstText(d.get("status"),"open");commitmentCounts[status]=(commitmentCounts[status]||0)+1;if(d.get("direction")==="delayed")commitmentCounts.delayed++;
        });
    }

    const label=cleanStrings(cluster.topics)[0]||cleanStrings(cluster.entities)[0]||"";
    let persistence={
    };
    if(label){
        const t=await db.doc(`trends/${slugify(label)}`).get().catch(()=>null);
        if(t&&t.exists)persistence={
            status:firstText(t.get("persistenceStatus")),score:Number(t.get("persistenceScore")||0)
        };
    }

    const summary=originality.asOfSummary({
        cluster,sourceIndependence:source,informationYield:yieldData,attentionGap:gap,persistence,freshnessCounts,openQuestions,
    commitmentCounts
    });

    const ref=db.collection(`storyClusters/${clusterId}/asOfSnapshots`).doc();
    await ref.create({
        ...summary,triggerArticleId:articleId,triggerArticlePublishedAt:article.publishedAt||article.createdAt||Timestamp.now(),
    capturedAt:FieldValue.serverTimestamp(),capturedAtMs:Date.now(),modelVersion:"as-of-v1.0",hindsightGuard:"Immutable capture: later evidence does not rewrite this knowledge-state snapshot.",
    caveat:"Historical reconstruction begins when ShiftInView started capturing knowledge snapshots."
    });

}
// -----------------------------------------------------------------------------
// Measurable intelligence — Information Delta, Consensus Drift,
// calibrated forecasts, quality telemetry, and versioned scoring models.
// -----------------------------------------------------------------------------
async function recordInformationDelta(articleId, article, clusterId) {

    const clusterSnap=await db.doc(`storyClusters/${clusterId}`).get();
    if(!clusterSnap.exists)return;

    const ids=cleanStrings(clusterSnap.data().articleIds).filter((id)=>id!==articleId).slice(0,20);

    const priorSnaps=ids.length?await db.getAll(...ids.map((id)=>db.doc(`articles/${id}`))):[];

    const priorClaims=priorSnaps.filter((s)=>s.exists).flatMap((s)=>cleanStrings(s.data().claims).concat(cleanStrings(s.data().factualClaims)));

    const incoming=cleanStrings(article.claims).concat(cleanStrings(article.factualClaims));

    const delta=quality.informationDelta(incoming,priorClaims);

    const summary=delta.claimCount===0
    ? "No structured claims were available, so ShiftInView will not invent a delta."
    : delta.novelClaims.length
    ? `${delta.novelClaims.length} of ${delta.claimCount} structured claim(s) add materially new information.`
    : "This coverage mostly repeats information already present in the development.";

    await db.doc(`storyClusters/${clusterId}/informationDeltas/${articleId}`).set({
        articleId,clusterId,novelClaims:delta.novelClaims,repeatedClaims:delta.repeatedClaims,noveltyScore:delta.noveltyScore,
    claimCount:delta.claimCount,summary,sourceName:firstText(article.sourceName),sourceUrl:firstText(article.canonicalUrl,
    article.sourceUrl,article.url),publishedAt:article.publishedAt||article.createdAt||Timestamp.now(),modelVersion:"delta-v1.0",
    createdAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });

    await db.doc(`articles/${articleId}`).set({
        informationNoveltyScore:delta.noveltyScore,_shiftInViewInternalWrite:FieldValue.serverTimestamp()
    },{
        merge:true
    });

}
async function recordMaterialChange(articleId,article,clusterId){
    const deltaSnap=await db.doc(`storyClusters/${clusterId}/informationDeltas/${articleId}`).get().catch(()=>null);
    const delta=deltaSnap&&deltaSnap.exists?deltaSnap.data():{};
    const mutations=await db.collection(`storyClusters/${clusterId}/claimEvolution`).where("sourceArticleId","==",articleId).limit(12).get().catch(()=>null);
    const novelty=Number(delta.noveltyScore||0),novelClaims=cleanStrings(delta.novelClaims),eventType=normalizeText(article.eventType||"");
    const correction=Boolean(article.correctionOf)||eventType.includes("correction")||eventType.includes("retraction");
    const outcomeChange=Boolean(article.observedOutcome)||Boolean(article.expectedOutcome)||cleanStrings(article.resolvedQuestions).length>0;
    const claimChange=Boolean(mutations&&!mutations.empty);
    const kinds=[];
    if(novelClaims.length)kinds.push("new_information");
    if(claimChange)kinds.push("claim_change");
    if(correction)kinds.push("correction");
    if(outcomeChange)kinds.push("expectation_or_resolution");
    const score=Math.min(1,novelty*.65+(claimChange?.22:0)+(correction?.35:0)+(outcomeChange?.2:0));
    if(score<.2||!kinds.length)return null;
    const occurredAt=article.publishedAt||article.createdAt||Timestamp.now();
    const summary=correction?"A correction or retraction materially changed the development.":
        claimChange?"A tracked claim changed materially.":
        novelClaims.length?`${novelClaims.length} materially new structured claim(s) were added.`:
        "The development changed materially.";
    const ref=db.doc(`storyClusters/${clusterId}/materialChanges/${articleId}`);
    let isNew=false;
    await db.runTransaction(async(tx)=>{
        const previous=await tx.get(ref);isNew=!previous.exists;
        tx.set(ref,{articleId,clusterId,summary,kinds,score,occurredAt,sourceName:firstText(article.sourceName),createdAt:FieldValue.serverTimestamp(),modelVersion:"material-change-v1.0"},{merge:true});
        const patch={lastMaterialChangeAt:occurredAt,lastMaterialChangeSummary:summary,lastMaterialChangeKinds:kinds,materialityScore:score,lastMaterialChangeArticleId:articleId};
        if(isNew)patch.materialChangeCount=FieldValue.increment(1);
        tx.set(db.doc(`storyClusters/${clusterId}`),patch,{merge:true});
    });
    if(isNew)await notifyMaterialChangeSubscribers(clusterId,articleId,summary,score,kinds);
    return {summary,kinds,score,occurredAt};
}
async function notifyMaterialChangeSubscribers(clusterId,articleId,summary,score,kinds){
    const subs=await db.collection("materialAlertSubscriptions").where("clusterId","==",clusterId).where("enabled","==",true).limit(500).get().catch(()=>null);
    if(!subs||subs.empty)return;
    const writer=db.bulkWriter();
    subs.docs.forEach((sub)=>{
        const uid=firstText(sub.get("uid"));if(!uid)return;
        const ref=db.collection(`users/${uid}/notifications`).doc();
        writer.set(ref,{type:"breaking",systemKind:"material_change",title:"Meaningful change",body:summary,materialKinds:kinds,clusterId,articleId,materialityScore:score,createdAt:FieldValue.serverTimestamp(),read:false});
    });
    await writer.close();
}

async function recordConsensusSnapshot(clusterId, cluster) {

    if(!cluster)return;
    const history=db.collection(`storyClusters/${clusterId}/consensusHistory`);

    const latest=await history.orderBy("createdAt","desc").limit(1).get().catch(()=>null);
    const prev=latest&&!latest.empty?latest.docs[0].data():null;

    const status=firstText(cluster.agreementStatus,"insufficient data"),note=firstText(cluster.agreementNote);

    if(prev&&prev.status===status&&prev.note===note&&Number(prev.sourceCount||0)===Number(cluster.sourceCount||0))return;

    const drift=prev?quality.consensusDrift(firstText(prev.status,"insufficient data"),status):"baseline";

    await history.add({
        status,note,drift,sourceCount:Number(cluster.sourceCount||0),primarySourceAvailable:cluster.primarySourceAvailable===true,
    signalScore:Number(cluster.signalScore||0),signalModelVersion:firstText(cluster.signalModelVersion,quality.MODEL_VERSION),
    createdAt:FieldValue.serverTimestamp()
    });

    await db.doc(`storyClusters/${clusterId}`).set({
        consensusDrift:drift,consensusUpdatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });

}
exports.shiftInViewForecastCalibration = onDocumentWritten("forecastPredictions/{forecastId}",async(event)=>{

    if(!event.data?.after?.exists)return;const d=event.data.after.data()||{
    };const p=Number(d.probability);const outcome=d.outcome??d.resolvedOutcome;
    const resolved=d.resolved===true||outcome===true||outcome===false||outcome===0||outcome===1;if(!resolved||!Number.isFinite(p))return;
    await event.data.after.ref.set({
        brierScore:quality.brierScore(p,outcome),calibrationProcessedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
    await recomputeForecastCalibration();
});
async function recomputeForecastCalibration(){
    const snap=await db.collection("forecastPredictions").where("resolved","==",true).limit(1000).get().catch(()=>null);
    if(!snap)return;
    const rows=snap.docs.map((d)=>d.data()).filter((d)=>Number.isFinite(Number(d.probability))&&(d.outcome===true||d.outcome===false||d.outcome===0||d.outcome===1));
    const summary=quality.calibrationSummary(rows);
    await db.doc("forecastCalibration/summary").set({
        ...summary,method:"Brier score + reliability bins",modelVersion:"forecast-calibration-v1.0",updatedAt:FieldValue.serverTimestamp()
    },{
        merge:true
    });
}

async function deleteExpiredReceipts(collectionName,now){
    let deleted=0;
    for(let page=0;page<8;page++){
        const snap=await db.collection(collectionName).where("expiresAt","<=",now).limit(400).get();
        if(snap.empty)break;
        const batch=db.batch();
        snap.docs.forEach((doc)=>batch.delete(doc.ref));
        await batch.commit();
        deleted+=snap.size;
        if(snap.size<400)break;
    }
    return deleted;
}
exports.shiftInViewReceiptCleanup = onSchedule({
    schedule:"every 24 hours",timeZone:"UTC"
},async()=>{
    const now=Timestamp.now();
    const [pipelineDeleted,socialDeleted]=await Promise.all([
        deleteExpiredReceipts("pipelineReceipts",now),
        deleteExpiredReceipts("socialEventReceipts",now)
    ]);
    await db.doc("operationsHealth/receiptCleanup").set({
        lastCleanupAt:FieldValue.serverTimestamp(),pipelineDeleted,socialDeleted
    },{merge:true});
});

exports.shiftInViewQualityTelemetry = onSchedule({
    schedule:"every 6 hours",timeZone:"UTC"
},async()=>{

    const [articles,clusters,sources]=await Promise.all([db.collection("articles").orderBy("pipelineProcessedAt","desc").limit(300).get().catch(()=>null),
    db.collection("storyClusters").orderBy("updatedAt","desc").limit(300).get().catch(()=>null),db.collection("sourceProfiles").limit(300).get().catch(()=>null)]);
    const ar=articles?articles.docs.map(d=>d.data()):[],cl=clusters?clusters.docs.map(d=>d.data()):[],sp=sources?sources.docs.map(d=>d.data()):[];
    const pct=(n,d)=>d?Math.round(n/d*1000)/10:0;
    const metrics={
        sampledArticles:ar.length,sampledClusters:cl.length,sampledSources:sp.length,pipelineCoveragePct:pct(ar.filter(x=>x.pipelineProcessedAt).length,
    ar.length),pipelineFailurePct:pct(ar.filter(x=>x.pipelineState==="failed").length,ar.length),
    articlesWithStructuredClaimsPct:pct(ar.filter(x=>cleanStrings(x.claims).length||cleanStrings(x.factualClaims).length).length,ar.length),
    articlesWithReviewedClaimsPct:pct(ar.filter(x=>(cleanStrings(x.claims).length||cleanStrings(x.factualClaims).length)&&Number(x?.semanticEnrichment?.generatedClaimCount||0)===0).length,ar.length),
    articlesWithAutoExtractedClaimsPct:pct(ar.filter(x=>Number(x?.semanticEnrichment?.generatedClaimCount||0)>0).length,ar.length),
    articlesWithGroundedAutoClaimsPct:pct(ar.filter(x=>Number(x?.semanticEnrichment?.generatedClaimCount||0)>0&&x?.semanticEnrichment?.grounding?.grounded===true).length,ar.filter(x=>Number(x?.semanticEnrichment?.generatedClaimCount||0)>0).length),
    articlesWithPrimaryOrResearchSourcePct:pct(ar.filter(x=>PRIMARY_TYPES.has(x.sourceType)).length,ar.length),
    clustersNeedingReviewPct:pct(cl.filter(x=>x.needsReview===true).length,cl.length),clustersWithPrimaryPct:pct(cl.filter(x=>x.primarySourceAvailable===true).length,
    cl.length),clustersWithConsensusPct:pct(cl.filter(x=>["broad agreement","partial agreement","mixed"].includes(x.agreementStatus)).length,
    cl.length),clustersWithLowAgreementConfidencePct:pct(cl.filter(x=>x.agreementConfidence==="low").length,cl.length),
    meanSourceTransparency:sp.length?Math.round(sp.reduce((s,x)=>s+Number(x.transparencyScore||0),0)/sp.length*10)/10:0,
    signalModelVersion:quality.MODEL_VERSION,clusterModelVersion:quality.CLUSTER_MODEL_VERSION,updatedAt:FieldValue.serverTimestamp()
    };
    await db.doc("qualityMetrics/current").set(metrics,{
        merge:true
    });
});
// -----------------------------------------------------------------------------
// Controlled source ingestion. Sources are server-owned Firestore records
// under sourceRegistry and must explicitly opt in with ingestionAllowed=true.
// No default third-party feed is bundled: licensing/terms remain an editorial
// configuration decision rather than an assumption in code.
// -----------------------------------------------------------------------------
exports.shiftInViewIngestConfiguredSources = onSchedule({
    schedule:"every 30 minutes",timeZone:"UTC",timeoutSeconds:300,memory:"512MiB"
},async()=>{

    const snap=await db.collection("sourceRegistry").where("enabled","==",true).where("ingestionAllowed","==",true).limit(40).get();
    const tierWeight={core:0,standard:1,experimental:2};
    const sources=snap.docs.map(d=>({
        id:d.id,...d.data()
    })).sort((a,b)=>(tierWeight[String(a.qualityTier||"standard")]??1)-(tierWeight[String(b.qualityTier||"standard")]??1));
    const results=[];
    for(let offset=0;offset<sources.length;offset+=4){

        const batch=sources.slice(offset,offset+4);
        results.push(...await Promise.all(batch.map(ingestOneSource)));
    }

    await db.doc("ingestionRuns/latest").set({
        sourceCount:sources.length,results,completedAt:FieldValue.serverTimestamp(),pipelineVersion:"rss-atom-v1.0"
    },{
        merge:true
    });
});
async function ingestOneSource(source){

    const stateRef=db.doc(`sourceRegistry/${source.id}`);

    try{

        const rows=await ingestion.fetchFeed(source);
        let created=0,updated=0,unchanged=0,rejected=0;

        for(const row of rows){

            if(!row.articleId||!row.canonicalUrl||!row.title){
                rejected++;
                continue;
            }

            const ref=db.doc(`articles/${row.articleId}`),existing=await ref.get();

            if(existing.exists&&existing.get("contentFingerprint")===row.contentFingerprint){
                unchanged++;
                continue;
            }

            const publishedAt=row.publishedAtIso?Timestamp.fromDate(new Date(row.publishedAtIso)):FieldValue.serverTimestamp();

            const patch={
                title:row.title,summary:row.summary,imageUrl:row.imageUrl||"",sourceName:row.sourceName,sourceUrl:row.sourceUrl,canonicalUrl:row.canonicalUrl,
    sourceType:row.sourceType,topics:row.topics,entities:row.entities,author:row.author,publishedAt,ingestionSourceId:source.id,
    contentFingerprint:row.contentFingerprint,ingestionPipelineVersion:"rss-atom-v1.0",lastIngestedAt:FieldValue.serverTimestamp()
            };

            if(existing.exists){
                await ref.set(patch,{
                    merge:true
                });
                updated++;
            }
            else{
                await ref.create({
                    ...patch,createdAt:FieldValue.serverTimestamp()
                });
                created++;
            }

        }

        await stateRef.set({
            lastIngestionStatus:"ok",lastIngestionAt:FieldValue.serverTimestamp(),lastIngestionCounts:{
                created,updated,unchanged,rejected
            },lastIngestionError:FieldValue.delete()
        },{
            merge:true
        });

        return {
            sourceId:source.id,status:"ok",created,updated,unchanged,rejected
        };

    }
    catch(error){
        const message=String(error?.message||error).slice(0,500);
        await stateRef.set({
            lastIngestionStatus:"error",lastIngestionAt:FieldValue.serverTimestamp(),lastIngestionError:message
        },{
            merge:true
        });
        return {
            sourceId:source.id,status:"error",error:message
        };
    }

}
// -----------------------------------------------------------------------------
// Bounded temporal ecosystem + non-causal market context.
// Both are evidence/data-provider driven. The server does not infer relationships
// or price causality from prose when structured input is absent.
// -----------------------------------------------------------------------------
async function recordEntityRelationships(articleId, article, clusterId){

    const raw=Array.isArray(article.relationships)?article.relationships:(Array.isArray(article.entityRelations)?article.entityRelations:[]);

    for(const item of raw.slice(0,24)){

        if(!item||typeof item!=="object")continue;

        const source=firstText(item.sourceEntity,item.source,item.from),target=firstText(item.targetEntity,item.target,item.to),
    relation=firstText(item.relationType,item.relation,item.type,"related_to");

        const confidence=Math.max(0,Math.min(1,Number(item.confidence||0)));
        if(!source||!target||source===target||confidence<.45)continue;

        const id=`${slugify(source)}--${slugify(relation)}--${slugify(target)}`.slice(0,480),ref=db.doc(`entityRelations/${id}`);

        const evidence=Array.from(new Set([articleId,...cleanStrings(item.evidenceArticleIds)])).slice(0,80);

        await db.runTransaction(async tx=>{
            const snap=await tx.get(ref),before=snap.exists?snap.data()||{
            }:{
            };const allEvidence=Array.from(new Set([...cleanStrings(before.evidenceArticleIds),...evidence])).slice(0,80),
    clusters=Array.from(new Set([...cleanStrings(before.clusterIds),clusterId])).slice(-40);tx.set(ref,{
                sourceEntity:source,targetEntity:target,relationType:relation,confidence:Math.max(Number(before.confidence||0),
    confidence),evidenceArticleIds:allEvidence,evidenceCount:allEvidence.length,clusterIds:clusters,active:item.active!==false,
    firstSeenAt:before.firstSeenAt||FieldValue.serverTimestamp(),lastSeenAt:FieldValue.serverTimestamp(),validUntil:item.validUntil||before.validUntil||null,
    modelVersion:"temporal-entity-graph-v1.0"
            },{
                merge:true
            });
        });

    }

}
async function recordStructuredMarketContext(articleId,article,clusterId){

    const raw=Array.isArray(article.marketContext)?article.marketContext:(Array.isArray(article.marketObservations)?article.marketObservations:[]);
    if(!raw.length)return;

    const entities=cleanStrings(article.entities).slice(0,12);

    for(const item of raw.slice(0,12)){

        if(!item||typeof item!=="object")continue;
        const symbol=firstText(item.assetSymbol,item.symbol),name=firstText(item.assetName,item.name),windowLabel=firstText(item.windowLabel,
    item.window,"event window"),provider=firstText(item.provider,item.sourceName),providerUrl=firstText(item.providerUrl,
    item.sourceUrl);
        const pct=Number(item.changePct);
        if(!symbol&&!name)continue;

        let observedAt=article.publishedAt||article.createdAt||Timestamp.now();
        if(item.observedAt){
            try{
                const dt=new Date(item.observedAt);
                if(Number.isFinite(dt.getTime()))observedAt=Timestamp.fromDate(dt);
            }
            catch{
            }
        }

        const id=`${clusterId}-${slugify(symbol||name)}-${articleId}`.slice(0,480);
        await db.doc(`marketContext/${id}`).set({
            clusterId,articleId,assetSymbol:symbol,assetName:name,changePct:Number.isFinite(pct)?pct:null,windowLabel,provider,
    providerUrl,entities,observedAt,relation:"temporal_association",caveat:"Observed near this development; ShiftInView does not claim the development caused the market move.",
    updatedAt:FieldValue.serverTimestamp(),modelVersion:"market-context-v1.0"
        },{
            merge:true
        });

    }

}
// -----------------------------------------------------------------------------
// Operations API. Admin rights are granted only through Firebase custom
// claims; the consumer app never receives privileged Firestore writes.
// -----------------------------------------------------------------------------
