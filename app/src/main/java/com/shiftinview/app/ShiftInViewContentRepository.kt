package com.shiftinview.app

import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.Query

interface ShiftInViewContentDataSource {
    fun loadArticle(id: String, onResult: (ShiftInViewArticleCard?) -> Unit)
    fun loadCluster(id: String, onResult: (ShiftInViewStoryCluster?) -> Unit)
    fun loadClusterArticles(id: String, onResult: (List<ShiftInViewArticleCard>) -> Unit)
    fun loadClusters(onResult: (List<ShiftInViewStoryCluster>) -> Unit)
    fun loadInsight(id: String, onResult: (ShiftInViewArticleInsight?) -> Unit)
    fun loadSourceProfile(article: ShiftInViewArticleCard, onResult: (ShiftInViewSourceProfile?) -> Unit)
    fun loadArticleVersions(articleId: String, onResult: (List<ShiftInViewArticleVersion>) -> Unit)
    fun loadTrends(onResult: (List<ShiftInViewTrend>) -> Unit)
    fun loadTrend(label: String, onResult: (ShiftInViewTrend?) -> Unit)
    fun loadTimeline(type: String, label: String, onResult: (List<ShiftInViewTimelineEvent>) -> Unit)
    fun loadEntityClusters(type: String, label: String, onResult: (List<ShiftInViewRankedCluster>) -> Unit)
    fun loadRelated(articleId: String, onResult: (List<ShiftInViewRelatedArticle>) -> Unit)
    fun loadRelatedArticles(articleId: String, onResult: (List<ShiftInViewArticleCard>) -> Unit)
    fun loadArticlesByIdsChecked(ids: List<String>, onResult: (List<ShiftInViewArticleCard>, Int) -> Unit)
}

class ShiftInViewFirebaseContentDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewContentDataSource {
    override fun loadArticle(id: String, onResult: (ShiftInViewArticleCard?) -> Unit) {
        if (id.isBlank()) return onResult(null)
        firebase.db.collection(ARTICLES).document(id).get()
            .addOnSuccessListener { onResult(if (it.exists()) ShiftInViewFirestoreMappers.article(it) else null) }
            .addOnFailureListener { onResult(null) }
    }

    override fun loadCluster(id: String, onResult: (ShiftInViewStoryCluster?) -> Unit) {
        if (id.isBlank()) return onResult(null)
        loadClusterDocument(id) { direct ->
            if (direct != null) return@loadClusterDocument onResult(direct)
            firebase.db.collection(CLUSTER_ALIASES).document(id).get()
                .addOnSuccessListener { alias ->
                    val target = alias.getString("targetClusterId")
                    if (target.isNullOrBlank()) onResult(null) else loadClusterDocument(target, onResult)
                }
                .addOnFailureListener { onResult(null) }
        }
    }

    private fun loadClusterDocument(id: String, onResult: (ShiftInViewStoryCluster?) -> Unit) {
        firebase.db.collection(CLUSTERS).document(id).get()
            .addOnSuccessListener { onResult(if (it.exists()) ShiftInViewFirestoreMappers.cluster(it) else null) }
            .addOnFailureListener { onResult(null) }
    }

    override fun loadClusterArticles(id: String, onResult: (List<ShiftInViewArticleCard>) -> Unit) {
        loadCluster(id) { cluster ->
            if (cluster == null || cluster.articleIds.isEmpty()) return@loadCluster onResult(emptyList())
            loadArticlesByIds(cluster.articleIds.take(30)) { rows ->
                onResult(rows.sortedWith(compareBy<ShiftInViewArticleCard> { ShiftInViewDataPolicy.sourceRank(it.sourceType) }
                    .thenByDescending { it.publishedAt?.seconds ?: 0L }))
            }
        }
    }

    override fun loadClusters(onResult: (List<ShiftInViewStoryCluster>) -> Unit) {
        firebase.db.collection(CLUSTERS)
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(60)
            .get()
            .addOnSuccessListener { onResult(it.documents.map(ShiftInViewFirestoreMappers::cluster)) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadInsight(id: String, onResult: (ShiftInViewArticleInsight?) -> Unit) {
        firebase.db.collection(ARTICLE_INSIGHTS).document(id).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener onResult(null)
                onResult(
                    ShiftInViewArticleInsight(
                        articleId = id,
                        whatHappened = document.getString("whatHappened") ?: "",
                        whyItMatters = document.getString("whyItMatters") ?: "",
                        whatChanges = document.getString("whatChanges") ?: "",
                        whatToWatchNext = document.getString("whatToWatchNext") ?: "",
                        evidenceArticleIds = ShiftInViewDataPolicy.strings(document.get("evidenceArticleIds")),
                        confidence = document.getDouble("confidence") ?: 0.0,
                        generatedBy = document.getString("generatedBy") ?: "unknown",
                    )
                )
            }
            .addOnFailureListener { onResult(null) }
    }

    override fun loadSourceProfile(article: ShiftInViewArticleCard, onResult: (ShiftInViewSourceProfile?) -> Unit) {
        val sourceDomain = ShiftInViewDataPolicy.domain(article.sourceUrl).ifBlank { ShiftInViewDataPolicy.slug(article.sourceName) }
        if (sourceDomain.isBlank()) return onResult(null)
        firebase.db.collection(SOURCE_PROFILES).document(ShiftInViewDataPolicy.slug(sourceDomain)).get()
            .addOnSuccessListener { document ->
                if (!document.exists()) return@addOnSuccessListener onResult(null)
                onResult(
                    ShiftInViewSourceProfile(
                        id = document.id,
                        displayName = document.getString("displayName") ?: article.sourceName,
                        domain = document.getString("domain") ?: sourceDomain,
                        sourceType = document.getString("sourceType") ?: article.sourceType,
                        articleCount = document.getLong("articleCount") ?: 0,
                        primaryCount = document.getLong("primaryCount") ?: 0,
                        transparencyScore = document.getDouble("transparencyScore") ?: 0.0,
                        primaryRatio = document.getDouble("primaryRatio") ?: 0.0,
                        metadataCompleteness = document.getDouble("metadataCompleteness") ?: 0.0,
                        structuredClaimCoverage = document.getDouble("structuredClaimCoverage") ?: 0.0,
                        lastIndexedAt = document.getTimestamp("updatedAt"),
                    )
                )
            }
            .addOnFailureListener { onResult(null) }
    }

    override fun loadArticleVersions(articleId: String, onResult: (List<ShiftInViewArticleVersion>) -> Unit) {
        if (articleId.isBlank()) return onResult(emptyList())
        firebase.db.collection("$ARTICLES/$articleId/versions")
            .orderBy("capturedAt", Query.Direction.DESCENDING)
            .limit(20)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { document ->
                    ShiftInViewArticleVersion(
                        id = document.id,
                        title = document.getString("title") ?: "",
                        summary = document.getString("summary") ?: "",
                        sourceUrl = document.getString("sourceUrl") ?: "",
                        topics = ShiftInViewDataPolicy.strings(document.get("topics")),
                        entities = ShiftInViewDataPolicy.strings(document.get("entities")),
                        eventType = document.getString("eventType") ?: "Development",
                        changedFields = ShiftInViewDataPolicy.strings(document.get("changedFields")),
                        capturedAt = document.getTimestamp("capturedAt"),
                    )
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadTrends(onResult: (List<ShiftInViewTrend>) -> Unit) {
        firebase.db.collection(TRENDS).orderBy("momentum", Query.Direction.DESCENDING).limit(60).get()
            .addOnSuccessListener { onResult(it.documents.map { doc -> ShiftInViewFirestoreMappers.trend(doc) }) }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadTrend(label: String, onResult: (ShiftInViewTrend?) -> Unit) {
        firebase.db.collection(TRENDS).document(ShiftInViewDataPolicy.slug(label)).get()
            .addOnSuccessListener { onResult(if (it.exists()) ShiftInViewFirestoreMappers.trend(it, label) else null) }
            .addOnFailureListener { onResult(null) }
    }

    override fun loadTimeline(type: String, label: String, onResult: (List<ShiftInViewTimelineEvent>) -> Unit) {
        val id = "${ShiftInViewDataPolicy.normalizedTargetType(type)}_${ShiftInViewDataPolicy.slug(label)}"
        firebase.db.collection(TIMELINES).document(id).collection("events")
            .orderBy("publishedAt", Query.Direction.DESCENDING)
            .limit(120)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { document ->
                    ShiftInViewTimelineEvent(
                        articleId = document.getString("articleId") ?: document.id,
                        clusterId = document.getString("clusterId") ?: "",
                        title = document.getString("title") ?: "Untitled",
                        sourceName = document.getString("sourceName") ?: "",
                        sourceType = document.getString("sourceType") ?: "secondary",
                        publishedAt = document.getTimestamp("publishedAt"),
                        eventType = document.getString("eventType") ?: "Development",
                    )
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadEntityClusters(type: String, label: String, onResult: (List<ShiftInViewRankedCluster>) -> Unit) {
        val normalizedLabel = ShiftInViewDataPolicy.normalize(label)
        ShiftInViewProductRepository.loadPersonalizedClusters(100) { rows ->
            onResult(rows.filter { row ->
                val topicMatch = row.cluster.topics.any { ShiftInViewDataPolicy.normalize(it) == normalizedLabel }
                val entityMatch = row.cluster.entities.any { ShiftInViewDataPolicy.normalize(it) == normalizedLabel }
                if (type == "entity") entityMatch else topicMatch || entityMatch
            }.take(40))
        }
    }

    override fun loadRelated(articleId: String, onResult: (List<ShiftInViewRelatedArticle>) -> Unit) {
        if (articleId.isBlank()) return onResult(emptyList())
        firebase.db.collection("articleRelations/$articleId/related")
            .orderBy("visibleCount", Query.Direction.DESCENDING)
            .limit(12)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.filter { it.getBoolean("eligible") == true }.take(8)
                    .map { ShiftInViewRelatedArticle(it.id, it.getLong("visibleCount") ?: 0) })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun loadRelatedArticles(articleId: String, onResult: (List<ShiftInViewArticleCard>) -> Unit) {
        loadRelated(articleId) { relations ->
            if (relations.isEmpty()) return@loadRelated onResult(emptyList())
            val orderedIds = relations.map { it.articleId }
            loadArticlesByIds(orderedIds) { articles ->
                val byId = articles.associateBy { it.id }
                onResult(orderedIds.mapNotNull(byId::get))
            }
        }
    }

    private fun loadArticlesByIds(ids: List<String>, onResult: (List<ShiftInViewArticleCard>) -> Unit) =
        loadArticlesByIdsChecked(ids) { rows, _ -> onResult(rows) }

    override fun loadArticlesByIdsChecked(ids: List<String>, onResult: (List<ShiftInViewArticleCard>, Int) -> Unit) {
        val clean = ids.distinct().filter(String::isNotBlank).take(MAX_ARTICLE_HYDRATION)
        if (clean.isEmpty()) return onResult(emptyList(), 0)
        val rows = mutableListOf<ShiftInViewArticleCard>()
        val chunks = clean.chunked(FIRESTORE_IN_BATCH)
        var pending = chunks.size
        var failures = 0
        chunks.forEach { chunk ->
            firebase.db.collection(ARTICLES).whereIn(FieldPath.documentId(), chunk).get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) task.result?.documents?.forEach { rows += ShiftInViewFirestoreMappers.article(it) } else failures += 1
                    pending -= 1
                    if (pending == 0) onResult(rows.distinctBy { it.id }, failures)
                }
        }
    }

    private companion object {
        const val MAX_ARTICLE_HYDRATION = 300
        const val FIRESTORE_IN_BATCH = 30
        const val CLUSTERS = "storyClusters"
        const val CLUSTER_ALIASES = "clusterAliases"
        const val ARTICLES = "articles"
        const val ARTICLE_INSIGHTS = "articleInsights"
        const val SOURCE_PROFILES = "sourceProfiles"
        const val TRENDS = "trends"
        const val TIMELINES = "timelines"
    }
}

object ShiftInViewContentRepository : ShiftInViewContentDataSource {
    internal var dataSource: ShiftInViewContentDataSource = ShiftInViewFirebaseContentDataSource()
    override fun loadArticle(id: String, onResult: (ShiftInViewArticleCard?) -> Unit) = dataSource.loadArticle(id, onResult)
    override fun loadCluster(id: String, onResult: (ShiftInViewStoryCluster?) -> Unit) = dataSource.loadCluster(id, onResult)
    override fun loadClusterArticles(id: String, onResult: (List<ShiftInViewArticleCard>) -> Unit) = dataSource.loadClusterArticles(id, onResult)
    override fun loadClusters(onResult: (List<ShiftInViewStoryCluster>) -> Unit) = dataSource.loadClusters(onResult)
    override fun loadInsight(id: String, onResult: (ShiftInViewArticleInsight?) -> Unit) = dataSource.loadInsight(id, onResult)
    override fun loadSourceProfile(article: ShiftInViewArticleCard, onResult: (ShiftInViewSourceProfile?) -> Unit) = dataSource.loadSourceProfile(article, onResult)
    override fun loadArticleVersions(articleId: String, onResult: (List<ShiftInViewArticleVersion>) -> Unit) = dataSource.loadArticleVersions(articleId, onResult)
    override fun loadTrends(onResult: (List<ShiftInViewTrend>) -> Unit) = dataSource.loadTrends(onResult)
    override fun loadTrend(label: String, onResult: (ShiftInViewTrend?) -> Unit) = dataSource.loadTrend(label, onResult)
    override fun loadTimeline(type: String, label: String, onResult: (List<ShiftInViewTimelineEvent>) -> Unit) = dataSource.loadTimeline(type, label, onResult)
    override fun loadEntityClusters(type: String, label: String, onResult: (List<ShiftInViewRankedCluster>) -> Unit) = dataSource.loadEntityClusters(type, label, onResult)
    override fun loadRelated(articleId: String, onResult: (List<ShiftInViewRelatedArticle>) -> Unit) = dataSource.loadRelated(articleId, onResult)
    override fun loadRelatedArticles(articleId: String, onResult: (List<ShiftInViewArticleCard>) -> Unit) = dataSource.loadRelatedArticles(articleId, onResult)
    override fun loadArticlesByIdsChecked(ids: List<String>, onResult: (List<ShiftInViewArticleCard>, Int) -> Unit) = dataSource.loadArticlesByIdsChecked(ids, onResult)
}
