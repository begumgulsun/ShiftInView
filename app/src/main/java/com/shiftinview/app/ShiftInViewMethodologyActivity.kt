package com.shiftinview.app

import android.app.Activity
import android.os.Bundle

class ShiftInViewMethodologyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Transparency & methodology",
            "How ShiftInView separates observation from inference."
        )

        body.addView(ShiftInViewUi.section(this, "Pre-release validation status"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "ShiftInView has not been opened to real users yet. Current fixtures and regression results are synthetic and are used only to test product and data paths before external testing.",
                true,
            )
        )

        val sections = listOf(
            "Signal labels" to
                "High/Developing/Early Signal are user-facing bands. Raw scores and model versions remain available for evaluation, not as claims of scientific certainty.",
            "Source independence methodology" to
                "Estimated from explicit attribution, syndication and upstream-source metadata. It is not a prestige or trust score.",
            "Evidence gaps methodology" to
                "Missing evidence dimensions such as primary documentation, independent confirmation or technical validation. They are not political-bias labels.",
            "Alternative explanations methodology" to
                "Shown only when an explanation and linked supporting/challenging evidence are explicitly structured. ShiftInView does not invent causes.",
            "Historical views" to
                "As‑Of states are immutable snapshots. Later evidence is not leaked backward into past assessments.",
            "Longitudinal consistency" to
                "Compares related claims across earlier developments. A changed target, number or statement is not automatically an error or deception.",
            "Forecasts methodology" to
                "Probabilistic forecasts are evaluated after resolution with calibration metrics such as Brier score."
        )

        sections.forEach { (heading, detail) ->
            body.addView(ShiftInViewUi.section(this, heading))
            body.addView(ShiftInViewUi.bodyText(this, detail, true))
        }

        finishShiftScreen(root)
    }
}
