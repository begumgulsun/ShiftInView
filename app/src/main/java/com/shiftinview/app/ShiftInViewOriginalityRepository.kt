package com.shiftinview.app

import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

object ShiftInViewOriginalityRepository {
    private val db = ShiftInViewFirebase.db

    private fun strings(value: Any?): List<String> =
        (value as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }
            .orEmpty()

    /**
     * Reads the current document name first and falls back to the pre-1.0 name only
     * for data created before the Evidence Gaps / Analysis Lens terminology migration.
     */
    private fun loadIntelligenceDoc(
        clusterId: String,
        primaryName: String,
        legacyName: String,
        done: (DocumentSnapshot?) -> Unit,
    ) {
        if (clusterId.isBlank()) return done(null)

        val primary = db.document("storyClusters/$clusterId/intelligence/$primaryName")
        val legacy = db.document("storyClusters/$clusterId/intelligence/$legacyName")

        fun loadLegacy() {
            legacy.get()
                .addOnSuccessListener { snapshot -> done(snapshot.takeIf { it.exists() }) }
                .addOnFailureListener { done(null) }
        }

        primary.get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) done(snapshot) else loadLegacy()
            }
            .addOnFailureListener { loadLegacy() }
    }

    fun loadSourceIndependence(clusterId: String, done: (ShiftInViewSourceIndependence?) -> Unit) {
        if (clusterId.isBlank()) return done(null)
        db.document("storyClusters/$clusterId/intelligence/sourceIndependence").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                val chains = (document.get("chains") as? List<*>)?.mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    ShiftInViewEchoChain(
                        rootDomain = row["rootDomain"]?.toString().orEmpty(),
                        members = strings(row["members"]),
                        memberCount = (row["memberCount"] as? Number)?.toLong() ?: 0L,
                    )
                }.orEmpty()
                done(
                    ShiftInViewSourceIndependence(
                        totalSources = document.getLong("totalSources") ?: 0L,
                        independentChains = document.getLong("independentChains") ?: 0L,
                        echoRatio = document.getDouble("echoRatio") ?: 0.0,
                        attributionCoverage = document.getDouble("explicitAttributionCoverage") ?: 0.0,
                        confidence = document.getString("confidence") ?: "low",
                        chains = chains,
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadCommitments(clusterId: String, done: (List<ShiftInViewCommitment>) -> Unit) {
        if (clusterId.isBlank()) return done(emptyList())
        db.collection("storyClusters/$clusterId/commitmentRefs").limit(30).get()
            .addOnSuccessListener { refs ->
                val ids = refs.documents.map { it.id }.filter(String::isNotBlank)
                if (ids.isEmpty()) return@addOnSuccessListener done(emptyList())
                val tasks = ids.map { id -> db.collection("commitments").document(id).get() }
                Tasks.whenAllComplete(tasks).addOnCompleteListener {
                    done(
                        tasks.mapNotNull { task -> task.result.takeIf { task.isSuccessful && it.exists() } }
                            .map { document ->
                                ShiftInViewCommitment(
                                    id = document.id,
                                    subject = document.getString("subject") ?: "",
                                    category = document.getString("category") ?: "Commitment",
                                    statement = document.getString("statement") ?: "",
                                    initialTargetDate = document.getString("initialTargetDate") ?: "",
                                    previousTargetDate = document.getString("previousTargetDate") ?: "",
                                    currentTargetDate = document.getString("currentTargetDate") ?: "",
                                    status = document.getString("status") ?: "open",
                                    gapDays = document.getLong("gapDays"),
                                    direction = document.getString("direction") ?: "unknown",
                                    updatedAt = document.getTimestamp("updatedAt"),
                                )
                            }
                    )
                }
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadPersistence(label: String, done: (ShiftInViewPersistence?) -> Unit) {
        val id = label.lowercase().trim().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(80)
        if (id.isBlank()) return done(null)
        db.collection("trends").document(id).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                done(
                    ShiftInViewPersistence(
                        status = document.getString("persistenceStatus") ?: "steady",
                        score = document.getDouble("persistenceScore") ?: 0.0,
                        activeWeeks = document.getLong("persistenceActiveWeeks") ?: 0L,
                        explanation = document.getString("persistenceExplanation") ?: "",
                        weeklyCounts = (document.get("persistenceWeeklyCounts") as? List<*>)
                            ?.mapNotNull { (it as? Number)?.toLong() }
                            .orEmpty(),
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadImpactChain(clusterId: String, done: (List<ShiftInViewImpactEdge>) -> Unit) {
        db.collection("storyClusters/$clusterId/impactEdges")
            .orderBy("confidence", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .addOnSuccessListener { snapshot ->
                done(snapshot.documents.map { document ->
                    ShiftInViewImpactEdge(
                        id = document.id,
                        from = document.getString("from") ?: "",
                        to = document.getString("to") ?: "",
                        relation = document.getString("relation") ?: "",
                        confidence = document.getDouble("confidence") ?: 0.0,
                        evidenceArticleIds = strings(document.get("evidenceArticleIds")),
                    )
                })
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadQuestions(clusterId: String, done: (List<ShiftInViewOpenQuestion>) -> Unit) {
        db.collection("storyClusters/$clusterId/unresolvedQuestions")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .addOnSuccessListener { snapshot ->
                done(snapshot.documents.map { document ->
                    ShiftInViewOpenQuestion(
                        id = document.id,
                        question = document.getString("question") ?: "",
                        status = document.getString("status") ?: "open",
                        firstSeenArticleId = document.getString("firstSeenArticleId") ?: "",
                        resolvedByArticleId = document.getString("resolvedByArticleId") ?: "",
                        updatedAt = document.getTimestamp("updatedAt"),
                    )
                })
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadClaimEvolution(clusterId: String, done: (List<ShiftInViewClaimMutation>) -> Unit) {
        if (clusterId.isBlank()) return done(emptyList())
        db.collection("storyClusters/$clusterId/claimEvolution")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .addOnSuccessListener { snapshot ->
                done(snapshot.documents.map { document ->
                    ShiftInViewClaimMutation(
                        id = document.id,
                        fromClaim = document.getString("fromClaim") ?: "",
                        toClaim = document.getString("toClaim") ?: "",
                        changeTypes = strings(document.get("changeTypes")),
                        confidence = document.getDouble("confidence") ?: 0.0,
                        fromSourceName = document.getString("fromSourceName") ?: "",
                        sourceName = document.getString("sourceName") ?: "",
                        createdAt = document.getTimestamp("createdAt"),
                    )
                })
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadInformationYield(clusterId: String, done: (ShiftInViewInformationYield?) -> Unit) {
        if (clusterId.isBlank()) return done(null)
        db.document("storyClusters/$clusterId/intelligence/informationYield").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                done(
                    ShiftInViewInformationYield(
                        articleCount = document.getLong("articleCount") ?: 0L,
                        claimOccurrences = document.getLong("claimOccurrences") ?: 0L,
                        uniqueNovelClaims = document.getLong("uniqueNovelClaims") ?: 0L,
                        independentChains = document.getLong("independentChains") ?: 0L,
                        score = document.getDouble("informationYieldScore") ?: 0.0,
                        label = document.getString("informationYieldLabel") ?: "low",
                        estimatedNoiseRatio = document.getDouble("estimatedNoiseRatio") ?: 0.0,
                        articlesPerNewFact = document.getDouble("articlesPerNewFact"),
                        explanation = document.getString("explanation") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadKnowledgeFreshness(clusterId: String, done: (List<ShiftInViewKnowledgeFreshness>) -> Unit) {
        if (clusterId.isBlank()) return done(emptyList())
        db.collection("storyClusters/$clusterId/knowledgeFreshness")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(40)
            .get()
            .addOnSuccessListener { snapshot ->
                done(snapshot.documents.map { document ->
                    ShiftInViewKnowledgeFreshness(
                        id = document.id,
                        claim = document.getString("claim") ?: "",
                        status = document.getString("status") ?: "current",
                        freshnessScore = document.getDouble("freshnessScore"),
                        timeSensitive = document.getBoolean("timeSensitive") ?: false,
                        validUntil = document.getString("validUntil") ?: "",
                        lastEvidenceAt = document.getTimestamp("lastEvidenceAt"),
                        updatedAt = document.getTimestamp("updatedAt"),
                    )
                })
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadAttentionInformationGap(clusterId: String, done: (ShiftInViewAttentionInformationGap?) -> Unit) {
        if (clusterId.isBlank()) return done(null)
        db.document("storyClusters/$clusterId/intelligence/attentionInformationGap").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                done(
                    ShiftInViewAttentionInformationGap(
                        articleCount = document.getLong("articleCount") ?: 0L,
                        attentionScore = document.getDouble("attentionScore") ?: 0.0,
                        informationScore = document.getDouble("informationScore") ?: 0.0,
                        gap = document.getDouble("gap") ?: 0.0,
                        label = document.getString("label") ?: "balanced",
                        explanation = document.getString("explanation") ?: "",
                        whatWouldChangeAssessment = strings(document.get("whatWouldChangeAssessment")),
                        caveat = document.getString("caveat") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadAsOfSnapshots(clusterId: String, done: (List<ShiftInViewAsOfSnapshot>) -> Unit) {
        if (clusterId.isBlank()) return done(emptyList())
        db.collection("storyClusters/$clusterId/asOfSnapshots")
            .orderBy("capturedAt", Query.Direction.DESCENDING)
            .limit(60)
            .get()
            .addOnSuccessListener { snapshot ->
                done(snapshot.documents.map { document ->
                    ShiftInViewAsOfSnapshot(
                        id = document.id,
                        title = document.getString("title") ?: "",
                        eventType = document.getString("eventType") ?: "Development",
                        signalScore = document.getDouble("signalScore") ?: 0.0,
                        sourceCount = document.getLong("sourceCount") ?: 0L,
                        agreementStatus = document.getString("agreementStatus") ?: "insufficient data",
                        independentChains = document.getLong("independentChains") ?: 0L,
                        echoRatio = document.getDouble("echoRatio") ?: 0.0,
                        informationYieldScore = document.getDouble("informationYieldScore") ?: 0.0,
                        informationYieldLabel = document.getString("informationYieldLabel") ?: "unknown",
                        estimatedNoiseRatio = document.getDouble("estimatedNoiseRatio") ?: 0.0,
                        attentionGap = document.getDouble("attentionInformationGap") ?: 0.0,
                        attentionLabel = document.getString("attentionInformationLabel") ?: "unknown",
                        persistenceStatus = document.getString("persistenceStatus") ?: "unknown",
                        persistenceScore = document.getDouble("persistenceScore") ?: 0.0,
                        openQuestions = document.getLong("openQuestions") ?: 0L,
                        capturedAt = document.getTimestamp("capturedAt"),
                        triggerArticlePublishedAt = document.getTimestamp("triggerArticlePublishedAt"),
                    )
                })
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadNarrativeEvolution(clusterId: String, done: (ShiftInViewNarrativeEvolution?) -> Unit) {
        db.document("storyClusters/$clusterId/intelligence/narrativeEvolution").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                val dominantFrames = (document.get("dominantFrames") as? List<*>)?.mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    row["frame"]?.toString().orEmpty() to ((row["count"] as? Number)?.toLong() ?: 0L)
                }.orEmpty()
                val transitions = (document.get("transitions") as? List<*>)?.mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    ShiftInViewNarrativeTransition(
                        from = row["from"]?.toString().orEmpty(),
                        to = row["to"]?.toString().orEmpty(),
                        fromSourceName = row["fromSourceName"]?.toString().orEmpty(),
                        toSourceName = row["toSourceName"]?.toString().orEmpty(),
                    )
                }.orEmpty()
                done(
                    ShiftInViewNarrativeEvolution(
                        status = document.getString("status") ?: "insufficient_data",
                        dominantFrames = dominantFrames,
                        transitions = transitions,
                        caveat = document.getString("caveat") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadSignalRoles(clusterId: String, done: (Map<String, List<String>>) -> Unit) {
        db.collection("storyClusters/$clusterId/sourceRoles").limit(100).get()
            .addOnSuccessListener { snapshot ->
                done(snapshot.documents.associate { document -> document.id to strings(document.get("labels")) })
            }
            .addOnFailureListener { done(emptyMap()) }
    }

    fun loadEvidenceGaps(clusterId: String, done: (List<ShiftInViewEvidenceGap>) -> Unit) {
        loadIntelligenceDoc(clusterId, "evidenceGaps", "blindspots") { document ->
            if (document == null) return@loadIntelligenceDoc done(emptyList())
            val rows = ((document.get("gaps") ?: document.get("blindspots")) as? List<*>)?.mapNotNull { raw ->
                val row = raw as? Map<*, *> ?: return@mapNotNull null
                ShiftInViewEvidenceGap(
                    type = row["type"]?.toString().orEmpty(),
                    severity = row["severity"]?.toString().orEmpty(),
                    explanation = row["explanation"]?.toString().orEmpty(),
                    whatCouldCloseGap = row["whatCouldCloseGap"]?.toString().orEmpty(),
                )
            }.orEmpty()
            done(rows)
        }
    }

    fun loadSurpriseAudit(clusterId: String, done: (ShiftInViewSurpriseAudit?) -> Unit) {
        db.document("storyClusters/$clusterId/intelligence/surpriseAudit").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                done(
                    ShiftInViewSurpriseAudit(
                        status = document.getString("status") ?: "insufficient_data",
                        expected = document.getString("expected") ?: "",
                        observed = document.getString("observed") ?: "",
                        divergence = document.getString("divergence") ?: "unknown",
                        gapDays = document.getLong("gapDays"),
                        priorSignals = strings(document.get("priorSignals")),
                        missingEvidence = strings(document.get("missingEvidence")),
                        whatWouldHaveReducedSurprise = strings(document.get("whatWouldHaveReducedSurprise")),
                        caveat = document.getString("caveat") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadAnalysisLenses(clusterId: String, done: (ShiftInViewAnalysisLenses?) -> Unit) {
        loadIntelligenceDoc(clusterId, "analysisLenses", "perspectiveLenses") { document ->
            if (document == null) return@loadIntelligenceDoc done(null)
            val raw = document.get("lenses") as? Map<*, *> ?: emptyMap<Any, Any>()
            val lenses = raw.entries.associate { entry ->
                entry.key.toString() to ((entry.value as? List<*>)?.mapNotNull { item ->
                    val row = item as? Map<*, *> ?: return@mapNotNull null
                    ShiftInViewAnalysisEvidence(
                        claim = row["claim"]?.toString().orEmpty(),
                        articleId = row["articleId"]?.toString().orEmpty(),
                        sourceName = row["sourceName"]?.toString().orEmpty(),
                    )
                }.orEmpty())
            }
            done(
                ShiftInViewAnalysisLenses(
                    defaultLens = document.getString("defaultLens") ?: "balanced",
                    lenses = lenses,
                    caveat = document.getString("caveat") ?: "",
                )
            )
        }
    }

    fun loadLongitudinalConsistency(clusterId: String, done: (ShiftInViewLongitudinalConsistency?) -> Unit) {
        db.document("storyClusters/$clusterId/intelligence/longitudinalConsistency").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                fun comparisons(value: Any?): List<ShiftInViewLongitudinalComparison> =
                    (value as? List<*>)?.mapNotNull { raw ->
                        val row = raw as? Map<*, *> ?: return@mapNotNull null
                        ShiftInViewLongitudinalComparison(
                            currentClaim = row["currentClaim"]?.toString().orEmpty(),
                            previousClaim = row["previousClaim"]?.toString().orEmpty(),
                            previousArticleId = row["previousArticleId"]?.toString().orEmpty(),
                            previousClusterId = row["previousClusterId"]?.toString().orEmpty(),
                            previousSourceName = row["previousSourceName"]?.toString().orEmpty(),
                            similarity = (row["similarity"] as? Number)?.toDouble() ?: 0.0,
                            changeTypes = strings(row["changeTypes"]),
                            contradiction = row["contradiction"] == true,
                            confidence = (row["confidence"] as? Number)?.toDouble() ?: 0.0,
                        )
                    }.orEmpty()
                done(
                    ShiftInViewLongitudinalConsistency(
                        status = document.getString("status") ?: "no_material_change",
                        comparisons = comparisons(document.get("comparisons")),
                        contradictions = comparisons(document.get("contradictions")),
                        caveat = document.getString("caveat") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadAlternativeExplanations(clusterId: String, done: (ShiftInViewAlternativeExplanations?) -> Unit) {
        db.document("storyClusters/$clusterId/intelligence/alternativeExplanations").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                val hypotheses = (document.get("hypotheses") as? List<*>)?.mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    ShiftInViewHypothesis(
                        id = row["id"]?.toString().orEmpty(),
                        label = row["label"]?.toString().orEmpty(),
                        evidenceFor = strings(row["evidenceFor"]),
                        evidenceAgainst = strings(row["evidenceAgainst"]),
                        confidence = (row["confidence"] as? Number)?.toDouble() ?: 0.0,
                        status = row["status"]?.toString().orEmpty(),
                    )
                }.orEmpty()
                done(
                    ShiftInViewAlternativeExplanations(
                        status = document.getString("status") ?: "insufficient_data",
                        hypotheses = hypotheses,
                        caveat = document.getString("caveat") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadTrajectoryBreak(clusterId: String, done: (ShiftInViewTrajectoryBreak?) -> Unit) {
        db.document("storyClusters/$clusterId/intelligence/trajectoryBreak").get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener done(null)
                done(
                    ShiftInViewTrajectoryBreak(
                        status = document.getString("status") ?: "insufficient_data",
                        breakDetected = document.getBoolean("breakDetected") == true,
                        reasons = strings(document.get("reasons")),
                        magnitude = document.getDouble("magnitude") ?: 0.0,
                        caveat = document.getString("caveat") ?: "",
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }
}
