package com.shiftinview.app

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

object ShiftInViewLibraryRepository {
    private val db = ShiftInViewFirebase.db
    private val auth = ShiftInViewFirebase.auth
    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun save(cluster: ShiftInViewStoryCluster, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        val ref = db.document("users/$userId/savedDevelopments/${cluster.id}")
        val payload = ShiftInViewLibraryFirestore.snapshot(cluster) + mapOf(
            "savedAt" to if (ShiftInViewSession.isPreview()) Timestamp.now() else FieldValue.serverTimestamp(),
            "materialSeenAt" to (cluster.lastMaterialChangeAt ?: Timestamp(0, 0)),
            "topics" to cluster.topics,
            "entities" to cluster.entities,
        )
        if (ShiftInViewSession.isPreview()) {
            ref.set(payload, SetOptions.merge())
            onDone(true)
        } else {
            ref.set(payload, SetOptions.merge())
                .addOnSuccessListener { onDone(true) }
                .addOnFailureListener { onDone(false) }
        }
    }

    fun unsave(clusterId: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        val ref = db.document("users/$userId/savedDevelopments/$clusterId")
        if (ShiftInViewSession.isPreview()) {
            ref.delete(); onDone(true)
        } else {
            ref.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
        }
    }

    fun loadSaved(onResult: (List<ShiftInViewLibraryItem>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        db.collection("users/$userId/savedDevelopments")
            .orderBy("savedAt", Query.Direction.DESCENDING)
            .limit(200)
            .get()
            .addOnSuccessListener { snap -> ShiftInViewLibraryFirestore.hydrateLiveState(snap.documents.map { ShiftInViewLibraryFirestore.libraryItem(it) }, onResult) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    /** Returns the previous view time and then records the current view. */
    fun recordViewed(cluster: ShiftInViewStoryCluster, onPrevious: (Timestamp?) -> Unit = {}) {
        if (ShiftInViewPrivateReadingSession.isPaused()) return onPrevious(null)
        val userId = uid() ?: return onPrevious(null)
        val ref = db.document("users/$userId/viewHistory/${cluster.id}")
        if (ShiftInViewSession.isPreview()) {
            // Firestore transactions require a server round-trip. Closed preview is deliberately
            // offline, so read the cached row and queue a normal local write instead.
            ref.get().addOnCompleteListener { task ->
                val existing = task.result
                val previous = existing?.getTimestamp("lastViewedAt")
                val existingCount = existing?.getLong("viewCount") ?: 0L
                ref.set(
                    ShiftInViewLibraryFirestore.snapshot(cluster) + mapOf(
                        "lastViewedAt" to Timestamp.now(),
                        "viewCount" to existingCount + 1L,
                    ),
                    SetOptions.merge(),
                )
                onPrevious(previous)
            }
        } else {
            db.runTransaction { transaction ->
                val existing = transaction.get(ref)
                val previous = existing.getTimestamp("lastViewedAt")
                val existingCount = existing.getLong("viewCount") ?: 0L
                transaction.set(
                    ref,
                    ShiftInViewLibraryFirestore.snapshot(cluster) + mapOf(
                        "lastViewedAt" to FieldValue.serverTimestamp(),
                        "viewCount" to existingCount + 1L,
                    ),
                    SetOptions.merge(),
                )
                previous
            }.addOnSuccessListener(onPrevious)
                .addOnFailureListener { onPrevious(null) }
        }
    }

    fun loadRecent(onResult: (List<ShiftInViewLibraryItem>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        db.collection("users/$userId/viewHistory")
            .orderBy("lastViewedAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .addOnSuccessListener { snap -> onResult(snap.documents.map { ShiftInViewLibraryFirestore.libraryItem(it) }) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    fun loadUpdatesSince(
        cluster: ShiftInViewStoryCluster,
        previousView: Timestamp,
        onResult: (List<ShiftInViewArticleCard>) -> Unit,
    ) {
        val ids = cluster.articleIds.distinct().filter(String::isNotBlank)
        if (ids.isEmpty()) return onResult(emptyList())
        val chunks = ids.chunked(30)
        val rows = mutableListOf<ShiftInViewArticleCard>()
        var pending = chunks.size
        chunks.forEach { chunk ->
            db.collection("articles")
                .whereIn(FieldPath.documentId(), chunk)
                .get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        task.result?.documents?.forEach { doc ->
                            val published = doc.getTimestamp("publishedAt") ?: doc.getTimestamp("createdAt")
                            if ((published?.seconds ?: 0L) > previousView.seconds) {
                                rows += ShiftInViewArticleCard(
                                    id = doc.id,
                                    title = doc.getString("title") ?: "Development",
                                    summary = doc.getString("summary") ?: doc.getString("description") ?: "",
                                    sourceName = doc.getString("sourceName") ?: doc.getString("source") ?: "Source",
                                    sourceUrl = doc.getString("sourceUrl") ?: doc.getString("url") ?: "",
                                    sourceType = doc.getString("sourceType") ?: "news",
                                    canonicalUrl = doc.getString("canonicalUrl") ?: doc.getString("url") ?: "",
                                    topics = ShiftInViewLibraryFirestore.stringList(doc.get("topics")),
                                    entities = ShiftInViewLibraryFirestore.stringList(doc.get("entities")),
                                    publishedAt = published,
                                    clusterId = doc.getString("clusterId") ?: cluster.id,
                                    authorUid = doc.getString("authorUid") ?: doc.getString("ownerUid") ?: "",
                                    importanceScore = doc.getDouble("importanceScore") ?: doc.getDouble("signalScore") ?: 0.0,
                                    eventType = doc.getString("eventType") ?: "Development",
                                )
                            }
                        }
                    }
                    pending -= 1
                    if (pending == 0) {
                        onResult(rows.sortedByDescending { it.publishedAt?.seconds ?: 0L }.take(8))
                    }
                }
        }
    }

    fun clearViewHistory(onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        if (ShiftInViewSession.isPreview()) {
            db.collection("users/$userId/viewHistory").get().addOnCompleteListener { task ->
                task.result?.documents?.forEach { it.reference.delete() }
                ShiftInViewFeedStateRepository.invalidate()
                onDone(true)
            }
            return
        }
        deleteQueryPages("users/$userId/viewHistory") { success ->
            if (success) ShiftInViewFeedStateRepository.invalidate()
            onDone(success)
        }
    }

    private fun deleteQueryPages(path: String, onDone: (Boolean) -> Unit) {
        db.collection(path).limit(400).get()
            .addOnSuccessListener { rows ->
                if (rows.isEmpty) return@addOnSuccessListener onDone(true)
                val batch = db.batch()
                rows.documents.forEach { batch.delete(it.reference) }
                batch.commit()
                    .addOnSuccessListener { deleteQueryPages(path, onDone) }
                    .addOnFailureListener { onDone(false) }
            }
            .addOnFailureListener { onDone(false) }
    }

    fun loadCluster(clusterId: String, onResult: (ShiftInViewStoryCluster?) -> Unit) {
        ShiftInViewContentRepository.loadCluster(clusterId, onResult)
    }
    fun setSavedNote(clusterId: String, note: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        val ref = db.document("users/$userId/savedDevelopments/$clusterId")
        val payload = mapOf(
            "note" to note.trim().take(2000),
            "noteUpdatedAt" to if (ShiftInViewSession.isPreview()) Timestamp.now() else FieldValue.serverTimestamp(),
        )
        if (ShiftInViewSession.isPreview()) { ref.set(payload, SetOptions.merge()); onDone(true) }
        else ref.set(payload, SetOptions.merge()).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    fun loadMaterialChangesSince(clusterId: String, since: Timestamp, onResult: (List<ShiftInViewMaterialChange>) -> Unit) {
        db.collection("storyClusters/$clusterId/materialChanges")
            .whereGreaterThan("occurredAt", since)
            .orderBy("occurredAt", Query.Direction.DESCENDING)
            .limit(20)
            .get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { doc ->
                    ShiftInViewMaterialChange(
                        id = doc.id,
                        clusterId = clusterId,
                        articleId = doc.getString("articleId") ?: doc.id,
                        summary = doc.getString("summary") ?: "",
                        kinds = ShiftInViewLibraryFirestore.stringList(doc.get("kinds")),
                        score = doc.getDouble("score") ?: 0.0,
                        occurredAt = doc.getTimestamp("occurredAt"),
                    )
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }
}
