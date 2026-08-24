package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Query
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Small copy helper for new product-polish surfaces without silently translating source content. */
object ShiftInViewProductCopy {
    fun text(context: Context, english: String, turkish: String): String =
        if (ShiftInViewI18n.isTurkish(context)) turkish else english
}

/** Local-only query history. It improves discovery without sending extra behavioral data to the server. */
object ShiftInViewRecentSearches {
    private const val PREFS = "shiftinview_recent_searches"
    private const val KEY = "queries"
    private const val MAX = 12

    fun remember(context: Context, query: String) {
        val clean = query.trim().replace(Regex("\\s+"), " ").take(120)
        if (clean.length < 2) return
        val next = (listOf(clean) + load(context).filterNot { it.equals(clean, true) }).take(MAX)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, next.joinToString("\n")).apply()
    }

    fun load(context: Context): List<String> = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY, "").orEmpty().lineSequence().map(String::trim).filter(String::isNotBlank).take(MAX).toList()

    fun clear(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
}

class ShiftInViewDraftsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = ShiftInViewProductCopy
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            c.text(this, "Drafts", "Taslaklar"),
            c.text(this, "Continue, review or delete unfinished community posts.", "Yarım kalan topluluk paylaşımlarını sürdür, gözden geçir veya sil."),
        )
        finishShiftScreen(root)
        val uid = ShiftInViewSession.readableUid()
        if (uid == null) {
            body.addView(ShiftInViewUi.emptyState(this, c.text(this, "Sign in first", "Önce giriş yap"), c.text(this, "Drafts are private to your account.", "Taslaklar hesabına özeldir.")))
            return
        }
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        ShiftInViewFirebase.db.collection("users/$uid/postDrafts").orderBy("updatedAt", Query.Direction.DESCENDING).limit(100).get()
            .addOnSuccessListener { snap ->
                host.removeAllViews()
                if (snap.isEmpty) {
                    host.addView(ShiftInViewUi.emptyState(this, c.text(this, "No drafts", "Taslak yok"), c.text(this, "Autosaved posts will appear here.", "Otomatik kaydedilen paylaşımlar burada görünür.")))
                    return@addOnSuccessListener
                }
                snap.documents.forEach { d ->
                    val note = d.getString("note").orEmpty()
                    val clusterId = d.getString("clusterId").orEmpty()
                    val format = d.getString("format").orEmpty().ifBlank { "discussion" }
                    val updated = d.getTimestamp("updatedAt")
                    val card = ShiftInViewUi.sectionCard(this, note.take(120).ifBlank { c.text(this, "Untitled draft", "Başlıksız taslak") }, "$format • ${ShiftInViewUi.relativeTime(this, updated?.toDate()?.time)}")
                    val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    row.addView(ShiftInViewUi.quietButton(this, c.text(this, "Continue", "Devam et")) {
                        if (clusterId.isBlank()) shiftToast(c.text(this, "This draft needs a development before publishing.", "Bu taslağın yayımlanmadan önce bir gelişmeye bağlanması gerekiyor."))
                        else startActivity(Intent(this, ShiftInViewShareToProfileActivity::class.java).putExtra("clusterId", clusterId))
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    row.addView(ShiftInViewUi.quietButton(this, c.text(this, "Delete", "Sil")) {
                        AlertDialog.Builder(this).setTitle(c.text(this, "Delete draft?", "Taslak silinsin mi?"))
                            .setNegativeButton(c.text(this, "Cancel", "İptal"), null)
                            .setPositiveButton(c.text(this, "Delete", "Sil")) { _, _ -> ShiftInViewSocialRepository.deleteDraft(d.id) { recreate() } }.show()
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    card.addView(row)
                    ShiftInViewUi.addCard(host, card, this)
                }
            }
            .addOnFailureListener { host.addView(ShiftInViewUi.bodyText(this, c.text(this, "Could not load drafts.", "Taslaklar yüklenemedi."), true)) }
    }
}

class ShiftInViewProfileTimelineActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = ShiftInViewProductCopy
        val targetUid = intent.getStringExtra("profileUid").orEmpty().ifBlank { ShiftInViewSession.readableUid().orEmpty() }
        val (root, body) = ShiftInViewUi.detailScreen(this, c.text(this, "Activity & contributions", "Aktivite ve katkılar"), c.text(this, "A chronological view of public posts and reader-created technology signals.", "Herkese açık paylaşımlar ve okuyucu teknoloji sinyallerinin kronolojik görünümü."))
        finishShiftScreen(root)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        if (targetUid.isBlank()) { host.addView(ShiftInViewUi.bodyText(this, c.text(this, "Sign in first.", "Önce giriş yap."), true)); return }
        ShiftInViewSocialRepository.loadSharesForProfile(targetUid) { shares ->
            ShiftInViewReaderSignalRepository.loadByOwner(targetUid) { signals ->
                data class Row(val seconds: Long, val kind: String, val title: String, val subtitle: String, val id: String, val clusterId: String = "")
                val rows = shares.map { Row(it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L, "post", it.title, it.note, it.id, it.clusterId) } +
                    signals.map { Row(it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L, "signal", it.title, it.summary, it.id) }
                host.removeAllViews()
                if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, c.text(this, "No public activity yet", "Henüz herkese açık aktivite yok"), c.text(this, "Public contributions will appear here.", "Herkese açık katkılar burada görünür.")))
                rows.sortedByDescending { it.seconds }.take(100).forEach { row ->
                    val kind = if (row.kind == "post") c.text(this, "Community post", "Topluluk paylaşımı") else c.text(this, "Technology signal", "Teknoloji sinyali")
                    val card = ShiftInViewUi.sectionCard(this, row.title, "$kind • ${ShiftInViewUi.relativeTime(this, row.seconds * 1000L)}")
                    if (row.subtitle.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this, row.subtitle.take(420)))
                    card.setOnClickListener {
                        if (row.kind == "signal") startActivity(Intent(this, ShiftInViewReaderSignalDetailActivity::class.java).putExtra("signalId", row.id))
                        else startActivity(Intent(this, ShiftInViewPostDiscussionActivity::class.java).putExtra("shareId", row.id).putExtra("title", row.title))
                    }
                    ShiftInViewUi.addCard(host, card, this)
                }
            }
        }
    }
}

class ShiftInViewWalkthroughActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val c = ShiftInViewProductCopy
        val (root, body) = ShiftInViewUi.detailScreen(this, c.text(this, "How ShiftInView works", "ShiftInView nasıl çalışır"), c.text(this, "A one-minute guide to the parts that make ShiftInView different.", "ShiftInView'i farklı yapan bölümlere bir dakikalık rehber."))
        finishShiftScreen(root)
        val steps = listOf(
            Triple(c.text(this,"1 · How strong is it? · Signal Score","1 · Ne kadar güçlü? · Signal Score"), c.text(this,"Evidence quality, source independence and material change—not likes—drive the score.","Puanı beğeniler değil; kanıt kalitesi, kaynak bağımsızlığı ve anlamlı değişim belirler."), "signal"),
            Triple(c.text(this,"2 · Why it matters","2 · Neden önemli"), c.text(this,"Each development separates what happened, why it matters, what changed and what to watch next.","Her gelişme ne olduğunu, neden önemli olduğunu, neyin değiştiğini ve sırada neyi izlemeniz gerektiğini ayırır."), "why"),
            Triple(c.text(this,"3 · Community ≠ evidence","3 · Topluluk ≠ kanıt"), c.text(this,"Comments, Useful and ratings show reader context, but popularity never turns into evidence quality.","Yorumlar, Useful ve puanlar okuyucu bağlamını gösterir; popülerlik hiçbir zaman kanıt kalitesine dönüşmez."), "community"),
            Triple(c.text(this,"4 · Go deeper when you need to","4 · Gerektiğinde derine in"), c.text(this,"Research Rooms, claim/evidence maps and forecasts are optional tools for deeper work—not requirements for reading the feed.","Research Rooms, iddia/kanıt haritaları ve tahminler daha derin çalışma için isteğe bağlı araçlardır; akışı okumak için zorunlu değildir."), "research"),
            Triple(c.text(this,"5 · Save, watch, return","5 · Kaydet, izle, geri dön"), c.text(this,"Use Library, Watchlists, alerts, material changes and Catch Me Up so important developments return when they matter.","Library, Watchlists, uyarılar, anlamlı değişiklikler ve Catch Me Up ile önemli gelişmeler gerektiğinde yeniden karşına gelir."), "watch"),
        )
        steps.forEach { (title, subtitle, tone) ->
            val card = ShiftInViewUi.sectionCard(this, title, subtitle)
            card.addView(ShiftInViewUi.pill(this, if (tone == "community") c.text(this,"Social context","Sosyal bağlam") else c.text(this,"Product guide","Ürün rehberi"), if (tone == "community") "neutral" else "accent"))
            ShiftInViewUi.addCard(body, card, this)
        }
    }
}

/** Offline pack stores ShiftInView metadata/summaries only; it never copies full publisher articles. */
object ShiftInViewOfflinePackRepository {
    const val MODE_SAVED = "saved"
    const val MODE_FOR_YOU = "for_you"
    const val MODE_FOLLOWING = "following"
    data class Meta(val mode: String = MODE_SAVED, val generatedAt: Long = 0L)

    private fun fileKey(): String = ShiftInViewSession.readableUid().orEmpty().ifBlank { "preview" }.replace(Regex("[^A-Za-z0-9._-]"), "_").take(96)
    fun file(context: Context) = File(context.filesDir, "shiftinview-offline-pack-${fileKey()}.json")
    private fun jsonArray(values: List<String>): JSONArray = JSONArray().apply { values.forEach { put(it) } }

    fun build(context: Context, mode: String = MODE_SAVED, done: (Boolean, Int) -> Unit) {
        val safeMode = mode.takeIf { it in setOf(MODE_SAVED, MODE_FOR_YOU, MODE_FOLLOWING) } ?: MODE_SAVED
        ShiftInViewLibraryRepository.loadSaved { saved ->
            fun write(extra: List<ShiftInViewRankedCluster>) {
                val json = JSONObject().put("generatedAt", System.currentTimeMillis()).put("mode", safeMode).put("items", JSONArray())
                val array = json.getJSONArray("items")
                val seen = linkedSetOf<String>()
                saved.take(60).forEach { item ->
                    if (seen.add(item.clusterId)) array.put(JSONObject()
                        .put("clusterId", item.clusterId).put("title", item.title).put("eventType", item.eventType)
                        .put("signalScore", item.signalScore).put("note", item.note).put("topics", jsonArray(item.topics))
                        .put("entities", jsonArray(item.entities)).put("materialChange", item.lastMaterialChangeSummary)
                        .put("summary", "").put("sources", JSONArray()).put("origin", "saved"))
                }
                extra.forEach { row ->
                    val cluster = row.cluster
                    if (seen.size >= 80 || !seen.add(cluster.id)) return@forEach
                    array.put(JSONObject()
                        .put("clusterId", cluster.id).put("title", cluster.title).put("eventType", cluster.eventType)
                        .put("signalScore", cluster.signalScore).put("note", "").put("topics", jsonArray(cluster.topics))
                        .put("entities", jsonArray(cluster.entities)).put("materialChange", cluster.lastMaterialChangeSummary)
                        .put("summary", cluster.summary).put("sources", jsonArray(cluster.sourceNames)).put("origin", safeMode))
                }
                runCatching { file(context).writeText(json.toString()) }
                    .onSuccess { done(true, array.length()) }.onFailure { done(false, 0) }
            }
            when (safeMode) {
                MODE_FOR_YOU -> ShiftInViewProductRepository.loadPersonalizedClusters(50) { write(it) }
                MODE_FOLLOWING -> ShiftInViewProductRepository.loadFollowingClusters(50) { write(it) }
                else -> write(emptyList())
            }
        }
    }

    fun read(context: Context): List<JSONObject> = runCatching {
        val root = JSONObject(file(context).readText()); val a = root.getJSONArray("items")
        (0 until a.length()).map { a.getJSONObject(it) }
    }.getOrDefault(emptyList())
    fun meta(context: Context): Meta = runCatching {
        val root = JSONObject(file(context).readText()); Meta(root.optString("mode", MODE_SAVED), root.optLong("generatedAt", 0L))
    }.getOrDefault(Meta())
    fun clear(context: Context) { runCatching { file(context).delete() } }
}

class ShiftInViewOfflinePackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    private fun render() {
        val c = ShiftInViewProductCopy
        val (root, body) = ShiftInViewUi.detailScreen(this, c.text(this,"Offline Shift Pack","Çevrimdışı Shift Paketi"), c.text(this,"Prepare a lightweight ShiftInView snapshot for flights, commutes or weak connections. Choose Saved only, or add For You / Following context. Full publisher articles are not copied.","Uçuş, yolculuk veya zayıf bağlantılar için hafif bir ShiftInView paketi hazırla. Yalnız Saved seçebilir veya Sana Özel / Takip bağlamını ekleyebilirsin. Yayıncıların tam makaleleri kopyalanmaz."))
        finishShiftScreen(root)
        val existing = ShiftInViewOfflinePackRepository.read(this)
        val meta = ShiftInViewOfflinePackRepository.meta(this)
        val modeLabel = when (meta.mode) {
            ShiftInViewOfflinePackRepository.MODE_FOR_YOU -> c.text(this,"Saved + For You","Saved + Sana Özel")
            ShiftInViewOfflinePackRepository.MODE_FOLLOWING -> c.text(this,"Saved + Following","Saved + Takip")
            else -> c.text(this,"Saved only","Yalnız Saved")
        }
        body.addView(ShiftInViewUi.sectionCard(this, c.text(this,"Current pack","Mevcut paket"), c.text(this,"${existing.size} ShiftInView items available offline • $modeLabel","${existing.size} ShiftInView öğesi çevrimdışı kullanılabilir • $modeLabel")))
        body.addView(ShiftInViewUi.section(this, c.text(this,"Prepare for offline","Çevrimdışı kullanım için hazırla")))
        body.addView(ShiftInViewUi.button(this, c.text(this,"Saved only","Yalnız Saved")) { buildMode(ShiftInViewOfflinePackRepository.MODE_SAVED) })
        body.addView(ShiftInViewUi.quietButton(this, c.text(this,"Saved + For You","Saved + Sana Özel")) { buildMode(ShiftInViewOfflinePackRepository.MODE_FOR_YOU) })
        body.addView(ShiftInViewUi.quietButton(this, c.text(this,"Saved + Following","Saved + Takip")) { buildMode(ShiftInViewOfflinePackRepository.MODE_FOLLOWING) })
        body.addView(ShiftInViewUi.quietButton(this, c.text(this,"Clear offline pack","Çevrimdışı paketi temizle")) { ShiftInViewOfflinePackRepository.clear(this); recreate() })
        body.addView(ShiftInViewUi.section(this, c.text(this,"Offline items","Çevrimdışı öğeler")))
        if (existing.isEmpty()) body.addView(ShiftInViewUi.bodyText(this, c.text(this,"Build a pack from your Saved library.","Saved kitaplığından bir paket oluştur."), true))
        existing.take(80).forEach { item ->
            val card = ShiftInViewUi.sectionCard(this, item.optString("title"), "${item.optString("eventType")} • ${item.optDouble("signalScore").toInt()}")
            val note = item.optString("note").ifBlank { item.optString("materialChange") }.ifBlank { item.optString("summary") }
            if (note.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this, note.take(360)))
            ShiftInViewUi.addCard(body, card, this)
        }
    }

    private fun buildMode(mode: String) {
        val c = ShiftInViewProductCopy
        ShiftInViewOfflinePackRepository.build(this, mode) { ok, count ->
            shiftToast(if (ok) c.text(this,"Offline pack updated: $count items.","Çevrimdışı paket güncellendi: $count öğe.") else c.text(this,"Could not build offline pack.","Çevrimdışı paket oluşturulamadı."))
            if (ok) recreate()
        }
    }
}
