package com.shiftinview.app

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions

/** Owner-only collection metadata and collaborator management. */
object ShiftInViewCollectionSettingsRepository {
    private val db = ShiftInViewFirebase.db
    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun updateCollectionSettings(
        collectionId: String,
        name: String,
        visibility: String,
        description: String,
        collaboratorUids: List<String>,
        onDone: (Boolean) -> Unit = {},
    ) {
        val userId = uid() ?: return onDone(false)
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return onDone(false)
        val safeVisibility = visibility.takeIf { it in setOf("private", "public", "shared") } ?: "private"
        val payload = mapOf(
            "name" to cleanName,
            "visibility" to safeVisibility,
            "description" to description.trim().take(500),
            "collaboratorUids" to if (safeVisibility == "shared") collaboratorUids.distinct().filter { it.isNotBlank() && it != userId }.take(20) else emptyList<String>(),
            "updatedAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        write(collectionId, payload, onDone = { ok ->
            if (ok) ShiftInViewActivityLogRepository.logCollection(userId, collectionId, "settings_updated", cleanName)
            onDone(ok)
        })
    }

    fun addCollaboratorByHandle(collectionId: String, handle: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        ShiftInViewSocialRepository.resolveHandle(handle) { collaboratorUid ->
            if (collaboratorUid.isNullOrBlank() || collaboratorUid == userId) return@resolveHandle onDone(false)
            write(collectionId, mapOf(
                "visibility" to "shared",
                "collaboratorUids" to FieldValue.arrayUnion(collaboratorUid),
                "updatedAt" to timestamp(),
            ), { ok ->
                if (ok) ShiftInViewActivityLogRepository.logCollection(userId, collectionId, "collaborator_added", handle.removePrefix("@"))
                onDone(ok)
            }, updateOnly = true)
        }
    }

    fun removeCollaboratorByHandle(collectionId: String, handle: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        ShiftInViewSocialRepository.resolveHandle(handle) { collaboratorUid ->
            if (collaboratorUid.isNullOrBlank() || collaboratorUid == userId) return@resolveHandle onDone(false)
            write(collectionId, mapOf(
                "collaboratorUids" to FieldValue.arrayRemove(collaboratorUid),
                "updatedAt" to timestamp(),
            ), { ok ->
                if (ok) ShiftInViewActivityLogRepository.logCollection(userId, collectionId, "collaborator_removed", handle.removePrefix("@"))
                onDone(ok)
            }, updateOnly = true)
        }
    }

    private fun timestamp(): Any = if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp()

    private fun write(collectionId: String, payload: Map<String, Any>, onDone: (Boolean) -> Unit, updateOnly: Boolean = false) {
        val userId = uid() ?: return onDone(false)
        if (collectionId.isBlank()) return onDone(false)
        val ref = db.document("users/$userId/collections/$collectionId")
        if (ShiftInViewSession.isPreview()) {
            if (updateOnly) ref.update(payload) else ref.set(payload, SetOptions.merge())
            onDone(true)
        } else {
            val task = if (updateOnly) ref.update(payload) else ref.set(payload, SetOptions.merge())
            task.addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
        }
    }
}
