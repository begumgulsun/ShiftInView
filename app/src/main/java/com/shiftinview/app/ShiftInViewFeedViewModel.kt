package com.shiftinview.app

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

sealed interface ShiftInViewFeedStatus {
    object Idle : ShiftInViewFeedStatus
    object Loading : ShiftInViewFeedStatus
    data class Ready(val count: Int) : ShiftInViewFeedStatus
    object Error : ShiftInViewFeedStatus
}

data class ShiftInViewFeedUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val rows: List<ShiftInViewRankedCluster> = emptyList(),
    val emptyMessage: String = "",
    val errorMessage: String = "",
    val noticeMessage: String = "",
    val canLoadMore: Boolean = true,
    val lastUpdatedAtMs: Long = 0L,
    val status: ShiftInViewFeedStatus = ShiftInViewFeedStatus.Idle,
)

class ShiftInViewFeedViewModel : ViewModel() {
    companion object {
        private const val INITIAL_LIMIT = 45L
        private const val PAGE_STEP = 30L
        private const val MAX_VISIBLE = 180L
        private const val AUTO_REFRESH_AFTER_MS = 5 * 60 * 1000L
    }

    private val _state = MutableLiveData(ShiftInViewFeedUiState())
    val state: LiveData<ShiftInViewFeedUiState> = _state

    private var generation = 0
    private var lastMode = ShiftInViewFeedMode.FOR_YOU
    private var requestedLimit = INITIAL_LIMIT

    internal var dataSource: ShiftInViewFeedDataSource = ShiftInViewProductionFeedDataSource

    fun loadForYou() {
        lastMode = ShiftInViewFeedMode.FOR_YOU
        requestedLimit = INITIAL_LIMIT
        load(lastMode, ShiftInViewFeedLoadKind.INITIAL)
    }

    fun loadFollowing() {
        lastMode = ShiftInViewFeedMode.FOLLOWING
        requestedLimit = INITIAL_LIMIT
        load(lastMode, ShiftInViewFeedLoadKind.INITIAL)
    }

    fun retry() = load(lastMode, ShiftInViewFeedLoadKind.INITIAL)

    /** User-visible refresh: re-read current data and personalization state from the top. */
    fun refresh() {
        if (_state.value?.refreshing == true) return
        ShiftInViewFeedStateRepository.invalidate()
        requestedLimit = maxOf(INITIAL_LIMIT, (_state.value?.rows?.size ?: 0).toLong()).coerceAtMost(MAX_VISIBLE)
        load(lastMode, ShiftInViewFeedLoadKind.REFRESH)
    }

    /** Progressive older-content window. Capped to keep the feed finite and inexpensive. */
    fun loadMore() {
        val current = _state.value ?: return
        if (current.loading || current.refreshing || current.loadingMore || !current.canLoadMore) return
        if (requestedLimit >= MAX_VISIBLE) return
        requestedLimit = (requestedLimit + PAGE_STEP).coerceAtMost(MAX_VISIBLE)
        load(lastMode, ShiftInViewFeedLoadKind.MORE)
    }

    fun refreshIfStale(nowMs: Long = System.currentTimeMillis()) {
        val current = _state.value ?: return
        if (current.rows.isNotEmpty() && current.lastUpdatedAtMs > 0L &&
            nowMs - current.lastUpdatedAtMs >= AUTO_REFRESH_AFTER_MS
        ) {
            refresh()
        }
    }

    private fun load(mode: ShiftInViewFeedMode, kind: ShiftInViewFeedLoadKind) {
        val request = ++generation
        val current = _state.value ?: ShiftInViewFeedUiState()
        _state.value = ShiftInViewFeedStateReducer.loading(current, kind)
        dispatch(mode, request, kind)
    }

    private fun dispatch(mode: ShiftInViewFeedMode, request: Int, kind: ShiftInViewFeedLoadKind) {
        val onResult: (ShiftInViewFeedLoadResult) -> Unit = result@{ result ->
            if (request != generation) return@result

            _state.value = when (result) {
                is ShiftInViewFeedLoadResult.Success -> {
                    val canLoadMore = result.rows.size >= requestedLimit.toInt() && requestedLimit < MAX_VISIBLE
                    ShiftInViewFeedStateReducer.success(
                        rows = result.rows,
                        emptyMessage = if (mode == ShiftInViewFeedMode.FOLLOWING) {
                            "Follow topics, entities or sources to build this feed."
                        } else {
                            "No material developments are available yet."
                        },
                        canLoadMore = canLoadMore,
                        warningMessage = result.warningMessage,
                    )
                }
                is ShiftInViewFeedLoadResult.Failure -> {
                    if (kind == ShiftInViewFeedLoadKind.MORE) {
                        requestedLimit = (requestedLimit - PAGE_STEP).coerceAtLeast(INITIAL_LIMIT)
                    }
                    ShiftInViewFeedStateReducer.failure(
                        _state.value ?: ShiftInViewFeedUiState(),
                        result.userMessage,
                    )
                }
            }
        }

        if (mode == ShiftInViewFeedMode.FOR_YOU) {
            dataSource.loadForYou(requestedLimit, onResult)
        } else {
            dataSource.loadFollowing(requestedLimit, onResult)
        }
    }
}
