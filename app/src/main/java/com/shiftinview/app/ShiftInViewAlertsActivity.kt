package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner

class ShiftInViewAlertsActivity : Activity() {
    private lateinit var alertsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Custom alerts",
            "Get notified only when a watched signal matches your rule."
        )

        val typeCodes = listOf("topic", "entity")
        val typeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@ShiftInViewAlertsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                listOf("Topic", "Entity").map { ShiftInViewI18n.t(this@ShiftInViewAlertsActivity, it) }
            )
            minimumHeight = ShiftInViewUi.dp(this@ShiftInViewAlertsActivity, 48)
        }
        val labelInput = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewAlertsActivity, "OpenAI, Robotics, Quantum Computing…")
            setText(intent.getStringExtra("label").orEmpty())
            minHeight = ShiftInViewUi.dp(this@ShiftInViewAlertsActivity, 48)
            maxLines = 2
        }
        val eventOptions = listOf(
            "" to "Any event",
            "Product Launch" to "Product Launch",
            "Research" to "Research",
            "Funding" to "Funding",
            "Acquisition" to "Acquisition",
            "Regulation" to "Regulation",
            "Security Incident" to "Security Incident",
            "Partnership" to "Partnership",
            "Benchmark" to "Benchmark",
            "Leadership Change" to "Leadership Change"
        )
        val eventSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@ShiftInViewAlertsActivity,
                android.R.layout.simple_spinner_dropdown_item,
                eventOptions.map { (_, label) -> ShiftInViewI18n.t(this@ShiftInViewAlertsActivity, label) }
            )
            minimumHeight = ShiftInViewUi.dp(this@ShiftInViewAlertsActivity, 48)
        }
        val highSignalOnly = CheckBox(this).apply {
            text = ShiftInViewI18n.t(this@ShiftInViewAlertsActivity, "High-signal only")
            minHeight = ShiftInViewUi.dp(this@ShiftInViewAlertsActivity, 48)
        }

        listOf(typeSpinner, labelInput, eventSpinner, highSignalOnly).forEach(body::addView)
        if (intent.getStringExtra("type") == "entity") typeSpinner.setSelection(1)

        body.addView(
            ShiftInViewUi.button(this, "Create alert") {
                ShiftInViewWatchRepository.createAlert(
                    type = typeCodes[typeSpinner.selectedItemPosition],
                    label = labelInput.text.toString(),
                    eventType = eventOptions[eventSpinner.selectedItemPosition].first,
                    highSignalOnly = highSignalOnly.isChecked
                ) { created ->
                    if (created) {
                        shiftToast(ShiftInViewI18n.t(this, "Alert created."))
                        labelInput.text?.clear()
                        refresh()
                    }
                }
            }
        )

        body.addView(ShiftInViewUi.section(this, "Active alerts"))
        alertsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(alertsContainer)
        finishShiftScreen(root)
        refresh()
    }

    private fun refresh() {
        alertsContainer.removeAllViews()
        ShiftInViewWatchRepository.loadAlerts { alerts ->
            alerts.forEach { alert ->
                val event = if (alert.eventType.isBlank()) {
                    ""
                } else {
                    " • ${ShiftInViewI18n.eventType(this, alert.eventType)}"
                }
                val signal = if (alert.highSignalOnly) {
                    " • ${ShiftInViewI18n.t(this, "high signal")}"
                } else {
                    ""
                }
                alertsContainer.addView(
                    ShiftInViewUi.button(
                        this,
                        "${alert.label}$event$signal\n${ShiftInViewI18n.t(this, "Tap to delete")}"
                    ) {
                        ShiftInViewWatchRepository.deleteAlert(alert.id) { refresh() }
                    }
                )
            }
        }
    }
}
