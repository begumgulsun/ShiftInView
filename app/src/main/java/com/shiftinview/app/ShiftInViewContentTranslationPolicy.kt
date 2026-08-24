package com.shiftinview.app

import android.content.Context

object ShiftInViewContentTranslationPolicy {
    private const val PREF = "shiftinview_language"
    private const val KEY = "content_translation"
    const val ORIGINAL = "original"
    const val ON_REQUEST = "on_request"

    fun mode(context: Context): String = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY, ORIGINAL) ?: ORIGINAL
    fun setMode(context: Context, mode: String) = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY, mode).apply()
    }
