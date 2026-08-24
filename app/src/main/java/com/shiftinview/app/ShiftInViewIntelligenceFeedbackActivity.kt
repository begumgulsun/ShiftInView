package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner

class ShiftInViewIntelligenceFeedbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clusterId = intent.getStringExtra("clusterId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, "Something looks wrong", ShiftInViewI18n.t(this, "Help improve the analysis without voting on which viewpoint you prefer."))
        finishShiftScreen(root)
        val codes = listOf("wrong_grouping", "not_materially_new", "source_relationship", "translation_meaning", "outdated", "unsupported_assessment", "other")
        val labels = listOf("Wrongly grouped stories", "This is not actually new", "Source relationship looks wrong", "Translation changed the meaning", "Outdated or superseded information", "Evidence does not support this assessment", "Other").map { ShiftInViewI18n.t(this, it) }
        val spinner = Spinner(this).apply { adapter = ArrayAdapter(this@ShiftInViewIntelligenceFeedbackActivity, android.R.layout.simple_spinner_dropdown_item, labels) }
        val details = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewIntelligenceFeedbackActivity, "Optional details"); minLines = 3; maxLines = 8 }
        body.addView(spinner); body.addView(details)
        body.addView(ShiftInViewUi.button(this, "Send analysis feedback") {
            ShiftInViewUserRepository.submitIntelligenceFeedback(clusterId, codes[spinner.selectedItemPosition], details.text.toString()) { ok ->
                if (ok) { shiftToast(ShiftInViewI18n.t(this, "Feedback sent")); finish() } else shiftToast(ShiftInViewI18n.t(this, "Could not send feedback"))
            }
        })
    }
}
