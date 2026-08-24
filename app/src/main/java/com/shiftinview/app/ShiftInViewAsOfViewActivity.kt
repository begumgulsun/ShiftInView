package com.shiftinview.app

import android.app.Activity
import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ShiftInViewAsOfViewActivity : Activity() {
    private lateinit var body: LinearLayout
    private val clusterId by lazy { intent.getStringExtra("clusterId").orEmpty() }
    private var snapshots: List<ShiftInViewAsOfSnapshot> = emptyList()

    private fun formatter() = SimpleDateFormat(
        if (ShiftInViewI18n.isTurkish(this)) "dd.MM.yyyy HH:mm" else "MMM d, yyyy HH:mm",
        if (ShiftInViewI18n.isTurkish(this)) Locale("tr", "TR") else Locale.US,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 40)
        }
        val scroll = ScrollView(this).apply { addView(body) }
        body.addView(ShiftInViewUi.quietButton(this, "‹ Back") { finish() })
        renderHeader()
        finishShiftScreen(scroll)
        load()
    }

    private fun renderHeader() {
        body.addView(ShiftInViewUi.section(this, "As‑Of View · Hindsight Guard"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                ShiftInViewI18n.t(
                    this,
                    "Reconstructs only the knowledge state ShiftInView had captured by a selected date. Later evidence is not backfilled into old snapshots. Historical coverage begins when snapshot capture is available.",
                ),
                true,
            )
        )
        body.addView(ShiftInViewUi.button(this, "Choose historical date") { pickDate() })
    }

    private fun load() {
        ShiftInViewOriginalityRepository.loadAsOfSnapshots(clusterId) { rows ->
            snapshots = rows
            if (rows.isEmpty()) {
                body.addView(
                    ShiftInViewUi.bodyText(
                        this,
                        ShiftInViewI18n.t(
                            this,
                            "No As‑Of snapshots yet. They accumulate as this development receives new evidence.",
                        ),
                        true,
                    )
                )
            } else {
                renderComparison(rows.last(), rows.first())
            }
        }
    }

    private fun pickDate() {
        val calendar = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                calendar.set(year, month, day, 23, 59, 59)
                val chosen = snapshots
                    .filter { (it.capturedAt?.toDate()?.time ?: Long.MAX_VALUE) <= calendar.timeInMillis }
                    .maxByOrNull { it.capturedAt?.toDate()?.time ?: 0L }
                if (chosen == null) {
                    val message = "${ShiftInViewI18n.t(this, "No captured knowledge state existed by this date.")} ${formatter().format(calendar.time)}"
                    body.addView(ShiftInViewUi.bodyText(this, message, true))
                } else {
                    renderComparison(chosen, snapshots.first())
                }
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private fun renderComparison(then: ShiftInViewAsOfSnapshot, now: ShiftInViewAsOfSnapshot) {
        val box = ShiftInViewUi.sectionCard(this, "As‑Of View")
        ShiftInViewUi.addCard(body, box, this)
        box.addView(
            ShiftInViewUi.metricCard(
                this,
                ShiftInViewI18n.t(this, "THEN"),
                then.capturedAt?.toDate()?.let { formatter().format(it) } ?: "—",
                summarize(then),
            )
        )
        box.addView(
            ShiftInViewUi.metricCard(
                this,
                ShiftInViewI18n.t(this, "NOW"),
                now.capturedAt?.toDate()?.let { formatter().format(it) } ?: "—",
                summarize(now),
            )
        )
        val delta = listOf(
            "${ShiftInViewI18n.t(this, "Signal")} ${signed(now.signalScore - then.signalScore)}",
            "${ShiftInViewI18n.t(this, "Sources")} ${signed((now.sourceCount - then.sourceCount).toDouble())}",
            "${ShiftInViewI18n.t(this, "Independent chains")} ${signed((now.independentChains - then.independentChains).toDouble())}",
            "${ShiftInViewI18n.t(this, "Open questions")} ${signed((now.openQuestions - then.openQuestions).toDouble())}",
        ).joinToString(" · ")
        val detail = listOf(
            "${ShiftInViewI18n.t(this, "Consensus")}: ${ShiftInViewI18n.status(this, then.agreementStatus)} → ${ShiftInViewI18n.status(this, now.agreementStatus)}",
            "${ShiftInViewI18n.t(this, "Persistence")}: ${ShiftInViewI18n.status(this, then.persistenceStatus)} → ${ShiftInViewI18n.status(this, now.persistenceStatus)}",
            "${ShiftInViewI18n.t(this, "Information yield")}: ${ShiftInViewI18n.status(this, then.informationYieldLabel)} → ${ShiftInViewI18n.status(this, now.informationYieldLabel)}",
        ).joinToString("\n")
        box.addView(
            ShiftInViewUi.metricCard(
                this,
                ShiftInViewI18n.t(this, "WHAT CHANGED SINCE THEN"),
                delta,
                detail,
            )
        )
    }

    private fun summarize(snapshot: ShiftInViewAsOfSnapshot): String {
        val sourceLabel = ShiftInViewI18n.t(this, if (snapshot.sourceCount == 1L) "source" else "sources")
        val independentLabel = ShiftInViewI18n.t(this, "Independent chains").lowercase()
        val eventAndSignal = buildString {
            append(ShiftInViewI18n.eventType(this@ShiftInViewAsOfViewActivity, snapshot.eventType))
            append(" • ")
            append(ShiftInViewUi.signalBand(this@ShiftInViewAsOfViewActivity, snapshot.signalScore))
            append(" • ${snapshot.sourceCount} $sourceLabel")
            append(" / ${snapshot.independentChains} $independentLabel")
        }
        return listOf(
            snapshot.title,
            eventAndSignal,
            "${ShiftInViewI18n.t(this, "Consensus")}: ${ShiftInViewI18n.status(this, snapshot.agreementStatus)} • ${ShiftInViewI18n.t(this, "Persistence")}: ${ShiftInViewI18n.status(this, snapshot.persistenceStatus)}",
            "${ShiftInViewI18n.t(this, "Information yield")}: ${ShiftInViewI18n.status(this, snapshot.informationYieldLabel)} • ${ShiftInViewI18n.t(this, "Noise")} ${(snapshot.estimatedNoiseRatio * 100).toInt()}%",
            "${ShiftInViewI18n.t(this, "Attention vs information")}: ${ShiftInViewI18n.status(this, snapshot.attentionLabel)} • ${snapshot.openQuestions} ${ShiftInViewI18n.t(this, "Unresolved questions").lowercase()}",
        ).joinToString("\n")
    }

    private fun signed(value: Double): String = if (value > 0) {
        "+${"%.1f".format(value)}"
    } else {
        "%.1f".format(value)
    }
}
