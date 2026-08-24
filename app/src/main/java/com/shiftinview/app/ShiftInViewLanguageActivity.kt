package com.shiftinview.app

import android.os.Bundle
import android.widget.RadioButton
import android.widget.RadioGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class ShiftInViewLanguageActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (screen, body) = ShiftInViewUi.detailScreen(
            this,
            "Language",
            ShiftInViewI18n.t(this, "The app interface language is separate from source-content language."),
        )
        body.addView(ShiftInViewUi.section(this, "App language"))
        body.addView(buildAppLanguageGroup())
        body.addView(ShiftInViewUi.section(this, "Article language"))
        body.addView(buildContentLanguageGroup())
        finishShiftScreen(screen)
    }

    private fun buildAppLanguageGroup(): RadioGroup {
        val group = RadioGroup(this)
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        val options = listOf(
            "" to "System default",
            "en" to "English",
            "tr" to "Turkish",
        )
        options.forEach { (tag, label) ->
            group.addView(RadioButton(this).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewLanguageActivity, label)
                minHeight = ShiftInViewUi.dp(this@ShiftInViewLanguageActivity, 48)
                isChecked = if (tag.isBlank()) current.isBlank() else current.startsWith(tag, true)
                setOnClickListener {
                    val locales = if (tag.isBlank()) {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(tag)
                    }
                    AppCompatDelegate.setApplicationLocales(locales)
                    persistLocale(tag)
                }
            })
        }
        return group
    }

    private fun buildContentLanguageGroup(): RadioGroup {
        val group = RadioGroup(this)
        listOf(
            ShiftInViewContentTranslationPolicy.ORIGINAL to "Original source language",
            ShiftInViewContentTranslationPolicy.ON_REQUEST to "Translate on request when available",
        ).forEach { (mode, label) ->
            group.addView(RadioButton(this).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewLanguageActivity, label)
                minHeight = ShiftInViewUi.dp(this@ShiftInViewLanguageActivity, 48)
                isChecked = ShiftInViewContentTranslationPolicy.mode(this@ShiftInViewLanguageActivity) == mode
                setOnClickListener {
                    ShiftInViewContentTranslationPolicy.setMode(this@ShiftInViewLanguageActivity, mode)
                }
            })
        }
        return group
    }

    private fun persistLocale(tag: String) {
        ShiftInViewUserRepository.saveAppLocale(tag)
    }
}
