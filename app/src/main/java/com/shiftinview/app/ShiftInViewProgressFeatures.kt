package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Private, non-competitive progress. These values never feed Signal Score, source quality,
 * search relevance or community ranking. A reader may optionally pin up to three unlocked
 * milestone labels to their public profile.
 */
data class ShiftInViewProgressSnapshot(
    val activeDays7: Int = 0,
    val activeDays30: Int = 0,
    val exploredDevelopments: Int = 0,
    val exploredLast7Days: Int = 0,
    val uniqueSources: Int = 0,
    val uniqueSources7Days: Int = 0,
    val savedCount: Int = 0,
    val publicPosts: Int = 0,
    val readerSignals: Int = 0,
    val researchRooms: Int = 0,
    val resolvedForecasts: Int = 0,
    val claimMaps: Int = 0,
    val earlySpots: Int = 0,
    val dailyRouteDays: Int = 0,
)

data class ShiftInViewMilestoneDefinition(
    val id: String,
    val titleEn: String,
    val titleTr: String,
    val descriptionEn: String,
    val descriptionTr: String,
    val target: Int,
    val value: (ShiftInViewProgressSnapshot) -> Int,
)

object ShiftInViewProgressRepository {
    private val db get() = ShiftInViewFirebase.db

    val definitions: List<ShiftInViewMilestoneDefinition> = listOf(
        ShiftInViewMilestoneDefinition("first_shift", "First Shift", "İlk Shift", "Used ShiftInView on your first active day.", "ShiftInView'de ilk aktif gününü tamamladın.", 1) { it.activeDays30 },
        ShiftInViewMilestoneDefinition("daily_route_5", "In Motion", "Akışa Girdin", "Completed Today's Route on 5 different days. No streak required.", "Bugünün Rotası'nı 5 farklı günde tamamladın. Ardışık olmasına gerek yok.", 5) { it.dailyRouteDays },
        ShiftInViewMilestoneDefinition("daily_route_15", "Shift Reader", "Shift Okuru", "Completed Today's Route on 15 different days.", "Bugünün Rotası'nı 15 farklı günde tamamladın.", 15) { it.dailyRouteDays },
        ShiftInViewMilestoneDefinition("daily_route_30", "Context Keeper", "Bağlam Koruyucusu", "Completed Today's Route on 30 different days and built a durable current-awareness habit.", "Bugünün Rotası'nı 30 farklı günde tamamlayarak kalıcı bir güncel takip alışkanlığı oluşturdun.", 30) { it.dailyRouteDays },
        ShiftInViewMilestoneDefinition("active_5", "Regular Reader", "Düzenli Okur", "Active on 5 different days in the last 30 days — they do not need to be consecutive.", "Son 30 günde ardışık olmak zorunda olmayan 5 farklı günde aktiftin.", 5) { it.activeDays30 },
        ShiftInViewMilestoneDefinition("active_15", "In the Loop", "Gündemi Yakından Takip", "Active on 15 different days in the last 30 days.", "Son 30 günde 15 farklı günde aktiftin.", 15) { it.activeDays30 },
        ShiftInViewMilestoneDefinition("explorer_10", "Signal Explorer", "Sinyal Kaşifi", "Explored 10 distinct developments.", "10 farklı gelişmeyi inceledin.", 10) { it.exploredDevelopments },
        ShiftInViewMilestoneDefinition("explorer_50", "Deep Explorer", "Derin Kaşif", "Explored 50 distinct developments.", "50 farklı gelişmeyi inceledin.", 50) { it.exploredDevelopments },
        ShiftInViewMilestoneDefinition("sources_5", "Source Scout", "Kaynak Kaşifi", "Read developments from 5 different sources.", "5 farklı kaynaktan gelişme okudun.", 5) { it.uniqueSources },
        ShiftInViewMilestoneDefinition("sources_15", "Wide Lens", "Geniş Bakış", "Read developments from 15 different sources.", "15 farklı kaynaktan gelişme okudun.", 15) { it.uniqueSources },
        ShiftInViewMilestoneDefinition("saved_10", "Curator", "Küratör", "Built a Library of 10 saved developments.", "Library'nde 10 gelişme biriktirdin.", 10) { it.savedCount },
        ShiftInViewMilestoneDefinition("community_1", "First Contribution", "İlk Katkı", "Published your first Community contribution.", "İlk Community katkını yayınladın.", 1) { it.publicPosts },
        ShiftInViewMilestoneDefinition("signal_1", "Signal Contributor", "Sinyal Katkıcısı", "Published your first reader technology signal.", "İlk okur teknoloji sinyalini yayınladın.", 1) { it.readerSignals },
        ShiftInViewMilestoneDefinition("research_1", "Research Builder", "Araştırma Kurucusu", "Created your first Research Room.", "İlk Research Room'unu oluşturdun.", 1) { it.researchRooms },
        ShiftInViewMilestoneDefinition("forecast_1", "Forecast Reviewed", "Tahminini Sınadın", "Resolved your first forecast and compared it with the outcome.", "İlk tahminini sonuçlandırıp gerçekleşen sonuçla karşılaştırdın.", 1) { it.resolvedForecasts },
        ShiftInViewMilestoneDefinition("claim_map_1", "Evidence Mapper", "Kanıt Haritalayıcısı", "Created your first Claim–Evidence Map.", "İlk Claim–Evidence Map'ini oluşturdun.", 1) { it.claimMaps },
        ShiftInViewMilestoneDefinition("early_eyes_3", "Early Eyes", "Early Eyes", "Caught 3 developments close to their first meaningful ShiftInView update.", "3 gelişmeyi ShiftInView'deki ilk anlamlı güncellemelerine yakınken yakaladın.", 3) { it.earlySpots },
        ShiftInViewMilestoneDefinition("early_eyes_5", "Early Eyes II", "Early Eyes II", "Caught 5 developments early and kept building an early-discovery habit.", "5 gelişmeyi erken yakaladın ve erken keşif alışkanlığını geliştirdin.", 5) { it.earlySpots },
        ShiftInViewMilestoneDefinition("early_eyes_8", "Early Eyes III", "Early Eyes III", "Caught 8 developments early. This is an achievement, not a credibility label.", "8 gelişmeyi erken yakaladın. Bu bir achievement'tır, güvenilirlik etiketi değildir.", 8) { it.earlySpots },
        ShiftInViewMilestoneDefinition("sources_30", "Source Explorer", "Kaynak Gezgini", "Read developments from 30 different sources.", "30 farklı kaynaktan gelişme okudun.", 30) { it.uniqueSources },
        ShiftInViewMilestoneDefinition("community_10", "Conversation Builder", "Sohbet Kurucusu", "Published 10 public Community contributions.", "10 herkese açık Community katkısı yayınladın.", 10) { it.publicPosts },
        ShiftInViewMilestoneDefinition("signal_5", "Signal Scout", "Sinyal İzleyicisi", "Published 5 reader technology signals.", "5 okur teknoloji sinyali yayınladın.", 5) { it.readerSignals },
        ShiftInViewMilestoneDefinition("research_3", "Research Builder III", "Araştırma Kurucusu III", "Created 3 Research Rooms.", "3 Research Room oluşturdun.", 3) { it.researchRooms },
        ShiftInViewMilestoneDefinition("forecast_5", "Forecast Analyst", "Tahmin Analisti", "Resolved 5 forecasts and compared them with outcomes.", "5 tahmini sonuçlandırıp gerçekleşen sonuçlarla karşılaştırdın.", 5) { it.resolvedForecasts },
        ShiftInViewMilestoneDefinition("claim_map_3", "Evidence Architect", "Kanıt Mimarı", "Created 3 Claim–Evidence Maps.", "3 Claim–Evidence Map oluşturdun.", 3) { it.claimMaps },
    )

    private val allowedIds = definitions.map { it.id }.toSet()
    fun definition(id: String): ShiftInViewMilestoneDefinition? = definitions.firstOrNull { it.id == id }
    fun isAllowedId(id: String): Boolean = id in allowedIds

    fun recordActiveDay() {
        val uid = ShiftInViewSession.readableUid() ?: return
        val zone = TimeZone.getDefault()
        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone }.format(Date())
        val timestamp: Any = if (ShiftInViewSession.isPreview()) Timestamp.now() else FieldValue.serverTimestamp()
        db.document("users/$uid/activityDays/$day").set(
            mapOf("day" to day, "timeZone" to zone.id, "recordedAt" to timestamp),
            SetOptions.merge(),
        )
    }

    fun load(done: (ShiftInViewProgressSnapshot) -> Unit) {
        val uid = ShiftInViewSession.readableUid() ?: return done(ShiftInViewProgressSnapshot())
        var pending = 9
        var activeDocs = emptyList<com.google.firebase.firestore.DocumentSnapshot>()
        var readDocs = emptyList<com.google.firebase.firestore.DocumentSnapshot>()
        var savedCount = 0
        var shares = emptyList<ShiftInViewPublicShare>()
        var signals = emptyList<ShiftInViewReaderSignal>()
        var researchRoomsCount = 0
        var forecasts = emptyList<ShiftInViewPersonalForecast>()
        var claimMaps = emptyList<ShiftInViewClaimMap>()
        var earlySpots = 0
        var dailyRouteDays = 0

        fun finishOne() {
            pending -= 1
            if (pending != 0) return
            val now = System.currentTimeMillis()
            val seven = now - 7L * 24 * 60 * 60 * 1000
            val thirty = now - 30L * 24 * 60 * 60 * 1000
            fun time(doc: com.google.firebase.firestore.DocumentSnapshot, field: String): Long? = doc.getTimestamp(field)?.toDate()?.time
            val active7 = activeDocs.mapNotNull { time(it, "recordedAt") }.count { it >= seven }
            val active30 = activeDocs.mapNotNull { time(it, "recordedAt") }.count { it >= thirty }
            val read7Docs = readDocs.filter { (time(it, "createdAt") ?: 0L) >= seven }
            val allSources = readDocs.mapNotNull { it.getString("source")?.trim()?.takeIf(String::isNotBlank) }.map { it.lowercase() }.toSet()
            val recentSources = read7Docs.mapNotNull { it.getString("source")?.trim()?.takeIf(String::isNotBlank) }.map { it.lowercase() }.toSet()
            done(
                ShiftInViewProgressSnapshot(
                    activeDays7 = active7,
                    activeDays30 = active30,
                    exploredDevelopments = readDocs.size,
                    exploredLast7Days = read7Docs.size,
                    uniqueSources = allSources.size,
                    uniqueSources7Days = recentSources.size,
                    savedCount = savedCount,
                    publicPosts = shares.size,
                    readerSignals = signals.size,
                    researchRooms = researchRoomsCount,
                    resolvedForecasts = forecasts.count { it.status == "resolved" },
                    claimMaps = claimMaps.size,
                    earlySpots = earlySpots,
                    dailyRouteDays = dailyRouteDays,
                )
            )
        }

        db.collection("users/$uid/activityDays").orderBy("recordedAt", Query.Direction.DESCENDING).limit(120).get()
            .addOnCompleteListener { activeDocs = if (it.isSuccessful) it.result?.documents.orEmpty() else emptyList(); finishOne() }
        db.collection("users/$uid/dailyShiftDays").orderBy("completedAt", Query.Direction.DESCENDING).limit(365).get()
            .addOnCompleteListener { dailyRouteDays = if (it.isSuccessful) it.result?.size() ?: 0 else 0; finishOne() }
        db.collection("users/$uid/readingEvents").orderBy("createdAt", Query.Direction.DESCENDING).limit(500).get()
            .addOnCompleteListener { readDocs = if (it.isSuccessful) it.result?.documents.orEmpty() else emptyList(); finishOne() }
        db.collection("users/$uid/savedDevelopments").limit(500).get()
            .addOnCompleteListener { savedCount = if (it.isSuccessful) it.result?.size() ?: 0 else 0; finishOne() }
        ShiftInViewSocialRepository.loadSharesForProfile(uid) { loadedShares ->
            shares = loadedShares
            finishOne()
            computeEarlySpots(loadedShares) { count -> earlySpots = count; finishOne() }
        }
        ShiftInViewReaderSignalRepository.loadByOwner(uid) { signals = it; finishOne() }
        db.collection("users/$uid/researchRooms").limit(100).get()
            .addOnCompleteListener { researchRoomsCount = if (it.isSuccessful) it.result?.size() ?: 0 else 0; finishOne() }
        ShiftInViewHistoricalRepository.loadForecasts { forecasts = it
            ShiftInViewHistoricalRepository.loadClaimMaps { claimMaps = it; finishOne() }
        }
    }

    private fun computeEarlySpots(shares: List<ShiftInViewPublicShare>, done: (Int) -> Unit) {
        val sample = shares.take(40)
        if (sample.isEmpty()) return done(0)
        var pending = sample.size
        var count = 0
        sample.forEach { share ->
            ShiftInViewContentRepository.loadCluster(share.clusterId) { cluster ->
                val shareMs = share.createdAt?.toDate()?.time
                val updateMs = cluster?.updatedAt?.toDate()?.time
                if (shareMs != null && updateMs != null && kotlin.math.abs(shareMs - updateMs) <= 3 * 60 * 60 * 1000L) count += 1
                pending -= 1
                if (pending == 0) done(count)
            }
        }
    }
}

class ShiftInViewProgressActivity : Activity() {
    private lateinit var body: LinearLayout
    private var pinned: List<String> = emptyList()
    private var snapshot = ShiftInViewProgressSnapshot()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            ShiftInViewProductCopy.text(this, "Your progress", "İlerlemen"),
            ShiftInViewProductCopy.text(this, "Private progress without points, rankings or pressure.", "Puan, sıralama veya baskı olmadan kişisel ilerleme."),
        )
        body = content
        finishShiftScreen(root)
        reload()
    }

    private fun reload() {
        body.removeAllViews()
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Milestones never change Signal Score, evidence quality or feed rank. Progress stays private unless you pin an unlocked milestone to your public profile.",
            "Milestone'lar Signal Score'u, kanıt kalitesini veya akış sıralamasını değiştirmez. Kazandığın bir milestone'u profiline sabitlemediğin sürece ilerlemen gizli kalır."), true))
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            pinned = profile?.pinnedMilestones.orEmpty().filter(ShiftInViewProgressRepository::isAllowedId).take(3)
            ShiftInViewProgressRepository.load { result -> snapshot = result; render() }
        }
    }

    private fun milestoneRarity(id: String): String = when (id) {
        "early_eyes_8", "sources_30", "community_10", "signal_5", "research_3", "forecast_5", "claim_map_3", "daily_route_30" ->
            ShiftInViewProductCopy.text(this, "Rare", "Nadir")
        "active_15", "explorer_50", "sources_15", "saved_10", "early_eyes_3", "early_eyes_5", "daily_route_15" ->
            ShiftInViewProductCopy.text(this, "Uncommon", "Seyrek")
        else -> ShiftInViewProductCopy.text(this, "Common", "Yaygın")
    }

    private fun render() {
        body.removeAllViews()
        val week = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Your week", "Bu haftan"), ShiftInViewProductCopy.text(this,
            "A calm snapshot of how you used the product — not a score.", "Ürünü nasıl kullandığının sakin bir özeti — puan değil."))
        week.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "${snapshot.activeDays7} active days • ${snapshot.exploredLast7Days} developments explored • ${snapshot.uniqueSources7Days} sources",
            "${snapshot.activeDays7} aktif gün • ${snapshot.exploredLast7Days} gelişme incelendi • ${snapshot.uniqueSources7Days} kaynak")))
        ShiftInViewUi.addCard(body, week, this)

        val habits = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Knowledge habits", "Bilgi alışkanlıkların"), "")
        habits.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "${snapshot.activeDays30} active days / 30 • ${snapshot.exploredDevelopments} distinct developments • ${snapshot.uniqueSources} distinct sources • ${snapshot.savedCount} saved",
            "30 günde ${snapshot.activeDays30} aktif gün • ${snapshot.exploredDevelopments} farklı gelişme • ${snapshot.uniqueSources} farklı kaynak • ${snapshot.savedCount} kayıt")))
        habits.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "${snapshot.dailyRouteDays} Today's Route completions — on different days, with no streak requirement.",
            "${snapshot.dailyRouteDays} Bugünün Rotası tamamlaması — farklı günlerde, seri şartı olmadan."), true))
        ShiftInViewUi.addCard(body, habits, this)

        val contribution = ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "Contributions", "Katkılar"), "")
        contribution.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "${snapshot.publicPosts} Community posts • ${snapshot.readerSignals} reader signals • ${snapshot.researchRooms} Research Rooms • ${snapshot.resolvedForecasts} resolved forecasts • ${snapshot.claimMaps} Claim–Evidence Maps • ${snapshot.earlySpots} early spots",
            "${snapshot.publicPosts} Community postu • ${snapshot.readerSignals} okur sinyali • ${snapshot.researchRooms} Research Room • ${snapshot.resolvedForecasts} sonuçlandırılmış tahmin • ${snapshot.claimMaps} Claim–Evidence Map • ${snapshot.earlySpots} erken yakalama")))
        ShiftInViewUi.addCard(body, contribution, this)

        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Milestones", "Milestone'lar")))
        ShiftInViewProgressRepository.definitions.forEach { definition ->
            val value = definition.value(snapshot)
            val unlocked = value >= definition.target
            val title = if (ShiftInViewI18n.isTurkish(this)) definition.titleTr else definition.titleEn
            val description = if (ShiftInViewI18n.isTurkish(this)) definition.descriptionTr else definition.descriptionEn
            val card = ShiftInViewUi.sectionCard(this, (if (unlocked) "✓ " else "") + title, "$description\n${minOf(value, definition.target)}/${definition.target}")
            card.addView(ShiftInViewUi.pill(this, milestoneRarity(definition.id), if (unlocked) "soft" else "muted"))
            if (unlocked) {
                val isPinned = definition.id in pinned
                card.addView(ShiftInViewUi.quietButton(this, if (isPinned) ShiftInViewProductCopy.text(this, "Unpin from profile", "Profilden kaldır") else ShiftInViewProductCopy.text(this, "Pin to profile", "Profile sabitle")) {
                    val next = if (isPinned) pinned - definition.id else {
                        if (pinned.size >= 3) {
                            shiftToast(ShiftInViewProductCopy.text(this, "You can pin up to 3 milestones.", "En fazla 3 milestone sabitleyebilirsin.")); return@quietButton
                        }
                        pinned + definition.id
                    }
                    ShiftInViewSocialRepository.updatePinnedMilestones(next) { ok -> if (ok) { pinned = next; render() } else shiftToast(ShiftInViewI18n.t(this, "Could not save")) }
                })
            }
            ShiftInViewUi.addCard(body, card, this)
        }
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Open public profile", "Herkese açık profili aç")) {
            startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java))
        })
    }
}
