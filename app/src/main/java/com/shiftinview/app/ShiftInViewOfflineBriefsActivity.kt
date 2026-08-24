package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewOfflineBriefsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(this, "Offline briefs", ShiftInViewI18n.t(this, "Only ShiftInView-generated briefing text is stored offline; publisher articles are not downloaded."))
        finishShiftScreen(root)
        val rows = ShiftInViewOfflineBriefRepository.load(this)
        if (rows.isEmpty()) body.addView(ShiftInViewUi.emptyState(this, "No offline briefs", "Save a Catch Me Up briefing before you lose connectivity."))
        rows.forEach { row ->
            val card = ShiftInViewUi.sectionCard(this, row.title, row.text.take(1200))
            card.addView(ShiftInViewUi.quietButton(this, "Delete") { ShiftInViewOfflineBriefRepository.delete(this, row.id); recreate() })
            ShiftInViewUi.addCard(body, card, this)
        }
    }
}
