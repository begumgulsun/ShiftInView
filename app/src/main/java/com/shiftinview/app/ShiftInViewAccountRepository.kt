package com.shiftinview.app

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query

interface ShiftInViewAccountDataSource {
    fun requestDataExport(onDone: (Boolean) -> Unit)
    fun loadReadyExports(onResult: (List<ShiftInViewExport>) -> Unit)
    fun loadExportJson(exportId: String, onResult: (String?) -> Unit)
    fun requestAccountDeletion(onDone: (Boolean) -> Unit)
}

class ShiftInViewFirebaseAccountDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewAccountDataSource {
    private fun uid(): String? = firebase.auth.currentUser?.uid

    override fun requestDataExport(onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        firebase.db.collection("privacyRequests").add(
            mapOf(
                "uid" to userId,
                "type" to "export",
                "status" to "queued",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun loadReadyExports(onResult: (List<ShiftInViewExport>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        firebase.db.collection("users/$userId/exports")
            .whereEqualTo("status", "ready")
            .limit(10)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { document ->
                    ShiftInViewExport(
                        id = document.id,
                        bytes = document.getLong("bytes") ?: 0,
                        chunkCount = document.getLong("chunkCount") ?: 0,
                        createdAt = document.getTimestamp("createdAt"),
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadExportJson(exportId: String, onResult: (String?) -> Unit) {
        val userId = uid() ?: return onResult(null)
        if (exportId.isBlank()) return onResult(null)
        firebase.db.collection("users/$userId/exports/$exportId/chunks")
            .orderBy("index", Query.Direction.ASCENDING)
            .limit(MAX_EXPORT_CHUNKS)
            .get()
            .addOnSuccessListener { snapshot -> onResult(snapshot.documents.joinToString("") { it.getString("data") ?: "" }) }
            .addOnFailureListener { onResult(null) }
    }

    override fun requestAccountDeletion(onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        firebase.db.document("accountDeletionRequests/$userId").set(
            mapOf(
                "uid" to userId,
                "status" to "queued",
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    private companion object { const val MAX_EXPORT_CHUNKS = 500L }
}

object ShiftInViewAccountRepository : ShiftInViewAccountDataSource {
    internal var dataSource: ShiftInViewAccountDataSource = ShiftInViewFirebaseAccountDataSource()
    override fun requestDataExport(onDone: (Boolean) -> Unit) = dataSource.requestDataExport(onDone)
    override fun loadReadyExports(onResult: (List<ShiftInViewExport>) -> Unit) = dataSource.loadReadyExports(onResult)
    override fun loadExportJson(exportId: String, onResult: (String?) -> Unit) = dataSource.loadExportJson(exportId, onResult)
    override fun requestAccountDeletion(onDone: (Boolean) -> Unit) = dataSource.requestAccountDeletion(onDone)
}
