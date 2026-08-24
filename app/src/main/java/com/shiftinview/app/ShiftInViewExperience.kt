package com.shiftinview.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch

/**
 * A user-selected complexity preference, never an age label.
 * Guided mode is designed for anyone who wants calmer navigation and plain-language explanations.
 */
object ShiftInViewExperience {
    enum class Mode { GUIDED, BALANCED, EXPERT }

    private const val PREFS = "shiftinview_experience"
    private const val KEY_MODE = "experience_mode"
    private const val KEY_CHOSEN = "experience_chosen"
    private const val KEY_REDUCE_MOTION = "reduce_motion"
    private const val KEY_COMFORTABLE_TEXT = "comfortable_text"
    private const val KEY_GUIDED_TIPS = "guided_tips"

    fun hasChoice(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_CHOSEN, false)

    fun mode(context: Context): Mode {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_MODE, Mode.BALANCED.name)
        return runCatching { Mode.valueOf(raw.orEmpty()) }.getOrDefault(Mode.BALANCED)
    }

    fun setMode(context: Context, mode: Mode, applySuggestedDefaults: Boolean = false) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_MODE, mode.name)
            .putBoolean(KEY_CHOSEN, true)
            .apply()
        if (applySuggestedDefaults) {
            when (mode) {
                Mode.GUIDED -> ShiftInViewAppearance.setFeedDetail(context, ShiftInViewAppearance.FeedDetail.MINIMAL)
                Mode.BALANCED -> ShiftInViewAppearance.setFeedDetail(context, ShiftInViewAppearance.FeedDetail.MINIMAL)
                Mode.EXPERT -> ShiftInViewAppearance.setFeedDetail(context, ShiftInViewAppearance.FeedDetail.BALANCED)
            }
        }
    }

    fun reduceMotion(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_REDUCE_MOTION, false)
    fun setReduceMotion(context: Context, enabled: Boolean) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
    fun comfortableText(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_COMFORTABLE_TEXT, false)
    fun setComfortableText(context: Context, enabled: Boolean) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_COMFORTABLE_TEXT, enabled).apply()
    fun textScale(context: Context): Float = if (comfortableText(context)) 1.12f else 1f
    fun guidedTips(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_GUIDED_TIPS, true)
    fun setGuidedTips(context: Context, enabled: Boolean) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_GUIDED_TIPS, enabled).apply()
    fun isGuided(context: Context): Boolean = mode(context) == Mode.GUIDED
    fun isExpert(context: Context): Boolean = mode(context) == Mode.EXPERT

    fun title(context: Context, mode: Mode): String = when (mode) {
        Mode.GUIDED -> ShiftInViewProductCopy.text(context, "Step by step", "Adım adım")
        Mode.BALANCED -> ShiftInViewProductCopy.text(context, "Balanced", "Dengeli")
        Mode.EXPERT -> ShiftInViewProductCopy.text(context, "All tools", "Tüm araçlar")
    }

    fun description(context: Context, mode: Mode): String = when (mode) {
        Mode.GUIDED -> ShiftInViewProductCopy.text(context,
            "A calmer, more guided version of ShiftInView for anyone who prefers apps to explain the next step. Nothing is removed; deeper tools stay one tap away.",
            "Uygulamaların bir sonraki adımı daha açık göstermesini tercih eden herkes için daha sakin ve yönlendirmeli ShiftInView. Hiçbir özellik silinmez; derin araçlar tek dokunuş uzakta kalır.")
        Mode.BALANCED -> ShiftInViewProductCopy.text(context,
            "A calm default with the main tools visible and advanced research kept in a second layer.",
            "Ana araçların görünür, gelişmiş araştırmanın ikinci katmanda kaldığı sakin varsayılan deneyim.")
        Mode.EXPERT -> ShiftInViewProductCopy.text(context,
            "Keep research, forecasting and advanced controls close at hand.",
            "Araştırma, tahmin ve gelişmiş kontrolleri daha görünür ve yakın tutar.")
    }
}

/** Guest sessions use Firebase anonymous auth so private reading state can survive an account upgrade. */
object ShiftInViewAccountAccess {
    fun isGuest(): Boolean = !ShiftInViewSession.isPreview() && ShiftInViewFirebase.auth.currentUser?.isAnonymous == true
    fun hasMemberIdentity(): Boolean = ShiftInViewSession.isPreview() || (ShiftInViewFirebase.auth.currentUser != null && ShiftInViewFirebase.auth.currentUser?.isAnonymous != true)

    fun requireMember(activity: Activity, reason: String, action: () -> Unit) {
        if (hasMemberIdentity()) { action(); return }
        val message = ShiftInViewProductCopy.text(activity,
            "$reason Create a free account to use public identity features. Your guest saves can stay with you.",
            "$reason Herkese açık kimlik özelliklerini kullanmak için ücretsiz hesap oluştur. Misafir olarak kaydettiklerin hesabına taşınabilir.")
        android.app.AlertDialog.Builder(activity)
            .setTitle(ShiftInViewProductCopy.text(activity, "Account needed", "Hesap gerekiyor"))
            .setMessage(message)
            .setPositiveButton(ShiftInViewProductCopy.text(activity, "Create / sign in", "Hesap oluştur / giriş yap")) { _, _ ->
                activity.startActivity(Intent(activity, ShiftInViewAuthActivity::class.java).putExtra("upgradeGuest", true))
            }
            .setNegativeButton(ShiftInViewProductCopy.text(activity, "Not now", "Şimdi değil"), null)
            .show()
    }
}

class ShiftInViewReadingExperienceActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Reading experience", "Okuma deneyimi"),
            ShiftInViewProductCopy.text(this,
                "Choose how much guidance and detail you want. This is about preference, not age or technical ability.",
                "Ne kadar yönlendirme ve ayrıntı istediğini seç. Bu bir yaş ya da teknoloji bilgisi etiketi değil, kullanım tercihidir.")
        )
        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "How should ShiftInView guide you?", "ShiftInView seni nasıl yönlendirsin?")))
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        ShiftInViewExperience.Mode.values().forEachIndexed { index, mode ->
            group.addView(RadioButton(this).apply {
                id = 91_100 + index
                text = "${ShiftInViewExperience.title(this@ShiftInViewReadingExperienceActivity, mode)}\n${ShiftInViewExperience.description(this@ShiftInViewReadingExperienceActivity, mode)}"
                minHeight = ShiftInViewUi.dp(this@ShiftInViewReadingExperienceActivity, 56)
                isChecked = ShiftInViewExperience.mode(this@ShiftInViewReadingExperienceActivity) == mode
                setOnClickListener { ShiftInViewExperience.setMode(this@ShiftInViewReadingExperienceActivity, mode, applySuggestedDefaults = true) }
            })
        }
        body.addView(group)

        val appearance = ShiftInViewUi.sectionCard(
            this,
            ShiftInViewProductCopy.text(this, "Feed & appearance", "Akış ve görünüm"),
            ShiftInViewProductCopy.text(this, "Fine-tune detail, visuals and light/dark mode.", "Detay, görsel yoğunluk ve açık/koyu modu ayrıca ayarla.")
        )
        appearance.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Open appearance settings", "Görünüm ayarlarını aç")) {
            startActivity(Intent(this, ShiftInViewAppearanceActivity::class.java))
        })
        appearance.addView(Switch(this).apply {
            text = ShiftInViewProductCopy.text(this@ShiftInViewReadingExperienceActivity, "Comfortable text", "Rahat yazı boyutu")
            isChecked = ShiftInViewExperience.comfortableText(this@ShiftInViewReadingExperienceActivity)
            minHeight = ShiftInViewUi.dp(this@ShiftInViewReadingExperienceActivity, 48)
            setOnCheckedChangeListener { _, checked ->
                ShiftInViewExperience.setComfortableText(this@ShiftInViewReadingExperienceActivity, checked)
                recreate()
            }
        })
        if (ShiftInViewExperience.isGuided(this)) {
            appearance.addView(Switch(this).apply {
                text = ShiftInViewProductCopy.text(this@ShiftInViewReadingExperienceActivity, "Show step-by-step tips", "Adım adım ipuçlarını göster")
                isChecked = ShiftInViewExperience.guidedTips(this@ShiftInViewReadingExperienceActivity)
                minHeight = ShiftInViewUi.dp(this@ShiftInViewReadingExperienceActivity, 48)
                setOnCheckedChangeListener { _, checked -> ShiftInViewExperience.setGuidedTips(this@ShiftInViewReadingExperienceActivity, checked) }
            })
        }
        appearance.addView(Switch(this).apply {
            text = ShiftInViewProductCopy.text(this@ShiftInViewReadingExperienceActivity, "Adapt home shortcuts to how I use ShiftInView", "Ana sayfa kısayollarını kullanımıma göre sırala")
            isChecked = ShiftInViewAdaptiveHome.enabled(this@ShiftInViewReadingExperienceActivity)
            minHeight = ShiftInViewUi.dp(this@ShiftInViewReadingExperienceActivity, 48)
            setOnCheckedChangeListener { _, checked -> ShiftInViewAdaptiveHome.setEnabled(this@ShiftInViewReadingExperienceActivity, checked) }
        })
        appearance.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "Only the small shortcut order adapts. Feed ranking and feature visibility never change silently.", "Yalnız küçük kısayolların sırası uyum sağlar. Akış sıralaması ve özellik görünürlüğü sessizce değişmez."), true))
        appearance.addView(Switch(this).apply {
            text = ShiftInViewProductCopy.text(this@ShiftInViewReadingExperienceActivity, "Reduce motion", "Hareketleri azalt")
            isChecked = ShiftInViewExperience.reduceMotion(this@ShiftInViewReadingExperienceActivity)
            minHeight = ShiftInViewUi.dp(this@ShiftInViewReadingExperienceActivity, 48)
            setOnCheckedChangeListener { _, checked -> ShiftInViewExperience.setReduceMotion(this@ShiftInViewReadingExperienceActivity, checked) }
        })
        ShiftInViewUi.addCard(body, appearance, this)

        val language = ShiftInViewUi.sectionCard(
            this,
            ShiftInViewProductCopy.text(this, "Language & translation", "Dil ve çeviri"),
            ShiftInViewProductCopy.text(this, "Change the interface language or review translation behavior.", "Arayüz dilini veya çeviri davranışını değiştir.")
        )
        language.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Language settings", "Dil ayarları")) {
            startActivity(Intent(this, ShiftInViewLanguageActivity::class.java))
        })
        ShiftInViewUi.addCard(body, language, this)
        finishShiftScreen(root)
    }
}

/** A single calmer entry point for advanced research tools. Guided mode links here instead of listing everything at once. */
class ShiftInViewResearchToolsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "More research tools", "Daha fazla araştırma aracı"),
            ShiftInViewProductCopy.text(this, "Use these when you want to go beyond everyday reading.", "Günlük okumanın ötesine geçmek istediğinde bu araçları kullan.")
        )
        data class Tool(val en: String, val tr: String, val enSubtitle: String, val trSubtitle: String, val cls: Class<out Activity>)
        val tools = listOf(
            Tool("Research Rooms", "Araştırma Odaları", "Work through a question with evidence and collaborators.", "Bir soruyu kanıtlar ve birlikte çalıştığın kişilerle adım adım incele.", ShiftInViewResearchRoomsActivity::class.java),
            Tool("Forecast Ledger", "Tahmin Defteri", "Write down a forecast and check it later.", "Bir tahmini kaydet, sonucu çıktığında ne kadar yaklaştığını gör.", ShiftInViewForecastLedgerActivity::class.java),
            Tool("Claim–Evidence Map", "İddia–Kanıt Haritası", "Compare what supports, challenges or contextualizes a claim.", "Bir iddiayı destekleyen, sorgulayan ve bağlam sağlayan kanıtları karşılaştır.", ShiftInViewClaimEvidenceMapsActivity::class.java),
            Tool("Advanced search", "Gelişmiş arama", "Use detailed source, date, topic and signal filters.", "Kaynak, tarih, konu ve sinyal filtrelerini ayrıntılı kullan.", ShiftInViewAdvancedSearchActivity::class.java),
            Tool("Watch questions", "Takip soruları", "Keep a question open as new evidence arrives.", "Yeni kanıt geldikçe bir soruyu açık tut ve gelişimini izle.", ShiftInViewWatchQuestionActivity::class.java),
            Tool("Transparency & methodology", "Şeffaflık ve yöntem", "See how ShiftInView produces its intelligence views.", "ShiftInView'in analizlerini nasıl oluşturduğunu gör.", ShiftInViewMethodologyActivity::class.java),
        )
        tools.forEach { tool ->
            val card = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, tool.en, tool.tr), ShiftInViewProductCopy.text(this, tool.enSubtitle, tool.trSubtitle))
            card.setOnClickListener { startActivity(Intent(this, tool.cls)) }
            ShiftInViewUi.addCard(body, card, this)
        }
        finishShiftScreen(root)
    }
}
