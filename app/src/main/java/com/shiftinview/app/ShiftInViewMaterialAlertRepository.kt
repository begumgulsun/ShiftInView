package com.shiftinview.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

object ShiftInViewMaterialAlertRepository {
    private val auth = ShiftInViewFirebase.auth
    private val db = ShiftInViewFirebase.db
    private fun uid(): String? = ShiftInViewSession.readableUid()
    private fun docId(uid: String, clusterId: String) = "${uid}_${clusterId}".take(220)

    fun isEnabled(clusterId: String, onResult: (Boolean) -> Unit) {
        val userId = uid() ?: return onResult(false)
        db.document("materialAlertSubscriptions/${docId(userId, clusterId)}").get()
            .addOnSuccessListener { onResult(it.exists() && it.getBoolean("enabled") != false) }
            .addOnFailureListener { onResult(false) }
    }

    fun toggle(clusterId: String, onDone: (Boolean, Boolean) -> Unit = { _, _ -> }) {
        isEnabled(clusterId) { enabled ->
            setEnabled(clusterId, !enabled) { ok -> onDone(ok, !enabled) }
        }
    }

    fun setEnabled(clusterId: String, enabled: Boolean, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        val ref = db.document("materialAlertSubscriptions/${docId(userId, clusterId)}")
        if (!enabled) {
            if (ShiftInViewSession.isPreview()) { ref.delete(); onDone(true) }
            else ref.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
            return
        }
        val payload = mapOf(
            "uid" to userId,
            "clusterId" to clusterId,
            "enabled" to true,
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        if (ShiftInViewSession.isPreview()) { ref.set(payload, SetOptions.merge()); onDone(true) }
        else ref.set(payload, SetOptions.merge()).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }
}
