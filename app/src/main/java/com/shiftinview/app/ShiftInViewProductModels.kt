package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewArticleCard(
    val id: String,
    val title: String,
    val summary: String,
    val sourceName: String,
    val sourceUrl: String,
    val sourceType: String,
    val canonicalUrl: String = "",
    val titleTranslations: Map<String, String> = emptyMap(),
    val summaryTranslations: Map<String, String> = emptyMap(),
    val topics: List<String>,
    val entities: List<String>,
    val publishedAt: Timestamp?,
    val clusterId: String,
    val authorUid: String,
    val importanceScore: Double,
    val eventType: String = "Development",
    val imageUrl: String = "",
    /** Optional structured coverage role supplied by ingestion/review, never inferred as political stance. */
    val coverageRole: String = "context",
    val aiGeneratedSummary: Boolean = false,
    val sourceCountry: String = "",
)

data class ShiftInViewArticleInsight(
    val articleId: String,
    val whatHappened: String,
    val whyItMatters: String,
    val whatChanges: String,
    val whatToWatchNext: String,
    val evidenceArticleIds: List<String>,
    val confidence: Double,
    val generatedBy: String
)

data class ShiftInViewStoryCluster(
    val id: String,
    val title: String,
    val summary: String = "",
    val canonicalArticleId: String,
    val articleIds: List<String>,
    val sourceNames: List<String>,
    val sourceCount: Long,
    val topics: List<String>,
    val entities: List<String>,
    val primarySourceAvailable: Boolean,
    val eventType: String = "Development",
    val agreementStatus: String = "insufficient data",
    val agreementNote: String = "",
    val signalScore: Double = 0.0,
    val updatedAt: Timestamp? = null,
    val cohesionScore: Double = 1.0,
    val needsReview: Boolean = false,
    val localizedTitles: Map<String, String> = emptyMap(),
    val localizedSummaries: Map<String, String> = emptyMap(),
    val lastMaterialChangeAt: Timestamp? = null,
    val lastMaterialChangeSummary: String = "",
    val lastMaterialChangeKinds: List<String> = emptyList(),
    val materialityScore: Double = 0.0,
    val materialChangeCount: Long = 0L,
    val independentReportingChains: Long = 0L,
    val communityReactionCount: Long = 0L,
    val communityCommentCount: Long = 0L,
    val communitySaveCount: Long = 0L,
    val communityShareCount: Long = 0L,
    val communityAssessmentCount: Long = 0L,
    val communityImportanceAvg: Double = 0.0,
    val communityCredibilityAvg: Double = 0.0,
)

data class ShiftInViewRankedCluster(
    val cluster: ShiftInViewStoryCluster,
    val canonical: ShiftInViewArticleCard?,
    val score: Double,
    val whyHighSignal: List<String>,
    val whySeen: String
)

/** Error-aware result used by the primary feed and search boundaries. */
data class ShiftInViewRankedLoad(
    val rows: List<ShiftInViewRankedCluster>,
    val partial: Boolean = false,
    val errorMessage: String = ""
) {
    val failed: Boolean get() = errorMessage.isNotBlank() && rows.isEmpty()
}

data class ShiftInViewTrend(
    val id: String,
    val displayName: String,
    val status: String,
    val current7d: Long,
    val previous7d: Long,
    val momentum: Double,
    val sourceDiversity: Long,
    val explanation: String
)

data class ShiftInViewTimelineEvent(
    val articleId: String,
    val clusterId: String,
    val title: String,
    val sourceName: String,
    val sourceType: String,
    val publishedAt: Timestamp?,
    val eventType: String = "Development"
)

data class ShiftInViewDigest(
    val id: String,
    val kind: String,
    val title: String,
    val articleIds: List<String>,
    val clusterIds: List<String>,
    val createdAt: Timestamp?
)

data class ShiftInViewSourceProfile(
    val id: String,
    val displayName: String,
    val domain: String,
    val sourceType: String,
    val articleCount: Long,
    val primaryCount: Long,
    val transparencyScore: Double = 0.0,
    val primaryRatio: Double = 0.0,
    val metadataCompleteness: Double = 0.0,
    val structuredClaimCoverage: Double = 0.0,
    val lastIndexedAt: Timestamp? = null
)

data class ShiftInViewSearchSuggestion(val type: String, val label: String, val subtitle: String = "")

data class ShiftInViewSearchLoad(
    val suggestions: List<ShiftInViewSearchSuggestion> = emptyList(),
    val rows: List<ShiftInViewRankedCluster> = emptyList(),
    val partial: Boolean = false,
    val closestFallback: Boolean = false,
    val errorMessage: String = "",
)
data class ShiftInViewWatchlist(val id: String, val name: String, val topics: List<String>, val entities: List<String>, val createdAt: Timestamp?)
data class ShiftInViewAlert(val id: String, val type: String, val label: String, val eventType: String, val highSignalOnly: Boolean, val enabled: Boolean)
data class ShiftInViewRelatedArticle(val articleId: String, val visibleCount: Long)
data class ShiftInViewExport(val id: String, val bytes: Long, val chunkCount: Long, val createdAt: Timestamp?)

data class ShiftInViewArticleVersion(
    val id: String,
    val title: String,
    val summary: String,
    val sourceUrl: String,
    val topics: List<String>,
    val entities: List<String>,
    val eventType: String,
    val changedFields: List<String>,
    val capturedAt: Timestamp?
)

data class ShiftInViewDigestPreferences(
    val dailyEnabled: Boolean = false,
    val weeklyEnabled: Boolean = false,
    val localHour: Int = 8,
    val timeZone: String = java.util.TimeZone.getDefault().id
)
