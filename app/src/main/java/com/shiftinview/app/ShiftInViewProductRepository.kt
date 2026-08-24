package com.shiftinview.app

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import kotlin.math.max

object ShiftInViewProductRepository {
    private val db = ShiftInViewFirebase.db
    private val auth = ShiftInViewFirebase.auth

    private const val MAX_ARTICLE_HYDRATION = 300
    private const val CLUSTERS = "storyClusters"

    private fun uid(): String? = ShiftInViewSession.readableUid()

    fun loadPersonalizedClusters(
        limit: Long = 45,
        onResult: (List<ShiftInViewRankedCluster>) -> Unit
    ) = loadPersonalizedClustersChecked(limit) { onResult(it.rows) }

    fun loadPersonalizedClustersChecked(
        limit: Long = 45,
        onResult: (ShiftInViewRankedLoad) -> Unit
    ) {
        val userId = uid()
        val safeLimit = limit.coerceIn(1L, 180L)
        val candidateLimit = max(safeLimit * 3, 120L).coerceAtMost(600L)

        db.collection(CLUSTERS)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(candidateLimit)
            .get()
            .addOnSuccessListener { snapshot ->
                val clusters = snapshot.documents.map(ShiftInViewFirestoreMappers::cluster)
                if (userId == null) {
                    hydrateAndRankChecked(clusters, emptyState(), safeLimit, onResult)
                } else {
                    loadStateChecked(userId) { state, failedParts ->
                        if (failedParts.any(::isCriticalStatePart)) {
                            onResult(ShiftInViewRankedLoad(emptyList(), errorMessage = STATE_CONTROLS_LOAD_FAILED))
                        } else {
                            hydrateAndRankChecked(clusters, state, safeLimit) { load ->
                                onResult(withStateWarning(load, failedParts))
                            }
                        }
                    }
                }
            }
            .addOnFailureListener {
                onResult(
                    ShiftInViewRankedLoad(
                        rows = emptyList(),
                        errorMessage = "ShiftInView could not load developments. Check your connection and try again."
                    )
                )
            }
    }

    fun loadFollowingClusters(
        limit: Long = 80,
        onResult: (List<ShiftInViewRankedCluster>) -> Unit
    ) = loadFollowingClustersChecked(limit) { onResult(it.rows) }

    fun loadFollowingClustersChecked(
        limit: Long = 80,
        onResult: (ShiftInViewRankedLoad) -> Unit
    ) {
        val userId = uid() ?: return onResult(ShiftInViewRankedLoad(emptyList()))
        val safeLimit = limit.coerceIn(1L, 180L)
        loadStateChecked(userId) { state, failedParts ->
            if ("following" in failedParts || failedParts.any(::isCriticalStatePart)) {
                onResult(ShiftInViewRankedLoad(emptyList(), errorMessage = STATE_CONTROLS_LOAD_FAILED))
                return@loadStateChecked
            }
            if (state.followedTopics.isEmpty() && state.followedEntities.isEmpty() && state.followedSources.isEmpty()) {
                onResult(ShiftInViewRankedLoad(emptyList()))
                return@loadStateChecked
            }
            val candidateLimit = max(safeLimit * 5, 240L).coerceAtMost(800L)
            db.collection(CLUSTERS)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(candidateLimit)
                .get()
                .addOnSuccessListener { snapshot ->
                    // Correctness rule: filter by explicit follows BEFORE ranking/truncation.
                    // Otherwise a followed development can disappear merely because it was
                    // outside the globally ranked top-N candidate set.
                    val followedClusters = snapshot.documents
                        .map(ShiftInViewFirestoreMappers::cluster)
                        .filter { cluster ->
                            ShiftInViewFollowingPolicy.matches(
                                cluster.topics,
                                cluster.entities,
                                cluster.sourceNames,
                                state.followedTopics,
                                state.followedEntities,
                                state.followedSources,
                            )
                        }
                    hydrateAndRankChecked(followedClusters, state, safeLimit) { load ->
                        onResult(withStateWarning(load, failedParts))
                    }
                }
                .addOnFailureListener {
                    onResult(
                        ShiftInViewRankedLoad(
                            rows = emptyList(),
                            errorMessage = "ShiftInView could not load followed developments. Check your connection and try again."
                        )
                    )
                }
        }
    }

    private fun hydrateAndRank(
        clusters: List<ShiftInViewStoryCluster>,
        state: ShiftInViewFeedUserState,
        limit: Long,
        onResult: (List<ShiftInViewRankedCluster>) -> Unit
    ) = hydrateAndRankChecked(clusters, state, limit) { onResult(it.rows) }

    private fun hydrateAndRankChecked(
        clusters: List<ShiftInViewStoryCluster>,
        state: ShiftInViewFeedUserState,
        limit: Long,
        onResult: (ShiftInViewRankedLoad) -> Unit
    ) {
        if (clusters.isEmpty()) return onResult(ShiftInViewRankedLoad(emptyList()))

        val canonicalIds = clusters
            .map { it.canonicalArticleId }
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_ARTICLE_HYDRATION)
        if (canonicalIds.isEmpty()) return onResult(ShiftInViewRankedLoad(emptyList()))

        ShiftInViewContentRepository.loadArticlesByIdsChecked(canonicalIds) { articleList, failedChunks ->
            val articles = articleList.associateBy { it.id }
            val nowSeconds = System.currentTimeMillis() / 1_000L

            val ranked = clusters.mapNotNull { cluster ->
                val article = articles[cluster.canonicalArticleId] ?: return@mapNotNull null
                if (!ShiftInViewRankingEngine.isVisible(cluster, article, state)) return@mapNotNull null
                ShiftInViewRankingEngine.rank(cluster, article, state, nowSeconds)
            }
                .sortedByDescending { it.score }
                .take(limit.toInt())

            val message = if (failedChunks > 0) {
                if (ranked.isEmpty()) {
                    "Developments were found, but article details could not be loaded. Try again."
                } else {
                    "Some development details could not be loaded. Showing the available results."
                }
            } else ""
            onResult(
                ShiftInViewRankedLoad(
                    rows = ranked,
                    partial = failedChunks > 0,
                    errorMessage = message,
                )
            )
        }
    }

    /** Global recent-development browse path for filter-only Advanced Search. */
    fun loadRecentClustersChecked(
        candidateLimit: Long = 600,
        resultLimit: Long = 180,
        onResult: (ShiftInViewRankedLoad) -> Unit,
    ) {
        val safeCandidates = candidateLimit.coerceIn(80L, 800L)
        val safeResult = resultLimit.coerceIn(1L, 240L)
        db.collection(CLUSTERS).orderBy("updatedAt", Query.Direction.DESCENDING).limit(safeCandidates).get()
            .addOnSuccessListener { snapshot ->
                val clusters = snapshot.documents.map(ShiftInViewFirestoreMappers::cluster)
                val userId = uid()
                if (userId == null) {
                    hydrateAndRankChecked(clusters, emptyState(), safeResult, onResult)
                } else {
                    loadStateChecked(userId) { state, failedParts ->
                        if (failedParts.any(::isCriticalStatePart)) onResult(ShiftInViewRankedLoad(emptyList(), errorMessage = STATE_CONTROLS_LOAD_FAILED))
                        else hydrateAndRankChecked(clusters, state, safeResult) { load -> onResult(withStateWarning(load, failedParts)) }
                    }
                }
            }
            .addOnFailureListener { onResult(ShiftInViewRankedLoad(emptyList(), errorMessage = "ShiftInView could not load recent developments. Check your connection and try again.")) }
    }

    fun search(
        query: String,
        onResult: (List<ShiftInViewSearchSuggestion>, List<ShiftInViewRankedCluster>) -> Unit
    ) = searchChecked(query) { onResult(it.suggestions, it.rows) }

    fun searchChecked(
        query: String,
        onResult: (ShiftInViewSearchLoad) -> Unit
    ) {
        val normalizedQuery = ShiftInViewSearchPolicy.normalize(query)
        if (normalizedQuery.length < 2) return onResult(ShiftInViewSearchLoad())

        // Search is intentionally global, not a filter over the personalized For You feed.
        // Newly indexed clusters use discoveryKeys; a recent-window fallback keeps pre-earlier release
        // data discoverable until a one-time backfill is run.
        val documents = linkedMapOf<String, DocumentSnapshot>()
        var pending = 2
        var queryFailures = 0

        fun complete(failed: Boolean = false) {
            if (failed) queryFailures += 1
            pending -= 1
            if (pending != 0) return
            if (documents.isEmpty() && queryFailures >= 2) {
                onResult(ShiftInViewSearchLoad(errorMessage = "Search could not reach ShiftInView data. Check your connection and try again."))
                return
            }
            val allClusters = documents.values.map(ShiftInViewFirestoreMappers::cluster)
            val exactMatches = allClusters.filter { matchesSearch(it, normalizedQuery) }.take(220)
            val closestFallback = exactMatches.isEmpty()
            val matchedClusters = if (!closestFallback) {
                exactMatches
            } else {
                allClusters
                    .map { cluster ->
                        cluster to ShiftInViewSearchPolicy.similarityScore(
                            title = cluster.title,
                            eventType = cluster.eventType,
                            topics = cluster.topics,
                            entities = cluster.entities,
                            sourceNames = cluster.sourceNames,
                            query = normalizedQuery,
                        )
                    }
                    .filter { (_, score) -> score >= 0.25 }
                    .sortedByDescending { (_, score) -> score }
                    .take(40)
                    .map { (cluster, _) -> cluster }
            }

            val userId = uid()
            val rank: (ShiftInViewFeedUserState) -> Unit = { state ->
                hydrateAndRankChecked(matchedClusters, state, 80) { load ->
                    val filtered = load.rows.take(40)
                    ShiftInViewContentRepository.loadTrends { trends ->
                        val suggestions = linkedMapOf<String, ShiftInViewSearchSuggestion>()
                        filtered.forEach { row ->
                            row.cluster.entities
                                .filter { ShiftInViewSearchPolicy.normalize(it).contains(normalizedQuery) }
                                .forEach { value ->
                                    suggestions["e:$value"] = ShiftInViewSearchSuggestion("entity", value, "Entity")
                                }
                            row.cluster.topics
                                .filter { ShiftInViewSearchPolicy.normalize(it).contains(normalizedQuery) }
                                .forEach { value ->
                                    suggestions["t:$value"] = ShiftInViewSearchSuggestion("topic", value, "Topic")
                                }
                        }
                        trends.filter { ShiftInViewSearchPolicy.normalize(it.displayName).contains(normalizedQuery) }
                            .forEach { trend ->
                                suggestions["t:${trend.displayName}"] = ShiftInViewSearchSuggestion(
                                    type = "topic",
                                    label = trend.displayName,
                                    subtitle = trend.status
                                )
                            }
                        val warning = when {
                            load.partial -> load.errorMessage
                            queryFailures > 0 -> "Search is showing partial results because one data path could not be reached."
                            else -> ""
                        }
                        onResult(
                            ShiftInViewSearchLoad(
                                suggestions = suggestions.values.take(10),
                                rows = filtered,
                                partial = warning.isNotBlank(),
                                closestFallback = closestFallback && filtered.isNotEmpty(),
                                errorMessage = warning,
                            )
                        )
                    }
                }
            }
            if (userId == null) {
                rank(emptyState())
            } else {
                loadStateChecked(userId) { state, failedParts ->
                    if (failedParts.any(::isCriticalStatePart)) {
                        onResult(ShiftInViewSearchLoad(errorMessage = STATE_CONTROLS_LOAD_FAILED))
                    } else {
                        rank(state)
                    }
                }
            }
        }

        val discoveryKey = ShiftInViewSearchPolicy.discoveryQueryKey(normalizedQuery)
        if (discoveryKey.isBlank()) {
            pending -= 1
        } else {
            db.collection(CLUSTERS)
                .whereArrayContains("discoveryKeys", discoveryKey)
                .limit(220)
                .get()
                .addOnSuccessListener { snapshot ->
                    snapshot.documents.forEach { documents[it.id] = it }
                    complete()
                }
                .addOnFailureListener { complete(failed = true) }
        }

        db.collection(CLUSTERS)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(600)
            .get()
            .addOnSuccessListener { snapshot ->
                snapshot.documents.forEach { documents[it.id] = it }
                complete()
            }
            .addOnFailureListener { complete(failed = true) }
    }

    private fun matchesSearch(cluster: ShiftInViewStoryCluster, normalizedQuery: String): Boolean =
        ShiftInViewSearchPolicy.matches(
            title = cluster.title,
            eventType = cluster.eventType,
            topics = cluster.topics,
            entities = cluster.entities,
            sourceNames = cluster.sourceNames,
            normalizedQuery = normalizedQuery,
        )

    private fun emptyState() = ShiftInViewFeedUserState()

    private fun loadStateChecked(userId: String, onResult: (ShiftInViewFeedUserState, Set<String>) -> Unit) {
        ShiftInViewFeedStateRepository.load(userId) { load -> onResult(load.state, load.failedParts) }
    }

    private fun isCriticalStatePart(part: String): Boolean =
        ShiftInViewFeedStateRepository.hasCriticalFailure(setOf(part))

    private fun withStateWarning(load: ShiftInViewRankedLoad, failedParts: Set<String>): ShiftInViewRankedLoad {
        if (failedParts.isEmpty() || load.failed) return load
        val message = if (load.errorMessage.isBlank()) STATE_PERSONALIZATION_PARTIAL else load.errorMessage
        return load.copy(partial = true, errorMessage = message)
    }

    private const val STATE_PERSONALIZATION_PARTIAL = "Some personalization signals could not be loaded. Ranking is using the available signals."
    private const val STATE_CONTROLS_LOAD_FAILED = "Your privacy or personalization controls could not be loaded safely. Try again."
}
