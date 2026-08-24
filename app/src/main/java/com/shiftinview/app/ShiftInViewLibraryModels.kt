package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewLibraryItem(
    val clusterId: String,
    val title: String,
    val eventType: String,
    val signalScore: Double,
    val savedAt: Timestamp? = null,
    val lastViewedAt: Timestamp? = null,
    val viewCount: Long = 0L,
    val localizedTitles: Map<String, String> = emptyMap(),
    val note: String = "",
    val lastMaterialChangeAt: Timestamp? = null,
    val lastMaterialChangeSummary: String = "",
    val lastMaterialChangeKinds: List<String> = emptyList(),
    val materialityScore: Double = 0.0,
    val topics: List<String> = emptyList(),
    val entities: List<String> = emptyList(),
)

data class ShiftInViewCollection(
    val id: String,
    val name: String,
    val itemCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val ownerUid: String = "",
    val visibility: String = "private",
    val description: String = "",
    val collaboratorUids: List<String> = emptyList(),
)

enum class ShiftInViewBriefingDensity(val maxItems: Int) {
    QUICK(3),
    STANDARD(7),
    DEEP(12),
}

enum class ShiftInViewBriefingWindow {
    SINCE_LAST_VISIT,
    LAST_24_HOURS,
    LAST_7_DAYS,
    LAST_30_DAYS,
}

data class ShiftInViewBriefingResult(
    val sinceSeconds: Long,
    val untilSeconds: Long,
    val density: ShiftInViewBriefingDensity,
    val rows: List<ShiftInViewRankedCluster>,
    val totalEligible: Int,
)


data class ShiftInViewMaterialChange(
    val id: String,
    val clusterId: String,
    val articleId: String,
    val summary: String,
    val kinds: List<String>,
    val score: Double,
    val occurredAt: Timestamp?,
)
