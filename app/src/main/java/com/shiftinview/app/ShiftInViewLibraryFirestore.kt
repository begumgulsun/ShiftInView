package com.shiftinview.app

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath

/** Shared snapshot/mapping helpers for saved items and collections. */
internal object ShiftInViewLibraryFirestore {
    private val db = ShiftInViewFirebase.db

    fun snapshot(cluster: ShiftInViewStoryCluster): Map<String, Any> = mapOf(
        "clusterId" to cluster.id,
        "title" to cluster.title,
        "eventType" to cluster.eventType,
        "signalScore" to cluster.signalScore,
        "localizedTitles" to cluster.localizedTitles,
        "updatedAt" to (cluster.updatedAt ?: Timestamp(0, 0)),
        "lastMaterialChangeAt" to (cluster.lastMaterialChangeAt ?: Timestamp(0, 0)),
        "lastMaterialChangeSummary" to cluster.lastMaterialChangeSummary,
        "lastMaterialChangeKinds" to cluster.lastMaterialChangeKinds,
        "materialityScore" to cluster.materialityScore,
        "topics" to cluster.topics,
        "entities" to cluster.entities,
    )

    fun stringList(value: Any?): List<String> =
        (value as? List<*>)?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) } ?: emptyList()

    fun libraryItem(doc: com.google.firebase.firestore.DocumentSnapshot) = ShiftInViewLibraryItem(
        clusterId = doc.getString("clusterId") ?: doc.id,
        title = doc.getString("title") ?: "Development",
        eventType = doc.getString("eventType") ?: "Development",
        signalScore = doc.getDouble("signalScore") ?: 0.0,
        savedAt = doc.getTimestamp("savedAt"),
        lastViewedAt = doc.getTimestamp("lastViewedAt"),
        viewCount = doc.getLong("viewCount") ?: 0L,
        localizedTitles = (doc.get("localizedTitles") as? Map<*, *>)
            ?.mapNotNull { (key, value) ->
                val k = key?.toString().orEmpty()
                val v = value?.toString().orEmpty()
                if (k.isBlank() || v.isBlank()) null else k to v
            }
            ?.toMap() ?: emptyMap(),
        note = doc.getString("note") ?: "",
        lastMaterialChangeAt = doc.getTimestamp("lastMaterialChangeAt"),
        lastMaterialChangeSummary = doc.getString("lastMaterialChangeSummary") ?: "",
        lastMaterialChangeKinds = stringList(doc.get("lastMaterialChangeKinds")),
        materialityScore = doc.getDouble("materialityScore") ?: 0.0,
        topics = stringList(doc.get("topics")),
        entities = stringList(doc.get("entities")),
    )

    fun hydrateLiveState(items: List<ShiftInViewLibraryItem>, onResult: (List<ShiftInViewLibraryItem>) -> Unit) {
        if (items.isEmpty()) return onResult(emptyList())
        val chunks = items.map { it.clusterId }.distinct().chunked(30)
        val live = mutableMapOf<String, com.google.firebase.firestore.DocumentSnapshot>()
        var pending = chunks.size
        chunks.forEach { ids ->
            db.collection("storyClusters").whereIn(FieldPath.documentId(), ids).get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) task.result?.documents?.forEach { live[it.id] = it }
                    pending -= 1
                    if (pending == 0) {
                        onResult(items.map { item ->
                            val doc = live[item.clusterId]
                            if (doc == null) item else item.copy(
                                title = doc.getString("title") ?: item.title,
                                eventType = doc.getString("eventType") ?: item.eventType,
                                signalScore = doc.getDouble("signalScore") ?: item.signalScore,
                                localizedTitles = (doc.get("localizedTitles") as? Map<*, *>)?.mapNotNull { (k, v) ->
                                    val key = k?.toString().orEmpty(); val value = v?.toString().orEmpty()
                                    if (key.isBlank() || value.isBlank()) null else key to value
                                }?.toMap() ?: item.localizedTitles,
                                lastMaterialChangeAt = doc.getTimestamp("lastMaterialChangeAt"),
                                lastMaterialChangeSummary = doc.getString("lastMaterialChangeSummary") ?: "",
                                lastMaterialChangeKinds = stringList(doc.get("lastMaterialChangeKinds")),
                                materialityScore = doc.getDouble("materialityScore") ?: 0.0,
                                topics = stringList(doc.get("topics")),
                                entities = stringList(doc.get("entities")),
                            )
                        })
                    }
                }
        }
    }
}
