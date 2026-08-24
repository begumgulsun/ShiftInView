package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewSignalHistoryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val type = intent.getStringExtra("type").orEmpty().ifBlank { "topic" }
        val label = intent.getStringExtra("label").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, "Signal history", ShiftInViewI18n.t(this, "Momentum, persistence and the sequence of developments behind the current signal stage."))
        finishShiftScreen(root)
        if (label.isBlank()) return
        ShiftInViewContentRepository.loadTrend(label) { trend ->
            if (trend != null) {
                val card = ShiftInViewUi.sectionCard(this, "#$label", ShiftInViewI18n.status(this, trend.status))
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "Last 7 days")}: ${trend.current7d} • ${ShiftInViewI18n.t(this, "Previous 7 days")}: ${trend.previous7d}"))
                card.addView(ShiftInViewUi.bodyText(this, trend.explanation, true))
                ShiftInViewUi.addCard(body, card, this)
            }
        }
        ShiftInViewContentRepository.loadTimeline(type, label) { events ->
            body.addView(ShiftInViewUi.section(this, "Development history"))
            if (events.isEmpty()) body.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No timeline events yet."), true))
            events.sortedByDescending { it.publishedAt?.seconds ?: 0L }.take(60).forEach { event ->
                val card = ShiftInViewUi.sectionCard(this, event.title, "${event.sourceName} • ${ShiftInViewI18n.eventType(this, event.eventType)}")
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewArticleDetailActivity::class.java).putExtra("articleId", event.articleId)) }
                ShiftInViewUi.addCard(body, card, this)
            }
        }
    }
}
