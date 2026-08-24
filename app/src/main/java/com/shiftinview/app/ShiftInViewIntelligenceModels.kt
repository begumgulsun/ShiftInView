package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewInformationDelta(
    val articleId: String,
    val summary: String,
    val noveltyScore: Double,
    val novelClaims: List<String>,
    val repeatedClaims: List<String>,
    val sourceName: String,
    val publishedAt: Timestamp?,
    )

data class ShiftInViewConsensusSnapshot(
    val status: String,
    val note: String,
    val drift: String,
    val sourceCount: Long,
    val signalScore: Double,
    val createdAt: Timestamp?,
    )

data class ShiftInViewQualityMetrics(
    val pipelineCoveragePct: Double,
    val pipelineFailurePct: Double,
    val articlesWithStructuredClaimsPct: Double,
    val articlesWithReviewedClaimsPct: Double,
    val articlesWithAutoExtractedClaimsPct: Double,
    val articlesWithGroundedAutoClaimsPct: Double,
    val articlesWithPrimaryOrResearchSourcePct: Double,
    val clustersNeedingReviewPct: Double,
    val clustersWithPrimaryPct: Double,
    val clustersWithConsensusPct: Double,
    val clustersWithLowAgreementConfidencePct: Double,
    val meanSourceTransparency: Double,
    val signalModelVersion: String,
    val clusterModelVersion: String,
    )

data class ShiftInViewForecastCalibration(
    val count: Long,
    val brier: Double?,
    val meanConfidence: Double?,
    val baseRate: Double?,
    )
