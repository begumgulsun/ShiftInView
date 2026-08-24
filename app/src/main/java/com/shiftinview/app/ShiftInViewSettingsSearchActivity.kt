package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout

class ShiftInViewSettingsSearchActivity : Activity() {
    private data class Entry(val en: String, val tr: String, val destination: Class<out Activity>, val keywords: List<String> = emptyList())
    private val entries = listOf(
        Entry("Reading experience", "Okuma deneyimi", ShiftInViewReadingExperienceActivity::class.java, listOf("easy", "simple", "help", "guided", "step by step", "too complicated", "hard to use", "less detail", "kolay", "sade", "yardım", "rehber", "adım adım", "teknoloji", "uygulama", "çok karışık", "anlamıyorum", "daha kolay", "az detay", "kullanmak zor")),
        Entry("Appearance", "Görünüm", ShiftInViewAppearanceActivity::class.java, listOf("text too small", "too much on screen", "dark", "light", "visuals", "yazılar küçük", "çok şey var", "karanlık", "aydınlık", "görseller", "daha büyük yazı")),
        Entry("Language & translation", "Dil ve çeviri", ShiftInViewLanguageActivity::class.java, listOf("I don't want English", "translate automatically", "Turkish", "English", "İngilizce istemiyorum", "Türkçe olsun", "otomatik çevir", "çeviri")),
        Entry("Notifications", "Bildirimler", ShiftInViewNotificationCenterActivity::class.java, listOf("too many notifications", "stop notifications", "çok bildirim", "bildirim istemiyorum", "sessize al")),
        Entry("Notification preferences", "Bildirim tercihleri", ShiftInViewPrivacyAccountActivity::class.java),
        Entry("Interests", "İlgi alanları", ShiftInViewOnboardingActivity::class.java),
        Entry("Following", "Takip ettiklerin", ShiftInViewFollowingActivity::class.java),
        Entry("Feed controls", "Akış kontrolleri", ShiftInViewFeedControlsActivity::class.java),
        Entry("Recommendation controls", "Öneri kontrolleri", ShiftInViewPersonalizationControlsActivity::class.java),
        Entry("Quick Glance widget", "Quick Glance widget", ShiftInViewWidgetSetupActivity::class.java),
        Entry("Privacy & data", "Gizlilik ve veriler", ShiftInViewPrivacyAccountActivity::class.java),
        Entry("Account security", "Hesap güvenliği", ShiftInViewAccountSecurityActivity::class.java),
        Entry("Blocked users & safety", "Engellenen kullanıcılar ve güvenlik", ShiftInViewSafetyCenterActivity::class.java),
        Entry("Community standards & terms", "Topluluk ilkeleri ve kullanım koşulları", ShiftInViewCommunityStandardsActivity::class.java, listOf("rules", "terms", "guidelines", "community rules", "kurallar", "koşullar", "topluluk kuralları", "kullanım koşulları", "ne yasak")),
        Entry("More research tools", "Daha fazla araştırma aracı", ShiftInViewResearchToolsActivity::class.java),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(this,
            ShiftInViewProductCopy.text(this, "Search settings", "Ayarlarda ara"),
            ShiftInViewProductCopy.text(this, "Find a setting without browsing every section.", "Her bölümü dolaşmadan istediğin ayarı bul."))
        val query = EditText(this).apply {
            hint = ShiftInViewProductCopy.text(this@ShiftInViewSettingsSearchActivity, "Search settings", "Ayar ara")
            minHeight = ShiftInViewUi.dp(this@ShiftInViewSettingsSearchActivity, 48)
            maxLines = 1
        }
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(query); body.addView(host)
        fun render(text: String) {
            host.removeAllViews()
            val q = text.trim().lowercase()
            val rows = if (q.isBlank()) entries.take(8) else entries.filter { entry ->
                entry.en.lowercase().contains(q) || entry.tr.lowercase().contains(q) || entry.keywords.any { it.lowercase().contains(q) || q.contains(it.lowercase()) }
            }
            if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this,
                ShiftInViewProductCopy.text(this, "No matching setting", "Eşleşen ayar yok"),
                ShiftInViewProductCopy.text(this, "Try a simpler word such as language, feed, notifications or privacy.", "Dil, akış, bildirim, gizlilik, kolay, sade veya yardım gibi bir kelime dene.")))
            rows.forEach { entry ->
                host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, entry.en, entry.tr)) {
                    startActivity(Intent(this, entry.destination))
                })
            }
        }
        query.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = render(s?.toString().orEmpty())
        })
        render("")
        finishShiftScreen(root)
    }
}
