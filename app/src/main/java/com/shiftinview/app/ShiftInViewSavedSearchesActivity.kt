package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewSavedSearchesActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(this, "Saved searches", ShiftInViewI18n.t(this, "Reusable discovery filters with optional new-match alerts."))
        finishShiftScreen(root)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(ShiftInViewUi.button(this, "New advanced search") { startActivity(Intent(this, ShiftInViewAdvancedSearchActivity::class.java)) })
        body.addView(host)
        load(host)
    }

    private fun load(host: LinearLayout) {
        host.removeAllViews()
        ShiftInViewSavedSearchRepository.load { rows ->
            if (rows.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No saved searches yet."), true))
            rows.forEach { saved ->
                val subtitle = buildString {
                    append(if (saved.alertEnabled) ShiftInViewI18n.t(this@ShiftInViewSavedSearchesActivity, "Alerts on") else ShiftInViewI18n.t(this@ShiftInViewSavedSearchesActivity, "Alerts off"))
                    if (saved.filters.topic.isNotBlank()) append(" • #${saved.filters.topic}")
                    if (saved.filters.entity.isNotBlank()) append(" • ${saved.filters.entity}")
                    if (saved.filters.source.isNotBlank()) append(" • ${saved.filters.source}")
                    if (saved.filters.hashtag.isNotBlank()) append(" • #${saved.filters.hashtag.removePrefix("#")}")
                    if (saved.filters.author.isNotBlank()) append(" • @${saved.filters.author.removePrefix("@")}")
                    if (saved.filters.country.isNotBlank()) append(" • ${saved.filters.country}")
                }
                val card = ShiftInViewUi.sectionCard(this, saved.query, subtitle)
                card.addView(ShiftInViewUi.quietButton(this, "Run / edit") { open(saved) })
                card.addView(ShiftInViewUi.quietButton(this, "Delete") { ShiftInViewSavedSearchRepository.delete(saved.id) { if (it) load(host) } })
                ShiftInViewUi.addCard(host, card, this)
            }
        }
    }

    private fun open(saved: ShiftInViewSavedSearch) {
        startActivity(Intent(this, ShiftInViewAdvancedSearchActivity::class.java)
            .putExtra("query", saved.query)
            .putExtra("eventType", saved.filters.eventType)
            .putExtra("topic", saved.filters.topic)
            .putExtra("entity", saved.filters.entity)
            .putExtra("source", saved.filters.source)
            .putExtra("highSignalOnly", saved.filters.highSignalOnly)
            .putExtra("primarySourceOnly", saved.filters.primarySourceOnly)
            .putExtra("sort", saved.filters.sort)
            .putExtra("hashtag", saved.filters.hashtag)
            .putExtra("dateFrom", saved.filters.dateFrom)
            .putExtra("dateTo", saved.filters.dateTo)
            .putExtra("country", saved.filters.country)
            .putExtra("sector", saved.filters.sector)
            .putExtra("postFormat", saved.filters.postFormat)
            .putExtra("author", saved.filters.author)
            .putExtra("sourceType", saved.filters.sourceType)
            .putExtra("signalMin", saved.filters.signalMin.toString())
            .putExtra("alertEnabled", saved.alertEnabled))
    }
}
