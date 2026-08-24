package com.shiftinview.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

object ShiftInViewUserRepository {
    private val auth = ShiftInViewFirebase.auth
    private val db = ShiftInViewFirebase.db

    data class NotificationPreferences(
        val pushEnabled: Boolean = true,
        val breakingNews: Boolean = true,
        val roomUpdates: Boolean = false,
        val forecastUpdates: Boolean = false,
        val socialUpdates: Boolean = false,
        val digestUpdates: Boolean = false,
        val mentionUpdates: Boolean = true,
        val followerUpdates: Boolean = false,
        val savedSearchUpdates: Boolean = false,
        val materialChangeUpdates: Boolean = true,
        val coauthorUpdates: Boolean = true,
        val quietHoursEnabled: Boolean = false,
        val quietStart: String = "22:00",
        val quietEnd: String = "08:00"
    )

    data class NotificationItem(
        val id: String,
        val read: Boolean,
        val title: String,
        val body: String,
        val systemKind: String,
        val digestKind: String,
        val itemCount: Long,
        val data: Map<String, String>
    )

    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun isSignedIn(): Boolean = ShiftInViewSession.authenticatedUid() != null

    fun signOut() {
        auth.signOut()
    }

    fun saveAppLocale(localeTag: String) {
        val userId = uid() ?: return
        db.document("users/$userId/preferences/app").set(
            mapOf(
                "locale" to localeTag,
                "effectiveLocale" to if (localeTag.isBlank()) java.util.Locale.getDefault().language else localeTag,
                "updatedAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
    }

    fun loadNotificationPreferences(onResult: (NotificationPreferences?) -> Unit) {
        val userId = uid() ?: return onResult(null)
        db.document("users/$userId/preferences/notifications").get()
            .addOnSuccessListener { document ->
                onResult(
                    NotificationPreferences(
                        pushEnabled = document.getBoolean("pushEnabled") ?: true,
                        breakingNews = document.getBoolean("breakingNews") ?: true,
                        roomUpdates = document.getBoolean("roomUpdates") ?: false,
                        forecastUpdates = document.getBoolean("forecastUpdates") ?: false,
                        socialUpdates = document.getBoolean("socialUpdates") ?: false,
                        digestUpdates = document.getBoolean("digestUpdates") ?: false,
                        mentionUpdates = document.getBoolean("mentionUpdates") ?: true,
                        followerUpdates = document.getBoolean("followerUpdates") ?: false,
                        savedSearchUpdates = document.getBoolean("savedSearchUpdates") ?: false,
                        materialChangeUpdates = document.getBoolean("materialChangeUpdates") ?: true,
                        coauthorUpdates = document.getBoolean("coauthorUpdates") ?: true,
                        quietHoursEnabled = document.getBoolean("quietHoursEnabled") ?: false,
                        quietStart = document.getString("quietStart") ?: "22:00",
                        quietEnd = document.getString("quietEnd") ?: "08:00"
                    )
                )
            }
            .addOnFailureListener { onResult(NotificationPreferences()) }
    }

    fun saveNotificationPreferences(
        preferences: NotificationPreferences,
        timeZone: String,
        onDone: (Boolean) -> Unit
    ) {
        val userId = uid() ?: return onDone(false)
        val ref = db.document("users/$userId/preferences/notifications")
        val payload = mapOf(
            "pushEnabled" to preferences.pushEnabled,
            "breakingNews" to preferences.breakingNews,
            "roomUpdates" to preferences.roomUpdates,
            "forecastUpdates" to preferences.forecastUpdates,
            "socialUpdates" to preferences.socialUpdates,
            "digestUpdates" to preferences.digestUpdates,
            "mentionUpdates" to preferences.mentionUpdates,
            "followerUpdates" to preferences.followerUpdates,
            "savedSearchUpdates" to preferences.savedSearchUpdates,
            "materialChangeUpdates" to preferences.materialChangeUpdates,
            "coauthorUpdates" to preferences.coauthorUpdates,
            "quietHoursEnabled" to preferences.quietHoursEnabled,
            "quietStart" to preferences.quietStart,
            "quietEnd" to preferences.quietEnd,
            "timeZone" to timeZone,
            "updatedAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp()
        )
        if (ShiftInViewSession.isPreview()) { ref.set(payload, SetOptions.merge()); onDone(true) }
        else ref.set(payload, SetOptions.merge()).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        targetLabel: String,
        reason: String,
        details: String,
        onDone: (Boolean) -> Unit
    ) {
        val userId = uid() ?: return onDone(false)
        if (targetType.isBlank() || targetId.isBlank() || reason !in REPORT_REASONS) return onDone(false)
        db.collection("reports").add(
            mapOf(
                "reporterId" to userId,
                "targetType" to targetType.take(40),
                "targetId" to targetId.take(240),
                "targetLabel" to targetLabel.take(300),
                "reason" to reason,
                "details" to details.trim().take(2_000),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    fun submitIntelligenceFeedback(clusterId: String, reason: String, details: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        if (clusterId.isBlank() || reason !in INTELLIGENCE_FEEDBACK_REASONS) return onDone(false)
        db.collection("intelligenceFeedback").add(
            mapOf(
                "reporterId" to userId,
                "clusterId" to clusterId.take(240),
                "reason" to reason,
                "details" to details.trim().take(2000),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    fun loadBlockedUserIds(onResult: (List<String>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        db.collection("users/$userId/blockedUsers")
            .limit(200)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { it.getString("blockedUid") ?: it.id })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun unblockUser(blockedUid: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        if (blockedUid.isBlank()) return onDone(false)
        val ref = db.document("users/$userId/blockedUsers/$blockedUid")
        if (ShiftInViewSession.isPreview()) { ref.delete(); onDone(true) }
        else ref.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    fun loadNotifications(onResult: (List<NotificationItem>?) -> Unit) {
        val userId = uid() ?: return onResult(null)
        db.collection("users/$userId/notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map(::toNotification))
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun markNotificationRead(notificationId: String) {
        val userId = uid() ?: return
        if (notificationId.isBlank()) return
        db.document("users/$userId/notifications/$notificationId").update("read", true)
    }

    fun markAllNotificationsRead(onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        db.collection("users/$userId/notifications").whereEqualTo("read", false).limit(200).get()
            .addOnSuccessListener { snap ->
                if (snap.isEmpty) return@addOnSuccessListener onDone(true)
                val batch = db.batch()
                snap.documents.forEach { batch.update(it.reference, "read", true) }
                batch.commit().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
            }.addOnFailureListener { onDone(false) }
    }

    private fun toNotification(document: DocumentSnapshot): NotificationItem {
        val data = mutableMapOf<String, String>()
        ROUTE_KEYS.forEach { key ->
            document.getString(key)?.takeIf { it.isNotBlank() }?.let { value ->
                data[key] = value
            }
        }
        return NotificationItem(
            id = document.id,
            read = document.getBoolean("read") == true,
            title = document.getString("title") ?: "ShiftInView",
            body = document.getString("body") ?: "",
            systemKind = document.getString("systemKind") ?: "",
            digestKind = document.getString("digestKind") ?: "",
            itemCount = document.getLong("itemCount") ?: 0L,
            data = data
        )
    }

    private val INTELLIGENCE_FEEDBACK_REASONS = setOf(
        "wrong_grouping", "not_materially_new", "source_relationship", "translation_meaning",
        "outdated", "unsupported_assessment", "other"
    )

    private val REPORT_REASONS = setOf(
        "spam",
        "harassment",
        "misinformation",
        "hate_or_abuse",
        "privacy",
        "other"
    )

    private val ROUTE_KEYS = listOf(
        "systemKind",
        "type",
        "articleId",
        "clusterId",
        "digestId",
        "forecastId",
        "roomId",
        "exportId",
        "alertLabel",
        "eventType",
        "profileUid",
        "followerName",
        "followerHandle",
        "commentId",
        "shareId",
        "mentionContext",
        "mentionAuthorName",
        "mentionAuthorHandle"
    )
}
