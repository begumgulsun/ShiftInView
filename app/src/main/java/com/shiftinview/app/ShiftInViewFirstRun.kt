package com.shiftinview.app

import android.content.Context

/** Local first-run state. Versioning forces materially richer onboarding to be shown once. */
object ShiftInViewFirstRun {
    private const val PREFS = "shiftinview_first_run"
    private const val KEY_COMPLETE = "onboarding_complete"
    private const val KEY_SETUP_VERSION = "setup_version"
    private const val KEY_LANGUAGE_CHOICE = "language_choice"
    private const val CURRENT_SETUP_VERSION = 3

    fun isComplete(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_COMPLETE, false) && prefs.getInt(KEY_SETUP_VERSION, 0) >= CURRENT_SETUP_VERSION
    }

    fun hasLanguageChoice(context: Context): Boolean = languageChoice(context).isNotBlank()

    fun languageChoice(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LANGUAGE_CHOICE, "").orEmpty()

    fun saveLanguageChoice(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_LANGUAGE_CHOICE, tag)
            .apply()
    }

    fun markComplete(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_COMPLETE, true)
            .putInt(KEY_SETUP_VERSION, CURRENT_SETUP_VERSION)
            .apply()
    }

    fun reset(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }
}
