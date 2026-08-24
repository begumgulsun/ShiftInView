package com.shiftinview.app

import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

data class ShiftInViewExploreState(
    val query: String = "",
    val suggestions: List<ShiftInViewSearchSuggestion> = emptyList(),
    val rows: List<ShiftInViewRankedCluster> = emptyList(),
    val trends: List<ShiftInViewTrend> = emptyList(),
    val searching: Boolean = false,
    val searchMessage: String = "",
    val searchFailed: Boolean = false,
    val closestFallback: Boolean = false,
)

class ShiftInViewExploreViewModel : ViewModel() {
    private val _state = MutableLiveData(ShiftInViewExploreState())
    val state: LiveData<ShiftInViewExploreState> = _state

    private val handler = Handler(Looper.getMainLooper())
    private var pendingSearch: Runnable? = null
    private var generation = 0

    fun loadTrends() {
        ShiftInViewContentRepository.loadTrends { rows ->
            update { it.copy(trends = rows.take(12)) }
        }
    }

    /** 300 ms debounce prevents a Firestore search on every typed character. */
    fun search(query: String) {
        val normalized = query.trim()
        val request = ++generation
        pendingSearch?.let(handler::removeCallbacks)
        pendingSearch = null

        update { it.copy(query = normalized, searching = normalized.length >= 2, searchMessage = "", searchFailed = false, closestFallback = false) }
        if (normalized.length < 2) {
            update { it.copy(suggestions = emptyList(), rows = emptyList(), searching = false) }
            return
        }

        val task = Runnable {
            ShiftInViewProductRepository.searchChecked(normalized) { result ->
                if (request != generation) return@searchChecked
                update {
                    it.copy(
                        query = normalized,
                        suggestions = result.suggestions,
                        rows = result.rows,
                        searching = false,
                        searchMessage = result.errorMessage,
                        searchFailed = result.errorMessage.isNotBlank() && result.rows.isEmpty() && result.suggestions.isEmpty(),
                        closestFallback = result.closestFallback,
                    )
                }
            }
        }
        pendingSearch = task
        handler.postDelayed(task, 300L)
    }

    override fun onCleared() {
        pendingSearch?.let(handler::removeCallbacks)
        pendingSearch = null
        super.onCleared()
    }

    private fun update(transform: (ShiftInViewExploreState) -> ShiftInViewExploreState) {
        _state.value = transform(_state.value ?: ShiftInViewExploreState())
    }
}

data class ShiftInViewShiftsState(
    val prefs: ShiftInViewDigestPreferences? = null,
    val digests: List<ShiftInViewDigest> = emptyList(),
    val saving: Boolean = false
)

class ShiftInViewShiftsViewModel : ViewModel() {
    private val _state = MutableLiveData(ShiftInViewShiftsState())
    val state: LiveData<ShiftInViewShiftsState> = _state

    fun load() {
        ShiftInViewDigestRepository.loadPreferences { preferences ->
            update { it.copy(prefs = preferences) }
        }
        ShiftInViewDigestRepository.loadDigests { digests ->
            update { it.copy(digests = digests) }
        }
    }

    fun save(
        daily: Boolean,
        weekly: Boolean,
        hour: Int,
        zone: String,
        done: (Boolean) -> Unit
    ) {
        update { it.copy(saving = true) }
        ShiftInViewDigestRepository.setPreferences(daily, weekly, hour, zone) { success ->
            update { it.copy(saving = false) }
            done(success)
        }
    }

    private fun update(transform: (ShiftInViewShiftsState) -> ShiftInViewShiftsState) {
        _state.value = transform(_state.value ?: ShiftInViewShiftsState())
    }
}
