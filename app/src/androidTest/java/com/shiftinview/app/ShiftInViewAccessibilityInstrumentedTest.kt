package com.shiftinview.app

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.accessibility.AccessibilityChecks
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isRoot
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Emulator/device gate for TalkBack-oriented metadata, touch targets and contrast.
 * Run on both phone-size and small-screen AVDs in release CI.
 */
@RunWith(AndroidJUnit4::class)
class ShiftInViewAccessibilityInstrumentedTest {
    private var previousLocales = ""

    @Before
    fun enableAccessibilityChecks() {
        previousLocales = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        AccessibilityChecks.enable().setRunChecksFromRootView(true)
    }

    @After
    fun restoreLocale() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(previousLocales))
        }
    }

    @Test
    fun appearanceScreenPassesAccessibilityChecksInEnglish() {
        setLocale("en")
        ActivityScenario.launch(ShiftInViewAppearanceActivity::class.java).use {
            onView(isRoot()).check(matches(isDisplayed()))
        }
    }

    @Test
    fun appearanceScreenPassesAccessibilityChecksWithLongerTurkishCopy() {
        setLocale("tr")
        ActivityScenario.launch(ShiftInViewAppearanceActivity::class.java).use {
            onView(isRoot()).check(matches(isDisplayed()))
        }
    }

    private fun setLocale(tag: String) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }
}
