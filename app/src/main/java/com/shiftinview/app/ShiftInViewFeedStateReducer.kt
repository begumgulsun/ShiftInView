package com.shiftinview.app

enum class ShiftInViewFeedMode { FOR_YOU, FOLLOWING }
enum class ShiftInViewFeedLoadKind { INITIAL, REFRESH, MORE }

object ShiftInViewFeedStateReducer {
    fun loading(
        previous: ShiftInViewFeedUiState,
        kind: ShiftInViewFeedLoadKind,
    ) = previous.copy(
        loading = kind == ShiftInViewFeedLoadKind.INITIAL && previous.rows.isEmpty(),
        refreshing = kind == ShiftInViewFeedLoadKind.REFRESH,
        loadingMore = kind == ShiftInViewFeedLoadKind.MORE,
        errorMessage = "",
        noticeMessage = "",
        status = ShiftInViewFeedStatus.Loading,
    )

    fun success(
        rows: List<ShiftInViewRankedCluster>,
        emptyMessage: String,
        canLoadMore: Boolean,
        warningMessage: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ) = ShiftInViewFeedUiState(
        loading = false,
        refreshing = false,
        loadingMore = false,
        rows = rows,
        emptyMessage = if (rows.isEmpty()) emptyMessage else "",
        errorMessage = "",
        noticeMessage = warningMessage,
        canLoadMore = canLoadMore,
        lastUpdatedAtMs = nowMs,
        status = ShiftInViewFeedStatus.Ready(rows.size),
    )

    /** Keeps the last usable rows on a transient network failure instead of blanking the feed. */
    fun failure(previous: ShiftInViewFeedUiState, message: String): ShiftInViewFeedUiState {
        if (previous.rows.isNotEmpty()) {
            return previous.copy(
                loading = false,
                refreshing = false,
                loadingMore = false,
                errorMessage = "",
                noticeMessage = message,
                status = ShiftInViewFeedStatus.Ready(previous.rows.size),
            )
        }
        return ShiftInViewFeedUiState(
            loading = false,
            refreshing = false,
            loadingMore = false,
            rows = emptyList(),
            emptyMessage = "",
            errorMessage = message,
            noticeMessage = "",
            canLoadMore = true,
            status = ShiftInViewFeedStatus.Error,
        )
    }
}
