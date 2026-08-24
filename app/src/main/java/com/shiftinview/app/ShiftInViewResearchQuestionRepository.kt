package com.shiftinview.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

object ShiftInViewResearchQuestionRepository {
    private val db = ShiftInViewFirebase.db
    private val auth = ShiftInViewFirebase.auth

    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun create(
        type: String,
        label: String,
        question: String,
        done: (Boolean) -> Unit
    ) {
        val userId = uid() ?: return done(false)
        val cleanQuestion = question.trim()
        if (cleanQuestion.isBlank()) return done(false)

        val payload = mapOf(
            "type" to type.take(40),
            "label" to label.trim().take(160),
            "question" to cleanQuestion.take(MAX_QUESTION_LENGTH),
            "status" to "open",
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
            "updatedAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp()
        )
        val ref = db.collection("users/$userId/watchQuestions").document()
        if (ShiftInViewSession.isPreview()) { ref.set(payload); done(true) }
        else ref.set(payload).addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun load(done: (List<ShiftInViewWatchQuestion>) -> Unit) {
        val userId = uid() ?: return done(emptyList())
        db.collection("users/$userId/watchQuestions")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(60)
            .get()
            .addOnSuccessListener { snapshot ->
                done(
                    snapshot.documents.map { document ->
                        ShiftInViewWatchQuestion(
                            id = document.id,
                            type = document.getString("type") ?: "topic",
                            label = document.getString("label") ?: "",
                            question = document.getString("question") ?: "",
                            status = document.getString("status") ?: "open",
                            createdAt = document.getTimestamp("createdAt")
                        )
                    }
                )
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun addEvidence(
        questionId: String,
        clusterId: String,
        stance: String,
        note: String = "",
        done: (Boolean) -> Unit
    ) {
        val userId = uid() ?: return done(false)
        if (questionId.isBlank() || clusterId.isBlank()) return done(false)
        if (stance !in ALLOWED_STANCES) return done(false)

        val payload = mapOf(
            "clusterId" to clusterId,
            "stance" to stance,
            "note" to note.trim().take(MAX_NOTE_LENGTH),
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp()
        )
        val evidence = db.collection("users/$userId/watchQuestions/$questionId/evidence").document()
        if (ShiftInViewSession.isPreview()) {
            evidence.set(payload)
            db.document("users/$userId/watchQuestions/$questionId").update("updatedAt", com.google.firebase.Timestamp.now())
            done(true)
        } else evidence.set(payload).addOnSuccessListener {
            db.document("users/$userId/watchQuestions/$questionId").update("updatedAt", FieldValue.serverTimestamp())
            done(true)
        }.addOnFailureListener { done(false) }
    }

    fun loadEvidence(
        questionId: String,
        done: (List<ShiftInViewWatchEvidence>) -> Unit
    ) {
        val userId = uid() ?: return done(emptyList())
        if (questionId.isBlank()) return done(emptyList())

        db.collection("users/$userId/watchQuestions/$questionId/evidence")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .get()
            .addOnSuccessListener { snapshot ->
                done(
                    snapshot.documents.map { document ->
                        ShiftInViewWatchEvidence(
                            id = document.id,
                            clusterId = document.getString("clusterId") ?: "",
                            stance = document.getString("stance") ?: "context",
                            note = document.getString("note") ?: "",
                            createdAt = document.getTimestamp("createdAt")
                        )
                    }
                )
            }
            .addOnFailureListener { done(emptyList()) }
    }

    private const val MAX_QUESTION_LENGTH = 500
    private const val MAX_NOTE_LENGTH = 1_500
    private val ALLOWED_STANCES = setOf("supports", "challenges", "context")
}
