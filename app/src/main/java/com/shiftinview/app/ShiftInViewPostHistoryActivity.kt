package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewPostHistoryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shareId = intent.getStringExtra("shareId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, "Edit history", ShiftInViewI18n.t(this, "Previous public versions are preserved for transparency."))
        finishShiftScreen(root)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        ShiftInViewSocialRepository.loadPostRevisions(shareId) { rows ->
            if (rows.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No earlier versions recorded."), true))
            rows.forEach { revision ->
                val card = ShiftInViewUi.sectionCard(this, revision.updateNote.ifBlank { ShiftInViewI18n.t(this, "Previous version") }, revision.format)
                if (revision.aiAssisted) card.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "AI-assisted"), "neutral"))
                card.addView(ShiftInViewRichText.view(this, revision.note))
                if (revision.coAuthorHandles.isNotEmpty()) card.addView(ShiftInViewUi.bodyText(this, revision.coAuthorHandles.joinToString(", ") { "@$it" }, true))
                ShiftInViewUi.addCard(host, card, this)
            }
        }
    }
}
