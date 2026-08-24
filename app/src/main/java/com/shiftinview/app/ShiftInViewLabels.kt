package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewVisibleLabel(val text: String, val tone: String = "neutral")

/**
 * Product-visible labels. These describe state/evidence and are intentionally separate
 * from social popularity. They are stable UI semantics rather than decorative colors.
 */
object ShiftInViewLabels {

    fun forLibraryItem(item: ShiftInViewLibraryItem): List<ShiftInViewVisibleLabel> = buildList {
        add(ShiftInViewVisibleLabel(item.eventType.ifBlank { "Development" }, "accent"))
        when {
            item.signalScore >= 85 -> add(ShiftInViewVisibleLabel("High signal", "positive"))
            item.signalScore >= 70 -> add(ShiftInViewVisibleLabel("Notable signal", "accent"))
            else -> add(ShiftInViewVisibleLabel("Watch", "neutral"))
        }
        if (item.lastMaterialChangeAt != null) add(ShiftInViewVisibleLabel("Updated", "accent"))
        if (item.materialityScore >= 0.85) add(ShiftInViewVisibleLabel("High materiality", "accent"))
        if (ShiftInViewSession.isPreview()) add(ShiftInViewVisibleLabel("Preview", "neutral"))
    }.distinctBy { it.text.lowercase() }.take(5)

    fun forCluster(cluster: ShiftInViewStoryCluster): List<ShiftInViewVisibleLabel> = buildList {
        add(ShiftInViewVisibleLabel(cluster.eventType.ifBlank { "Development" }, "accent"))
        when {
            cluster.signalScore >= 85 -> add(ShiftInViewVisibleLabel("High signal", "positive"))
            cluster.signalScore >= 70 -> add(ShiftInViewVisibleLabel("Notable signal", "accent"))
            else -> add(ShiftInViewVisibleLabel("Watch", "neutral"))
        }
        val ageHours = cluster.updatedAt?.let { (Timestamp.now().seconds - it.seconds).coerceAtLeast(0) / 3600.0 }
        when {
            ageHours != null && ageHours <= 2.0 -> add(ShiftInViewVisibleLabel("Now", "warning"))
            ageHours != null && ageHours <= 24.0 -> add(ShiftInViewVisibleLabel("Recent", "neutral"))
        }
        if (ageHours != null && ageHours <= 6.0 && cluster.signalScore >= 75.0) add(ShiftInViewVisibleLabel("Time-sensitive", "warning"))
        if (cluster.materialChangeCount > 0L) add(ShiftInViewVisibleLabel("Updated", "accent"))
        if (cluster.materialityScore >= 0.85) add(ShiftInViewVisibleLabel("High materiality", "accent"))
        if (cluster.primarySourceAvailable) add(ShiftInViewVisibleLabel("Primary source", "positive"))
        else if (cluster.signalScore >= 75) add(ShiftInViewVisibleLabel("Primary source missing", "warning"))
        when {
            cluster.independentReportingChains >= 3L -> add(ShiftInViewVisibleLabel("Independent confirmation", "positive"))
            cluster.sourceCount >= 3L -> add(ShiftInViewVisibleLabel("Multi-source", "neutral"))
        }
        when (cluster.agreementStatus.lowercase()) {
            "developing" -> add(ShiftInViewVisibleLabel("Developing", "warning"))
            "broad agreement", "supported" -> add(ShiftInViewVisibleLabel("Broad agreement", "positive"))
            "mixed", "disputed" -> add(ShiftInViewVisibleLabel("Mixed evidence", "warning"))
        }
        if (cluster.needsReview) add(ShiftInViewVisibleLabel("Needs review", "warning"))
        if (ShiftInViewSession.isPreview()) add(ShiftInViewVisibleLabel("Preview", "neutral"))
    }.distinctBy { it.text.lowercase() }.take(8)
}
