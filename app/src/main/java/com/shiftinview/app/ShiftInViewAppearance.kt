package com.shiftinview.app

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import androidx.appcompat.app.AppCompatDelegate

/** Persistent app appearance preference. System remains the default. */
object ShiftInViewAppearance {
    enum class Mode { SYSTEM, LIGHT, DARK }
    enum class FeedVisuals { BALANCED, RICH, MINIMAL }
    enum class FeedDetail { MINIMAL, BALANCED, RICH }

    private const val PREFS = "shiftinview_appearance"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_DYNAMIC = "dynamic_color"
    private const val KEY_FEED_VISUALS = "feed_visuals"
    private const val KEY_FEED_DETAIL = "feed_detail"

    fun current(context: Context): Mode {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MODE, Mode.SYSTEM.name)
        return runCatching { Mode.valueOf(raw.orEmpty()) }.getOrDefault(Mode.SYSTEM)
    }

    fun set(context: Context, mode: Mode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_MODE, mode.name).apply()
        apply(context, mode)
    }

    fun dynamicColorEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_DYNAMIC, false)

    fun feedVisuals(context: Context): FeedVisuals {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FEED_VISUALS, FeedVisuals.BALANCED.name)
        return runCatching { FeedVisuals.valueOf(raw.orEmpty()) }.getOrDefault(FeedVisuals.BALANCED)
    }

    fun setFeedVisuals(context: Context, value: FeedVisuals) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_FEED_VISUALS, value.name).apply()
    }

    fun feedDetail(context: Context): FeedDetail {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_FEED_DETAIL, FeedDetail.MINIMAL.name)
        return runCatching { FeedDetail.valueOf(raw.orEmpty()) }.getOrDefault(FeedDetail.MINIMAL)
    }

    fun setFeedDetail(context: Context, value: FeedDetail) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_FEED_DETAIL, value.name).apply()
        // Keep media density coherent with the overall card-detail choice.
        setFeedVisuals(context, when (value) {
            FeedDetail.MINIMAL -> FeedVisuals.MINIMAL
            FeedDetail.BALANCED -> FeedVisuals.BALANCED
            FeedDetail.RICH -> FeedVisuals.RICH
        })
    }

    fun setDynamicColor(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun apply(context: Context, mode: Mode = current(context)) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(UiModeManager::class.java)
            manager?.setApplicationNightMode(
                when (mode) {
                    Mode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                    Mode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    Mode.DARK -> UiModeManager.MODE_NIGHT_YES
                }
            )
        } else {
            AppCompatDelegate.setDefaultNightMode(
                when (mode) {
                    Mode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    Mode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    Mode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                }
            )
        }
    }
}

class ShiftInViewAppearanceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Appearance",
            "Choose how ShiftInView looks on this device."
        )
        val choices = RadioGroup(this).apply { orientation = if (ShiftInViewDeviceQa.isCompact(this@ShiftInViewAppearanceActivity)) RadioGroup.VERTICAL else RadioGroup.HORIZONTAL }
        val current = ShiftInViewAppearance.current(this)
        listOf(
            ShiftInViewAppearance.Mode.SYSTEM to "System",
            ShiftInViewAppearance.Mode.LIGHT to "Light",
            ShiftInViewAppearance.Mode.DARK to "Dark",
        ).forEachIndexed { index, (mode, label) ->
            choices.addView(RadioButton(this).apply {
                id = 8_200 + index
                text = ShiftInViewI18n.t(this@ShiftInViewAppearanceActivity, label)
                minHeight = ShiftInViewUi.dp(this@ShiftInViewAppearanceActivity, 48)
                isChecked = mode == current
                setOnClickListener {
                    ShiftInViewAppearance.set(this@ShiftInViewAppearanceActivity, mode)
                    recreate()
                }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        body.addView(ShiftInViewUi.section(this, "Theme"))
        body.addView(choices)
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "System follows your phone. Light and Dark stay fixed until you change them.",
                muted = true,
            )
        )
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "ShiftInView keeps backgrounds calm, then uses restrained editorial color accents to distinguish topics, people, research and risk without turning the feed into colored tiles.",
            "ShiftInView arka planları sakin tutar; konu, kişi, araştırma ve risk bağlamlarını renkli kutulara dönüştürmeden ayırmak için kontrollü editoryal renk vurguları kullanır."), true))
        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Feed detail", "Akış detay seviyesi")))
        val detailChoices = RadioGroup(this).apply { orientation = if (ShiftInViewDeviceQa.isCompact(this@ShiftInViewAppearanceActivity)) RadioGroup.VERTICAL else RadioGroup.HORIZONTAL }
        val detailCurrent = ShiftInViewAppearance.feedDetail(this)
        listOf(
            ShiftInViewAppearance.FeedDetail.MINIMAL to ShiftInViewProductCopy.text(this, "Minimal", "Minimal"),
            ShiftInViewAppearance.FeedDetail.BALANCED to ShiftInViewProductCopy.text(this, "Balanced", "Dengeli"),
            ShiftInViewAppearance.FeedDetail.RICH to ShiftInViewProductCopy.text(this, "Rich", "Zengin"),
        ).forEachIndexed { index, pair ->
            detailChoices.addView(RadioButton(this).apply {
                id = 8_260 + index; text = pair.second; minHeight = ShiftInViewUi.dp(this@ShiftInViewAppearanceActivity, 48); isChecked = pair.first == detailCurrent
                setOnClickListener { ShiftInViewAppearance.setFeedDetail(this@ShiftInViewAppearanceActivity, pair.first) }
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        body.addView(detailChoices)
        val detailPreviewHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun renderDetailPreview(mode: ShiftInViewAppearance.FeedDetail) {
            detailPreviewHost.removeAllViews()
            detailPreviewHost.addView(ShiftInViewFeedModePreview.build(this, mode))
        }
        renderDetailPreview(detailCurrent)
        for (i in 0 until detailChoices.childCount) {
            (detailChoices.getChildAt(i) as? RadioButton)?.setOnCheckedChangeListener { button, checked ->
                if (!checked) return@setOnCheckedChangeListener
                val selected = when (button.id) {
                    8_260 -> ShiftInViewAppearance.FeedDetail.MINIMAL
                    8_261 -> ShiftInViewAppearance.FeedDetail.BALANCED
                    else -> ShiftInViewAppearance.FeedDetail.RICH
                }
                ShiftInViewAppearance.setFeedDetail(this, selected)
                renderDetailPreview(selected)
            }
        }
        body.addView(detailPreviewHost)
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Minimal is the default: headline, essential context and core actions. Balanced adds a short summary and social context. Rich exposes the full card. You can expand any single card temporarily without changing this setting.",
            "Varsayılan Minimal: başlık, temel bağlam ve ana aksiyonlar. Dengeli kısa özet ve sosyal bağlam ekler. Zengin görünüm kartın tüm ayrıntılarını gösterir. Bu ayarı değiştirmeden tek bir kartı geçici olarak genişletebilirsin."), true))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            body.addView(ShiftInViewUi.section(this, "Dynamic color"))
            body.addView(Switch(this).apply {
                text = ShiftInViewI18n.t(this@ShiftInViewAppearanceActivity, "Use the Android system palette")
                isChecked = ShiftInViewAppearance.dynamicColorEnabled(this@ShiftInViewAppearanceActivity)
                minHeight = ShiftInViewUi.dp(this@ShiftInViewAppearanceActivity, 48)
                setOnCheckedChangeListener { _, checked ->
                    ShiftInViewAppearance.setDynamicColor(this@ShiftInViewAppearanceActivity, checked)
                    recreate()
                }
            })
            body.addView(ShiftInViewUi.bodyText(this, "On Android 12+, ShiftInView can use your device accent palette while keeping evidence labels semantically consistent.", true))
        }
        finishShiftScreen(root)
    }
}
