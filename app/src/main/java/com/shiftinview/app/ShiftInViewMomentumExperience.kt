package com.shiftinview.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.firebase.Timestamp
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * A calm daily engagement layer built from real current developments, not arbitrary chores.
 * Two of the three cues complete the day. There is no streak penalty, XP or competitive score.
 */
object ShiftInViewDailyRoute {
    enum class Cue { READ, CONTEXT, DECIDE }
    data class State(val targetClusterId: String, val read: Boolean, val context: Boolean, val decide: Boolean) {
        val completedCount: Int get() = listOf(read, context, decide).count { it }
        val completed: Boolean get() = completedCount >= 2
    }

    private const val PREFS = "shiftinview_daily_route"
    private fun day(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getDefault() }.format(Date())
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun key(name: String) = "${day()}_$name"

    fun target(context: Context): String = prefs(context).getString(key("target"), "").orEmpty()

    /** Keep the first meaningful lead of the day stable so the route does not move under the reader. */
    fun setTarget(context: Context, clusterId: String) {
        if (clusterId.isBlank() || target(context).isNotBlank()) return
        prefs(context).edit().putString(key("target"), clusterId).apply()
    }

    fun state(context: Context): State {
        val p = prefs(context)
        return State(
            targetClusterId = target(context),
            read = p.getBoolean(key("read"), false),
            context = p.getBoolean(key("context"), false),
            decide = p.getBoolean(key("decide"), false),
        )
    }

    fun mark(context: Context, cue: Cue, clusterId: String) {
        val target = target(context)
        if (target.isBlank() || clusterId != target) return
        val p = prefs(context)
        val field = when (cue) { Cue.READ -> "read"; Cue.CONTEXT -> "context"; Cue.DECIDE -> "decide" }
        p.edit().putBoolean(key(field), true).apply()
        val updated = state(context)
        if (updated.completed && !p.getBoolean(key("recorded"), false)) {
            p.edit().putBoolean(key("recorded"), true).apply()
            recordCompletedDay()
        }
    }

    private fun recordCompletedDay() {
        val uid = ShiftInViewSession.readableUid() ?: return
        val today = day()
        val timestamp: Any = if (ShiftInViewSession.isPreview()) Timestamp.now() else com.google.firebase.firestore.FieldValue.serverTimestamp()
        ShiftInViewFirebase.db.document("users/$uid/dailyShiftDays/$today").set(
            mapOf("day" to today, "timeZone" to TimeZone.getDefault().id, "completedAt" to timestamp),
            SetOptions.merge(),
        )
    }
}

/** Short-form visual discovery that keeps ShiftInView editorial rather than turning the main feed into video. */
class ShiftInViewShiftingNowActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Shifting Now", "Şu Anda Değişenler"),
            ShiftInViewProductCopy.text(
                this,
                "Where meaningful technology activity is accelerating. Momentum is not popularity and never changes Signal Score.",
                "Teknolojide anlamlı hareketin hızlandığı yerler. Momentum popülerlik değildir ve Signal Score'u değiştirmez.",
            ),
        )
        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Visual briefs", "Görsel özetler")))
        val briefHost = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(briefHost) })
        ShiftInViewProductRepository.loadPersonalizedClustersChecked(12) { load ->
            briefHost.removeAllViews()
            load.rows.take(6).forEach { row ->
                val cluster = row.cluster
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    val art = FrameLayout(this@ShiftInViewShiftingNowActivity)
                    art.addView(ShiftInViewArtworkView(this@ShiftInViewShiftingNowActivity).apply {
                        bind(cluster.topics.firstOrNull() ?: cluster.entities.firstOrNull(), cluster.eventType, cluster.title)
                    }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this@ShiftInViewShiftingNowActivity, 150)))
                    addView(art)
                    addView(ShiftInViewUi.section(this@ShiftInViewShiftingNowActivity, ShiftInViewDevelopmentPresentation.title(this@ShiftInViewShiftingNowActivity, cluster)))
                    val summary = ShiftInViewDevelopmentPresentation.summary(this@ShiftInViewShiftingNowActivity, cluster, row.canonical?.summary.orEmpty()).take(170)
                    addView(ShiftInViewUi.bodyText(this@ShiftInViewShiftingNowActivity, summary, true))
                    addView(ShiftInViewUi.pill(this@ShiftInViewShiftingNowActivity, ShiftInViewUi.signalBand(this@ShiftInViewShiftingNowActivity, cluster.signalScore), "accent"))
                    setOnClickListener { startActivity(Intent(this@ShiftInViewShiftingNowActivity, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id)) }
                }
                briefHost.addView(card, LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 280), ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = ShiftInViewUi.dp(this@ShiftInViewShiftingNowActivity, 12) })
            }
        }

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Momentum, not hype", "Popülerlik değil, hareket")))
        val trendHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(trendHost)
        ShiftInViewContentRepository.loadTrends { rows ->
            trendHost.removeAllViews()
            rows.sortedByDescending { it.momentum }.take(10).forEach { trend ->
                val direction = when {
                    trend.momentum >= 1.25 -> ShiftInViewProductCopy.text(this, "Accelerating", "Hızlanıyor")
                    trend.momentum >= 1.05 -> ShiftInViewProductCopy.text(this, "Building", "Güçleniyor")
                    else -> ShiftInViewProductCopy.text(this, "Active", "Aktif")
                }
                val card = ShiftInViewUi.sectionCard(this, trend.displayName, "$direction · ${trend.sourceDiversity} ${ShiftInViewI18n.t(this, "sources")}")
                card.addView(ShiftInViewArtworkView(this).apply { bind(trend.displayName, "Trend", trend.displayName) }, 0,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 120)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewShiftingNowActivity, 8) })
                if (trend.explanation.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this, trend.explanation, true))
                card.setOnClickListener { ShiftInViewTags.open(this, "topic", trend.displayName) }
                ShiftInViewUi.addCard(trendHost, card, this)
            }
        }
        finishShiftScreen(root)
    }
}

/**
 * Unranked contributor discovery. No #1/#2 positions and no follower/like based status.
 * Readers are surfaced by verified expertise and descriptive public-sharing patterns.
 */
class ShiftInViewContributorSpotlightsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val topic = intent.getStringExtra("topic").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "People adding context", "Bağlam katan kişiler"),
            ShiftInViewProductCopy.text(
                this,
                "A rotating discovery surface, not a leaderboard. No numbered ranks; follower and like counts do not decide placement.",
                "Dönen bir keşif alanıdır, sıralama tablosu değildir. Numara yoktur; takipçi ve beğeni sayısı yerleşimi belirlemez.",
            ),
        )
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        ShiftInViewSocialRepository.loadVerifiedExperts { profiles ->
            host.removeAllViews()
            val filtered = if (topic.isBlank()) profiles else profiles.filter { p ->
                p.expertiseAreas.any { it.contains(topic, true) || topic.contains(it, true) } || p.interests.any { it.contains(topic, true) || topic.contains(it, true) }
            }.ifEmpty { profiles }
            if (filtered.isEmpty()) {
                host.addView(ShiftInViewUi.emptyState(this, ShiftInViewProductCopy.text(this, "No spotlight yet", "Henüz öne çıkan kişi yok"), ShiftInViewProductCopy.text(this, "As public contribution history grows, useful reader profiles will appear here.", "Herkese açık katkı geçmişi büyüdükçe yararlı okuyucu profilleri burada görünecek.")))
                return@loadVerifiedExperts
            }
            filtered.take(10).forEach { profile ->
                ShiftInViewReaderInsights.load(profile, profile.uid) { insights ->
                    val summary = ShiftInViewPremiumExperience.profileFollowSummary(this, profile, insights)
                    val card = ShiftInViewUi.identityCard(this, profile.displayName, summary.ifBlank { profile.role })
                    val labels = insights.take(3).map { ShiftInViewI18n.t(this, it.title) }
                    if (labels.isNotEmpty()) card.addView(ShiftInViewUi.tagStrip(this, labels))
                    card.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "Shown for expertise and public contribution patterns—not popularity.", "Uzmanlık ve herkese açık katkı davranışları nedeniyle gösterilir; popülerlik nedeniyle değil."), true))
                    card.setOnClickListener { startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                    ShiftInViewUi.addCard(host, card, this)
                }
            }
        }
        finishShiftScreen(root)
    }
}

class ShiftInViewDailyRouteActivity : Activity() {
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Today's route", "Bugünün Rotası"),
            ShiftInViewProductCopy.text(
                this,
                "A small path through what matters now. Complete any two cues naturally; there is no streak penalty and no score.",
                "Şu anda önemli olanı anlamak için küçük bir rota. İki adımı doğal şekilde tamamlaman yeterli; seri baskısı ve puan yok.",
            ),
        )
        body = content
        finishShiftScreen(root)
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::body.isInitialized) render()
    }

    private fun render() {
        body.removeAllViews()
        val target = ShiftInViewDailyRoute.target(this)
        if (target.isBlank()) {
            ShiftInViewProductRepository.loadPersonalizedClustersChecked(12) { load ->
                val lead = load.rows.maxByOrNull { it.score }?.cluster ?: load.rows.firstOrNull()?.cluster
                if (lead == null) {
                    body.addView(ShiftInViewUi.emptyState(this, ShiftInViewProductCopy.text(this, "No route yet", "Henüz rota yok"), ShiftInViewProductCopy.text(this, "When a meaningful development is available, ShiftInView will build today's route around it.", "Anlamlı bir gelişme olduğunda ShiftInView bugünün rotasını onun etrafında kuracak.")))
                } else {
                    ShiftInViewDailyRoute.setTarget(this, lead.id)
                    render()
                }
            }
            return
        }
        ShiftInViewContentRepository.loadCluster(target) { cluster ->
            if (cluster == null) return@loadCluster
            body.removeAllViews()
            val state = ShiftInViewDailyRoute.state(this)
            val hero = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Today's lead development", "Bugünün ana gelişmesi"), ShiftInViewDevelopmentPresentation.title(this, cluster))
            hero.addView(ShiftInViewArtworkView(this).apply { bind(cluster.topics.firstOrNull() ?: cluster.entities.firstOrNull(), cluster.eventType, cluster.title) }, 0,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 150)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewDailyRouteActivity, 10) })
            hero.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "${state.completedCount}/3 cues · any 2 complete today's route", "${state.completedCount}/3 adım · 2 tanesi bugünün rotasını tamamlar"), true))
            hero.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id)) }
            ShiftInViewUi.addCard(body, hero, this)

            data class CueRow(val done: Boolean, val titleEn: String, val titleTr: String, val detailEn: String, val detailTr: String, val action: () -> Unit)
            val cues = listOf(
                CueRow(state.read, "Read the development", "Gelişmeyi oku", "Open the concise view and understand what happened.", "Kısa görünümü aç ve ne olduğunu anla.") { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id)) },
                CueRow(state.context, "Check the context", "Bağlamı kontrol et", "Compare coverage or open the source panel once.", "Haberleri karşılaştır veya kaynak panelini bir kez aç.") { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id).putExtra("focusSection", "evidence")) },
                CueRow(state.decide, "Decide if it matters to you", "Senin için önemli mi karar ver", "Save it if you want to return to it; skipping this cue never blocks completion.", "Geri dönmek istiyorsan kaydet; bu adımı atlamak tamamlamayı engellemez.") { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id)) },
            )
            cues.forEach { cue ->
                val card = ShiftInViewUi.sectionCard(this, (if (cue.done) "✓ " else "") + ShiftInViewProductCopy.text(this, cue.titleEn, cue.titleTr), ShiftInViewProductCopy.text(this, cue.detailEn, cue.detailTr))
                card.setOnClickListener { cue.action() }
                ShiftInViewUi.addCard(body, card, this)
            }
            if (state.completed) {
                val complete = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Route complete", "Rota tamamlandı"), ShiftInViewProductCopy.text(this, "You understood today's lead without turning the product into a checklist. Come back when the context changes.", "Bugünün ana gelişmesini uygulamayı görev listesine çevirmeden yakaladın. Bağlam değiştiğinde tekrar bakabilirsin."))
                complete.addView(ShiftInViewUi.pill(this, ShiftInViewProductCopy.text(this, "Complete", "Tamamlandı"), "positive"))
                ShiftInViewUi.addCard(body, complete, this)
            }
        }
    }
}

/** Lightweight, local-only adaptation for shortcut order. It never changes feed ranking or hides features. */
object ShiftInViewAdaptiveHome {
    private const val PREFS = "shiftinview_adaptive_home"
    private const val KEY_ENABLED = "enabled"
    private val keys = listOf("catchup", "library", "community", "research")

    fun enabled(context: Context): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)
    fun setEnabled(context: Context, enabled: Boolean) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, enabled).apply()

    fun record(context: Context, key: String) {
        if (key !in keys) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.edit().putInt("count_$key", (p.getInt("count_$key", 0) + 1).coerceAtMost(999)).apply()
    }

    fun preferred(context: Context): List<String> {
        if (!enabled(context)) return listOf("catchup", "library")
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val scored = keys.map { it to p.getInt("count_$it", 0) }
        val total = scored.sumOf { it.second }
        if (total < 4) return listOf("catchup", "library")
        return scored.sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { keys.indexOf(it.first) }).map { it.first }.take(2)
    }
}
