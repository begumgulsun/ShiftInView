package com.shiftinview.app

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

data class ShiftInViewMute(val type: String, val label: String, val until: Timestamp?)

object ShiftInViewMuteRepository {
    private val auth = ShiftInViewFirebase.auth
    private val db = ShiftInViewFirebase.db

    private fun uid(): String? = ShiftInViewSession.readableUid()
    private fun key(type: String, label: String): String =
        "${type}_${label.lowercase().trim().replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(100)}"

    fun mute(type: String, label: String, days: Int?, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        if (label.isBlank()) return onDone(false)
        val until = days?.let { Timestamp((System.currentTimeMillis() / 1000L) + it * 86_400L, 0) }
        val ref = db.document("users/$userId/mutedTargets/${key(type, label)}")
        val payload = mapOf(
            "type" to type,
            "label" to label.trim(),
            "until" to until,
            "createdAt" to if (ShiftInViewSession.isPreview()) Timestamp.now() else FieldValue.serverTimestamp(),
        )
        if (ShiftInViewSession.isPreview()) {
            ref.set(payload, SetOptions.merge()); ShiftInViewFeedStateRepository.invalidate(); onDone(true)
        } else ref.set(payload, SetOptions.merge()).addOnSuccessListener {
            ShiftInViewFeedStateRepository.invalidate(); onDone(true)
        }.addOnFailureListener { onDone(false) }
    }

    fun loadActive(onResult: (List<ShiftInViewMute>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        val now = System.currentTimeMillis() / 1000L
        db.collection("users/$userId/mutedTargets").get()
            .addOnSuccessListener { snap -> onResult(snap.documents.mapNotNull { doc ->
                val until = doc.getTimestamp("until")
                if (until != null && until.seconds <= now) null else ShiftInViewMute(doc.getString("type") ?: "topic", doc.getString("label") ?: "", until)
            }) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun unmute(type: String, label: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        val ref = db.document("users/$userId/mutedTargets/${key(type, label)}")
        if (ShiftInViewSession.isPreview()) { ref.delete(); ShiftInViewFeedStateRepository.invalidate(); onDone(true) }
        else ref.delete().addOnSuccessListener { ShiftInViewFeedStateRepository.invalidate(); onDone(true) }.addOnFailureListener { onDone(false) }
    }
}
