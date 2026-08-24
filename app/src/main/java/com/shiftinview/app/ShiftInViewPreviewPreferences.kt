package com.shiftinview.app

import android.content.Context

object ShiftInViewPreviewPreferences {
    private const val PREFS = "shiftinview_preview_preferences"
    private const val KEY_INTERESTS = "interests"

    fun setInterests(context: Context, interests: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_INTERESTS, interests.toSet())
            .apply()
    }

    fun interests(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_INTERESTS, emptySet())
            .orEmpty().sorted()
}
