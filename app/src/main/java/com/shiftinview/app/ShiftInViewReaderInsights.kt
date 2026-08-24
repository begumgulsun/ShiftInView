package com.shiftinview.app

import kotlin.math.abs

data class ShiftInViewReaderInsight(val title: String, val detail: String, val detailTr: String = "")

/**
 * Descriptive, non-punitive profile insights derived only from explicit public shares.
 * Followers, likes and private activity never contribute. Real accounts need a minimum
 * public sample; preview mode uses a smaller fictional sample so the UX can be inspected.
 */
object ShiftInViewReaderInsights {
    fun load(profile: ShiftInViewPublicProfile, targetUid: String, done: (List<ShiftInViewReaderInsight>) -> Unit) {
        ShiftInViewSocialRepository.loadSharesForProfile(targetUid) { shares ->
            val sample = shares.take(24)
            val minimum = if (ShiftInViewSession.isPreview()) 1 else 10
            if (sample.size < minimum) return@loadSharesForProfile done(emptyList())

            val rows = mutableListOf<ShiftInViewStoryCluster>()
            var pending = sample.size
            if (pending == 0) return@loadSharesForProfile done(emptyList())
            sample.forEach { share ->
                ShiftInViewContentRepository.loadCluster(share.clusterId) { cluster ->
                    if (cluster != null) rows += cluster
                    pending -= 1
                    if (pending == 0) done(build(profile, sample, rows))
                }
            }
        }
    }

    private fun build(
        profile: ShiftInViewPublicProfile,
        shares: List<ShiftInViewPublicShare>,
        clusters: List<ShiftInViewStoryCluster>,
    ): List<ShiftInViewReaderInsight> {
        if (clusters.isEmpty()) return emptyList()
        val out = mutableListOf<ShiftInViewReaderInsight>()
        val avgSignal = clusters.map { it.signalScore }.average()
        val primaryRatio = clusters.count { it.primarySourceAvailable }.toDouble() / clusters.size
        val diverseRatio = clusters.count { it.sourceCount >= 3 }.toDouble() / clusters.size
        val earlyPairs = shares.mapNotNull { share ->
            val cluster = clusters.firstOrNull { it.id == share.clusterId } ?: return@mapNotNull null
            val shareMs = share.createdAt?.toDate()?.time ?: return@mapNotNull null
            val updateMs = cluster.updatedAt?.toDate()?.time ?: return@mapNotNull null
            abs(shareMs - updateMs) <= 3 * 60 * 60 * 1000L
        }
        val earlyRatio = if (earlyPairs.isEmpty()) 0.0 else earlyPairs.count { it }.toDouble() / earlyPairs.size
        val topic = clusters.flatMap { it.topics }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

        if (earlyRatio >= 0.5) out += ShiftInViewReaderInsight(
            "Early spotter",
            "Often shares a public development close to its first meaningful ShiftInView update.",
        )
        if (primaryRatio >= 0.45) out += ShiftInViewReaderInsight(
            "Primary-source leaning",
            "A large share of recent public posts point to developments with a primary source available.",
        )
        if (diverseRatio >= 0.55) out += ShiftInViewReaderInsight(
            "Source-diverse",
            "Recent public shares frequently involve developments supported by three or more sources.",
        )
        if (avgSignal >= 78.0) out += ShiftInViewReaderInsight(
            "High-signal focus",
            "Recent public shares tend to concentrate on higher-signal developments rather than raw volume.",
        )
        topic?.takeIf { it.isNotBlank() }?.let {
            out += ShiftInViewReaderInsight(
                "Strongest public focus",
                "Most recent public sharing activity is concentrated around $it.",
                "Son herkese açık paylaşım etkinliği ağırlıklı olarak $it etrafında yoğunlaşıyor.",
            )
        }
        if (profile.expertVerified && profile.expertiseAreas.isNotEmpty()) out += ShiftInViewReaderInsight(
            "Verified expertise",
            "ShiftInView has verified expertise metadata for ${profile.expertiseAreas.take(2).joinToString(" and ")}.",
            "ShiftInView, ${profile.expertiseAreas.take(2).joinToString(" ve ")} alanları için doğrulanmış uzmanlık bilgisine sahip.",
        )
        return out.distinctBy { it.title }.take(4)
    }
}
