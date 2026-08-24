package com.shiftinview.app

sealed interface ShiftInViewFeedLoadResult {
    data class Success(
        val rows: List<ShiftInViewRankedCluster>,
        val warningMessage: String = "",
    ) : ShiftInViewFeedLoadResult

    data class Failure(val userMessage: String) : ShiftInViewFeedLoadResult
}

interface ShiftInViewFeedDataSource {
    fun loadForYou(limit: Long, onResult: (ShiftInViewFeedLoadResult) -> Unit)
    fun loadFollowing(limit: Long, onResult: (ShiftInViewFeedLoadResult) -> Unit)
}

/**
 * Error-aware boundary for the primary product loop.
 *
 * The current implementation no longer performs a separate Firestore preflight. The repository now
 * reports cluster-query failures and partial article-hydration failures
 * directly, avoiding both an extra read and the old "network error = empty"
 * ambiguity on the main feed.
 */
object ShiftInViewProductionFeedDataSource : ShiftInViewFeedDataSource {
    override fun loadForYou(limit: Long, onResult: (ShiftInViewFeedLoadResult) -> Unit) {
        ShiftInViewProductRepository.loadPersonalizedClustersChecked(limit) { result ->
            deliver(result, onResult)
        }
    }

    override fun loadFollowing(limit: Long, onResult: (ShiftInViewFeedLoadResult) -> Unit) {
        ShiftInViewProductRepository.loadFollowingClustersChecked(limit) { result ->
            deliver(result, onResult)
        }
    }

    private fun deliver(
        result: ShiftInViewRankedLoad,
        onResult: (ShiftInViewFeedLoadResult) -> Unit,
    ) {
        if (result.failed) {
            onResult(ShiftInViewFeedLoadResult.Failure(result.errorMessage))
        } else {
            onResult(
                ShiftInViewFeedLoadResult.Success(
                    rows = result.rows,
                    warningMessage = if (result.partial) result.errorMessage else "",
                )
            )
        }
    }
}
