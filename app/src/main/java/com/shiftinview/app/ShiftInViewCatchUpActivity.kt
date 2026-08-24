package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView

class ShiftInViewCatchUpActivity : Activity() {
    private lateinit var results: LinearLayout
    private lateinit var status: TextView
    private var window = ShiftInViewBriefingWindow.SINCE_LAST_VISIT
    private var density = ShiftInViewBriefingDensity.STANDARD
    private var type: String = ""
    private var label: String = ""
    private var currentRows: List<ShiftInViewRankedCluster> = emptyList()
    private lateinit var speech: ShiftInViewBriefingSpeech

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShiftInViewAdaptiveHome.record(this, "catchup")
        speech = ShiftInViewBriefingSpeech(this)
        type = intent.getStringExtra("type").orEmpty()
        label = intent.getStringExtra("label").orEmpty()

        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Catch me up",
            ShiftInViewI18n.t(this, "Choose how much context you want. Every mode covers the same period."),
        )
        finishShiftScreen(root)

        body.addView(ShiftInViewUi.section(this, "Time period"))
        body.addView(buildWindowGroup())
        body.addView(ShiftInViewUi.section(this, "Briefing depth"))
        body.addView(buildDensityGroup())
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                ShiftInViewI18n.t(this, "All modes cover the same period. Shorter modes show fewer, higher-priority developments."),
                true,
            )
        )
        status = ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Building your catch-up…"), true)
        body.addView(status)
        results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(results)
        body.addView(ShiftInViewUi.quietButton(this, "Listen to briefing") {
            speech.speak(ShiftInViewBriefingUi.speechText(this, currentRows, density))
        })
        body.addView(ShiftInViewUi.quietButton(this, "Save briefing offline") {
            val text = ShiftInViewBriefingUi.speechText(this, currentRows, density)
            val ok = text.isNotBlank() && ShiftInViewOfflineBriefRepository.save(this, ShiftInViewBriefingUi.densityTitle(this, density), text)
            shiftToast(ShiftInViewI18n.t(this, if (ok) "Briefing saved offline" else "Nothing to save yet"))
        })
        body.addView(ShiftInViewUi.button(this, "I'm caught up") {
            ShiftInViewBriefingRepository.markCaughtUp { ok -> if (ok) shiftToast(ShiftInViewI18n.t(this, "Catch-up baseline updated")) }
        })

        ShiftInViewBriefingRepository.beginSession { load() }
    }

    private fun buildWindowGroup(): RadioGroup = RadioGroup(this).apply {
        orientation = LinearLayout.HORIZONTAL
        listOf(
            ShiftInViewBriefingWindow.SINCE_LAST_VISIT to "Since last visit",
            ShiftInViewBriefingWindow.LAST_24_HOURS to "24h",
            ShiftInViewBriefingWindow.LAST_7_DAYS to "7d",
            ShiftInViewBriefingWindow.LAST_30_DAYS to "30d",
        ).forEach { (value, label) ->
            addView(RadioButton(this@ShiftInViewCatchUpActivity).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewCatchUpActivity, label)
                isChecked = value == window
                minHeight = ShiftInViewUi.dp(this@ShiftInViewCatchUpActivity, 48)
                setOnClickListener { window = value; load() }
            })
        }
    }

    private fun buildDensityGroup(): RadioGroup = RadioGroup(this).apply {
        orientation = RadioGroup.VERTICAL
        ShiftInViewBriefingDensity.values().forEach { value ->
            addView(RadioButton(this@ShiftInViewCatchUpActivity).apply {
                text = buildString {
                    append(ShiftInViewBriefingUi.densityTitle(this@ShiftInViewCatchUpActivity, value))
                    append("\n")
                    append(ShiftInViewBriefingUi.densityDescription(this@ShiftInViewCatchUpActivity, value))
                }
                isChecked = value == density
                minHeight = ShiftInViewUi.dp(this@ShiftInViewCatchUpActivity, 64)
                setOnClickListener { density = value; load() }
            })
        }
    }

    private fun load() {
        if (!::results.isInitialized) return
        status.text = ShiftInViewI18n.t(this, "Building your catch-up…")
        ShiftInViewBriefingRepository.loadCatchUp(window, density, type, label) { result ->
            currentRows = result.rows
            val shown = result.rows.size
            val eligible = result.totalEligible
            status.text = if (shown == 0) {
                ShiftInViewI18n.t(this, "No meaningful developments in this period.")
            } else {
                ShiftInViewI18n.t(this, "Showing {shown} of {total} meaningful developments.")
                    .replace("{shown}", shown.toString())
                    .replace("{total}", eligible.toString())
            }
            ShiftInViewBriefingUi.renderRows(this, results, result.rows, density)
        }
    }

    override fun onDestroy() {
        speech.shutdown()
        super.onDestroy()
    }
}
