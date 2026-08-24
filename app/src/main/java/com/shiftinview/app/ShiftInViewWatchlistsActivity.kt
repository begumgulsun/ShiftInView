package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout

class ShiftInViewWatchlistsActivity : Activity() {
    private lateinit var watchlistsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Watchlists",
            "Build focused views such as AI Race or Chips."
        )

        val nameInput = input("Watchlist name")
        val topicsInput = input("Topics, comma-separated")
        val entitiesInput = input("Entities, comma-separated")
        listOf(nameInput, topicsInput, entitiesInput).forEach(body::addView)

        body.addView(
            ShiftInViewUi.button(this, "Create watchlist") {
                ShiftInViewWatchRepository.createWatchlist(
                    name = nameInput.text.toString(),
                    topics = splitValues(topicsInput.text.toString()),
                    entities = splitValues(entitiesInput.text.toString())
                ) { created ->
                    if (created) {
                        nameInput.text?.clear()
                        topicsInput.text?.clear()
                        entitiesInput.text?.clear()
                        refresh()
                    }
                }
            }
        )

        watchlistsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(watchlistsContainer)
        finishShiftScreen(root)
        refresh()
    }

    private fun input(hint: String) = EditText(this).apply {
        this.hint = ShiftInViewI18n.t(this@ShiftInViewWatchlistsActivity, hint)
        minHeight = ShiftInViewUi.dp(this@ShiftInViewWatchlistsActivity, 48)
        maxLines = 3
    }

    private fun splitValues(value: String): List<String> = value
        .split(',')
        .map(String::trim)
        .filter(String::isNotBlank)

    private fun refresh() {
        watchlistsContainer.removeAllViews()
        ShiftInViewWatchRepository.loadWatchlists { watchlists ->
            watchlists.forEach { watchlist ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(
                    ShiftInViewUi.button(this, watchlist.name) {
                        startActivity(
                            Intent(this, ShiftInViewWatchlistDetailActivity::class.java)
                                .putExtra("watchlistId", watchlist.id)
                        )
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                row.addView(
                    ShiftInViewUi.quietButton(this, "Delete") {
                        ShiftInViewWatchRepository.deleteWatchlist(watchlist.id) { refresh() }
                    }
                )
                watchlistsContainer.addView(row)
            }
        }
    }
}
