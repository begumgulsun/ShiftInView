package com.shiftinview.app

import com.google.firebase.firestore.Query

data class ShiftInViewFeedUserState(
    val interests: Set<String> = emptySet(),
    val followedTopics: Set<String> = emptySet(),
    val followedEntities: Set<String> = emptySet(),
    val followedSources: Set<String> = emptySet(),
    val hiddenSources: Set<String> = emptySet(),
    val blockedUsers: Set<String> = emptySet(),
    val readArticleIds: Set<String> = emptySet(),
    val topicWeights: Map<String, Double> = emptyMap(),
    val entityWeights: Map<String, Double> = emptyMap(),
    val eventWeights: Map<String, Double> = emptyMap(),
    val mutedTopics: Set<String> = emptySet(),
    val mutedEntities: Set<String> = emptySet(),
    val coverageScope: String = "global",
    val localRegions: Set<String> = emptySet(),
    val muteWords: Set<String> = emptySet(),
    val boostWords: Set<String> = emptySet(),
    val preferPrimaryResearchOfficial: Boolean = false,
    /** Positive affinity learned from the reader's own recent reading history. */
    val historyTopicWeights: Map<String, Double> = emptyMap(),
    val historyEntityWeights: Map<String, Double> = emptyMap(),
    val historyAuthorWeights: Map<String, Double> = emptyMap(),
    /** Development IDs recently shared by readers this user follows. */
    val followedReaderSharedClusterIds: Set<String> = emptySet(),
)

data class ShiftInViewFeedStateLoad(
    val state: ShiftInViewFeedUserState,
    val failedParts: Set<String> = emptySet(),
)

interface ShiftInViewFeedStateDataSource {
    fun load(userId: String, onResult: (ShiftInViewFeedStateLoad) -> Unit)
    fun invalidate()
}

class ShiftInViewFirebaseFeedStateDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewFeedStateDataSource {
    @Volatile private var cached: Cached? = null

    override fun invalidate() {
        cached = null
    }

    override fun load(userId: String, onResult: (ShiftInViewFeedStateLoad) -> Unit) {
        val now = System.currentTimeMillis()
        cached?.takeIf { it.uid == userId && now - it.loadedAtMs <= CACHE_TTL_MS }?.let {
            onResult(ShiftInViewFeedStateLoad(it.state, it.failedParts))
            return
        }

        var pending = 9
        val failures = linkedSetOf<String>()
        var interests = emptySet<String>()
        var followedTopics = emptySet<String>()
        var followedEntities = emptySet<String>()
        var followedSources = emptySet<String>()
        var hiddenSources = emptySet<String>()
        var blockedUsers = emptySet<String>()
        var readArticleIds = emptySet<String>()
        val topicWeights = mutableMapOf<String, Double>()
        val entityWeights = mutableMapOf<String, Double>()
        val eventWeights = mutableMapOf<String, Double>()
        var mutedTopics = emptySet<String>()
        var mutedEntities = emptySet<String>()
        var coverageScope = "global"
        var localRegions = emptySet<String>()
        var muteWords = emptySet<String>()
        var boostWords = emptySet<String>()
        var preferPrimaryResearchOfficial = false
        val historyTopicWeights = mutableMapOf<String, Double>()
        val historyEntityWeights = mutableMapOf<String, Double>()
        val historyAuthorWeights = mutableMapOf<String, Double>()
        var followedReaderSharedClusterIds = emptySet<String>()

        fun finishPart(failedPart: String? = null) {
            failedPart?.let(failures::add)
            pending -= 1
            if (pending != 0) return
            val state = ShiftInViewFeedUserState(
                interests, followedTopics, followedEntities, followedSources, hiddenSources, blockedUsers,
                readArticleIds, topicWeights.toMap(), entityWeights.toMap(), eventWeights.toMap(),
                mutedTopics, mutedEntities, coverageScope, localRegions, muteWords, boostWords, preferPrimaryResearchOfficial,
                historyTopicWeights.toMap(), historyEntityWeights.toMap(), historyAuthorWeights.toMap(), followedReaderSharedClusterIds,
            )
            if (failures.isEmpty()) cached = Cached(userId, state, System.currentTimeMillis(), emptySet())
            onResult(ShiftInViewFeedStateLoad(state, failures.toSet()))
        }

        firebase.db.document("users/$userId/preferences/interests").get()
            .addOnSuccessListener { doc ->
                interests = ShiftInViewDataPolicy.strings(doc.get("topics")).map(ShiftInViewDataPolicy::normalize).toSet()
                finishPart()
            }
            .addOnFailureListener { finishPart("interests") }

        firebase.db.collection("users/$userId/following").get()
            .addOnSuccessListener { snapshot ->
                followedTopics = snapshot.documents.filter { it.getString("type") == "topic" }
                    .map { ShiftInViewDataPolicy.normalize(it.getString("label").orEmpty()) }.filter(String::isNotBlank).toSet()
                followedEntities = snapshot.documents.filter { it.getString("type") == "entity" }
                    .map { ShiftInViewDataPolicy.normalize(it.getString("label").orEmpty()) }.filter(String::isNotBlank).toSet()
                followedSources = snapshot.documents.filter { it.getString("type") == "source" }
                    .map { ShiftInViewDataPolicy.normalize(it.getString("label").orEmpty()) }.filter(String::isNotBlank).toSet()
                finishPart()
            }
            .addOnFailureListener { finishPart("following") }

        firebase.db.collection("users/$userId/hiddenSources").get()
            .addOnSuccessListener { snapshot ->
                hiddenSources = snapshot.documents.flatMap { listOfNotNull(it.getString("source"), it.getString("domain")) }
                    .map(ShiftInViewDataPolicy::normalize).filter(String::isNotBlank).toSet()
                finishPart()
            }
            .addOnFailureListener { finishPart("hiddenSources") }

        firebase.db.collection("users/$userId/blockedUsers").get()
            .addOnSuccessListener { snapshot ->
                blockedUsers = snapshot.documents.map { it.getString("blockedUid") ?: it.id }.toSet()
                finishPart()
            }
            .addOnFailureListener { finishPart("blockedUsers") }

        firebase.db.collection("users/$userId/readingEvents")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(150).get()
            .addOnSuccessListener { snapshot ->
                readArticleIds = snapshot.documents.map { it.id }.toSet()
                snapshot.documents.forEachIndexed { index, doc ->
                    // Recency-decayed local affinity. It is deliberately small and never changes evidence scores.
                    val weight = (1.0 - index.coerceAtMost(100) / 125.0).coerceAtLeast(0.2)
                    ShiftInViewDataPolicy.strings(doc.get("topics")).forEach { raw ->
                        val key = ShiftInViewDataPolicy.normalize(raw)
                        if (key.isNotBlank()) historyTopicWeights[key] = (historyTopicWeights[key] ?: 0.0) + weight
                    }
                    ShiftInViewDataPolicy.strings(doc.get("entities")).forEach { raw ->
                        val key = ShiftInViewDataPolicy.normalize(raw)
                        if (key.isNotBlank()) historyEntityWeights[key] = (historyEntityWeights[key] ?: 0.0) + weight
                    }
                    doc.getString("authorUid")?.trim()?.takeIf(String::isNotBlank)?.let { authorUid ->
                        historyAuthorWeights[authorUid] = (historyAuthorWeights[authorUid] ?: 0.0) + weight
                    }
                }
                finishPart()
            }
            .addOnFailureListener { finishPart("readingEvents") }

        firebase.db.collection("userFollows").whereEqualTo("followerUid", userId).limit(90).get()
            .addOnSuccessListener { follows ->
                val targetUids = follows.documents.mapNotNull { it.getString("targetUid") }.distinct().take(90)
                if (targetUids.isEmpty()) {
                    followedReaderSharedClusterIds = emptySet()
                    finishPart()
                } else {
                    val chunks = targetUids.chunked(30)
                    val clusterIds = linkedSetOf<String>()
                    var remaining = chunks.size
                    var failed = false
                    chunks.forEach { chunk ->
                        firebase.db.collection("publicShares").whereIn("uid", chunk).limit(90).get()
                            .addOnCompleteListener { task ->
                                if (task.isSuccessful) task.result?.documents?.mapNotNullTo(clusterIds) { it.getString("clusterId") }
                                else failed = true
                                remaining -= 1
                                if (remaining == 0) {
                                    followedReaderSharedClusterIds = clusterIds
                                    finishPart(if (failed) "readerShares" else null)
                                }
                            }
                    }
                }
            }
            .addOnFailureListener { finishPart("readerShares") }

        firebase.db.collection("users/$userId/mutedTargets").get()
            .addOnSuccessListener { snapshot ->
                val nowSeconds = System.currentTimeMillis() / 1_000L
                val active = snapshot.documents.filter { doc ->
                    val until = doc.getTimestamp("until")?.seconds
                    until == null || until > nowSeconds
                }
                mutedTopics = active.filter { it.getString("type") == "topic" }
                    .map { ShiftInViewDataPolicy.normalize(it.getString("label").orEmpty()) }.filter(String::isNotBlank).toSet()
                mutedEntities = active.filter { it.getString("type") == "entity" }
                    .map { ShiftInViewDataPolicy.normalize(it.getString("label").orEmpty()) }.filter(String::isNotBlank).toSet()
                finishPart()
            }
            .addOnFailureListener { finishPart("mutedTargets") }


        firebase.db.document("users/$userId/preferences/feedControls").get()
            .addOnSuccessListener { doc ->
                coverageScope = doc.getString("scope")?.takeIf { it == "local" } ?: "global"
                localRegions = ShiftInViewDataPolicy.strings(doc.get("localRegions")).map(ShiftInViewDataPolicy::normalize).toSet()
                muteWords = ShiftInViewDataPolicy.strings(doc.get("muteWords")).map(ShiftInViewDataPolicy::normalize).toSet()
                boostWords = ShiftInViewDataPolicy.strings(doc.get("boostWords")).map(ShiftInViewDataPolicy::normalize).toSet()
                preferPrimaryResearchOfficial = doc.getBoolean("preferPrimaryResearchOfficial") == true
                finishPart()
            }
            .addOnFailureListener { finishPart("feedControls") }

        firebase.db.collection("users/$userId/feedFeedback")
            .orderBy("createdAt", Query.Direction.DESCENDING).limit(300).get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { doc ->
                    val delta = when (doc.getString("action")) { "more" -> 1.2; "less" -> -1.8; else -> 0.0 }
                    ShiftInViewDataPolicy.strings(doc.get("topics")).forEach { value ->
                        val key = ShiftInViewDataPolicy.normalize(value)
                        topicWeights[key] = (topicWeights[key] ?: 0.0) + delta
                    }
                    ShiftInViewDataPolicy.strings(doc.get("entities")).forEach { value ->
                        val key = ShiftInViewDataPolicy.normalize(value)
                        entityWeights[key] = (entityWeights[key] ?: 0.0) + delta
                    }
                    val eventType = ShiftInViewDataPolicy.normalize(doc.getString("eventType").orEmpty())
                    if (eventType.isNotBlank()) eventWeights[eventType] = (eventWeights[eventType] ?: 0.0) + delta
                }
                finishPart()
            }
            .addOnFailureListener { finishPart("feedFeedback") }
    }

    private data class Cached(
        val uid: String,
        val state: ShiftInViewFeedUserState,
        val loadedAtMs: Long,
        val failedParts: Set<String>,
    )

    private companion object { const val CACHE_TTL_MS = 60_000L }
}

object ShiftInViewFeedStateRepository : ShiftInViewFeedStateDataSource {
    internal var dataSource: ShiftInViewFeedStateDataSource = ShiftInViewFirebaseFeedStateDataSource()
    override fun load(userId: String, onResult: (ShiftInViewFeedStateLoad) -> Unit) = dataSource.load(userId, onResult)
    override fun invalidate() = dataSource.invalidate()

    fun hasCriticalFailure(failedParts: Set<String>): Boolean =
        failedParts.any { it == "hiddenSources" || it == "blockedUsers" || it == "mutedTargets" }
}
