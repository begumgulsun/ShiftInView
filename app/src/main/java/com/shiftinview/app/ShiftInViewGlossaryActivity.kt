package com.shiftinview.app

import android.app.Activity
import android.os.Bundle

class ShiftInViewGlossaryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Glossary",
            "Short explanations of ShiftInView intelligence terms."
        )
        val terms = listOf(
            "Signal" to
                "A combination of material novelty, independent evidence and importance rather than raw article volume.",
            "Evidence gap" to
                "A missing evidence dimension, such as a primary source or independent confirmation.",
            "Source independence" to
                "An estimate of how many genuinely distinct reporting chains sit behind many published articles.",
            "Information yield" to
                "How much materially new structured information appeared relative to total coverage.",
            "As‑Of View" to
                "Reconstructs what was known at a past date without leaking later information backward.",
            "Persistence" to
                "Distinguishes a short attention spike from repeated evidence of a more structural change.",
            "Save" to
                "Keep a development so you can find it again later. Saving does not subscribe you to future updates.",
            "Follow" to
                "Subscribe to future developments about a topic or entity.",
            "Watch Question" to
                "Collect supporting, challenging and contextual evidence around a research question."
        )

        terms.forEach { (term, description) ->
            ShiftInViewUi.addCard(
                body,
                ShiftInViewUi.sectionCard(this, term, description),
                this
            )
        }
        finishShiftScreen(root)
    }
}
