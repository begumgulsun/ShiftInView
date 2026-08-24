package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.widget.LinearLayout
import android.widget.RatingBar

object ShiftInViewCommunityUi {
    fun showAssessmentDialog(activity: Activity, clusterId: String, onSaved: (() -> Unit)? = null) {
        val wrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ShiftInViewUi.dp(activity, 24), 0, ShiftInViewUi.dp(activity, 24), 0)
        }
        wrap.addView(ShiftInViewUi.bodyText(activity, "Community assessment is a reader opinion layer. It does not affect Signal Score.", true))
        wrap.addView(ShiftInViewUi.bodyText(activity, "Importance"))
        val importance = RatingBar(activity, null, android.R.attr.ratingBarStyleSmall).apply { numStars = 5; stepSize = 1f; rating = 4f }
        wrap.addView(importance)
        wrap.addView(ShiftInViewUi.bodyText(activity, "Credibility"))
        val credibility = RatingBar(activity, null, android.R.attr.ratingBarStyleSmall).apply { numStars = 5; stepSize = 1f; rating = 4f }
        wrap.addView(credibility)
        ShiftInViewSocialRepository.loadMyCommunityAssessment(clusterId) { previous ->
            previous?.let { importance.rating = it.importance.toFloat(); credibility.rating = it.credibility.toFloat() }
        }
        AlertDialog.Builder(activity)
            .setTitle(ShiftInViewI18n.t(activity, "Community assessment"))
            .setView(wrap)
            .setNegativeButton(ShiftInViewI18n.t(activity, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(activity, "Save")) { _, _ ->
                ShiftInViewSocialRepository.submitCommunityAssessment(clusterId, importance.rating.toDouble(), credibility.rating.toDouble()) { ok ->
                    activity.shiftToast(ShiftInViewI18n.t(activity, if (ok) "Assessment saved" else "Could not save assessment"))
                    if (ok) onSaved?.invoke()
                }
            }.show()
    }
}
