package com.shiftinview.app

import android.app.Activity
import android.os.Bundle

class ShiftInViewPrivacyDataUseActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Privacy & data use",
            "A plain-language view of what personalization uses and why."
        )
        val sections = listOf(
            "Reading & interaction" to
                "Opened developments, follows, more/less feedback and hidden sources may be used to improve personal ranking.",
            "Private controls" to
                "Blocks, export requests and account preferences stay in user-private paths and are not inputs to global intelligence scores.",
            "Private library" to
                "Saved developments, collections and recently viewed history are private to your account and do not change global intelligence scores.",
            "Aggregate recommendations" to
                "Co-reading relations do not expose individual reader identities and stay hidden below the configured cohort threshold.",
            "Source content" to
                "Article text belongs to the source publisher. Changing the ShiftInView interface language does not silently rewrite source content.",
            "Your control" to
                "You can manage personalization, request an export and request account deletion."
        )

        sections.forEach { (title, detail) ->
            ShiftInViewUi.addCard(
                body,
                ShiftInViewUi.sectionCard(this, title, detail),
                this
            )
        }
        finishShiftScreen(root)
    }
}
