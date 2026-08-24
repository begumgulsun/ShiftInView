package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.view.View
import com.google.firebase.Timestamp
import kotlin.math.ceil

/**
 * ShiftInView-native profile identity. It adds self-expression without turning evidence,
 * credibility or feed rank into a game. Achievements are frequent; avatar frames are rare.
 */

/**
 * Decorative profile identity only. The avatar crop stays stable; long-term identity is
 * expressed by a restrained orbit that becomes more structured at rarer frame tiers.
 */
class ShiftInViewIdentityFrameView(
    activity: Activity,
    private val frameId: String,
    private val rarity: String,
    private val accent: Int,
) : View(activity) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val pad = 2.5f * density
        val rect = RectF(pad, pad, width - pad, height - pad)
        paint.color = accent
        nodePaint.color = accent
        when (rarity) {
            "signature" -> {
                paint.strokeWidth = 2.2f * density
                canvas.drawArc(rect, -70f, 285f, false, paint)
                val innerPad = 5.5f * density
                val inner = RectF(innerPad, innerPad, width - innerPad, height - innerPad)
                paint.strokeWidth = 1.1f * density
                canvas.drawArc(inner, 120f, 175f, false, paint)
                canvas.drawCircle(width * .86f, height * .20f, 3.3f * density, nodePaint)
                canvas.drawCircle(width * .15f, height * .77f, 2.1f * density, nodePaint)
            }
            "rare" -> {
                paint.strokeWidth = 2f * density
                canvas.drawArc(rect, -40f, 205f, false, paint)
                canvas.drawArc(rect, 205f, 92f, false, paint)
                canvas.drawCircle(width * .86f, height * .20f, 2.7f * density, nodePaint)
            }
            else -> {
                paint.strokeWidth = 1.7f * density
                val sweep = if (frameId == "curator_line") 300f else 255f
                canvas.drawArc(rect, -72f, sweep, false, paint)
                canvas.drawCircle(width * .82f, height * .14f, 2.2f * density, nodePaint)
            }
        }
    }
}

data class ShiftInViewProfileShowcaseItem(
    val type: String,
    val id: String,
    val title: String,
    val targetId: String = id,
)

data class ShiftInViewIdentityFrameDefinition(
    val id: String,
    val titleEn: String,
    val titleTr: String,
    val rarity: String,
    val descriptionEn: String,
    val descriptionTr: String,
    val accentKey: String,
    val unlocked: (ShiftInViewProgressSnapshot, Boolean) -> Boolean,
)

object ShiftInViewProfileIdentityPolicy {
    val frames = listOf(
        ShiftInViewIdentityFrameDefinition(
            "signal_orbit", "Signal Orbit", "Sinyal Yörüngesi", "distinctive",
            "A long-term reading frame: 20 active days, 120 developments and 25 different sources.",
            "Uzun dönem okuma çerçevesi: 20 aktif gün, 120 gelişme ve 25 farklı kaynak.", "ai",
        ) { p, _ -> p.activeDays30 >= 20 && p.exploredDevelopments >= 120 && p.uniqueSources >= 25 },
        ShiftInViewIdentityFrameDefinition(
            "curator_line", "Curator Line", "Küratör Çizgisi", "distinctive",
            "Built from sustained curation: 60 saved developments, 30 sources and 8 public contributions.",
            "Sürdürülen kürasyonla açılır: 60 kayıtlı gelişme, 30 kaynak ve 8 herkese açık katkı.", "business",
        ) { p, _ -> p.savedCount >= 60 && p.uniqueSources >= 30 && p.publicPosts >= 8 },
        ShiftInViewIdentityFrameDefinition(
            "research_arc", "Research Arc", "Araştırma Yayı", "rare",
            "Requires repeated research work: 4 Research Rooms, 4 Claim–Evidence Maps and 25 sources.",
            "Tekrarlanan araştırma çalışması ister: 4 Research Room, 4 Claim–Evidence Map ve 25 kaynak.", "research",
        ) { p, _ -> p.researchRooms >= 4 && p.claimMaps >= 4 && p.uniqueSources >= 25 },
        ShiftInViewIdentityFrameDefinition(
            "forecast_compass", "Forecast Compass", "Tahmin Pusulası", "rare",
            "Requires 10 resolved forecasts and at least 18 active days in the last 30 days.",
            "10 sonuçlandırılmış tahmin ve son 30 günde en az 18 aktif gün ister.", "forecast",
        ) { p, _ -> p.resolvedForecasts >= 10 && p.activeDays30 >= 18 },
        ShiftInViewIdentityFrameDefinition(
            "early_eyes_signature", "Early Eyes Signature", "Early Eyes İmzası", "signature",
            "A rare early-discovery frame: 10 early spots, 15 public contributions and 22 active days.",
            "Nadir erken keşif çerçevesi: 10 erken yakalama, 15 herkese açık katkı ve 22 aktif gün.", "insight",
        ) { p, _ -> p.earlySpots >= 10 && p.publicPosts >= 15 && p.activeDays30 >= 22 },
        ShiftInViewIdentityFrameDefinition(
            "shift_compass", "Shift Compass", "Shift Pusulası", "rare",
            "A long-term current-awareness frame: 45 completed Today's Routes, 150 developments, 30 sources and 20 active days in the last 30 days.",
            "Uzun dönem güncel takip çerçevesi: 45 tamamlanmış Bugünün Rotası, 150 gelişme, 30 kaynak ve son 30 günde 20 aktif gün.", "insight",
        ) { p, _ -> p.dailyRouteDays >= 45 && p.exploredDevelopments >= 150 && p.uniqueSources >= 30 && p.activeDays30 >= 20 },
        ShiftInViewIdentityFrameDefinition(
            "verified_signature", "Verified Signature", "Doğrulanmış İmza", "signature",
            "Reserved for profiles whose expertise has been verified by ShiftInView.",
            "Uzmanlığı ShiftInView tarafından doğrulanmış profillere ayrılmıştır.", "expert",
        ) { _, verified -> verified },
    )

    fun definition(id: String) = frames.firstOrNull { it.id == id }
    fun isKnown(id: String) = id.isBlank() || frames.any { it.id == id }
    fun unlocked(id: String, progress: ShiftInViewProgressSnapshot, expertVerified: Boolean): Boolean =
        id.isBlank() || definition(id)?.unlocked?.invoke(progress, expertVerified) == true

    fun rarityLabel(activity: Activity, rarity: String): String = when (rarity) {
        "signature" -> ShiftInViewProductCopy.text(activity, "Signature", "İmza")
        "rare" -> ShiftInViewProductCopy.text(activity, "Rare", "Nadir")
        else -> ShiftInViewProductCopy.text(activity, "Distinctive", "Seçkin")
    }
}

object ShiftInViewDailyLensPolicy {
    const val MAX_TEXT = 180
    const val MAX_TOPIC = 40
    const val TTL_HOURS = 24

    fun isActive(text: String, expiresAt: Timestamp?): Boolean =
        text.isNotBlank() && (expiresAt?.toDate()?.time ?: 0L) > System.currentTimeMillis()

    fun remainingHours(expiresAt: Timestamp?): Int {
        val remaining = ((expiresAt?.toDate()?.time ?: 0L) - System.currentTimeMillis()).coerceAtLeast(0L)
        return ceil(remaining / 3_600_000.0).toInt()
    }
}

class ShiftInViewProfileStudioActivity : Activity() {
    private lateinit var body: LinearLayout
    private var profile: ShiftInViewPublicProfile? = null
    private var progress = ShiftInViewProgressSnapshot()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Profile Studio", "Profil Stüdyosu"),
            ShiftInViewProductCopy.text(this, "A living identity — without points, leaderboards or credibility shortcuts.", "Puan, sıralama veya güvenilirlik kestirmeleri olmadan yaşayan bir kimlik."),
        )
        body = content
        finishShiftScreen(root)
        reload()
    }

    private fun reload() {
        body.removeAllViews()
        ShiftInViewSocialRepository.loadMyProfile { loaded ->
            profile = loaded
            if (loaded == null) {
                body.addView(ShiftInViewUi.emptyState(this, "Set up your public profile first", "Profile Studio becomes available after you create a public identity."))
                return@loadMyProfile
            }
            ShiftInViewProgressRepository.load { snapshot ->
                progress = snapshot
                render(loaded)
            }
        }
    }

    private fun render(p: ShiftInViewPublicProfile) {
        body.removeAllViews()
        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "24h Lens", "24 Saatlik Bakış")))
        val lensCard = ShiftInViewUi.sectionCard(
            this,
            if (ShiftInViewDailyLensPolicy.isActive(p.dailyThought, p.dailyThoughtExpiresAt)) p.dailyThought else ShiftInViewProductCopy.text(this, "What is on your mind today?", "Bugün gündemde aklında ne var?"),
            ShiftInViewProductCopy.text(this, "A short profile thought that removes itself after 24 hours, so it never looks stale.", "24 saat sonra kendiliğinden kaldırılan kısa profil düşüncesi; böylece eski bir mesaj gibi görünmez."),
        )
        if (p.dailyThoughtTopic.isNotBlank() && ShiftInViewDailyLensPolicy.isActive(p.dailyThought, p.dailyThoughtExpiresAt)) {
            lensCard.addView(ShiftInViewUi.pill(this, p.dailyThoughtTopic, "accent"))
        }
        if (ShiftInViewDailyLensPolicy.isActive(p.dailyThought, p.dailyThoughtExpiresAt)) {
            lensCard.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
                "About ${ShiftInViewDailyLensPolicy.remainingHours(p.dailyThoughtExpiresAt)}h left",
                "Yaklaşık ${ShiftInViewDailyLensPolicy.remainingHours(p.dailyThoughtExpiresAt)} saat kaldı"), true))
        }
        lensCard.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Edit 24h Lens", "24 Saatlik Bakışı düzenle")) { editDailyLens(p) })
        if (p.dailyThought.isNotBlank()) lensCard.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Clear now", "Şimdi kaldır")) {
            ShiftInViewSocialRepository.updateDailyLens("", "") { if (it) reload() }
        })
        ShiftInViewUi.addCard(body, lensCard, this)

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Live profile", "Yaşayan profil")))
        val identity = ShiftInViewUi.sectionCard(
            this,
            ShiftInViewProductCopy.text(this, "Current focus & conversation cues", "Güncel odak ve sohbet ipuçları"),
            ShiftInViewProductCopy.text(this, "Show what you are exploring now and up to three topics people can ask you about.", "Şu sıralar neyi araştırdığını ve insanların sana sorabileceği en fazla üç konuyu göster."),
        )
        if (p.currentFocus.isNotBlank()) identity.addView(ShiftInViewUi.pill(this, "🔭 ${p.currentFocus}", "accent"))
        p.askMeAbout.take(3).forEach { identity.addView(ShiftInViewUi.pill(this, "💬 $it", "soft")) }
        identity.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Edit live profile", "Yaşayan profili düzenle")) { editLiveIdentity(p) })
        ShiftInViewUi.addCard(body, identity, this)

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Identity frame", "Kimlik çerçevesi")))
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Frames are intentionally much rarer than achievements. They never change Signal Score, reach or credibility.",
            "Çerçeveler bilinçli olarak achievement'lardan çok daha nadirdir. Signal Score'u, erişimi veya güvenilirliği asla değiştirmez."), true))
        val standard = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Standard", "Standart"), ShiftInViewProductCopy.text(this, "Clean profile identity with no prestige frame.", "Prestij çerçevesi olmayan sade profil kimliği."))
        standard.addView(ShiftInViewUi.quietButton(this, if (p.selectedFrameId.isBlank()) ShiftInViewProductCopy.text(this, "Selected", "Seçili") else ShiftInViewProductCopy.text(this, "Use standard", "Standart kullan")) {
            ShiftInViewSocialRepository.updateProfileIdentity(p.currentFocus, p.askMeAbout, "") { if (it) reload() }
        })
        ShiftInViewUi.addCard(body, standard, this)
        ShiftInViewProfileIdentityPolicy.frames.forEach { frame ->
            val unlocked = frame.unlocked(progress, p.expertVerified)
            val title = if (ShiftInViewI18n.isTurkish(this)) frame.titleTr else frame.titleEn
            val detail = if (ShiftInViewI18n.isTurkish(this)) frame.descriptionTr else frame.descriptionEn
            val card = ShiftInViewUi.sectionCard(this, title, "${ShiftInViewProfileIdentityPolicy.rarityLabel(this, frame.rarity)} · $detail")
            card.addView(ShiftInViewUi.profileFramePreview(this, p.displayName, p.avatarUrl, frame.id, frame.accentKey))
            card.addView(ShiftInViewUi.quietButton(this, when {
                !unlocked -> ShiftInViewProductCopy.text(this, "Locked", "Kilitli")
                p.selectedFrameId == frame.id -> ShiftInViewProductCopy.text(this, "Selected", "Seçili")
                else -> ShiftInViewProductCopy.text(this, "Use frame", "Çerçeveyi kullan")
            }) {
                if (!unlocked) {
                    AlertDialog.Builder(this).setTitle(title).setMessage(detail).setPositiveButton("OK", null).show()
                } else {
                    ShiftInViewSocialRepository.updateProfileIdentity(p.currentFocus, p.askMeAbout, frame.id) { if (it) reload() }
                }
            })
            ShiftInViewUi.addCard(body, card, this)
        }

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Achievements & showcase", "Achievement ve vitrin")))
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Achievements & pinned badges", "Achievement ve sabit rozetler")) {
            startActivity(Intent(this, ShiftInViewProgressActivity::class.java))
        })
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Pin up to three public posts, reader signals or public collections from your profile into Showcase. This is curation, not ranking.",
            "Profilindeki en fazla üç herkese açık gönderiyi, okur sinyalini veya public koleksiyonu Vitrin'e sabitleyebilirsin. Bu bir kürasyondur, sıralama değildir."), true))
        if (p.showcaseItems.isNotEmpty()) p.showcaseItems.forEach { body.addView(ShiftInViewUi.pill(this, it.title, "soft")) }
        if (p.showcaseItems.isNotEmpty()) body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Clear showcase", "Vitrini temizle")) {
            ShiftInViewSocialRepository.updateProfileShowcase(emptyList()) { if (it) reload() }
        })
    }

    private fun editDailyLens(p: ShiftInViewPublicProfile) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 8, 32, 0) }
        val thought = EditText(this).apply {
            hint = ShiftInViewProductCopy.text(this@ShiftInViewProfileStudioActivity, "A thought about today's technology agenda", "Bugünün teknoloji gündemi hakkında bir düşünce")
            setText(if (ShiftInViewDailyLensPolicy.isActive(p.dailyThought, p.dailyThoughtExpiresAt)) p.dailyThought else "")
            maxLines = 4
        }
        val topic = EditText(this).apply { hint = ShiftInViewProductCopy.text(this@ShiftInViewProfileStudioActivity, "Optional topic", "İsteğe bağlı konu"); setText(p.dailyThoughtTopic) }
        wrap.addView(thought); wrap.addView(topic)
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewProductCopy.text(this, "24h Lens", "24 Saatlik Bakış"))
            .setMessage(ShiftInViewProductCopy.text(this, "It disappears automatically 24 hours after you save it.", "Kaydettikten 24 saat sonra otomatik olarak kaybolur."))
            .setView(wrap)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                ShiftInViewSocialRepository.updateDailyLens(thought.text.toString(), topic.text.toString()) { if (it) reload() }
            }.show()
    }

    private fun editLiveIdentity(p: ShiftInViewPublicProfile) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 8, 32, 0) }
        val focus = EditText(this).apply { hint = ShiftInViewProductCopy.text(this@ShiftInViewProfileStudioActivity, "Currently exploring", "Şu sıralar araştırıyor"); setText(p.currentFocus) }
        val ask = EditText(this).apply { hint = ShiftInViewProductCopy.text(this@ShiftInViewProfileStudioActivity, "Ask me about — up to 3, comma separated", "Bana şunu sor — en fazla 3, virgülle ayır"); setText(p.askMeAbout.joinToString(", ")) }
        wrap.addView(focus); wrap.addView(ask)
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewProductCopy.text(this, "Live profile", "Yaşayan profil"))
            .setView(wrap)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                val topics = ask.text.toString().split(",").map(String::trim).filter(String::isNotBlank).distinct().take(3)
                ShiftInViewSocialRepository.updateProfileIdentity(focus.text.toString(), topics, p.selectedFrameId) { if (it) reload() }
            }.show()
    }
}
