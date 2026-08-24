package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewMarketContextActivity : Activity() {
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val label = intent.getStringExtra("label").orEmpty()
        val clusterId = intent.getStringExtra("clusterId").orEmpty()
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            "Market context",
            "Observed market movement around a development. This is temporal context, not a causal claim or investment advice."
        )
        body = content
        finishShiftScreen(root)

        if (clusterId.isNotBlank()) {
            ShiftInViewFinalQualityRepository.loadClusterMarketContext(clusterId, ::render)
        } else {
            ShiftInViewFinalQualityRepository.loadEntityMarketContext(label, ::render)
        }
    }

    private fun render(rows: List<ShiftInViewMarketObservation>) {
        if (rows.isEmpty()) {
            body.addView(
                ShiftInViewUi.emptyState(
                    this,
                    "No market context attached",
                    "ShiftInView only shows market observations supplied by an approved data source. It will not infer a price reaction from a headline."
                )
            )
            return
        }

        rows.forEach { observation ->
            val movement = observation.changePct?.let { change ->
                val prefix = if (change >= 0) "+" else ""
                "$prefix${"%.2f".format(change)}%"
            } ?: ShiftInViewI18n.t(this, "Movement unavailable")

            val title = observation.assetSymbol.ifBlank {
                observation.assetName.ifBlank {
                    ShiftInViewI18n.t(this, "Market observation")
                }
            }
            val provider = observation.provider
                .takeIf(String::isNotBlank)
                ?.let { " • $it" }
                .orEmpty()
            val caveat = observation.caveat.ifBlank {
                ShiftInViewI18n.t(this, "Temporal association; no causal claim")
            }
            val detail = "${observation.windowLabel}$provider\n$caveat"

            ShiftInViewUi.addCard(
                body,
                ShiftInViewUi.metricCard(this, title, movement, detail),
                this
            )
        }
    }
}
