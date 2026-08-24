package com.shiftinview.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object ShiftInViewPersonalizationRepository {
    private val auth = ShiftInViewFirebase.auth
    private val db = ShiftInViewFirebase.db
    private fun uid(): String? = ShiftInViewSession.readableUid()

    data class HiddenSource(val id: String, val source: String, val domain: String)

    fun loadHiddenSources(onResult: (List<HiddenSource>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        db.collection("users/$userId/hiddenSources").limit(200).get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { doc ->
                    HiddenSource(doc.id, doc.getString("source") ?: doc.id, doc.getString("domain") ?: "")
                }.sortedBy { it.source.lowercase() })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun unhideSource(id: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        db.document("users/$userId/hiddenSources/$id").delete()
            .addOnSuccessListener {
                ShiftInViewFeedStateRepository.invalidate()
                onDone(true)
            }
            .addOnFailureListener { onDone(false) }
    }

    fun unhideSourceByName(source: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        db.collection("users/$userId/hiddenSources").whereEqualTo("source", source).limit(5).get()
            .addOnSuccessListener { snap ->
                val batch = db.batch(); snap.documents.forEach { batch.delete(it.reference) }
                batch.commit().addOnSuccessListener { ShiftInViewFeedStateRepository.invalidate(); onDone(true) }.addOnFailureListener { onDone(false) }
            }.addOnFailureListener { onDone(false) }
    }

    /** Clears private reading-history signals while keeping explicit follows, saves and profile content. */
    fun clearReadingHistory(onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        deleteFeedbackPages("users/$userId/readingEvents") { first ->
            if (!first) return@deleteFeedbackPages onDone(false)
            deleteFeedbackPages("users/$userId/viewHistory") { second ->
                if (second) ShiftInViewFeedStateRepository.invalidate()
                onDone(second)
            }
        }
    }

    /** Clears learned More/Less tuning only. Explicit interests, follows, saves and hidden sources remain intact. */
    fun resetRecommendationTuning(onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        deleteFeedbackPages("users/$userId/feedFeedback") { success ->
            if (success) ShiftInViewFeedStateRepository.invalidate()
            onDone(success)
        }
    }

    private fun deleteFeedbackPages(path: String, onDone: (Boolean) -> Unit) {
        db.collection(path).limit(400).get()
            .addOnSuccessListener { snap ->
                if (snap.isEmpty) return@addOnSuccessListener onDone(true)
                val batch = db.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                batch.commit()
                    .addOnSuccessListener { deleteFeedbackPages(path, onDone) }
                    .addOnFailureListener { onDone(false) }
            }
            .addOnFailureListener { onDone(false) }
    }
}
