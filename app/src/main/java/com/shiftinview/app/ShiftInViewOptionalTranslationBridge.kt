package com.shiftinview.app

import android.app.Activity
import android.content.Intent

/**
 * Optional compatibility bridge for a translation module that may exist in the host app.
 * Source content remains in its original language unless the user explicitly requests translation.
 */
object ShiftInViewOptionalTranslationBridge {
    private val candidateClasses = listOf(
        "TranslationActivity",
        "TranslateActivity",
        "ShiftInViewTranslationActivity"
    )

    fun resolve(activity: Activity): Intent? {
        candidateClasses.forEach { simpleName ->
            try {
                return Intent(activity, Class.forName("${activity.packageName}.$simpleName"))
            } catch (_: ClassNotFoundException) {
                // Optional module is not installed in this host app.
            }
        }
        return null
    }
}
