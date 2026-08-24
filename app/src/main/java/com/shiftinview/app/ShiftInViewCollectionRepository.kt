package com.shiftinview.app

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

/** Collection ownership, sharing and membership operations, separated from saved/history library state. */
object ShiftInViewCollectionRepository {
    private val db = ShiftInViewFirebase.db
    private val auth = ShiftInViewFirebase.auth
    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun createCollection(name: String, onDone: (String?) -> Unit = {}) {
        val userId = uid() ?: return onDone(null)
        val clean = name.trim().take(80)
        if (clean.isBlank()) return onDone(null)
        val ref = db.collection("users/$userId/collections").document()
        val payload = mapOf(
            "name" to clean,
            "ownerUid" to userId,
            "visibility" to "private",
            "description" to "",
            "collaboratorUids" to emptyList<String>(),
            "itemCount" to 0L,
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
            "updatedAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        if (ShiftInViewSession.isPreview()) {
            ref.set(payload)
            ShiftInViewActivityLogRepository.logCollection(userId, ref.id, "collection_created", clean)
            onDone(ref.id)
        } else ref.set(payload).addOnSuccessListener {
            ShiftInViewActivityLogRepository.logCollection(userId, ref.id, "collection_created", clean)
            onDone(ref.id)
        }.addOnFailureListener { onDone(null) }
    }
    fun loadCollections(onResult: (List<ShiftInViewCollection>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        db.collection("users/$userId/collections")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { doc ->
                    ShiftInViewCollection(
                        id = doc.id,
                        name = doc.getString("name") ?: "Collection",
                        itemCount = doc.getLong("itemCount") ?: 0L,
                        createdAt = doc.getTimestamp("createdAt"),
                        ownerUid = doc.getString("ownerUid") ?: userId,
                        visibility = doc.getString("visibility") ?: "private",
                        description = doc.getString("description") ?: "",
                        collaboratorUids = ShiftInViewLibraryFirestore.stringList(doc.get("collaboratorUids")),
                    )
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }
    fun addToCollection(
        collectionId: String,
        cluster: ShiftInViewStoryCluster,
        onDone: (Boolean) -> Unit = {},
    ) {
        val userId = uid() ?: return onDone(false)
        addToCollectionForOwner(userId, collectionId, cluster, onDone)
    }
    fun addToCollectionForOwner(
        ownerUid: String,
        collectionId: String,
        cluster: ShiftInViewStoryCluster,
        onDone: (Boolean) -> Unit = {},
    ) {
        val userId = uid() ?: return onDone(false)
        if (ownerUid.isBlank() || collectionId.isBlank()) return onDone(false)
        val collectionRef = db.document("users/$ownerUid/collections/$collectionId")
        val itemRef = db.document("users/$ownerUid/collections/$collectionId/items/${cluster.id}")
        if (ShiftInViewSession.isPreview()) {
            // Transactions cannot commit while the closed preview is intentionally offline.
            // Preview collection writes are local-first; production still enforces collaborator rules server-side.
            collectionRef.get().addOnCompleteListener { task ->
                val collection = task.result
                val collaborators = ShiftInViewLibraryFirestore.stringList(collection?.get("collaboratorUids"))
                if (ownerUid != userId && userId !in collaborators) return@addOnCompleteListener onDone(false)
                itemRef.set(
                    ShiftInViewLibraryFirestore.snapshot(cluster) + mapOf("addedAt" to com.google.firebase.Timestamp.now(), "addedByUid" to userId),
                    SetOptions.merge(),
                )
                ShiftInViewActivityLogRepository.logCollection(ownerUid, collectionId, "item_added", cluster.title)
                onDone(true)
            }
        } else {
            db.runTransaction { tx ->
                val collection = tx.get(collectionRef)
                if (!collection.exists()) throw IllegalStateException("Collection missing")
                val collaborators = ShiftInViewLibraryFirestore.stringList(collection.get("collaboratorUids"))
                if (ownerUid != userId && userId !in collaborators) throw IllegalStateException("Not a collaborator")
                tx.set(
                    itemRef,
                    ShiftInViewLibraryFirestore.snapshot(cluster) + mapOf("addedAt" to FieldValue.serverTimestamp(), "addedByUid" to userId),
                    SetOptions.merge(),
                )
            }.addOnSuccessListener {
                ShiftInViewActivityLogRepository.logCollection(ownerUid, collectionId, "item_added", cluster.title)
                onDone(true)
            }.addOnFailureListener { onDone(false) }
        }
    }

    fun removeFromCollection(
        collectionId: String,
        clusterId: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        val userId = uid() ?: return onDone(false)
        val itemRef = db.document("users/$userId/collections/$collectionId/items/$clusterId")
        if (ShiftInViewSession.isPreview()) { itemRef.delete(); onDone(true) }
        else itemRef.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    fun removeFromCollectionForOwner(ownerUid: String, collectionId: String, clusterId: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        if (ownerUid.isBlank() || collectionId.isBlank() || clusterId.isBlank()) return onDone(false)
        val collectionRef = db.document("users/$ownerUid/collections/$collectionId")
        val itemRef = db.document("users/$ownerUid/collections/$collectionId/items/$clusterId")
        if (ShiftInViewSession.isPreview()) {
            collectionRef.get().addOnCompleteListener { task ->
                val collaborators = ShiftInViewLibraryFirestore.stringList(task.result?.get("collaboratorUids"))
                if (ownerUid != userId && userId !in collaborators) return@addOnCompleteListener onDone(false)
                itemRef.delete()
                ShiftInViewActivityLogRepository.logCollection(ownerUid, collectionId, "item_removed", clusterId)
                onDone(true)
            }
        } else {
            db.runTransaction { tx ->
                val collection = tx.get(collectionRef)
                if (!collection.exists()) throw IllegalStateException("Collection missing")
                val collaborators = ShiftInViewLibraryFirestore.stringList(collection.get("collaboratorUids"))
                if (ownerUid != userId && userId !in collaborators) throw IllegalStateException("Not a collaborator")
                if (tx.get(itemRef).exists()) tx.delete(itemRef)
            }.addOnSuccessListener {
                ShiftInViewActivityLogRepository.logCollection(ownerUid, collectionId, "item_removed", clusterId)
                onDone(true)
            }.addOnFailureListener { onDone(false) }
        }
    }

    fun deleteCollection(collectionId: String, onDone: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return onDone(false)
        val collectionRef = db.document("users/$userId/collections/$collectionId")
        if (ShiftInViewSession.isPreview()) {
            collectionRef.collection("items").get().addOnCompleteListener { task ->
                task.result?.documents?.forEach { it.reference.delete() }
                collectionRef.collection("activity").get().addOnCompleteListener { activity ->
                    activity.result?.documents?.forEach { it.reference.delete() }
                    collectionRef.delete()
                    onDone(true)
                }
            }
        } else deleteCollectionItemsPage(collectionRef, onDone)
    }

    private fun deleteCollectionItemsPage(
        collectionRef: com.google.firebase.firestore.DocumentReference,
        onDone: (Boolean) -> Unit,
    ) {
        collectionRef.collection("items").limit(400).get()
            .addOnSuccessListener { items ->
                if (items.isEmpty) {
                    deleteCollectionActivityPage(collectionRef, onDone)
                    return@addOnSuccessListener
                }
                val batch = db.batch()
                items.documents.forEach { batch.delete(it.reference) }
                batch.commit()
                    .addOnSuccessListener { deleteCollectionItemsPage(collectionRef, onDone) }
                    .addOnFailureListener { onDone(false) }
            }
            .addOnFailureListener { onDone(false) }
    }

    private fun deleteCollectionActivityPage(
        collectionRef: com.google.firebase.firestore.DocumentReference,
        onDone: (Boolean) -> Unit,
    ) {
        collectionRef.collection("activity").limit(400).get()
            .addOnSuccessListener { rows ->
                if (rows.isEmpty) {
                    collectionRef.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
                    return@addOnSuccessListener
                }
                val batch = db.batch(); rows.documents.forEach { batch.delete(it.reference) }
                batch.commit().addOnSuccessListener { deleteCollectionActivityPage(collectionRef, onDone) }.addOnFailureListener { onDone(false) }
            }.addOnFailureListener { onDone(false) }
    }

    fun loadCollectionItems(collectionId: String, onResult: (List<ShiftInViewLibraryItem>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        db.collection("users/$userId/collections/$collectionId/items")
            .orderBy("addedAt", Query.Direction.DESCENDING)
            .limit(200)
            .get()
            .addOnSuccessListener { snap -> onResult(snap.documents.map { ShiftInViewLibraryFirestore.libraryItem(it) }) }
            .addOnFailureListener { onResult(emptyList()) }
    }
    fun loadCollection(ownerUid: String, collectionId: String, onResult: (ShiftInViewCollection?) -> Unit) {
        if (ownerUid.isBlank() || collectionId.isBlank()) return onResult(null)
        db.document("users/$ownerUid/collections/$collectionId").get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) onResult(null) else onResult(
                    ShiftInViewCollection(
                        id = doc.id,
                        name = doc.getString("name") ?: "Collection",
                        itemCount = doc.getLong("itemCount") ?: 0L,
                        createdAt = doc.getTimestamp("createdAt"),
                        ownerUid = doc.getString("ownerUid") ?: ownerUid,
                        visibility = doc.getString("visibility") ?: "private",
                        description = doc.getString("description") ?: "",
                        collaboratorUids = ShiftInViewLibraryFirestore.stringList(doc.get("collaboratorUids")),
                    )
                )
            }.addOnFailureListener { onResult(null) }
    }

    fun loadCollectionsForOwner(ownerUid: String, publicOnly: Boolean = false, onResult: (List<ShiftInViewCollection>) -> Unit) {
        if (ownerUid.isBlank()) return onResult(emptyList())
        var query: com.google.firebase.firestore.Query = db.collection("users/$ownerUid/collections")
        if (publicOnly) query = query.whereEqualTo("visibility", "public")
        query.limit(100).get()
            .addOnSuccessListener { snap ->
                val rows = snap.documents.map { doc ->
                    ShiftInViewCollection(
                        id = doc.id,
                        name = doc.getString("name") ?: "Collection",
                        itemCount = doc.getLong("itemCount") ?: 0L,
                        createdAt = doc.getTimestamp("createdAt"),
                        ownerUid = doc.getString("ownerUid") ?: ownerUid,
                        visibility = doc.getString("visibility") ?: "private",
                        description = doc.getString("description") ?: "",
                        collaboratorUids = ShiftInViewLibraryFirestore.stringList(doc.get("collaboratorUids")),
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
                onResult(rows)
            }.addOnFailureListener { onResult(emptyList()) }
    }

    fun loadSharedWithMe(onResult: (List<ShiftInViewCollection>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        if (ShiftInViewSession.isPreview()) {
            // The closed preview has a known fictional collaborator so the Shared state is
            // inspectable without relying on a collection-group index/network round trip.
            db.collection("users/preview-alex/collections").get()
                .addOnSuccessListener { snap ->
                    onResult(snap.documents.filter { userId in ShiftInViewLibraryFirestore.stringList(it.get("collaboratorUids")) }.map { doc ->
                        ShiftInViewCollection(
                            id = doc.id,
                            name = doc.getString("name") ?: "Collection",
                            itemCount = doc.getLong("itemCount") ?: 0L,
                            createdAt = doc.getTimestamp("createdAt"),
                            ownerUid = doc.getString("ownerUid") ?: "preview-alex",
                            visibility = doc.getString("visibility") ?: "shared",
                            description = doc.getString("description") ?: "",
                            collaboratorUids = ShiftInViewLibraryFirestore.stringList(doc.get("collaboratorUids")),
                        )
                    })
                }.addOnFailureListener { onResult(emptyList()) }
            return
        }
        db.collectionGroup("collections")
            .whereArrayContains("collaboratorUids", userId)
            .limit(100)
            .get()
            .addOnSuccessListener { snap ->
                onResult(snap.documents.map { doc ->
                    ShiftInViewCollection(
                        id = doc.id,
                        name = doc.getString("name") ?: "Collection",
                        itemCount = doc.getLong("itemCount") ?: 0L,
                        createdAt = doc.getTimestamp("createdAt"),
                        ownerUid = doc.getString("ownerUid") ?: doc.reference.parent.parent?.id.orEmpty(),
                        visibility = doc.getString("visibility") ?: "shared",
                        description = doc.getString("description") ?: "",
                        collaboratorUids = ShiftInViewLibraryFirestore.stringList(doc.get("collaboratorUids")),
                    )
                })
            }.addOnFailureListener { onResult(emptyList()) }
    }

    fun loadCollectionItemsForOwner(ownerUid: String, collectionId: String, onResult: (List<ShiftInViewLibraryItem>) -> Unit) {
        if (ownerUid.isBlank() || collectionId.isBlank()) return onResult(emptyList())
        db.collection("users/$ownerUid/collections/$collectionId/items")
            .orderBy("addedAt", Query.Direction.DESCENDING)
            .limit(200)
            .get()
            .addOnSuccessListener { snap -> ShiftInViewLibraryFirestore.hydrateLiveState(snap.documents.map { ShiftInViewLibraryFirestore.libraryItem(it) }, onResult) }
            .addOnFailureListener { onResult(emptyList()) }
    }
}
