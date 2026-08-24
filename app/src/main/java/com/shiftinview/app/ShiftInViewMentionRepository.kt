package com.shiftinview.app

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions

enum class ShiftInViewMentionPrivacy(val wireValue: String) {
    EVERYONE("everyone"),
    CONNECTIONS("connections"),
    OFF("off");

    companion object {
        fun fromWire(value: String?): ShiftInViewMentionPrivacy = when (value?.lowercase()) {
            CONNECTIONS.wireValue -> CONNECTIONS
            OFF.wireValue -> OFF
            else -> EVERYONE
        }
    }
}

data class ShiftInViewMentionCandidate(
    val uid: String,
    val displayName: String,
    val handle: String,
)

interface ShiftInViewMentionDataSource {
    fun loadPrivacy(done: (ShiftInViewMentionPrivacy?) -> Unit)
    fun savePrivacy(value: ShiftInViewMentionPrivacy, done: (Boolean) -> Unit)
    fun searchCandidates(query: String, done: (List<ShiftInViewMentionCandidate>) -> Unit)
}

class ShiftInViewFirebaseMentionDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewMentionDataSource {
    override fun loadPrivacy(done: (ShiftInViewMentionPrivacy?) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            firebase.db.document("users/${ShiftInViewSession.PREVIEW_UID}/preferences/social").get()
                .addOnSuccessListener { done(ShiftInViewMentionPrivacy.fromWire(it.getString("mentionPrivacy"))) }
                .addOnFailureListener { done(ShiftInViewMentionPrivacy.EVERYONE) }
            return
        }
        val uid = firebase.auth.currentUser?.uid ?: return done(null)
        firebase.db.document("users/$uid/preferences/social").get()
            .addOnSuccessListener { done(ShiftInViewMentionPrivacy.fromWire(it.getString("mentionPrivacy"))) }
            .addOnFailureListener { done(null) }
    }

    override fun savePrivacy(value: ShiftInViewMentionPrivacy, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            firebase.db.document("users/${ShiftInViewSession.PREVIEW_UID}/preferences/social").set(
                mapOf("mentionPrivacy" to value.wireValue, "updatedAt" to com.google.firebase.Timestamp.now()),
                SetOptions.merge(),
            )
            done(true)
            return
        }
        val uid = firebase.auth.currentUser?.uid ?: return done(false)
        firebase.db.document("users/$uid/preferences/social").set(
            mapOf(
                "mentionPrivacy" to value.wireValue,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        ).addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    override fun searchCandidates(query: String, done: (List<ShiftInViewMentionCandidate>) -> Unit) {
        val normalized = query.trim().lowercase().removePrefix("@").take(32)
        if (normalized.length < 2) return done(emptyList())
        if (ShiftInViewSession.isPreview()) {
            ShiftInViewSocialRepository.searchProfiles(normalized) { rows ->
                val handles = rows.map { it.handle }
                ShiftInViewMentionPreviewPolicy.resolveAllowedHandles(ShiftInViewSession.PREVIEW_UID, handles) { allowed ->
                    done(allowed.filter { it.handle.startsWith(normalized, true) }.take(8))
                }
            }
            return
        }
        if (firebase.auth.currentUser?.uid == null) return done(emptyList())
        firebase.functions.getHttpsCallable("shiftInViewSearchMentionCandidates")
            .call(mapOf("query" to normalized))
            .addOnSuccessListener { result ->
                val root = result.data as? Map<*, *> ?: return@addOnSuccessListener done(emptyList())
                val rows = root["profiles"] as? List<*> ?: return@addOnSuccessListener done(emptyList())
                done(rows.mapNotNull { raw ->
                    val row = raw as? Map<*, *> ?: return@mapNotNull null
                    val uid = row["uid"] as? String ?: return@mapNotNull null
                    val handle = row["handle"] as? String ?: return@mapNotNull null
                    ShiftInViewMentionCandidate(
                        uid = uid,
                        displayName = (row["displayName"] as? String).orEmpty().ifBlank { "Reader" },
                        handle = handle,
                    )
                })
            }
            .addOnFailureListener { done(emptyList()) }
    }
}

/** Stable UI-facing facade; implementation is replaceable in tests. */
object ShiftInViewMentionRepository : ShiftInViewMentionDataSource {
    internal var dataSource: ShiftInViewMentionDataSource = ShiftInViewFirebaseMentionDataSource()

    override fun loadPrivacy(done: (ShiftInViewMentionPrivacy?) -> Unit) = dataSource.loadPrivacy(done)
    override fun savePrivacy(value: ShiftInViewMentionPrivacy, done: (Boolean) -> Unit) = dataSource.savePrivacy(value, done)
    override fun searchCandidates(query: String, done: (List<ShiftInViewMentionCandidate>) -> Unit) =
        dataSource.searchCandidates(query, done)
}
