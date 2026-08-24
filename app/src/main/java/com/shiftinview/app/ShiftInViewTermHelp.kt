package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog

object ShiftInViewTermHelp {
    private val descriptions = mapOf(
        "Source independence" to "Estimates how many genuinely distinct reporting chains sit behind published coverage.",
        "Evidence gaps" to "Shows evidence dimensions that are still missing, not which viewpoint is politically correct.",
        "Information yield" to "Compares materially new structured information with the amount of coverage.",
        "Attention vs information" to "Separates high coverage volume from actual information density.",
        "Persistence" to "Distinguishes a short attention spike from a signal that persists across time.",
        "Expected vs observed" to "Compares what was reasonably expected from earlier evidence with what later happened.",
        "Narrative evolution" to "Tracks which aspect of the same development is being emphasized over time.",
        "Knowledge that needs attention" to "Highlights claims that may now be stale, disputed or superseded.",
    )
    fun has(term: String): Boolean = descriptions.containsKey(term)

    fun show(activity: Activity, term: String) {
        val text = descriptions[term] ?: return
        AlertDialog.Builder(activity)
            .setTitle(ShiftInViewI18n.t(activity, term))
            .setMessage(ShiftInViewI18n.t(activity, text))
            .setPositiveButton(ShiftInViewI18n.t(activity, "Got it"), null)
            .show()
    }
}
