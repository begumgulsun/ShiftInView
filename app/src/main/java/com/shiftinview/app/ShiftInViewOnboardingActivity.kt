package com.shiftinview.app

import android.os.Bundle
import android.widget.CheckBox
import android.widget.GridLayout
import android.widget.LinearLayout
import android.view.Gravity
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/** First run is intentionally two-step so language choice cannot disappear inside onboarding. */
class ShiftInViewOnboardingActivity : AppCompatActivity() {
    private val choices = listOf(
        "Artificial Intelligence", "Cybersecurity", "Robotics", "Semiconductors", "Quantum Computing",
        "Space Technology", "Biotechnology", "Climate Tech", "Developer Tools", "Startups",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val firstSetup = !ShiftInViewFirstRun.isComplete(this)
        if (firstSetup) {
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = shiftToast(ShiftInViewI18n.t(this@ShiftInViewOnboardingActivity, "Complete setup to open your feed."))
            })
        }
        if (firstSetup && !ShiftInViewFirstRun.hasLanguageChoice(this)) renderLanguageStep()
        else if (firstSetup && !ShiftInViewExperience.hasChoice(this)) renderExperienceStep()
        else renderInterestsStep(firstSetup)
    }

    private fun renderLanguageStep() {
        val (root, body) = ShiftInViewUi.screen(
            this,
            "Choose your language",
            "Choose English or Turkish for the ShiftInView interface. Source-language articles stay separate from the interface language.",
        )
        body.addView(ShiftInViewUi.section(this, "App language"))
        body.addView(ShiftInViewUi.bodyText(this, "Choose the language you want to use in menus, labels, buttons and explanations. You can change it later from Profile.", true))
        body.addView(ShiftInViewUi.button(this, "English") { chooseLanguage("en") })
        body.addView(ShiftInViewUi.button(this, "Türkçe") { chooseLanguage("tr") })
        body.addView(ShiftInViewUi.bodyText(this, "Source articles are not silently rewritten. Translation remains an explicit reading action.", true))
        finishShiftScreen(root)
    }

    private fun chooseLanguage(tag: String) {
        val before = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        ShiftInViewFirstRun.saveLanguageChoice(this, tag)
        ShiftInViewUserRepository.saveAppLocale(tag)
        if (before.startsWith(tag, true)) recreate()
        else AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    private fun renderExperienceStep() {
        val (root, body) = ShiftInViewUi.screen(
            this,
            ShiftInViewProductCopy.text(this, "How would you like to use ShiftInView?", "ShiftInView'i nasıl kullanmak istersin?"),
            ShiftInViewProductCopy.text(this,
                "Choose the version that feels easiest to use. This is not an age or ability label, and you can change it any time.",
                "Sana en rahat gelen kullanım biçimini seç. Bu bir yaş ya da teknoloji bilgisi etiketi değildir; istediğin zaman değiştirebilirsin."),
        )
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "New to apps like this? Start with Step by step. You will still have access to every feature.",
            "Bu tür uygulamalara alışık değilsen Adım adım ile başlayabilirsin. Yine de bütün özelliklere erişebilirsin."), true))
        listOf(
            ShiftInViewExperience.Mode.GUIDED,
            ShiftInViewExperience.Mode.BALANCED,
            ShiftInViewExperience.Mode.EXPERT,
        ).forEach { mode ->
            val card = ShiftInViewUi.sectionCard(this, ShiftInViewExperience.title(this, mode), ShiftInViewExperience.description(this, mode))
            card.setOnClickListener {
                ShiftInViewExperience.setMode(this, mode, applySuggestedDefaults = true)
                renderInterestsStep(true)
            }
            ShiftInViewUi.addCard(body, card, this)
        }
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Step by step keeps everyday reading simple while leaving deeper tools available under More research tools.",
            "Adım adım kullanım günlük okumayı sade tutar; daha derin araçlar 'Daha fazla araştırma aracı' altında yine erişilebilir kalır."), true))
        finishShiftScreen(root)
    }

    private fun renderInterestsStep(firstSetup: Boolean) {
        val (root, body) = if (firstSetup) {
            ShiftInViewUi.screen(this, "What should ShiftInView watch?", "Choose 3–5 areas for your starting intelligence feed. You can refine them later.")
        } else {
            ShiftInViewUi.detailScreen(this, "Interests", "Update the areas ShiftInView watches for you.")
        }
        val language = ShiftInViewFirstRun.languageChoice(this).ifBlank {
            if (AppCompatDelegate.getApplicationLocales().toLanguageTags().startsWith("tr", true)) "tr" else "en"
        }
        val languageName = if (language == "tr") "Türkçe" else "English"
        val langCard = ShiftInViewUi.sectionCard(this, "App language", languageName)
        langCard.addView(ShiftInViewUi.quietButton(this, "Change language") {
            if (firstSetup) {
                ShiftInViewFirstRun.reset(this)
                recreate()
            } else startActivity(android.content.Intent(this, ShiftInViewLanguageActivity::class.java))
        })
        ShiftInViewUi.addCard(body, langCard, this)

        body.addView(ShiftInViewUi.section(this, "Choose 3–5 interests"))
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Pick what you genuinely want to keep up with. Not sure yet? Start with the recommended mix and refine it after using the feed.",
            "Gerçekten takip etmek istediğin alanları seç. Henüz emin değilsen önerilen dengeli karışımla başlayıp akışı kullandıktan sonra değiştirebilirsin."), true))
        val boxes = choices.map { canonical ->
            CheckBox(this).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewOnboardingActivity, canonical)
                tag = canonical
                minHeight = ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 48)
                isChecked = canonical in ShiftInViewPreviewPreferences.interests(this@ShiftInViewOnboardingActivity)
            }
        }
        val columns = ShiftInViewDeviceQa.onboardingColumns(this)
        val grid = GridLayout(this).apply { columnCount = columns; alignmentMode = GridLayout.ALIGN_BOUNDS }
        boxes.forEachIndexed { index, box ->
            val canonical = box.tag.toString()
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 10), ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 10), ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 10), ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 8))
                background = ShiftInViewUi.roundedBackground(this@ShiftInViewOnboardingActivity, ShiftInViewUi.softSurfaceColor(this@ShiftInViewOnboardingActivity), 16)
                addView(ShiftInViewArtworkView(this@ShiftInViewOnboardingActivity).apply { bind(canonical, "Technology topic", canonical) }, LinearLayout.LayoutParams(-1, ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 74)))
                addView(box)
                setOnClickListener { box.isChecked = !box.isChecked }
            }
            val params = GridLayout.LayoutParams(GridLayout.spec(index / columns), GridLayout.spec(index % columns, 1f)).apply {
                width = 0; height = GridLayout.LayoutParams.WRAP_CONTENT
                setMargins(ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 4), ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 4), ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 4), ShiftInViewUi.dp(this@ShiftInViewOnboardingActivity, 4))
            }
            grid.addView(card, params)
        }
        body.addView(grid)
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Use recommended mix", "Önerilen karışımı kullan")) {
            val recommended = setOf("Artificial Intelligence", "Cybersecurity", "Robotics", "Semiconductors")
            boxes.forEach { it.isChecked = it.tag.toString() in recommended }
        })
        body.addView(ShiftInViewUi.button(this, if (firstSetup) "Start ShiftInView" else "Save interests") {
            val selected = boxes.filter { it.isChecked }.map { it.tag.toString() }
            if (selected.size !in 3..5) {
                shiftToast(ShiftInViewI18n.t(this, "Choose 3 to 5 topics.")); return@button
            }
            if (ShiftInViewSession.isPreview()) ShiftInViewPreviewPreferences.setInterests(this, selected)
            ShiftInViewPersonalizationActionRepository.saveInterests(selected, onboardingComplete = true) { ok ->
                if (ok) {
                    if (firstSetup) {
                        ShiftInViewFirstRun.markComplete(this)
                        startActivity(android.content.Intent(this, ShiftInViewMainActivity::class.java).putExtra("tab", "today"))
                    }
                    finish()
                } else shiftToast(ShiftInViewI18n.t(this, "Could not save"))
            }
        })
        finishShiftScreen(root)
    }
}
