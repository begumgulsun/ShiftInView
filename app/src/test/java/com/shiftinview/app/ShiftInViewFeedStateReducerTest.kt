package com.shiftinview.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShiftInViewFeedStateReducerTest {
    @Test fun initial_failure_is_not_rendered_as_empty_feed() {
        val state = ShiftInViewFeedStateReducer.failure(ShiftInViewFeedUiState(), "network unavailable")
        assertFalse(state.loading)
        assertTrue(state.rows.isEmpty())
        assertTrue(state.emptyMessage.isEmpty())
        assertEquals("network unavailable", state.errorMessage)
        assertEquals(ShiftInViewFeedStatus.Error, state.status)
    }

    @Test fun refresh_and_more_have_distinct_loading_states() {
        val refresh = ShiftInViewFeedStateReducer.loading(ShiftInViewFeedUiState(), ShiftInViewFeedLoadKind.REFRESH)
        assertTrue(refresh.refreshing)
        assertFalse(refresh.loadingMore)
        val more = ShiftInViewFeedStateReducer.loading(ShiftInViewFeedUiState(), ShiftInViewFeedLoadKind.MORE)
        assertTrue(more.loadingMore)
        assertFalse(more.refreshing)
    }

    @Test fun partial_warning_does_not_become_an_error_state() {
        val state = ShiftInViewFeedStateReducer.success(
            rows = emptyList(),
            emptyMessage = "Nothing new",
            canLoadMore = false,
            warningMessage = "partial",
            nowMs = 123L,
        )
        assertEquals("partial", state.noticeMessage)
        assertTrue(state.errorMessage.isEmpty())
        assertEquals(123L, state.lastUpdatedAtMs)
    }
}
