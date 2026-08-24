package com.shiftinview.app

import com.google.firebase.firestore.Query

object ShiftInViewIntelligenceRepository {
    private val db = ShiftInViewFirebase.db

    fun loadInformationDeltas(clusterId: String, onResult: (List<ShiftInViewInformationDelta>) -> Unit) {
        if (clusterId.isBlank()) return onResult(emptyList())
        db.collection("storyClusters/$clusterId/informationDeltas")
            .orderBy("publishedAt", Query.Direction.DESCENDING).limit(30).get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { d ->
                    ShiftInViewInformationDelta(
                        articleId = d.getString("articleId").orEmpty(),
                        summary = d.getString("summary").orEmpty(),
                        noveltyScore = d.getDouble("noveltyScore") ?: 0.0,
                        novelClaims = strings(d.get("novelClaims")),
                        repeatedClaims = strings(d.get("repeatedClaims")),
                        sourceName = d.getString("sourceName").orEmpty(),
                        publishedAt = d.getTimestamp("publishedAt"),
                    )
                })
            }.addOnFailureListener { onResult(emptyList()) }
    }

    fun loadConsensusHistory(clusterId: String, onResult: (List<ShiftInViewConsensusSnapshot>) -> Unit) {
        if (clusterId.isBlank()) return onResult(emptyList())
        db.collection("storyClusters/$clusterId/consensusHistory")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(20).get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { d ->
                    ShiftInViewConsensusSnapshot(
                        status = d.getString("status") ?: "insufficient data",
                        note = d.getString("note").orEmpty(),
                        drift = d.getString("drift") ?: "stable",
                        sourceCount = d.getLong("sourceCount") ?: 0L,
                        signalScore = d.getDouble("signalScore") ?: 0.0,
                        createdAt = d.getTimestamp("createdAt"),
                    )
                })
            }.addOnFailureListener { onResult(emptyList()) }
    }

    fun loadQualityMetrics(onResult: (ShiftInViewQualityMetrics?) -> Unit) {
        db.document("qualityMetrics/current").get().addOnSuccessListener { d ->
            if (!d.exists()) return@addOnSuccessListener onResult(null)
            onResult(ShiftInViewQualityMetrics(
                pipelineCoveragePct = d.getDouble("pipelineCoveragePct") ?: 0.0,
                pipelineFailurePct = d.getDouble("pipelineFailurePct") ?: 0.0,
                articlesWithStructuredClaimsPct = d.getDouble("articlesWithStructuredClaimsPct") ?: 0.0,
                articlesWithReviewedClaimsPct = d.getDouble("articlesWithReviewedClaimsPct") ?: 0.0,
                articlesWithAutoExtractedClaimsPct = d.getDouble("articlesWithAutoExtractedClaimsPct") ?: 0.0,
                articlesWithGroundedAutoClaimsPct = d.getDouble("articlesWithGroundedAutoClaimsPct") ?: 0.0,
                articlesWithPrimaryOrResearchSourcePct = d.getDouble("articlesWithPrimaryOrResearchSourcePct") ?: 0.0,
                clustersNeedingReviewPct = d.getDouble("clustersNeedingReviewPct") ?: 0.0,
                clustersWithPrimaryPct = d.getDouble("clustersWithPrimaryPct") ?: 0.0,
                clustersWithConsensusPct = d.getDouble("clustersWithConsensusPct") ?: 0.0,
                clustersWithLowAgreementConfidencePct = d.getDouble("clustersWithLowAgreementConfidencePct") ?: 0.0,
                meanSourceTransparency = d.getDouble("meanSourceTransparency") ?: 0.0,
                signalModelVersion = d.getString("signalModelVersion").orEmpty(),
                clusterModelVersion = d.getString("clusterModelVersion").orEmpty(),
            ))
        }.addOnFailureListener { onResult(null) }
    }

    fun loadForecastCalibration(onResult: (ShiftInViewForecastCalibration?) -> Unit) {
        db.document("forecastCalibration/summary").get().addOnSuccessListener { d ->
            if (!d.exists()) return@addOnSuccessListener onResult(null)
            onResult(ShiftInViewForecastCalibration(
                count = d.getLong("count") ?: 0L,
                brier = d.getDouble("brier"),
                meanConfidence = d.getDouble("meanConfidence"),
                baseRate = d.getDouble("baseRate"),
            ))
        }.addOnFailureListener { onResult(null) }
    }

    private fun strings(v: Any?): List<String> =
        (v as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) } ?: emptyList()
        }
