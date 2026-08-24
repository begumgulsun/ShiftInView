package com.shiftinview.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Premium-consumer presentation policies. These are deliberately presentation-only:
 * they never alter Signal Score, evidence quality or ranking mathematics.
 */
object ShiftInViewPremiumExperience {
    data class MetricCopy(val title: String, val technicalName: String, val detail: String)

    fun metricCopy(context: Context, key: String): MetricCopy = when (key.lowercase()) {
        "signal" -> MetricCopy(
            ShiftInViewProductCopy.text(context, "How strong is this development?", "Bu gelişme ne kadar güçlü?"),
            "Signal Score",
            ShiftInViewProductCopy.text(context, "Evidence quality, independent sourcing and meaningful change.", "Kanıt kalitesi, bağımsız kaynaklar ve anlamlı değişim."),
        )
        "evidence" -> MetricCopy(
            ShiftInViewProductCopy.text(context, "How well is it supported?", "Ne kadar iyi destekleniyor?"),
            ShiftInViewProductCopy.text(context, "Evidence & Source Independence", "Kanıt & Kaynak Bağımsızlığı"),
            ShiftInViewProductCopy.text(context, "Independent reporting, missing evidence and alternative explanations.", "Bağımsız haberler, eksik kanıtlar ve alternatif açıklamalar."),
        )
        "change" -> MetricCopy(
            ShiftInViewProductCopy.text(context, "What actually changed?", "Gerçekte ne değişti?"),
            ShiftInViewProductCopy.text(context, "Information Delta & Claim Evolution", "Bilgi Değişimi & İddia Evrimi"),
            ShiftInViewProductCopy.text(context, "Material changes, claim history and unresolved questions.", "Anlamlı değişiklikler, iddia geçmişi ve açık sorular."),
        )
        "outlook" -> MetricCopy(
            ShiftInViewProductCopy.text(context, "Where could this go next?", "Bundan sonra nereye gidebilir?"),
            ShiftInViewProductCopy.text(context, "Trajectory & Forecast Calibration", "Yörünge & Tahmin Kalibrasyonu"),
            ShiftInViewProductCopy.text(context, "Expectations, trajectory breaks, commitments and observed outcomes.", "Beklentiler, yön kırılmaları, taahhütler ve gözlenen sonuçlar."),
        )
        "consensus" -> MetricCopy(
            ShiftInViewProductCopy.text(context, "How much do sources agree?", "Kaynaklar ne kadar hemfikir?"),
            "Consensus Drift",
            ShiftInViewProductCopy.text(context, "Tracks whether independent sources are converging or diverging over time.", "Bağımsız kaynakların zaman içinde yakınlaşıp uzaklaşmasını izler."),
        )
        else -> MetricCopy(key, key, "")
    }

    fun reasonLines(context: Context, whySeen: String): List<String> {
        val reasons = whySeen.split(" • ").map(String::trim).filter(String::isNotBlank)
        if (reasons.isEmpty()) return emptyList()
        return reasons.map { raw ->
            val lower = raw.lowercase()
            when {
                "follow" in lower && ("topic" in lower || "entity" in lower) -> ShiftInViewProductCopy.text(context, "You follow this topic or company", "Bu konu veya şirketi takip ediyorsun")
                "follow" in lower && "source" in lower -> ShiftInViewProductCopy.text(context, "You follow this source", "Bu kaynağı takip ediyorsun")
                "interest" in lower -> ShiftInViewProductCopy.text(context, "It matches one of your interests", "İlgi alanlarından biriyle eşleşiyor")
                "history" in lower || "read" in lower -> ShiftInViewProductCopy.text(context, "It fits your recent reading pattern", "Yakın okuma geçmişinle örtüşüyor")
                "primary" in lower -> ShiftInViewProductCopy.text(context, "Primary-source coverage is available", "Birincil kaynak desteği var")
                "high signal" in lower || "signal" in lower -> ShiftInViewProductCopy.text(context, "It currently has a strong evidence signal", "Şu anda güçlü bir kanıt sinyali taşıyor")
                else -> ShiftInViewI18n.t(context, raw)
            }
        }.distinct().take(4)
    }

    fun haptic(view: View) {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP,
        )
    }

    fun profileFollowSummary(context: Context, profile: ShiftInViewPublicProfile, insights: List<ShiftInViewReaderInsight>): String {
        val parts = mutableListOf<String>()
        profile.expertiseAreas.firstOrNull()?.let(parts::add)
            ?: profile.interests.firstOrNull()?.let(parts::add)
            ?: profile.role.takeIf(String::isNotBlank)?.let(parts::add)
        insights.take(2).forEach { parts += ShiftInViewI18n.t(context, it.title) }
        if (profile.expertVerified) parts += ShiftInViewI18n.t(context, "Verified expert")
        return parts.distinct().take(3).joinToString(" · ")
    }

    fun contextualTip(context: Context, key: String): String? {
        val prefs = context.getSharedPreferences("shiftinview_contextual_tips", Context.MODE_PRIVATE)
        val count = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, count).apply()
        return when (key) {
            "save" -> if (count == 3) ShiftInViewProductCopy.text(context, "Tip: organize saved developments into a Collection when a topic starts growing.", "İpucu: Bir konu büyümeye başladığında kaydettiğin gelişmeleri Koleksiyon içinde düzenleyebilirsin.") else null
            "research" -> if (count == 2) ShiftInViewProductCopy.text(context, "Tip: move a developing question into a Research Room when you want to track evidence with others.", "İpucu: Gelişen bir soruyu başkalarıyla kanıt üzerinden izlemek istediğinde Research Room'a taşıyabilirsin.") else null
            else -> null
        }
    }

    fun addWhyFollowCard(activity: Activity, host: LinearLayout, profile: ShiftInViewPublicProfile, insights: List<ShiftInViewReaderInsight>) {
        if (profile.uid == ShiftInViewSocialRepository.currentUid()) return
        val summary = profileFollowSummary(activity, profile, insights)
        if (summary.isBlank()) return
        val card = ShiftInViewUi.sectionCard(
            activity,
            ShiftInViewProductCopy.text(activity, "Why follow this reader?", "Bu okuyucu neden takip edilmeye değer?"),
            summary,
        )
        card.addView(ShiftInViewUi.bodyText(activity, ShiftInViewProductCopy.text(
            activity,
            "Based on public interests and recent sharing patterns—not follower count or popularity.",
            "Herkese açık ilgi alanları ve yakın paylaşım davranışlarına dayanır; takipçi sayısı veya popülerliğe değil.",
        ), true))
        host.addView(card)
    }
}

/** A compact visual preview so feed-density choices do not require guesswork. */
object ShiftInViewFeedModePreview {
    fun build(activity: Activity, mode: ShiftInViewAppearance.FeedDetail): View {
        val card = ShiftInViewUi.sectionCard(
            activity,
            when (mode) {
                ShiftInViewAppearance.FeedDetail.MINIMAL -> ShiftInViewProductCopy.text(activity, "Minimal preview", "Minimal önizleme")
                ShiftInViewAppearance.FeedDetail.BALANCED -> ShiftInViewProductCopy.text(activity, "Balanced preview", "Dengeli önizleme")
                ShiftInViewAppearance.FeedDetail.RICH -> ShiftInViewProductCopy.text(activity, "Rich preview", "Zengin önizleme")
            },
            ShiftInViewProductCopy.text(activity, "AI infrastructure update · 3 independent sources", "AI altyapı güncellemesi · 3 bağımsız kaynak"),
        )
        card.addView(TextView(activity).apply {
            text = ShiftInViewProductCopy.text(activity, "A cleaner example of how one development will look in your feed.", "Bir gelişmenin akışında nasıl görüneceğine dair sade bir örnek.")
            setTextColor(ShiftInViewUi.textColor(activity)); textSize = 14f
            visibility = if (mode == ShiftInViewAppearance.FeedDetail.MINIMAL) View.GONE else View.VISIBLE
        })
        if (mode == ShiftInViewAppearance.FeedDetail.RICH) {
            card.addView(ShiftInViewUi.bodyText(activity, ShiftInViewProductCopy.text(activity, "Why you see this: follows AI · primary source available · strong evidence signal", "Bunu görme nedenin: AI'ı takip ediyorsun · birincil kaynak var · güçlü kanıt sinyali"), true))
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(ShiftInViewUi.pill(activity, "Primary source", "positive"))
            row.addView(ShiftInViewUi.pill(activity, "High signal", "accent"))
            card.addView(row)
        }
        return card
    }
}

object ShiftInViewFirstValueCoach {
    private const val PREFS = "shiftinview_first_value_coach"
    private const val KEY = "dismissed"
    fun shouldShow(context: Context): Boolean = !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)
    fun dismiss(context: Context) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply() }
}

object ShiftInViewVisualQualityPolicy {
    /** Prefer a real article image, but avoid repeating the same hero art across neighboring feed cards. */
    fun allowArticleImage(url: String, position: Int, rows: List<ShiftInViewRankedCluster>): Boolean {
        val clean = url.trim()
        if (!clean.startsWith("https://")) return false
        val neighbors = (maxOf(0, position - 2) until position).mapNotNull { index ->
            rows.getOrNull(index)?.canonical?.imageUrl?.trim()?.takeIf { it.startsWith("https://") }
        }
        return clean !in neighbors
    }
}
