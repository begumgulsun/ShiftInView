"use strict";
function clamp(v,min,max){
    return Math.max(min,Math.min(max,v));
}
function round(v,n=3){
    const p=10**n;
    return Math.round(v*p)/p;
}
function norm(v){
    return String(v||"").toLowerCase().replace(/[^\p{L}\p{N}%.$€£-]+/gu," ").replace(/\s+/g," ").trim();
}
function slug(v){
    return norm(v).replace(/ /g,"-").slice(0,120);
}
function domainOf(value){
    try{
        const s=String(value||"").trim();
        if(!s)return "";
        const u=new URL(/^https?:\/\//i.test(s)?s:`https://${s}`);
        return u.hostname.toLowerCase().replace(/^www\./,"");
    }
    catch{
        return "";
    }
}
function strings(v){
    return Array.isArray(v)?v.map(x=>String(x||"").trim()).filter(Boolean):[];
}
function tokenSet(v){
    return new Set(norm(v).split(" ").filter(x=>x.length>2));
}
function similarity(a,b){
    const A=tokenSet(a),B=tokenSet(b);
    if(!A.size||!B.size)return 0;
    const inter=[...A].filter(x=>B.has(x)).length;
    return inter/new Set([...A,...B]).size;
}
function attributionDomains(article){

    const candidates=[article.syndicatedFromUrl,article.originalSourceUrl,article.attributionUrl,article.upstreamSourceUrl]
    .concat(strings(article.citedUrls)).concat(strings(article.references));

    return Array.from(new Set(candidates.map(domainOf).filter(Boolean)));

}
function sourceIndependence(articles){

    const rows=(articles||[]).map(a=>{
        const own=domainOf(a.canonicalUrl||a.sourceUrl||a.url)||slug(a.sourceName||"unknown");const attrs=attributionDomains(a).filter(d=>d!==own);return{
            own,attrs,sourceName:String(a.sourceName||own||"Unknown source")
        };
    }).filter(r=>r.own);

    const domains=Array.from(new Set(rows.map(r=>r.own)));

    const known=new Set(domains);

    const rootFor=new Map();

    for(const r of rows){
        const explicit=r.attrs.find(d=>known.has(d))||r.attrs[0]||"";
        rootFor.set(r.own,explicit||r.own);
    }

    function root(d,seen=new Set()){
        if(seen.has(d))return d;
        seen.add(d);
        const p=rootFor.get(d);
        if(!p||p===d||!rootFor.has(p))return p||d;
        return root(p,seen);
    }

    const grouped=new Map();

    for(const r of rows){
        const rt=root(r.own);
        if(!grouped.has(rt))grouped.set(rt,new Set());
        grouped.get(rt).add(r.own);
    }

    const explicitCount=rows.filter(r=>r.attrs.length).length;

    const coverage=rows.length?explicitCount/rows.length:0;

    const chains=[...grouped.entries()].map(([rootDomain,members])=>({
        rootDomain,members:[...members].sort(),memberCount:members.size
    })).sort((a,b)=>b.memberCount-a.memberCount);

    const independentChains=chains.length,totalSources=domains.length;

    const echoRatio=totalSources?1-independentChains/totalSources:0;

    const confidence=coverage>=.6?"high":coverage>=.25?"medium":"low";

    return{
        totalSources,independentChains,echoRatio:round(clamp(echoRatio,0,1),3),explicitAttributionCoverage:round(coverage,
    3),confidence,chains
    };

}
function signalPersistence(weeklyCounts,weeklySourceDiversity=[]){

    const c=[0,1,2,3].map(i=>Math.max(0,Number((weeklyCounts||[])[i]||0)));

    const d=[0,1,2,3].map(i=>Math.max(0,Number((weeklySourceDiversity||[])[i]||0)));

    const activeWeeks=c.filter(x=>x>=2).length,total=c.reduce((a,b)=>a+b,0),diversity=Math.max(...d,0);

    const sustained=Math.min(1,(activeWeeks/4)*.55+(Math.min(total,20)/20)*.25+(Math.min(diversity,12)/12)*.20);

    let status="steady";

    const prev=Math.max(c[1],1);

    if(c[0]>=5&&c[0]>=prev*2&&activeWeeks<=2)status="flash";

    else if(activeWeeks>=3&&total>=10&&diversity>=6)status="structural";

    else if(activeWeeks>=2&&c[0]>=c[1]&&total>=5)status="emerging";

    else if(c[1]>=3&&c[0]<=c[1]*.5)status="fading";

    const explanation=status==="structural"?`${activeWeeks}/4 active weeks with ${total} unique developments and ${diversity} sources.`:
    status==="flash"?`Attention spiked to ${c[0]} developments this week without enough multi-week persistence yet.`:
    status==="emerging"?`Repeated activity is appearing across ${activeWeeks} of the last 4 weeks.`:
    status==="fading"?`Current activity fell materially from the previous week.`:`Activity is present but not yet clearly persistent or fading.`;

    return{
        status,score:round(sustained,3),activeWeeks,totalDevelopments:total,sourceDiversity:diversity,weeklyCounts:c,explanation
    };

}
function parseDate(v){
    if(!v)return null;
    const d=new Date(v);
    return Number.isNaN(d.getTime())?null:d;
}
function expectationGap(previousTarget,currentTarget,status="open",now=new Date()){

    const p=parseDate(previousTarget),c=parseDate(currentTarget);
    let gapDays=null,direction="unknown";

    if(p&&c){
        gapDays=Math.round((c-p)/86400000);
        direction=gapDays>0?"delayed":gapDays<0?"accelerated":"unchanged";
    }

    const current=c||p;

    let state=String(status||"open").toLowerCase();

    if(["met","completed","delivered","resolved"].includes(state))state="met";

    else if(["cancelled","canceled","withdrawn"].includes(state))state="cancelled";

    else if(current&&current.getTime()<now.getTime()&&state==="open")state="overdue";

    return{
        previousTarget:p?p.toISOString():null,currentTarget:c?c.toISOString():null,gapDays,direction,status:state
    };

}
function normalizeImpactLinks(links,sourceArticleId){

    return (Array.isArray(links)?links:[]).map((x,i)=>{
        if(!x||typeof x!=="object")return null;const from=String(x.from||x.source||"").trim(),to=String(x.to||x.target||"").trim(),
    relation=String(x.relation||x.impact||"").trim();if(!from||!to||!relation)return null;const confidence=clamp(Number(x.confidence??0),
    0,1);const evidence=Array.from(new Set(strings(x.evidenceArticleIds).concat(sourceArticleId?[sourceArticleId]:[])));return{
            key:slug(x.key||`${from}-${relation}-${to}`)||`impact-${i}`,from,to,relation,confidence,evidenceArticleIds:evidence
        };
    }).filter(Boolean);

}
function normalizeQuestions(value){

    return (Array.isArray(value)?value:[]).map(x=>typeof x==="string"?{
        question:x
    }:x).filter(x=>x&&typeof x==="object"&&String(x.question||x.text||"").trim()).map(x=>({
        question:String(x.question||x.text).trim(),key:slug(x.key||x.question||x.text),evidenceArticleIds:strings(x.evidenceArticleIds)
    }));

}
// ---------------------------------------------------------------------------
// Change Intelligence — claim evolution / mutation detection.
// This is deliberately heuristic and observable: it compares structured claims,
// detects wording/certainty/date/number changes, and reports confidence. It does
// not infer hidden intent or claim that wording drift is misinformation.
// ---------------------------------------------------------------------------
const MODALITY_PATTERNS=[
{
    level:0,name:"speculative",re:/\b(may|might|could|possibly|potentially|exploring|considering|evaluating)\b/i
},
{
    level:1,name:"tentative",re:/\b(expected|likely|seeks?|hopes?|aims?)\b/i
},
{
    level:2,name:"targeted",re:/\b(targets?|plans?|planning|intends?|scheduled|set to)\b/i
},
{
    level:3,name:"definitive",re:/\b(will|confirmed|announced|committed|launches?|ships?|available)\b/i
},
];
function modality(v){
    let best={
        level:1,name:"neutral"
    };
    for(const p of MODALITY_PATTERNS)if(p.re.test(String(v||""))&&p.level>=best.level)best={
        level:p.level,name:p.name
    };
    return best;
}
function coreClaim(v){
    let s=String(v||"").toLowerCase();
    for(const p of MODALITY_PATTERNS)s=s.replace(p.re," ");
    return s.replace(/[^\p{L}\p{N}%.$€£]+/gu," ").replace(/\s+/g," ").trim();
}
function numberTokens(v){
    return Array.from(new Set((String(v||"").match(/\b\d+(?:[.,]\d+)?%?\b/g)||[]).map(x=>x.replace(",",".")))).sort();
}
function dateTokens(v){
    const s=String(v||"");
    return Array.from(new Set((s.match(/\b(?:20\d{2}-\d{2}-\d{2}|Q[1-4]\s*20\d{2}|20\d{2}|January|February|March|April|May|June|July|August|September|October|November|December)\b/gi)||[]).map(x=>x.toLowerCase().replace(/\s+/g,
    "")))).sort();
}
function claimEvolution(currentClaims,priorRecords){

    const current=(currentClaims||[]).map(String).filter(Boolean);
    const prior=(priorRecords||[]).filter(x=>x&&String(x.claim||"").trim());
    const out=[];

    for(const claim of current){
        let best=null,bestScore=0;
        for(const p of prior){
            const score=similarity(coreClaim(claim),coreClaim(p.claim));
            if(score>bestScore){
                bestScore=score;
                best=p;
            }
        }

        if(!best||bestScore<.48||norm(best.claim)===norm(claim))continue;

        const beforeMod=modality(best.claim),afterMod=modality(claim),beforeNum=numberTokens(best.claim),afterNum=numberTokens(claim),
    beforeDate=dateTokens(best.claim),afterDate=dateTokens(claim);

        const changes=[];

        if(afterMod.level>beforeMod.level)changes.push("certainty_strengthened");
        else if(afterMod.level<beforeMod.level)changes.push("certainty_weakened");

        if(JSON.stringify(beforeNum)!==JSON.stringify(afterNum)&&(beforeNum.length||afterNum.length))changes.push("numeric_changed");

        if(JSON.stringify(beforeDate)!==JSON.stringify(afterDate)&&(beforeDate.length||afterDate.length))changes.push("date_changed");

        if(!changes.length&&bestScore>=.58)changes.push("wording_drift");

        if(!changes.length)continue;

        const confidence=round(clamp(bestScore*(changes.includes("wording_drift")?.82:.95),0,1),3);

        out.push({
            key:slug(`${best.articleId||"prior"}-${claim}-${changes.join("-")}`),fromClaim:String(best.claim),toClaim:claim,
    fromArticleId:String(best.articleId||""),fromSourceName:String(best.sourceName||""),fromPublishedAt:best.publishedAt||null,
    changeTypes:changes,similarity:round(bestScore,3),confidence,beforeModality:beforeMod.name,afterModality:afterMod.name
        });

    }

    return out.sort((a,b)=>b.confidence-a.confidence);

}
// Information Yield answers: how much materially new structured information did
// the coverage produce relative to its volume and observable echoing?
function informationYield({
    articleCount=0,claimOccurrences=0,uniqueNovelClaims=0,independentChains=0,echoRatio=0
}
={
}){

    const articles=Math.max(0,Number(articleCount||0)),claims=Math.max(0,Number(claimOccurrences||0)),novel=Math.max(0,Number(uniqueNovelClaims||0)),
    chains=Math.max(0,Number(independentChains||0));

    const noveltyRate=claims?novel/claims:0;
    const independentRatio=articles?Math.min(1,chains/articles):0;
    const articlesPerNewFact=novel?articles/novel:null;

    const score=clamp(noveltyRate*.62+independentRatio*.23+(1-clamp(Number(echoRatio||0),0,1))*.15,0,1);

    const estimatedNoiseRatio=articles?clamp((1-Math.min(1,novel/articles))*.65+clamp(Number(echoRatio||0),0,1)*.35,0,1):0;

    const label=score>=.58?"high":score>=.32?"medium":"low";

    let explanation="No coverage volume is available yet.";
    if(articles&& !novel){
        explanation=`${articles} article(s) produced no materially new structured claim in the current evidence set.`;
    }else if(articles&&novel){
        const density=articlesPerNewFact?` — about ${round(articlesPerNewFact,1)} article(s) per new claim`:"";
        explanation=`${novel} materially new structured claim(s) across ${articles} article(s)${density}.`;
    }

    return{
        articleCount:articles,claimOccurrences:claims,uniqueNovelClaims:novel,independentChains:chains,informationYieldScore:round(score,
    3),informationYieldLabel:label,noveltyRate:round(noveltyRate,3),estimatedNoiseRatio:round(estimatedNoiseRatio,3),articlesPerNewFact:articlesPerNewFact==null?null:round(articlesPerNewFact,
    2),explanation
    };

}
function normalizeClaimUpdates(article){

    const out=[];
    const push=(claim,status,extra={
    })=>{
        const text=String(claim||"").trim();
        if(text)out.push({
            claim:text,key:slug(extra.key||text),status:String(status||"current").toLowerCase(),replacesClaim:String(extra.replacesClaim||extra.supersedesClaim||"").trim(),
    validUntil:String(extra.validUntil||"").trim(),timeSensitive:extra.timeSensitive===true,evidenceArticleIds:strings(extra.evidenceArticleIds)
        });
    };

    for(const x of Array.isArray(article?.claimUpdates)?article.claimUpdates:[]){
        if(typeof x==="string")push(x,"current");
        else if(x&&typeof x==="object")push(x.claim||x.text,x.status||"current",x);
    }

    strings(article?.supersededClaims).forEach(x=>push(x,"superseded"));
    strings(article?.disputedClaims).forEach(x=>push(x,"disputed"));
    strings(article?.staleClaims).forEach(x=>push(x,"stale"));

    return out;

}
function knowledgeFreshness({
    explicitStatus="current",latestEvidenceAt=null,validUntil=null,timeSensitive=false,now=new Date()
}
={
}){

    const explicit=String(explicitStatus||"current").toLowerCase();
    const last=parseDate(latestEvidenceAt),until=parseDate(validUntil),today=parseDate(now)||new Date();
    let status=explicit;
    let ageDays=last?Math.max(0,Math.floor((today-last)/86400000)):null;

    if(["superseded","replaced"].includes(explicit))status="superseded";
    else if(["disputed","contested"].includes(explicit))status="disputed";
    else if(["stale","expired"].includes(explicit))status="stale";
    else if(until&&until<today)status="stale";
    else if(timeSensitive&&ageDays!=null&&ageDays>=90)status="aging";
    else status="current";

    const freshnessScore=ageDays==null?null:round(Math.exp(-ageDays/(timeSensitive?90:180)),3);

    return{
        status,ageDays,freshnessScore,timeSensitive,validUntil:until?until.toISOString():null
    };

}
// ---------------------------------------------------------------------------
// Attention–Information Gap.
// This compares observable coverage volume with structured information gain
// and evidence strength. "Potentially undercovered" is intentionally cautious:
// ShiftInView only sees its configured source universe, not the whole web.
// ---------------------------------------------------------------------------
function attentionInformationGap({
    articleCount=0,informationYieldScore=0,independentChains=0,signalScore=0,persistenceScore=0,primarySourceAvailable=false
}
={
}){

    const articles=Math.max(0,Number(articleCount||0));

    const attentionScore=clamp(Math.log1p(articles)/Math.log(65),0,1);

    const yieldScore=clamp(Number(informationYieldScore||0),0,1);

    const independenceScore=clamp(Number(independentChains||0)/6,0,1);

    const normalizedSignal=clamp(Number(signalScore||0)/10,0,1);

    const persistence=clamp(Number(persistenceScore||0),0,1);

    const informationScore=clamp(yieldScore*.48+independenceScore*.20+normalizedSignal*.17+persistence*.10+(primarySourceAvailable?.05:0),
    0,1);

    const gap=informationScore-attentionScore;

    let label="balanced";

    if(articles<2)label="insufficient_coverage";

    else if(informationScore>=.58&&attentionScore<=.48)label="potentially_undercovered_high_signal";

    else if(attentionScore>=.68&&yieldScore<=.32)label="attention_heavy_low_yield";

    else if(gap>=.18)label="information_dense";

    else if(gap<=-.18)label="attention_heavy";

    const explanation=label==="potentially_undercovered_high_signal"?`${articles} article(s) carry comparatively strong structured information/evidence despite limited observed coverage.`:
    label==="attention_heavy_low_yield"?`${articles} article(s) generated high observed attention while structured information yield remains low.`:
    label==="information_dense"?`Observed information/evidence density is stronger than coverage volume alone suggests.`:
    label==="attention_heavy"?`Observed coverage volume is stronger than measured information/evidence density.`:
    label==="insufficient_coverage"?`There is not enough observed coverage to compare attention and information yet.`:`Observed attention and information density are broadly balanced.`;

    const whatWouldChange=label==="potentially_undercovered_high_signal"?["More broad coverage without additional novel evidence would reduce the gap.",
    "Lower source independence or weaker persistence would reduce the assessment."]:
    label==="attention_heavy_low_yield"?["New materially novel claims would raise information yield.","Additional independent reporting chains or primary evidence would strengthen the signal."]:
    ["Materially new evidence, independent reporting, or a sustained change in coverage volume could change this assessment."];

    return{
        articleCount:articles,attentionScore:round(attentionScore,3),informationScore:round(informationScore,3),gap:round(gap,
    3),label,explanation,whatWouldChangeAssessment:whatWouldChange,caveat:"Coverage is measured only across ShiftInView's configured source universe; this is not a claim about the entire web."
    };

}
// Build a compact immutable knowledge-state record. The backend stores this
// at capture time; later evidence never rewrites the snapshot, preventing
// hindsight leakage in As-Of View.
function asOfSummary({
    cluster={
    },sourceIndependence={
    },informationYield={
    },attentionGap={
    },persistence={
    },freshnessCounts={
    },openQuestions=0,commitmentCounts={
    }
}
={
}){

    return{

        title:String(cluster.title||""),eventType:String(cluster.eventType||"Development"),signalScore:Number(cluster.signalScore||0),
    sourceCount:Number(cluster.sourceCount||0),primarySourceAvailable:cluster.primarySourceAvailable===true,
        agreementStatus:String(cluster.agreementStatus||"insufficient data"),agreementNote:String(cluster.agreementNote||""),
    
        independentChains:Number(sourceIndependence.independentChains||0),echoRatio:Number(sourceIndependence.echoRatio||0),
    sourceIndependenceConfidence:String(sourceIndependence.confidence||"low"),
        informationYieldScore:Number(informationYield.informationYieldScore||0),informationYieldLabel:String(informationYield.informationYieldLabel||"unknown"),
    estimatedNoiseRatio:Number(informationYield.estimatedNoiseRatio||0),
        attentionInformationGap:Number(attentionGap.gap||0),attentionInformationLabel:String(attentionGap.label||"unknown"),
    
        persistenceStatus:String(persistence.status||"unknown"),persistenceScore:Number(persistence.score||0),
        freshnessCounts:{
            current:Number(freshnessCounts.current||0),aging:Number(freshnessCounts.aging||0),superseded:Number(freshnessCounts.superseded||0),
    disputed:Number(freshnessCounts.disputed||0),stale:Number(freshnessCounts.stale||0)
        },
        openQuestions:Number(openQuestions||0),commitmentCounts:{
            open:Number(commitmentCounts.open||0),delayed:Number(commitmentCounts.delayed||0),overdue:Number(commitmentCounts.overdue||0),
    met:Number(commitmentCounts.met||0)
        }

    };

}
// ---------------------------------------------------------------------------
// Evidence-balanced interpretation layers.
// These functions intentionally report observable gaps/framing/roles. They do
// not infer political bias, source virtue, hidden motives, or causal certainty.
// ---------------------------------------------------------------------------
const FRAME_PATTERNS={

    technical_progress:/\b(benchmark|architecture|model|chip|processor|latency|throughput|research|prototype|performance|accuracy)\b/i,
    
    commercialization:/\b(customer|pricing|revenue|sales|market|launch|subscription|commercial|product|adoption)\b/i,
    scaling_constraints:/\b(capacity|supply|shortage|bottleneck|manufactur|scal(?:e|ing)|yield|constraint)\b/i,
    risk_safety:/\b(risk|safety|failure|harm|vulnerability|breach|concern|incident|security)\b/i,
    regulation_policy:/\b(regulat|law|policy|court|government|compliance|antitrust|approval)\b/i,
    competition_strategy:/\b(compete|competitor|strategy|partnership|acquisition|merger|investment|rival)\b/i,
};
function articleFrames(article){

    const explicit=strings(article?.framingTags||article?.narrativeFrames||article?.perspectiveTags).map(slug).filter(x=>FRAME_PATTERNS[x]||Object.keys(FRAME_PATTERNS).includes(x));

    if(explicit.length)return Array.from(new Set(explicit));

    const text=`${article?.title||''} ${article?.summary||article?.description||''}`;

    return Object.entries(FRAME_PATTERNS).filter(([,re])=>re.test(text)).map(([k])=>k);

}
function narrativeEvolution(articles){

    const rows=(articles||[]).map(a=>({
        articleId:String(a.id||a.articleId||''),sourceName:String(a.sourceName||''),publishedAt:a.publishedAt||a.createdAt||null,
    frames:articleFrames(a)
    })).filter(x=>x.frames.length).sort((a,b)=>+new Date(a.publishedAt||0)-+new Date(b.publishedAt||0));

    if(!rows.length)return{
        status:'insufficient_data',dominantFrames:[],transitions:[],frameCounts:{
        },caveat:'No reliable framing tags or observable framing cues were available.'
    };

    const counts={
    };
    rows.forEach(r=>r.frames.forEach(f=>counts[f]=(counts[f]||0)+1));

    const dominantFrames=Object.entries(counts).sort((a,b)=>b[1]-a[1]).slice(0,4).map(([frame,count])=>({
        frame,count
    }));

    const transitions=[];
    let prev=null;

    for(const r of rows){
        const f=r.frames[0];
        if(prev&&prev.frame!==f)transitions.push({
            from:prev.frame,to:f,fromArticleId:prev.articleId,toArticleId:r.articleId,fromSourceName:prev.sourceName,toSourceName:r.sourceName,
    observedAt:r.publishedAt||null
        });
        prev={
            frame:f,...r
        };
    }

    return{
        status:'observed',dominantFrames,transitions:transitions.slice(-8),frameCounts:counts,caveat:'Narrative Evolution describes coverage emphasis, not whether a frame is true, fair, or intentional.'
    };

}
function signalRoleLabels(articles,{
    chains=[],noveltyByArticle={
    }
}
={
}){

    const rows=(articles||[]).map(a=>({
        ...a,id:String(a.id||a.articleId||'')
    })).filter(a=>a.id).sort((a,b)=>+new Date(a.publishedAt||a.createdAt||0)-+new Date(b.publishedAt||b.createdAt||0));

    const rootSet=new Set((chains||[]).map(c=>String(c.rootDomain||'')));
    let earliestIndependent='';

    for(const a of rows){
        const d=domainOf(a.canonicalUrl||a.sourceUrl||a.url);
        if(rootSet.has(d)&&!['primary','government','research','company_announcement'].includes(String(a.sourceType||''))){
            earliestIndependent=a.id;
            break;
        }
    }

    const roles={
    };

    for(const a of rows){
        const r=[];
        const d=domainOf(a.canonicalUrl||a.sourceUrl||a.url);
        const st=String(a.sourceType||'');
        const novelty=Number(noveltyByArticle[a.id]||a.informationNoveltyScore||0);

        if(['primary','government','research','company_announcement'].includes(st))r.push('PRIMARY_SOURCE');

        if(a.id===earliestIndependent)r.push('EARLIEST_INDEPENDENT_REPORT');
        else if(rootSet.has(d)&&d)r.push('INDEPENDENT_CONFIRMATION');

        if(a.correctionOf||/\b(correction|corrected|retraction|retracted)\b/i.test(`${a.eventType||''} ${a.title||''}`))r.push('CORRECTION');

        if(novelty>=.65)r.push('HIGH_NOVELTY');
        else if(novelty>=.22)r.push('FOLLOW_UP');

        if(String(a.contentType||'').toLowerCase()==='analysis'||/\b(analysis|explainer|opinion)\b/i.test(String(a.title||'')))r.push('ANALYSIS');

        const attrs=attributionDomains(a);
        if(attrs.length&&novelty<.12)r.push('ECHO');

        roles[a.id]=Array.from(new Set(r));

    }

    return roles;

}
function evidenceGaps({
    sourceCount=0,primarySourceAvailable=false,independentChains=0,attributionCoverage=0,agreementStatus='',disagreeingEvidenceCount=0,
    sourceTypes=[],sourceCountries=[],frameCounts={
    },attentionLabel='',eventType=''
}
={
}){

    const out=[];
    const push=(type,severity,explanation,closeWith)=>out.push({
        type,severity,explanation,whatCouldCloseGap:closeWith
    });

    const n=Number(sourceCount||0),ind=Number(independentChains||0),attr=Number(attributionCoverage||0);
    const types=strings(sourceTypes).map(x=>x.toLowerCase());

    if(n>=2&&!primarySourceAvailable)push('primary_source_gap','medium','No primary, government, research, or company-announcement source is currently attached.',
    'Locate original documentation or a direct primary statement.');

    if(n>=4&&ind<=1)push('independence_gap','high',`${n} observed sources currently collapse to ${ind} estimated independent reporting chain(s).`,
    'Add independently sourced reporting rather than additional derivative coverage.');

    else if(n>=6&&ind/n<.3)push('independence_gap','medium','Source count is materially larger than estimated independent reporting chains.',
    'Broaden independent reporting chains and improve attribution metadata.');

    if(n>=4&&attr<.25)push('attribution_gap','medium','Attribution coverage is too sparse to estimate reporting independence confidently.',
    'Capture explicit upstream citations, syndication links, and original-source references.');

    if(/broad agreement/i.test(String(agreementStatus))&&n>=4&&Number(disagreeingEvidenceCount||0)===0)push('counterevidence_gap',
    'low','Broad agreement is observed, but no structured counterevidence is currently recorded.','Actively search for credible contradicting evidence or failed replications.');

    if(/research|benchmark|product/i.test(String(eventType))&&!types.includes('research'))push('technical_evidence_gap','medium',
    'The development is technical, but no research-class source is represented in the current evidence set.','Add a paper, benchmark methodology, technical documentation, or independent technical evaluation.');

    const countries=Array.from(new Set(strings(sourceCountries).map(x=>x.toUpperCase())));
    if(n>=5&&sourceCountries.length>=4&&countries.length<=1)push('geographic_gap','low','Coverage metadata currently represents only one country despite a multi-source story.',
    'Add reporting or primary material from other relevant regions.');

    const fc=Object.values(frameCounts||{
    }).map(Number).filter(Number.isFinite);
    const total=fc.reduce((a,b)=>a+b,0),max=fc.length?Math.max(...fc):0;
    if(total>=5&&max/total>=.8)push('framing_concentration','low','Coverage emphasis is concentrated in one narrative frame.',
    'Add technically relevant evidence framed from other business, regulatory, risk, or technical angles.');

    if(String(attentionLabel)==='potentially_undercovered_high_signal')push('coverage_gap','medium','Measured information density is high relative to coverage inside the configured ShiftInView source universe.',
    'Expand monitored sources before treating the apparent coverage gap as global.');

    return out;

}
const PERSPECTIVE_PATTERNS={

    opportunities:/\b(opportunit|growth|improv|gain|benefit|efficien|expand|reduce cost|lower cost)\b/i,
    risks:/\b(risk|harm|concern|threat|failure|loss|vulnerab|shortage|delay)\b/i,
    technical:/\b(benchmark|architecture|latency|throughput|accuracy|model|chip|research|method)\b/i,
    business:/\b(revenue|pricing|customer|market|sales|margin|investment|acquisition|partnership)\b/i,
    regulatory:/\b(regulat|policy|law|court|government|compliance|approval|antitrust)\b/i,
};
function analysisLenses(articles){

    const buckets={
        balanced:[],opportunities:[],risks:[],technical:[],business:[],regulatory:[]
    };

    for(const a of articles||[]){
        const claims=strings(a.claims).concat(strings(a.factualClaims));
        for(const claim of claims){
            const base={
                claim,articleId:String(a.id||a.articleId||''),sourceName:String(a.sourceName||'')
            };
            buckets.balanced.push(base);
            for(const [k,re] of Object.entries(PERSPECTIVE_PATTERNS))if(re.test(claim))buckets[k].push(base);
        }
    }

    const dedupe=arr=>{
        const seen=new Set();
        return arr.filter(x=>{
            const k=norm(x.claim);if(!k||seen.has(k))return false;seen.add(k);return true;
        }).slice(0,12)
    };

    Object.keys(buckets).forEach(k=>buckets[k]=dedupe(buckets[k]));

    return{
        defaultLens:'balanced',lenses:buckets,caveat:'Analysis Lens changes evidence emphasis, not the underlying feed ranking or factual record. Balanced remains the default.'
    };

}
function surpriseAudit({
    expected='',observed='',gapDirection='unknown',gapDays=null,priorSignals=[],missingEvidence=[],asOfDate=null
}
={
}){

    const exp=String(expected||'').trim(),obs=String(observed||'').trim();
    if(!exp||!obs)return{
        status:'insufficient_data',expected:exp,observed:obs,divergence:'unknown',priorSignals:strings(priorSignals),missingEvidence:strings(missingEvidence),
    whatWouldHaveReducedSurprise:strings(missingEvidence),asOfDate,caveat:'ShiftInView will not invent an expectation baseline that was not captured before the outcome.'
    };

    let divergence=String(gapDirection||'unknown');
    if(gapDays===0)divergence='matched';

    const missing=strings(missingEvidence);
    return{
        status:'observed_divergence',expected:exp,observed:obs,divergence,gapDays:Number.isFinite(Number(gapDays))?Number(gapDays):null,
    priorSignals:strings(priorSignals),
        missingEvidence:missing,
        whatWouldHaveReducedSurprise:missing,
        asOfDate,
        caveat:'This audit compares previously captured expectations with later observations. It does not claim the outcome was predictable in hindsight.'
    };

}
// ---------------------------------------------------------------------------
// Deeper temporal reasoning without feature sprawl.
// These are evidence-bound analytical primitives. They do not invent causes,
// historical expectations, or contradictions that are absent from the data.
// ---------------------------------------------------------------------------
function negation(v){
    return /\b(no|not|never|without|failed to|did not|won't|will not|cannot|can't)\b/i.test(String(v||''));
}
function longitudinalConsistency(currentClaims,historicalClaims){

    const current=(currentClaims||[]).map(x=>typeof x==='string'?{
        claim:x
    }:x).filter(x=>x&&String(x.claim||'').trim());

    const historical=(historicalClaims||[]).filter(x=>x&&String(x.claim||'').trim());

    const rows=[];

    for(const cur of current){
        let best=null,bestScore=0;
        for(const h of historical){
            const score=similarity(coreClaim(cur.claim),coreClaim(h.claim));
            if(score>bestScore){
                bestScore=score;
                best=h;
            }
        }

        if(!best||bestScore<.48)continue;

        const mutation=claimEvolution([String(cur.claim)],[best])[0]||null;

        const polarityChanged=negation(cur.claim)!==negation(best.claim)&&bestScore>=.58;

        const contradiction=polarityChanged;

        if(!mutation&&!contradiction)continue;

        rows.push({
            currentClaim:String(cur.claim),previousClaim:String(best.claim),previousArticleId:String(best.articleId||''),
    previousClusterId:String(best.clusterId||''),previousSourceName:String(best.sourceName||''),previousObservedAt:best.publishedAt||best.observedAt||null,
    similarity:round(bestScore,3),changeTypes:Array.from(new Set([...(mutation?.changeTypes||[]),...(polarityChanged?['polarity_changed']:[])])),
    contradiction,confidence:round(clamp((mutation?.confidence||bestScore)*(contradiction?1:.92),0,1),3)
        });

    }

    const contradictions=rows.filter(x=>x.contradiction||x.changeTypes.includes('numeric_changed')||x.changeTypes.includes('date_changed'));

    return{
        status:rows.length?'observed':'no_material_change',comparisons:rows.slice(0,20),contradictions:contradictions.slice(0,
    12),caveat:'Longitudinal Consistency compares related claims across earlier developments. A changed claim is not automatically an error or deception.'
    };

}
function competingHypotheses(items){

    const raw=Array.isArray(items)?items:[];
    const out=[];

    for(const x of raw){
        if(!x||typeof x!=='object')continue;
        const label=String(x.label||x.title||x.hypothesis||x.explanation||'').trim();
        if(!label)continue;
        const forIds=strings(x.evidenceFor||x.supportingEvidenceArticleIds||x.supports),againstIds=strings(x.evidenceAgainst||x.contradictingEvidenceArticleIds||x.challenges);
        if(!forIds.length&&!againstIds.length)continue;
        out.push({
            id:slug(x.id||label),label,evidenceFor:forIds,evidenceAgainst:againstIds,confidence:round(clamp(Number(x.confidence??0),
    0,1),3),status:forIds.length&&againstIds.length?'contested':forIds.length?'supported':'challenged'
        });
    }

    return{
        status:out.length?'observed':'insufficient_data',hypotheses:out.slice(0,8),caveat:'Alternative Explanations only surfaces explicitly structured hypotheses with linked evidence. It does not generate speculative causes.'
    };

}
function trajectoryBreak(snapshots){

    const rows=(snapshots||[]).filter(Boolean).slice().sort((a,b)=>+new Date(a.capturedAt||a.triggerArticlePublishedAt||0)-+new Date(b.capturedAt||b.triggerArticlePublishedAt||0));

    if(rows.length<3)return{
        status:'insufficient_data',breakDetected:false,reasons:[],magnitude:0,caveat:'At least three historical knowledge states are needed to assess a trajectory break.'
    };

    const last=rows[rows.length-1],prev=rows[rows.length-2],baseline=rows.slice(0,-1);
    const avgSignal=baseline.reduce((a,x)=>a+Number(x.signalScore||0),0)/baseline.length;
    const currentSignal=Number(last.signalScore||0);
    const signalDelta=currentSignal-avgSignal;

    const reasons=[];
    if(Math.abs(signalDelta)>=2.2)reasons.push(`Signal moved ${signalDelta>0?'+':''}${round(signalDelta,1)} vs prior-state average.`);
    const persistenceChanged=String(last.persistenceStatus||'')!==String(prev.persistenceStatus||'');
    const meaningfulPersistence=['structural','flash','fading'].includes(String(last.persistenceStatus||''));
    if(persistenceChanged&&meaningfulPersistence){
        reasons.push(`Persistence changed ${prev.persistenceStatus||'unknown'} → ${last.persistenceStatus||'unknown'}.`);
    }
    const sourceJump=Number(last.independentChains||0)-Number(prev.independentChains||0);
    if(Math.abs(sourceJump)>=3)reasons.push(`Independent reporting chains changed by ${sourceJump>0?'+':''}${sourceJump}.`);
    const openDelta=Number(last.openQuestions||0)-Number(prev.openQuestions||0);
    if(Math.abs(openDelta)>=3)reasons.push(`Unresolved questions changed by ${openDelta>0?'+':''}${openDelta}.`);

    const magnitude=clamp(Math.abs(signalDelta)/4+Math.abs(sourceJump)/10+Math.abs(openDelta)/12,0,1);
    return{
        status:reasons.length?'observed_break':'within_expected_range',breakDetected:reasons.length>0,reasons,magnitude:round(magnitude,
    3),baselineStates:baseline.length,caveat:'Trajectory Break flags a measurable departure from ShiftInView\'s prior captured states; it does not claim the event was objectively unforeseeable.'
    };

}
module.exports={
    sourceIndependence,
    signalPersistence,
    expectationGap,
    normalizeImpactLinks,
    normalizeQuestions,
    claimEvolution,
    informationYield,
    normalizeClaimUpdates,
    knowledgeFreshness,
    attentionInformationGap,
    asOfSummary,
    narrativeEvolution,
    signalRoleLabels,
    evidenceGaps,
    analysisLenses,
    surpriseAudit,
    articleFrames,
    domainOf,
    slug,
    longitudinalConsistency,
    competingHypotheses,
    trajectoryBreak
};
