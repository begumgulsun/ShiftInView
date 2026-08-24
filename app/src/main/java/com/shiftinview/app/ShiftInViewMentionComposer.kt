package com.shiftinview.app

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout

/**
 * Reusable @mention autocomplete for any user-authored text field.
 * Candidate discovery is privacy-aware on the server; profiles that cannot be
 * mentioned by the current user are not returned.
 */
class ShiftInViewMentionComposer(
    private val activity: Activity,
    private val input: EditText,
    private val suggestionsHost: LinearLayout,
    private val repository: ShiftInViewMentionDataSource = ShiftInViewMentionRepository,
) {
    private val handler = Handler(Looper.getMainLooper())
    private var generation = 0
    private var pending: Runnable? = null
    private var disposed = false

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = schedule()
        override fun afterTextChanged(s: Editable?) = Unit
    }

    init {
        input.addTextChangedListener(watcher)
    }

    fun dispose() {
        disposed = true
        generation += 1
        pending?.let(handler::removeCallbacks)
        pending = null
        input.removeTextChangedListener(watcher)
        suggestionsHost.removeAllViews()
    }

    private fun schedule() {
        if (disposed) return
        val token = ShiftInViewMentionTextPolicy.tokenAtCursor(
            input.text?.toString().orEmpty(),
            input.selectionStart,
        ) ?: run {
            clearSuggestions()
            return
        }
        val query = token.query
        if (query.length < 2) {
            clearSuggestions()
            return
        }
        val request = ++generation
        pending?.let(handler::removeCallbacks)
        val task = Runnable {
            repository.searchCandidates(query) { rows ->
                if (disposed || request != generation) return@searchCandidates
                render(rows)
            }
        }
        pending = task
        handler.postDelayed(task, DEBOUNCE_MS)
    }

    private fun render(rows: List<ShiftInViewMentionCandidate>) {
        suggestionsHost.removeAllViews()
        if (rows.isEmpty()) return
        suggestionsHost.addView(
            ShiftInViewUi.bodyText(
                activity,
                ShiftInViewI18n.t(activity, "Mention a reader"),
                muted = true,
            )
        )
        rows.take(MAX_SUGGESTIONS).forEach { candidate ->
            suggestionsHost.addView(
                ShiftInViewUi.quietButton(
                    activity,
                    "@${candidate.handle} · ${candidate.displayName}",
                ) { insert(candidate.handle) }
            )
        }
    }

    private fun insert(handle: String) {
        val currentText = input.text?.toString().orEmpty()
        val replacement = ShiftInViewMentionTextPolicy.replaceCurrentToken(
            currentText,
            input.selectionStart,
            handle,
        ) ?: return
        input.setText(replacement.text)
        input.setSelection(replacement.cursor.coerceAtMost(replacement.text.length))
        clearSuggestions()
    }

    private fun clearSuggestions() {
        generation += 1
        pending?.let(handler::removeCallbacks)
        pending = null
        suggestionsHost.removeAllViews()
    }

    private companion object {
        const val DEBOUNCE_MS = 260L
        const val MAX_SUGGESTIONS = 6
    }
}
