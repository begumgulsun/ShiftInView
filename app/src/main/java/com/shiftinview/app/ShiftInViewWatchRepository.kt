package com.shiftinview.app

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import java.util.Locale

interface ShiftInViewWatchDataSource {
    fun createWatchlist(name: String, topics: List<String>, entities: List<String>, onDone: (Boolean) -> Unit)
    fun loadWatchlists(onResult: (List<ShiftInViewWatchlist>) -> Unit)
    fun loadWatchlistFeed(watchlist: ShiftInViewWatchlist, onResult: (List<ShiftInViewRankedCluster>) -> Unit)
    fun deleteWatchlist(id: String, onDone: (Boolean) -> Unit)
    fun createAlert(type: String, label: String, eventType: String, highSignalOnly: Boolean, onDone: (Boolean) -> Unit)
    fun loadAlerts(onResult: (List<ShiftInViewAlert>) -> Unit)
    fun deleteAlert(id: String, onDone: (Boolean) -> Unit)
}

class ShiftInViewFirebaseWatchDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewWatchDataSource {
    private fun uid(): String? = ShiftInViewSession.readableUid()

    override fun createWatchlist(name: String, topics: List<String>, entities: List<String>, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        val cleanName = name.trim().take(120)
        if (cleanName.isBlank()) return onDone(false)
        val payload = mapOf(
            "name" to cleanName,
            "topics" to topics.map(String::trim).filter(String::isNotBlank).distinct().take(30),
            "entities" to entities.map(String::trim).filter(String::isNotBlank).distinct().take(30),
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        val ref = firebase.db.collection("users/$userId/watchlists").document()
        if (ShiftInViewSession.isPreview()) { ref.set(payload); onDone(true) }
        else ref.set(payload).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun loadWatchlists(onResult: (List<ShiftInViewWatchlist>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        firebase.db.collection("users/$userId/watchlists")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { document ->
                    ShiftInViewWatchlist(
                        id = document.id,
                        name = document.getString("name") ?: "Watchlist",
                        topics = strings(document.get("topics")),
                        entities = strings(document.get("entities")),
                        createdAt = document.getTimestamp("createdAt"),
                    )
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadWatchlistFeed(watchlist: ShiftInViewWatchlist, onResult: (List<ShiftInViewRankedCluster>) -> Unit) {
        val topics = watchlist.topics.map(::norm).toSet()
        val entities = watchlist.entities.map(::norm).toSet()
        ShiftInViewProductRepository.loadPersonalizedClusters(100) { rows ->
            onResult(rows.filter { row ->
                row.cluster.topics.any { norm(it) in topics } || row.cluster.entities.any { norm(it) in entities }
            })
        }
    }

    override fun deleteWatchlist(id: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        if (id.isBlank()) return onDone(false)
        val ref = firebase.db.document("users/$userId/watchlists/$id")
        if (ShiftInViewSession.isPreview()) { ref.delete(); onDone(true) }
        else ref.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun createAlert(type: String, label: String, eventType: String, highSignalOnly: Boolean, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        val cleanLabel = label.trim().take(160)
        if (cleanLabel.isBlank()) return onDone(false)
        val payload = mapOf(
            "type" to normalizedType(type),
            "label" to cleanLabel,
            "normalizedLabel" to norm(cleanLabel),
            "eventType" to eventType.trim().take(80),
            "highSignalOnly" to highSignalOnly,
            "enabled" to true,
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        val ref = firebase.db.collection("users/$userId/alerts").document()
        if (ShiftInViewSession.isPreview()) { ref.set(payload); onDone(true) }
        else ref.set(payload).addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun loadAlerts(onResult: (List<ShiftInViewAlert>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        firebase.db.collection("users/$userId/alerts").limit(100).get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { document ->
                    ShiftInViewAlert(
                        id = document.id,
                        type = document.getString("type") ?: "topic",
                        label = document.getString("label") ?: "",
                        eventType = document.getString("eventType") ?: "",
                        highSignalOnly = document.getBoolean("highSignalOnly") == true,
                        enabled = document.getBoolean("enabled") != false,
                    )
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun deleteAlert(id: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        if (id.isBlank()) return onDone(false)
        val ref = firebase.db.document("users/$userId/alerts/$id")
        if (ShiftInViewSession.isPreview()) { ref.delete(); onDone(true) }
        else ref.delete().addOnSuccessListener { onDone(true) }.addOnFailureListener { onDone(false) }
    }

    private fun strings(value: Any?): List<String> = (value as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
    private fun normalizedType(type: String): String = if (type == "entity") "entity" else "topic"
    private fun norm(value: String): String = value.lowercase(Locale.ROOT).trim().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
}

object ShiftInViewWatchRepository : ShiftInViewWatchDataSource {
    internal var dataSource: ShiftInViewWatchDataSource = ShiftInViewFirebaseWatchDataSource()
    override fun createWatchlist(name: String, topics: List<String>, entities: List<String>, onDone: (Boolean) -> Unit) = dataSource.createWatchlist(name, topics, entities, onDone)
    override fun loadWatchlists(onResult: (List<ShiftInViewWatchlist>) -> Unit) = dataSource.loadWatchlists(onResult)
    override fun loadWatchlistFeed(watchlist: ShiftInViewWatchlist, onResult: (List<ShiftInViewRankedCluster>) -> Unit) = dataSource.loadWatchlistFeed(watchlist, onResult)
    override fun deleteWatchlist(id: String, onDone: (Boolean) -> Unit) = dataSource.deleteWatchlist(id, onDone)
    override fun createAlert(type: String, label: String, eventType: String, highSignalOnly: Boolean, onDone: (Boolean) -> Unit) = dataSource.createAlert(type, label, eventType, highSignalOnly, onDone)
    override fun loadAlerts(onResult: (List<ShiftInViewAlert>) -> Unit) = dataSource.loadAlerts(onResult)
    override fun deleteAlert(id: String, onDone: (Boolean) -> Unit) = dataSource.deleteAlert(id, onDone)
}
