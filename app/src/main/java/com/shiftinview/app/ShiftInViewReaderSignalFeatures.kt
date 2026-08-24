package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.UUID

/** First-class reader-created technology signals retained from the earliest product specification. */
data class ShiftInViewReaderSignal(
    val id: String,
    val ownerUid: String,
    val title: String,
    val summary: String,
    val sourceUrl: String,
    val category: String,
    val timeHorizon: String,
    val expectedImpact: String,
    val opportunityRisk: String,
    val authorName: String = "Reader",
    val authorHandle: String = "",
    val authorAvatarUrl: String = "",
    val commentCount: Long = 0L,
    val reactionCount: Long = 0L,
    val assessmentCount: Long = 0L,
    val importanceAvg: Double = 0.0,
    val credibilityAvg: Double = 0.0,
    val status: String = "active",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

object ShiftInViewReaderSignalRepository {
    private val db get() = ShiftInViewFirebase.db
    private val functions get() = ShiftInViewFirebase.functions
    private fun uid() = ShiftInViewSession.readableUid()
    private fun now() = Timestamp.now()

    fun save(signal: ShiftInViewReaderSignal, done: (Boolean, String) -> Unit) {
        val userId = uid() ?: return done(false, "")
        val id = signal.id.ifBlank { UUID.randomUUID().toString() }
        if (!ShiftInViewSession.isPreview()) {
            functions.getHttpsCallable("shiftInViewSaveReaderSignal").call(mapOf(
                "signalId" to signal.id,
                "title" to signal.title,
                "summary" to signal.summary,
                "sourceUrl" to signal.sourceUrl,
                "category" to signal.category,
                "timeHorizon" to signal.timeHorizon,
                "expectedImpact" to signal.expectedImpact,
                "opportunityRisk" to signal.opportunityRisk,
            )).addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                done(true, data?.get("signalId")?.toString().orEmpty().ifBlank { id })
            }.addOnFailureListener { done(false, "") }
            return
        }
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            val ref = db.document("readerSignals/$id")
            ref.get().addOnCompleteListener { previous ->
                val old = previous.result
                val stats = old?.get("socialStats") ?: mapOf(
                    "commentCount" to 0L, "reactionCount" to 0L, "assessmentCount" to 0L,
                    "importanceSum" to 0.0, "credibilitySum" to 0.0, "importanceAvg" to 0.0, "credibilityAvg" to 0.0,
                )
                ref.set(mapOf(
                    "ownerUid" to userId,
                    "title" to signal.title.trim().take(140),
                    "summary" to signal.summary.trim().take(1600),
                    "sourceUrl" to signal.sourceUrl.trim().take(600),
                    "category" to signal.category.trim().take(60),
                    "timeHorizon" to signal.timeHorizon.trim().take(80),
                    "expectedImpact" to signal.expectedImpact.trim().take(1200),
                    "opportunityRisk" to signal.opportunityRisk.trim().take(1200),
                    "authorName" to (profile?.displayName ?: "Preview Reader"),
                    "authorHandle" to (profile?.handle ?: "previewreader"),
                    "authorAvatarUrl" to (profile?.avatarUrl ?: ""),
                    "socialStats" to stats,
                    "status" to "active",
                    "createdAt" to (old?.getTimestamp("createdAt") ?: now()),
                    "updatedAt" to now(),
                ), SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful, id) }
            }
        }
    }

    fun loadAll(done: (List<ShiftInViewReaderSignal>) -> Unit) {
        db.collection("readerSignals").orderBy("updatedAt", Query.Direction.DESCENDING).limit(150).get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::fromDoc).filter { it.status == "active" }) }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadByOwner(ownerUid: String, done: (List<ShiftInViewReaderSignal>) -> Unit) {
        if (ownerUid.isBlank()) return done(emptyList())
        db.collection("readerSignals").whereEqualTo("ownerUid", ownerUid).limit(100).get()
            .addOnSuccessListener { snap ->
                done(snap.documents.map(::fromDoc).filter { it.status == "active" }.sortedByDescending { it.updatedAt?.seconds ?: 0L })
            }.addOnFailureListener { done(emptyList()) }
    }

    fun loadOne(signalId: String, done: (ShiftInViewReaderSignal?) -> Unit) {
        if (signalId.isBlank()) return done(null)
        db.document("readerSignals/$signalId").get().addOnSuccessListener { done(it.takeIf(DocumentSnapshot::exists)?.let(::fromDoc)) }
            .addOnFailureListener { done(null) }
    }

    fun delete(signalId: String, done: (Boolean) -> Unit = {}) {
        if (ShiftInViewSession.isPreview()) {
            db.document("readerSignals/$signalId").delete().addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        functions.getHttpsCallable("shiftInViewDeleteReaderSignal").call(mapOf("signalId" to signalId))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun loadComments(signalId: String, done: (List<ShiftInViewPostComment>) -> Unit) =
        loadCommentsPage(signalId, null, 80) { rows, _ -> done(rows) }

    fun loadCommentsPage(
        signalId: String,
        cursor: ShiftInViewCommentCursor? = null,
        limit: Long = 60,
        mode: ShiftInViewCommentSortPolicy.Mode = ShiftInViewCommentSortPolicy.Mode.NEWEST,
        done: (List<ShiftInViewPostComment>, ShiftInViewCommentCursor?) -> Unit,
    ) {
        val effectiveMode = if (ShiftInViewSession.isPreview()) ShiftInViewCommentSortPolicy.Mode.NEWEST else mode
        var query: Query = if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST) {
            db.collection("readerSignals/$signalId/comments")
                .orderBy("communityQualityScore", Query.Direction.DESCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
        } else {
            db.collection("readerSignals/$signalId/comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
        }
        if (cursor != null) query = if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST) query.startAfter(cursor.qualityScore, cursor.createdAt, cursor.id) else query.startAfter(cursor.createdAt, cursor.id)
        val bounded = limit.coerceIn(20, 100)
        query.limit(bounded).get().addOnSuccessListener { snap ->
            val rows = snap.documents.map(::commentFromDoc)
            val last = snap.documents.lastOrNull()
            val next = last?.getTimestamp("createdAt")?.let { ts -> ShiftInViewCommentCursor(ts, last.id, last.getDouble("communityQualityScore") ?: 50.0) }
                ?.takeIf { snap.documents.size.toLong() >= bounded }
            done(rows, next)
        }.addOnFailureListener {
            if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST && cursor == null) loadCommentsPage(signalId, null, limit, ShiftInViewCommentSortPolicy.Mode.NEWEST, done)
            else done(emptyList(), null)
        }
    }

    fun createComment(signalId: String, text: String, parentCommentId: String = "", replyToHandle: String = "", done: (Boolean) -> Unit) {
        val userId = uid() ?: return done(false)
        val clean = text.trim().take(1200)
        if (clean.isBlank()) return done(false)
        if (!ShiftInViewSession.isPreview()) {
            functions.getHttpsCallable("shiftInViewCreateReaderSignalComment").call(mapOf(
                "signalId" to signalId, "text" to clean, "parentCommentId" to parentCommentId, "replyToHandle" to replyToHandle,
            )).addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
            return
        }
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            val id = UUID.randomUUID().toString()
            db.document("readerSignals/$signalId/comments/$id").set(mapOf(
                "authorUid" to userId, "authorName" to (profile?.displayName ?: "Preview Reader"),
                "authorHandle" to (profile?.handle ?: "previewreader"), "authorAvatarUrl" to (profile?.avatarUrl ?: ""),
                "text" to clean, "parentCommentId" to parentCommentId, "replyToHandle" to replyToHandle,
                "likeCount" to 0L, "reactionCounts" to emptyMap<String, Long>(), "replyCount" to 0L, "communityQualityScore" to 50.0, "status" to "active", "createdAt" to now(), "updatedAt" to now(),
            )).addOnCompleteListener { done(it.isSuccessful) }
        }
    }

    fun editComment(signalId: String, commentId: String, text: String, done: (Boolean) -> Unit) {
        val clean = text.trim().take(1200)
        if (clean.isBlank()) return done(false)
        if (ShiftInViewSession.isPreview()) {
            db.document("readerSignals/$signalId/comments/$commentId").set(mapOf("text" to clean, "edited" to true, "updatedAt" to now()), SetOptions.merge())
                .addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        functions.getHttpsCallable("shiftInViewEditReaderSignalComment").call(mapOf("signalId" to signalId, "commentId" to commentId, "text" to clean))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun deleteComment(signalId: String, commentId: String, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            db.document("readerSignals/$signalId/comments/$commentId").delete().addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        functions.getHttpsCallable("shiftInViewDeleteReaderSignalComment").call(mapOf("signalId" to signalId, "commentId" to commentId))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun isCommentLiked(signalId: String, commentId: String, done: (Boolean) -> Unit) =
        isCommentReactionSelected(signalId, commentId, "useful", done)

    fun isCommentReactionSelected(signalId: String, commentId: String, reaction: String, done: (Boolean) -> Unit) {
        val userId = uid() ?: return done(false)
        val normalized = normalizeCommentReaction(reaction)
        val id = readerCommentReactionId(userId, signalId, commentId, normalized)
        db.document("readerSignalCommentLikes/$id").get().addOnSuccessListener { done(it.exists()) }.addOnFailureListener { done(false) }
    }

    fun toggleCommentLike(signalId: String, commentId: String, done: (Boolean, Boolean, Long) -> Unit) =
        toggleCommentReaction(signalId, commentId, "useful", done)

    fun toggleCommentReaction(signalId: String, commentId: String, reaction: String, done: (Boolean, Boolean, Long) -> Unit) {
        val userId = uid() ?: return done(false, false, 0L)
        val normalized = normalizeCommentReaction(reaction)
        if (ShiftInViewSession.isPreview()) {
            val id = readerCommentReactionId(userId, signalId, commentId, normalized)
            val likeRef = db.document("readerSignalCommentLikes/$id")
            val opposite = oppositeQualityReaction(normalized)
            val oppositeRef = opposite?.let { db.document("readerSignalCommentLikes/${readerCommentReactionId(userId, signalId, commentId, it)}") }
            val commentRef = db.document("readerSignals/$signalId/comments/$commentId")
            likeRef.get().addOnSuccessListener { selected ->
                val continueWithComment: (Boolean) -> Unit = { oppositeSelected ->
                    commentRef.get().addOnSuccessListener { comment ->
                        val counts = longMap(comment.get("reactionCounts")).toMutableMap()
                        val legacyUseful = (comment.getLong("likeCount") ?: 0L).coerceAtLeast(0L)
                        if (!counts.containsKey("useful")) counts["useful"] = legacyUseful
                        val current = (counts[normalized] ?: 0L).coerceAtLeast(0L)
                        val active = !selected.exists()
                        val next = (current + if (active) 1L else -1L).coerceAtLeast(0L)
                        counts[normalized] = next
                        if (active) {
                            likeRef.set(mapOf("uid" to userId, "signalId" to signalId, "commentId" to commentId, "reaction" to normalized, "createdAt" to now()))
                            if (oppositeSelected && opposite != null && oppositeRef != null) {
                                oppositeRef.delete()
                                counts[opposite] = ((counts[opposite] ?: 0L) - 1L).coerceAtLeast(0L)
                            }
                        } else likeRef.delete()
                        commentRef.set(mapOf("reactionCounts" to counts, "likeCount" to (counts["useful"] ?: 0L), "updatedAt" to now()), SetOptions.merge())
                            .addOnCompleteListener { done(it.isSuccessful, active, next) }
                    }
                }
                if (oppositeRef == null) continueWithComment(false)
                else oppositeRef.get().addOnSuccessListener { continueWithComment(it.exists()) }.addOnFailureListener { continueWithComment(false) }
            }; return
        }
        functions.getHttpsCallable("shiftInViewToggleReaderSignalCommentLike").call(mapOf("signalId" to signalId, "commentId" to commentId, "reaction" to normalized))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *> ?: emptyMap<Any, Any>()
                done(true, data["reacted"] == true || data["liked"] == true, (data["count"] as? Number)?.toLong() ?: 0L)
            }.addOnFailureListener { done(false, false, 0L) }
    }

    private fun normalizeCommentReaction(value: String): String = when (value.trim().lowercase()) {
        "not_useful", "insightful", "curious", "idea", "needs_evidence" -> value.trim().lowercase()
        else -> "useful"
    }

    private fun oppositeQualityReaction(value: String): String? = when (value) {
        "useful" -> "not_useful"
        "not_useful" -> "useful"
        else -> null
    }

    private fun readerCommentReactionId(uid: String, signalId: String, commentId: String, reaction: String): String =
        if (reaction == "useful") "${uid}_${signalId}_${commentId}" else "${uid}_${signalId}_${commentId}_${reaction}"

    private fun longMap(value: Any?): Map<String, Long> =
        (value as? Map<*, *>)?.mapNotNull { (key, raw) ->
            val name = key?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            name to ((raw as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
        }?.toMap() ?: emptyMap()

    fun isReacted(signalId: String, done: (Boolean) -> Unit) {
        val userId = uid() ?: return done(false)
        db.document("readerSignalReactions/${userId}_$signalId").get().addOnSuccessListener { done(it.exists()) }.addOnFailureListener { done(false) }
    }

    fun toggleReaction(signalId: String, done: (Boolean, Boolean, Long) -> Unit) {
        val userId = uid() ?: return done(false, false, 0L)
        if (ShiftInViewSession.isPreview()) {
            val reactionRef = db.document("readerSignalReactions/${userId}_$signalId")
            val signalRef = db.document("readerSignals/$signalId")
            reactionRef.get().addOnSuccessListener { reaction ->
                signalRef.get().addOnSuccessListener { signal ->
                    val stats = (signal.get("socialStats") as? Map<*, *>)?.mapKeys { it.key.toString() }?.toMutableMap() ?: mutableMapOf()
                    val old = (stats["reactionCount"] as? Number)?.toLong() ?: 0L
                    val reacted = !reaction.exists(); val count = (old + if (reacted) 1 else -1).coerceAtLeast(0L)
                    if (reacted) reactionRef.set(mapOf("uid" to userId, "signalId" to signalId, "reaction" to "useful", "createdAt" to now())) else reactionRef.delete()
                    stats["reactionCount"] = count
                    signalRef.set(mapOf("socialStats" to stats, "updatedAt" to now()), SetOptions.merge()).addOnCompleteListener { done(true, reacted, count) }
                }
            }; return
        }
        functions.getHttpsCallable("shiftInViewToggleReaderSignalReaction").call(mapOf("signalId" to signalId))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *> ?: emptyMap<Any, Any>()
                done(true, data["reacted"] == true, (data["count"] as? Number)?.toLong() ?: 0L)
            }.addOnFailureListener { done(false, false, 0L) }
    }

    fun setAssessment(signalId: String, importance: Int, credibility: Int, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) return done(true)
        functions.getHttpsCallable("shiftInViewSetReaderSignalAssessment").call(mapOf("signalId" to signalId, "importance" to importance, "credibility" to credibility))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun isSaved(signalId: String, done: (Boolean) -> Unit) {
        val userId = uid() ?: return done(false)
        db.document("users/$userId/savedReaderSignals/$signalId").get().addOnSuccessListener { done(it.exists()) }.addOnFailureListener { done(false) }
    }

    fun toggleSaved(signalId: String, done: (Boolean, Boolean) -> Unit) {
        val userId = uid() ?: return done(false, false)
        val ref = db.document("users/$userId/savedReaderSignals/$signalId")
        ref.get().addOnSuccessListener { snap ->
            if (snap.exists()) ref.delete().addOnCompleteListener { done(it.isSuccessful, false) }
            else ref.set(mapOf("signalId" to signalId, "savedAt" to now())).addOnCompleteListener { done(it.isSuccessful, true) }
        }.addOnFailureListener { done(false, false) }
    }

    fun loadSavedIds(done: (Set<String>) -> Unit) {
        val userId = uid() ?: return done(emptySet())
        db.collection("users/$userId/savedReaderSignals").limit(250).get().addOnSuccessListener { snap -> done(snap.documents.map { it.id }.toSet()) }
            .addOnFailureListener { done(emptySet()) }
    }

    private fun fromDoc(d: DocumentSnapshot): ShiftInViewReaderSignal {
        val stats = d.get("socialStats") as? Map<*, *> ?: emptyMap<Any, Any>()
        return ShiftInViewReaderSignal(
            id = d.id, ownerUid = d.getString("ownerUid").orEmpty(), title = d.getString("title").orEmpty(), summary = d.getString("summary").orEmpty(),
            sourceUrl = d.getString("sourceUrl").orEmpty(), category = d.getString("category").orEmpty(), timeHorizon = d.getString("timeHorizon").orEmpty(),
            expectedImpact = d.getString("expectedImpact").orEmpty(), opportunityRisk = d.getString("opportunityRisk").orEmpty(), authorName = d.getString("authorName") ?: "Reader",
            authorHandle = d.getString("authorHandle").orEmpty(), authorAvatarUrl = d.getString("authorAvatarUrl").orEmpty(),
            commentCount = (stats["commentCount"] as? Number)?.toLong() ?: 0L, reactionCount = (stats["reactionCount"] as? Number)?.toLong() ?: 0L,
            assessmentCount = (stats["assessmentCount"] as? Number)?.toLong() ?: 0L, importanceAvg = (stats["importanceAvg"] as? Number)?.toDouble() ?: 0.0,
            credibilityAvg = (stats["credibilityAvg"] as? Number)?.toDouble() ?: 0.0, status = d.getString("status") ?: "active",
            createdAt = d.getTimestamp("createdAt"), updatedAt = d.getTimestamp("updatedAt"),
        )
    }

    private fun commentFromDoc(d: DocumentSnapshot) = ShiftInViewPostComment(
        id = d.id, authorUid = d.getString("authorUid").orEmpty(), authorName = d.getString("authorName") ?: "Reader",
        authorHandle = d.getString("authorHandle").orEmpty(), authorAvatarUrl = d.getString("authorAvatarUrl").orEmpty(), text = d.getString("text").orEmpty(),
        parentCommentId = d.getString("parentCommentId").orEmpty(), replyToHandle = d.getString("replyToHandle").orEmpty(),
        likeCount = d.getLong("likeCount") ?: 0L, reactionCounts = longMap(d.get("reactionCounts")).toMutableMap().apply { if (!containsKey("useful") && (d.getLong("likeCount") ?: 0L) > 0L) put("useful", d.getLong("likeCount") ?: 0L) }, replyCount = d.getLong("replyCount") ?: 0L, status = d.getString("status") ?: "active",
        createdAt = d.getTimestamp("createdAt"), updatedAt = d.getTimestamp("updatedAt"),
    )
}

class ShiftInViewAuthActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val current = ShiftInViewFirebase.auth.currentUser
        val upgradeGuest = intent.getBooleanExtra("upgradeGuest", false)
        if (ShiftInViewSession.isPreview() || (current != null && !current.isAnonymous && !upgradeGuest)) { openApp(); return }

        val (root, body) = ShiftInViewUi.screen(
            this,
            ShiftInViewProductCopy.text(this, "Welcome to ShiftInView", "ShiftInView'e hoş geldin"),
            ShiftInViewProductCopy.text(this,
                "Create an account to keep a public identity across devices, or continue as a guest and decide later.",
                "Cihazlar arasında kalıcı bir profil için hesap oluşturabilir ya da misafir devam edip daha sonra karar verebilirsin."),
        )
        val experienceCard = ShiftInViewUi.sectionCard(
            this,
            ShiftInViewProductCopy.text(this, "How should ShiftInView feel?", "ShiftInView sana nasıl hissettirsin?"),
            ShiftInViewProductCopy.text(this,
                "Choose this now so the app starts at the right level of guidance. You can change it later from Reading experience.",
                "Uygulama daha ilk andan sana uygun yönlendirme düzeyinde başlasın. Sonradan Okuma deneyimi bölümünden değiştirebilirsin."),
        )
        if (!ShiftInViewExperience.hasChoice(this)) {
            experienceCard.addView(ShiftInViewUi.primaryButton(this, ShiftInViewProductCopy.text(this,
                "Show me step by step",
                "Bana adım adım göster")) {
                ShiftInViewExperience.setMode(this, ShiftInViewExperience.Mode.GUIDED, applySuggestedDefaults = true)
                recreate()
            })
            experienceCard.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this,
                "Balanced — keep it simple but show the main tools",
                "Dengeli — sade tut ama ana araçları göster")) {
                ShiftInViewExperience.setMode(this, ShiftInViewExperience.Mode.BALANCED, applySuggestedDefaults = true)
                recreate()
            })
            experienceCard.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this,
                "Show all tools",
                "Tüm araçları göster")) {
                ShiftInViewExperience.setMode(this, ShiftInViewExperience.Mode.EXPERT, applySuggestedDefaults = true)
                recreate()
            })
            experienceCard.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
                "If apps often feel crowded or unclear, Step by step is the easiest place to start. Nothing is permanently hidden.",
                "Uygulamalar sana sık sık kalabalık veya anlaşılması zor geliyorsa Adım adım en rahat başlangıçtır. Hiçbir özellik kalıcı olarak gizlenmez."), true))
        } else {
            val selected = ShiftInViewExperience.mode(this)
            experienceCard.addView(ShiftInViewUi.pill(this, ShiftInViewExperience.title(this, selected), "accent"))
            experienceCard.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Change", "Değiştir")) {
                startActivity(Intent(this, ShiftInViewReadingExperienceActivity::class.java))
            })
        }
        ShiftInViewUi.addCard(body, experienceCard, this)

        if (current == null && ShiftInViewExperience.isGuided(this)) {
            val lookFirst = ShiftInViewUi.sectionCard(
                this,
                ShiftInViewProductCopy.text(this, "Want to look around first?", "Önce biraz göz atmak ister misin?"),
                ShiftInViewProductCopy.text(this,
                    "You can start without creating a profile. Read, search, translate and save privately; create an account only when you want to join the public conversation.",
                    "Profil oluşturmadan başlayabilirsin. Oku, ara, çevir ve özel olarak kaydet; herkese açık sohbete katılmak istediğinde hesap oluştur."),
            )
            lookFirst.addView(ShiftInViewUi.primaryButton(this, ShiftInViewProductCopy.text(this, "Start as guest", "Misafir olarak başla")) {
                ShiftInViewFirebase.auth.signInAnonymously().addOnCompleteListener { task ->
                    if (task.isSuccessful) openApp()
                    else shiftToast(task.exception?.localizedMessage ?: ShiftInViewProductCopy.text(this, "Could not start guest mode.", "Misafir modu açılamadı."))
                }
            })
            ShiftInViewUi.addCard(body, lookFirst, this)
            body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Or create / sign in to an account", "Ya da hesap oluştur / giriş yap")))
        }

        if (current?.isAnonymous == true) {
            val guestCard = ShiftInViewUi.sectionCard(
                this,
                ShiftInViewProductCopy.text(this, "You are using guest mode", "Misafir modunu kullanıyorsun"),
                ShiftInViewProductCopy.text(this,
                    "Your private guest saves can stay with you when you create an account on this device.",
                    "Bu cihazda hesap oluşturduğunda misafir olarak yaptığın özel kayıtlar seninle kalabilir."),
            )
            ShiftInViewUi.addCard(body, guestCard, this)
        }
        val status = ShiftInViewUi.bodyText(this, "", true)
        body.addView(ShiftInViewUi.primaryButton(this, ShiftInViewProductCopy.text(this, "Continue with Google", "Google ile devam et")) {
            ShiftInViewGoogleSignIn.start(this, { message -> status.text = message }) { ok -> if (ok) openApp() }
        })
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Fast sign-in uses Android Credential Manager. You can still use email or guest mode.",
            "Hızlı giriş Android Credential Manager kullanır. İstersen e-posta veya misafir modu da kullanabilirsin."), true))
        val email = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewAuthActivity, "Email"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val password = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewAuthActivity, "Password"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        body.addView(email); body.addView(password); body.addView(status)
        body.addView(ShiftInViewUi.button(this, ShiftInViewProductCopy.text(this, "Sign in", "Giriş yap")) {
            authenticate(email.text.toString(), password.text.toString(), create = false, status = status)
        })
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Create account", "Ücretsiz hesap oluştur")) {
            authenticate(email.text.toString(), password.text.toString(), create = true, status = status)
        })
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Forgot password", "Şifremi unuttum")) {
            val address = email.text.toString().trim()
            if (address.isBlank()) { status.text = ShiftInViewProductCopy.text(this, "Enter your email first.", "Önce e-posta adresini yaz."); return@quietButton }
            ShiftInViewFirebase.auth.sendPasswordResetEmail(address).addOnCompleteListener {
                status.text = ShiftInViewProductCopy.text(this,
                    if (it.isSuccessful) "Password reset email sent." else "Could not send reset email.",
                    if (it.isSuccessful) "Şifre yenileme e-postası gönderildi." else "Şifre yenileme e-postası gönderilemedi.")
            }
        })
        if (current == null && !ShiftInViewExperience.isGuided(this)) {
            body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Or", "Ya da")))
            body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Continue as guest", "Misafir devam et")) {
                status.text = ShiftInViewProductCopy.text(this, "Starting guest mode…", "Misafir modu açılıyor…")
                ShiftInViewFirebase.auth.signInAnonymously().addOnCompleteListener { task ->
                    if (task.isSuccessful) openApp()
                    else status.text = task.exception?.localizedMessage ?: ShiftInViewProductCopy.text(this, "Could not start guest mode.", "Misafir modu açılamadı.")
                }
            })
            body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
                "Guest mode is for reading first: browse, search, translate, save privately and use Catch Me Up. Public posts, comments, follows and shared research ask you to create an account when you need them.",
                "Misafir modu önce okumak içindir: keşfet, ara, çevir, özel olarak kaydet ve Catch Me Up kullan. Herkese açık post, yorum, takip ve ortak araştırma gerektiğinde hesap oluşturman istenir."), true))
        }
        finishShiftScreen(root)
    }

    private fun authenticate(email: String, password: String, create: Boolean, status: TextView) {
        val address = email.trim()
        if (address.isBlank() || password.length < 6) {
            status.text = ShiftInViewProductCopy.text(this, "Use a valid email and a password of at least 6 characters.", "Geçerli bir e-posta ve en az 6 karakterlik şifre kullan.")
            return
        }
        status.text = ShiftInViewProductCopy.text(this, if (create) "Creating account…" else "Signing in…", if (create) "Hesap oluşturuluyor…" else "Giriş yapılıyor…")
        val current = ShiftInViewFirebase.auth.currentUser
        val task = if (create && current?.isAnonymous == true) {
            val credential = com.google.firebase.auth.EmailAuthProvider.getCredential(address, password)
            current.linkWithCredential(credential)
        } else if (create) {
            ShiftInViewFirebase.auth.createUserWithEmailAndPassword(address, password)
        } else {
            // Signing into an existing account from guest mode intentionally switches accounts.
            ShiftInViewFirebase.auth.signInWithEmailAndPassword(address, password)
        }
        task.addOnCompleteListener {
            if (it.isSuccessful) openApp()
            else status.text = it.exception?.localizedMessage ?: ShiftInViewProductCopy.text(this, "Authentication failed.", "Giriş işlemi tamamlanamadı.")
        }
    }

    private fun openApp() {
        startActivity(Intent(this, ShiftInViewMainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

class ShiftInViewReaderSignalsActivity : Activity() {
    private var mode = "all"
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        val (root, body) = ShiftInViewUi.detailScreen(this, "Reader signals", "Reader-created technology signals are social contributions, not verified ShiftInView intelligence.")
        finishShiftScreen(root)
        body.addView(ShiftInViewUi.button(this, "Create technology signal") { startActivity(Intent(this, ShiftInViewSignalComposerActivity::class.java)) })
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("all" to "All", "mine" to "Mine", "saved" to "Saved").forEach { (key, label) ->
            tabs.addView(ShiftInViewUi.quietButton(this, if (mode == key) "• $label" else label) { mode = key; render() }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        body.addView(tabs)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; body.addView(host)
        ShiftInViewReaderSignalRepository.loadAll { all ->
            ShiftInViewReaderSignalRepository.loadSavedIds { saved ->
                val me = ShiftInViewSession.readableUid()
                val rows = when (mode) { "mine" -> all.filter { it.ownerUid == me }; "saved" -> all.filter { it.id in saved }; else -> all }
                host.removeAllViews()
                if (rows.isEmpty()) host.addView(ShiftInViewUi.emptyState(this, "No reader signals here yet", "Create or save a structured signal to build this view."))
                rows.forEach { signal ->
                    val byline = buildString { append(signal.category.ifBlank { "Technology" }); if (signal.timeHorizon.isNotBlank()) append(" • ${signal.timeHorizon}"); append(" • ${signal.authorName}"); if (signal.authorHandle.isNotBlank()) append(" @${signal.authorHandle}") }
                    val card = ShiftInViewUi.sectionCard(this, signal.title, byline)
                    card.addView(ShiftInViewUi.bodyText(this, signal.summary))
                    card.addView(ShiftInViewUi.bodyText(this, "${signal.reactionCount} useful • ${signal.commentCount} comments • ${signal.assessmentCount} ratings", true))
                    card.setOnClickListener { startActivity(Intent(this, ShiftInViewReaderSignalDetailActivity::class.java).putExtra("signalId", signal.id)) }
                    if (signal.ownerUid == me) {
                        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                        actions.addView(ShiftInViewUi.quietButton(this, "Edit") { startActivity(Intent(this, ShiftInViewSignalComposerActivity::class.java).putExtra("signalId", signal.id)) }, LinearLayout.LayoutParams(0, -2, 1f))
                        actions.addView(ShiftInViewUi.quietButton(this, "Delete") { confirmDelete(signal) }, LinearLayout.LayoutParams(0, -2, 1f))
                        card.addView(actions)
                    }
                    ShiftInViewUi.addCard(host, card, this)
                }
            }
        }
    }

    private fun confirmDelete(signal: ShiftInViewReaderSignal) {
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Delete signal?"))
            .setMessage(ShiftInViewI18n.t(this, "This removes the signal and its discussion."))
            .setPositiveButton(ShiftInViewI18n.t(this, "Delete")) { _, _ -> ShiftInViewReaderSignalRepository.delete(signal.id) { if (it) render() } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}

class ShiftInViewSignalComposerActivity : Activity() {
    private var existing: ShiftInViewReaderSignal? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(this, "Technology signal", "Structure what changed, where it came from, when it matters and what it could change.")
        finishShiftScreen(root)
        val title = field("Title"); val summary = field("Summary", true); val source = field("Source URL")
        val category = field("Category / sector"); val horizon = field("Time horizon"); val impact = field("Expected impact", true); val risk = field("Opportunity / risk", true)
        listOf(title, summary, source, category, horizon, impact, risk).forEach(body::addView)
        body.addView(ShiftInViewUi.bodyText(this, "Reader signals are clearly labeled as community contributions and never enter the server-owned Signal Score as evidence.", true))
        body.addView(ShiftInViewUi.button(this, "Publish signal") {
            if (title.text.isBlank() || summary.text.isBlank()) { shiftToast(ShiftInViewI18n.t(this, "Title and summary are required.")); return@button }
            val url = source.text.toString().trim()
            if (url.isNotBlank() && ShiftInViewUrlPolicy.safeExternalUri(url) == null) { shiftToast(ShiftInViewI18n.t(this, "Use a valid http/https source URL.")); return@button }
            val signal = ShiftInViewReaderSignal(
                id = existing?.id.orEmpty(), ownerUid = ShiftInViewSession.readableUid().orEmpty(), title = title.text.toString(), summary = summary.text.toString(),
                sourceUrl = url, category = category.text.toString(), timeHorizon = horizon.text.toString(), expectedImpact = impact.text.toString(), opportunityRisk = risk.text.toString(),
            )
            ShiftInViewReaderSignalRepository.save(signal) { ok, id -> if (ok) { startActivity(Intent(this, ShiftInViewReaderSignalDetailActivity::class.java).putExtra("signalId", id)); finish() } else shiftToast(ShiftInViewI18n.t(this, "Could not save signal")) }
        })
        val signalId = intent.getStringExtra("signalId").orEmpty()
        if (signalId.isNotBlank()) ShiftInViewReaderSignalRepository.loadOne(signalId) { s -> s?.let {
            existing = it; title.setText(it.title); summary.setText(it.summary); source.setText(it.sourceUrl); category.setText(it.category); horizon.setText(it.timeHorizon); impact.setText(it.expectedImpact); risk.setText(it.opportunityRisk)
        } }
    }

    private fun field(label: String, multiline: Boolean = false) = EditText(this).apply {
        hint = ShiftInViewI18n.t(this@ShiftInViewSignalComposerActivity, label)
        minHeight = ShiftInViewUi.dp(this@ShiftInViewSignalComposerActivity, 48)
        if (multiline) { minLines = 3; maxLines = 8 }
    }
}

class ShiftInViewReaderSignalDetailActivity : Activity() {
    private val signalId by lazy { intent.getStringExtra("signalId").orEmpty() }
    private var commentSort = ShiftInViewCommentSortPolicy.Mode.BEST
    private val loadedSignalComments = mutableListOf<ShiftInViewPostComment>()
    private var signalCommentCursor: ShiftInViewCommentCursor? = null
    private val expandedSignalRoots = mutableSetOf<String>()
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }

    private fun render() {
        ShiftInViewReaderSignalRepository.loadOne(signalId) { signal ->
            if (signal == null) { shiftToast(ShiftInViewI18n.t(this, "Signal not found")); finish(); return@loadOne }
            val (root, body) = ShiftInViewUi.detailScreen(this, signal.title, "Reader-created technology signal • Community ≠ Signal Score")
            finishShiftScreen(root)
            val author = ShiftInViewUi.sectionCard(this, signal.authorName, signal.authorHandle.takeIf { it.isNotBlank() }?.let { "@$it" } ?: "Reader")
            author.setOnClickListener { startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", signal.ownerUid)) }
            ShiftInViewUi.addCard(body, author, this)
            body.addView(ShiftInViewUi.bodyText(this, signal.summary))
            if (signal.category.isNotBlank()) body.addView(ShiftInViewUi.bodyText(this, "Category: ${signal.category}", true))
            if (signal.timeHorizon.isNotBlank()) body.addView(ShiftInViewUi.bodyText(this, "Time horizon: ${signal.timeHorizon}", true))
            if (signal.expectedImpact.isNotBlank()) body.addView(ShiftInViewUi.sectionCard(this, "Expected impact", signal.expectedImpact))
            if (signal.opportunityRisk.isNotBlank()) body.addView(ShiftInViewUi.sectionCard(this, "Opportunity / risk", signal.opportunityRisk))
            if (signal.sourceUrl.isNotBlank()) body.addView(ShiftInViewUi.quietButton(this, "Open source") {
                ShiftInViewUrlPolicy.safeExternalUri(signal.sourceUrl)?.let { startActivity(Intent(Intent.ACTION_VIEW, it)) }
            })
            body.addView(ShiftInViewUi.bodyText(this, "${signal.reactionCount} useful • ${signal.commentCount} comments • ${signal.assessmentCount} ratings", true))
            if (signal.assessmentCount > 0) body.addView(ShiftInViewUi.bodyText(this, "Community rating: importance %.1f/5 • credibility %.1f/5".format(signal.importanceAvg, signal.credibilityAvg), true))
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(ShiftInViewUi.quietButton(this, "Useful") { ShiftInViewReaderSignalRepository.toggleReaction(signal.id) { ok, _, _ -> if (ok) render() } }, LinearLayout.LayoutParams(0, -2, 1f))
            actions.addView(ShiftInViewUi.quietButton(this, "Save") { ShiftInViewReaderSignalRepository.toggleSaved(signal.id) { ok, saved -> if (ok) shiftToast(ShiftInViewI18n.t(this, if (saved) "Saved" else "Removed from saved")) } }, LinearLayout.LayoutParams(0, -2, 1f))
            actions.addView(ShiftInViewUi.quietButton(this, "Rate") { ratingDialog(signal) }, LinearLayout.LayoutParams(0, -2, 1f))
            body.addView(actions)
            if (signal.ownerUid != ShiftInViewSession.readableUid()) {
                body.addView(ShiftInViewUi.quietButton(this, "Report signal") {
                    startActivity(Intent(this, ShiftInViewSafetyCenterActivity::class.java)
                        .putExtra("targetType", "reader_signal")
                        .putExtra("targetId", signal.id)
                        .putExtra("targetLabel", signal.title))
                })
            }
            body.addView(ShiftInViewUi.section(this, "Discussion"))
            val composer = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewReaderSignalDetailActivity, "Add a comment"); minLines = 2 }
            body.addView(composer)
            body.addView(ShiftInViewUi.button(this, "Comment") { ShiftInViewReaderSignalRepository.createComment(signal.id, composer.text.toString()) { if (it) render() else shiftToast(ShiftInViewI18n.t(this, "Could not post comment")) } })
            val commentsHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val commentSortRow = ShiftInViewUi.actionRow(this)
            commentSortRow.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Best", "En iyi")) { commentSort = ShiftInViewCommentSortPolicy.Mode.BEST; loadedSignalComments.clear(); signalCommentCursor = null; loadSignalCommentPage(signal, commentsHost, reset = true) }, ShiftInViewUi.actionItemParams(this))
            commentSortRow.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Newest", "En yeni")) { commentSort = ShiftInViewCommentSortPolicy.Mode.NEWEST; loadedSignalComments.clear(); signalCommentCursor = null; loadSignalCommentPage(signal, commentsHost, reset = true) }, ShiftInViewUi.actionItemParams(this))
            body.addView(commentSortRow)
            body.addView(commentsHost)
            loadedSignalComments.clear(); signalCommentCursor = null; expandedSignalRoots.clear()
            loadSignalCommentPage(signal, commentsHost, reset = true)
        }
    }

    private fun loadSignalCommentPage(signal: ShiftInViewReaderSignal, host: LinearLayout, reset: Boolean) {
        ShiftInViewReaderSignalRepository.loadCommentsPage(signal.id, if (reset) null else signalCommentCursor, 60, commentSort) { rows, next ->
            loadedSignalComments += rows.filterNot { row -> loadedSignalComments.any { it.id == row.id } }
            signalCommentCursor = next
            renderComments(signal, loadedSignalComments, host)
        }
    }

    private fun renderComments(signal: ShiftInViewReaderSignal, rows: List<ShiftInViewPostComment>, host: LinearLayout) {
        host.removeAllViews()
        val roots = rows.filter { it.parentCommentId.isBlank() }
        if (roots.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, "No comments yet.", true))
        val replies = rows.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
        val sortedRoots = when (commentSort) {
            ShiftInViewCommentSortPolicy.Mode.NEWEST -> roots.sortedByDescending { it.createdAt?.seconds ?: 0L }
            ShiftInViewCommentSortPolicy.Mode.BEST -> roots.sortedByDescending { ShiftInViewCommentSortPolicy.bestScore(it.reactionCounts, it.replyCount, it.createdAt?.seconds ?: 0L) }
        }
        sortedRoots.forEach { root ->
            addCommentCard(signal, root, host, false)
            val children = replies[root.id].orEmpty().sortedBy { it.createdAt?.seconds ?: 0L }
            val visible = if (root.id in expandedSignalRoots) children else children.take(2)
            visible.forEach { reply -> addCommentCard(signal, reply, host, true) }
            if (children.size > visible.size) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Show ${children.size-visible.size} more replies", "${children.size-visible.size} yanıt daha göster")) { expandedSignalRoots += root.id; renderComments(signal, rows, host) })
            else if (root.id in expandedSignalRoots && children.size > 2) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Collapse replies", "Yanıtları daralt")) { expandedSignalRoots -= root.id; renderComments(signal, rows, host) })
        }
        if (signalCommentCursor != null) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Load older comments", "Daha eski yorumları yükle")) { loadSignalCommentPage(signal, host, reset = false) })
    }

    private fun addCommentCard(signal: ShiftInViewReaderSignal, comment: ShiftInViewPostComment, host: LinearLayout, reply: Boolean) {
        val title = if (comment.status == "deleted") "Deleted reader" else buildString { append(comment.authorName); if (comment.authorHandle.isNotBlank()) append(" @${comment.authorHandle}") }
        val card = ShiftInViewUi.sectionCard(this, if (reply) "↳ $title" else title, if (comment.status == "deleted") "Comment deleted" else comment.text)
        if (comment.status != "deleted") {
            card.addView(ShiftInViewSocialReactionUi.readerSignalCommentEvaluation(this, signal.id, comment.id, comment.reactionCounts))
            card.addView(ShiftInViewSocialReactionUi.readerSignalCommentReactionRow(this, signal.id, comment.id, comment.reactionCounts))
            val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Translate", "Çevir")) {
                ShiftInViewTranslationManager.translateText(this, comment.text) { translated, changed ->
                    if (changed) AlertDialog.Builder(this).setTitle(ShiftInViewProductCopy.text(this, "Translation", "Çeviri")).setMessage(translated).setPositiveButton("OK", null).show()
                    else shiftToast(ShiftInViewProductCopy.text(this, "Already in your language or translation unavailable.", "Zaten dilinde veya çeviri kullanılamıyor."))
                }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            if (!reply) actions.addView(ShiftInViewUi.quietButton(this, "Reply") { commentDialog(signal, comment) }, LinearLayout.LayoutParams(0, -2, 1f))
            if (comment.authorUid == ShiftInViewSession.readableUid()) {
                actions.addView(ShiftInViewUi.quietButton(this, "Edit") { editCommentDialog(signal, comment) }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(ShiftInViewUi.quietButton(this, "Delete") { ShiftInViewReaderSignalRepository.deleteComment(signal.id, comment.id) { if (it) render() } }, LinearLayout.LayoutParams(0, -2, 1f))
            } else {
                actions.addView(ShiftInViewUi.quietButton(this, "Report") {
                    startActivity(Intent(this, ShiftInViewSafetyCenterActivity::class.java)
                        .putExtra("targetType", "reader_signal_comment")
                        .putExtra("targetId", "${signal.id}/${comment.id}")
                        .putExtra("targetLabel", comment.text.take(120)))
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            card.addView(actions)
        }
        ShiftInViewUi.addCard(host, card, this)
    }

    private fun commentDialog(signal: ShiftInViewReaderSignal, parent: ShiftInViewPostComment) {
        val input = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewReaderSignalDetailActivity, "Reply"); minLines = 2 }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Reply to @${parent.authorHandle.ifBlank { parent.authorName }}"))
            .setView(input).setPositiveButton(ShiftInViewI18n.t(this, "Reply")) { _, _ ->
                ShiftInViewReaderSignalRepository.createComment(signal.id, input.text.toString(), parent.id, parent.authorHandle) { if (it) render() }
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }

    private fun editCommentDialog(signal: ShiftInViewReaderSignal, comment: ShiftInViewPostComment) {
        val input = EditText(this).apply { setText(comment.text); minLines = 2 }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Edit comment")).setView(input)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ -> ShiftInViewReaderSignalRepository.editComment(signal.id, comment.id, input.text.toString()) { if (it) render() } }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }

    private fun ratingDialog(signal: ShiftInViewReaderSignal) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36, 8, 36, 8) }
        val importance = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewReaderSignalDetailActivity, "Importance 1–5"); inputType = InputType.TYPE_CLASS_NUMBER }
        val credibility = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewReaderSignalDetailActivity, "Credibility 1–5"); inputType = InputType.TYPE_CLASS_NUMBER }
        wrap.addView(importance); wrap.addView(credibility)
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Rate this reader signal")).setView(wrap)
            .setMessage(ShiftInViewI18n.t(this, "Community ratings are social context and never change ShiftInView's evidence-based Signal Score."))
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                val i = importance.text.toString().toIntOrNull(); val c = credibility.text.toString().toIntOrNull()
                if (i != null && c != null && i in 1..5 && c in 1..5) ShiftInViewReaderSignalRepository.setAssessment(signal.id, i, c) { if (it) render() }
                else shiftToast(ShiftInViewI18n.t(this, "Use ratings from 1 to 5."))
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }
}
