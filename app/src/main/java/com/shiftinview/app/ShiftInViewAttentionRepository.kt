package com.shiftinview.app

object ShiftInViewAttentionRepository {
    fun load(feedRows: List<ShiftInViewRankedCluster>, done: (List<ShiftInViewAttentionItem>) -> Unit) {
        ShiftInViewLibraryRepository.loadSaved { saved ->
            val items = mutableListOf<ShiftInViewAttentionItem>()
            saved.forEach { item ->
                val savedAt = item.savedAt?.seconds ?: Long.MAX_VALUE
                val changeAt = item.lastMaterialChangeAt?.seconds ?: 0L
                if (changeAt > savedAt) {
                    items += ShiftInViewAttentionItem(
                        item.clusterId,
                        item.title,
                        "A saved development changed materially",
                        1.0 + item.materialityScore,
                    )
                }
            }
            val current = feedRows.map { it.cluster }
            saved.filter { savedItem -> savedItem.clusterId !in current.map { it.id } }.forEach { savedItem ->
                val related = current.firstOrNull { now ->
                    now.signalScore >= 6.5 && (
                        now.topics.any { it in savedItem.topics } || now.entities.any { it in savedItem.entities }
                    )
                }
                if (related != null) {
                    items += ShiftInViewAttentionItem(
                        related.id,
                        related.title,
                        "Related to something in your Library",
                        0.72 + related.signalScore / 10.0,
                    )
                }
            }
            done(items.distinctBy { it.clusterId }.sortedByDescending { it.priority }.take(4))
        }
    }
}
