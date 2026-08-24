package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout

class ShiftInViewForesightActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(this, "Foresight", "Signals that may matter next — grounded in observed development momentum, not predictions presented as facts.")
        val radar = ShiftInViewForesightRadarView(this).apply { minimumHeight = ShiftInViewUi.dp(this@ShiftInViewForesightActivity, 310) }
        body.addView(radar, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 330)))
        val cards=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        body.addView(ShiftInViewUi.section(this,"Signal spaces")); body.addView(cards)
        body.addView(ShiftInViewUi.quietButton(this,"Watchlists") { startActivity(android.content.Intent(this,ShiftInViewWatchlistsActivity::class.java)) })
        body.addView(ShiftInViewUi.quietButton(this,"Daily & weekly shifts") { startActivity(android.content.Intent(this,ShiftInViewShiftsActivity::class.java)) })
        finishShiftScreen(root)
        ShiftInViewContentRepository.loadTrends { rows ->
            radar.bind(rows)
            cards.removeAllViews()
            rows.take(6).forEach { trend ->
                val status = if (trend.momentum >= 1.2) "Rising" else if (trend.momentum >= 1.0) "Active" else "Cooling"
                val card=ShiftInViewUi.sectionCard(this,trend.displayName,"$status • ${trend.sourceDiversity} ${ShiftInViewI18n.t(this, "sources")}")
                card.addView(ShiftInViewArtworkView(this).apply { bind(trend.displayName, "Trend", trend.displayName) }, 0,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 112)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewForesightActivity, 8) })
                card.addView(ShiftInViewUi.pill(this, if (trend.momentum >= 1.2) "Momentum up" else "Ongoing", if (trend.momentum >= 1.2) "positive" else "neutral"))
                if(trend.explanation.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this,trend.explanation,true))
                card.setOnClickListener { ShiftInViewTags.open(this,"topic",trend.displayName) }
                ShiftInViewUi.addCard(cards,card,this)
            }
        }
    }
}
