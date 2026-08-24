package com.shiftinview.app

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

interface ShiftInViewPersonalizationActionDataSource {
    fun follow(type: String, label: String, onDone: (Boolean) -> Unit)
    fun unfollow(type: String, label: String, onDone: (Boolean) -> Unit)
    fun isFollowing(type: String, label: String, onResult: (Boolean) -> Unit)
    fun loadFollowing(onResult: (List<Triple<String, String, String>>) -> Unit)
    fun saveInterests(topics: List<String>, onboardingComplete: Boolean, onDone: (Boolean) -> Unit)
    fun isOnboardingComplete(onResult: (Boolean) -> Unit)
    fun recordFeedback(article: ShiftInViewArticleCard, action: String, onDone: (Boolean) -> Unit)
    fun recordReading(articleId: String)
    fun blockUser(blockedUid: String, onDone: (Boolean) -> Unit)
    fun recordEntityVisit(type: String, label: String)
    fun loadSinceLastVisit(type: String, label: String, onResult: (List<ShiftInViewTimelineEvent>) -> Unit)
}

class ShiftInViewFirebasePersonalizationActionDataSource(
    private val firebase: ShiftInViewFirebaseAccess = ShiftInViewFirebase,
) : ShiftInViewPersonalizationActionDataSource {
    private fun uid(): String? = firebase.auth.currentUser?.uid ?: ShiftInViewSession.PREVIEW_UID.takeIf { ShiftInViewSession.isPreview() }
    private fun invalidate() = ShiftInViewFeedStateRepository.invalidate()

    override fun follow(type: String, label: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        val cleanType = normalizedType(type)
        val cleanLabel = label.trim().take(160)
        if (cleanLabel.isBlank()) return onDone(false)
        val ref = firebase.db.document("users/$userId/following/${cleanType}_${slug(cleanLabel)}")
        val payload = mapOf(
            "type" to cleanType,
            "label" to cleanLabel,
            "normalizedLabel" to norm(cleanLabel),
            "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
        )
        if (ShiftInViewSession.isPreview()) { ref.set(payload); invalidate(); onDone(true) }
        else ref.set(payload).addOnSuccessListener { invalidate(); onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun unfollow(type: String, label: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        val key = "${normalizedType(type)}_${slug(label)}"
        val ref = firebase.db.document("users/$userId/following/$key")
        if (ShiftInViewSession.isPreview()) { ref.delete(); invalidate(); onDone(true) }
        else ref.delete().addOnSuccessListener { invalidate(); onDone(true) }.addOnFailureListener { onDone(false) }
    }

    override fun isFollowing(type: String, label: String, onResult: (Boolean) -> Unit) {
        val userId = uid() ?: return onResult(false)
        firebase.db.document("users/$userId/following/${normalizedType(type)}_${slug(label)}").get()
            .addOnSuccessListener { onResult(it.exists()) }
            .addOnFailureListener { onResult(false) }
    }

    override fun loadFollowing(onResult: (List<Triple<String, String, String>>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        firebase.db.collection("users/$userId/following")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .get()
            .addOnSuccessListener { snapshot ->
                onResult(snapshot.documents.map { document ->
                    Triple(document.id, document.getString("type") ?: "topic", document.getString("label") ?: document.id)
                })
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    override fun saveInterests(topics: List<String>, onboardingComplete: Boolean, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        val cleanTopics = topics.map { it.trim().take(160) }.filter(String::isNotBlank).distinct().take(30)
        if (ShiftInViewSession.isPreview()) {
            firebase.db.document("users/$userId/preferences/interests").set(
                mapOf("topics" to cleanTopics, "onboardingComplete" to onboardingComplete, "updatedAt" to com.google.firebase.Timestamp.now()),
                SetOptions.merge(),
            )
            cleanTopics.forEach { topic ->
                firebase.db.document("users/$userId/following/topic_${slug(topic)}").set(
                    mapOf("type" to "topic", "label" to topic, "normalizedLabel" to norm(topic), "createdAt" to com.google.firebase.Timestamp.now()),
                    SetOptions.merge(),
                )
            }
            invalidate(); onDone(true); return
        }
        val batch = firebase.db.batch()
        batch.set(
            firebase.db.document("users/$userId/preferences/interests"),
            mapOf(
                "topics" to cleanTopics,
                "onboardingComplete" to onboardingComplete,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        )
        cleanTopics.forEach { topic ->
            batch.set(
                firebase.db.document("users/$userId/following/topic_${slug(topic)}"),
                mapOf(
                    "type" to "topic",
                    "label" to topic,
                    "normalizedLabel" to norm(topic),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            )
        }
        batch.commit().addOnSuccessListener { invalidate(); onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    override fun isOnboardingComplete(onResult: (Boolean) -> Unit) {
        val userId = uid() ?: return onResult(true)
        firebase.db.document("users/$userId/preferences/interests").get()
            .addOnSuccessListener { onResult(it.getBoolean("onboardingComplete") == true) }
            .addOnFailureListener { onResult(true) }
    }

    override fun recordFeedback(article: ShiftInViewArticleCard, action: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        if (action !in ALLOWED_FEEDBACK_ACTIONS) return onDone(false)
        if (ShiftInViewSession.isPreview()) {
            val ref = firebase.db.collection("users/$userId/feedFeedback").document()
            ref.set(mapOf(
                "articleId" to article.id, "clusterId" to article.clusterId, "action" to action,
                "topics" to article.topics, "entities" to article.entities, "source" to article.sourceName,
                "sourceDomain" to domain(article.sourceUrl), "eventType" to article.eventType,
                "createdAt" to com.google.firebase.Timestamp.now(),
            ))
            if (action == "hide_source") firebase.db.document("users/$userId/hiddenSources/${slug(article.sourceName)}").set(
                mapOf("source" to article.sourceName, "domain" to domain(article.sourceUrl), "createdAt" to com.google.firebase.Timestamp.now()), SetOptions.merge())
            invalidate(); onDone(true); return
        }
        val batch = firebase.db.batch()
        batch.set(
            firebase.db.collection("users/$userId/feedFeedback").document(),
            mapOf(
                "articleId" to article.id,
                "clusterId" to article.clusterId,
                "action" to action,
                "topics" to article.topics,
                "entities" to article.entities,
                "source" to article.sourceName,
                "sourceDomain" to domain(article.sourceUrl),
                "eventType" to article.eventType,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        if (action == "hide_source") {
            batch.set(
                firebase.db.document("users/$userId/hiddenSources/${slug(article.sourceName)}"),
                mapOf(
                    "source" to article.sourceName,
                    "domain" to domain(article.sourceUrl),
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            )
        }
        batch.commit().addOnSuccessListener { invalidate(); onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    override fun recordReading(articleId: String) {
        if (ShiftInViewPrivateReadingSession.isPaused()) return
        val userId = uid() ?: return
        if (articleId.isBlank()) return
        // Persist the article's semantic context so reading history can become a positive,
        // privacy-local recommendation signal instead of only an "already read" penalty.
        firebase.db.document("articles/$articleId").get().addOnCompleteListener { task ->
            val doc = task.result
            val payload = mutableMapOf<String, Any>(
                "articleId" to articleId,
                "createdAt" to if (ShiftInViewSession.isPreview()) com.google.firebase.Timestamp.now() else FieldValue.serverTimestamp(),
            )
            if (doc?.exists() == true) {
                payload["topics"] = ShiftInViewDataPolicy.strings(doc.get("topics")).take(12)
                payload["entities"] = ShiftInViewDataPolicy.strings(doc.get("entities")).take(12)
                payload["authorUid"] = doc.getString("authorUid").orEmpty()
                payload["source"] = doc.getString("sourceName").orEmpty()
            }
            firebase.db.document("users/$userId/readingEvents/$articleId").set(payload, SetOptions.merge())
                .addOnSuccessListener { invalidate() }
        }
    }

    override fun blockUser(blockedUid: String, onDone: (Boolean) -> Unit) {
        val userId = uid() ?: return onDone(false)
        val target = blockedUid.trim()
        if (target.isBlank() || target == userId) return onDone(false)
        if (ShiftInViewSession.isPreview()) {
            firebase.db.document("users/$userId/blockedUsers/$target").set(mapOf("blockedUid" to target, "createdAt" to com.google.firebase.Timestamp.now()), SetOptions.merge())
            invalidate(); onDone(true); return
        }
        firebase.db.document("users/$userId/blockedUsers/$target").set(
            mapOf("blockedUid" to target, "createdAt" to FieldValue.serverTimestamp()),
            SetOptions.merge(),
        ).addOnSuccessListener { invalidate(); onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    override fun recordEntityVisit(type: String, label: String) {
        if (ShiftInViewPrivateReadingSession.isPaused()) return
        val userId = uid() ?: return
        val cleanLabel = label.trim()
        if (cleanLabel.isBlank()) return
        val cleanType = normalizedType(type)
        firebase.db.document("users/$userId/entityVisits/${cleanType}_${slug(cleanLabel)}").set(
            mapOf(
                "type" to cleanType,
                "label" to cleanLabel,
                "lastVisitedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        )
    }

    override fun loadSinceLastVisit(type: String, label: String, onResult: (List<ShiftInViewTimelineEvent>) -> Unit) {
        val userId = uid() ?: return onResult(emptyList())
        firebase.db.document("users/$userId/entityVisits/${normalizedType(type)}_${slug(label)}").get()
            .addOnSuccessListener { visit ->
                val lastVisitedAt = visit.getTimestamp("lastVisitedAt") ?: return@addOnSuccessListener onResult(emptyList())
                ShiftInViewContentRepository.loadTimeline(type, label) { events ->
                    onResult(events.filter { (it.publishedAt?.seconds ?: 0L) > lastVisitedAt.seconds })
                }
            }
            .addOnFailureListener { onResult(emptyList()) }
    }

    private fun normalizedType(type: String): String = when (type.trim().lowercase()) {
        "entity" -> "entity"
        "source" -> "source"
        else -> "topic"
    }
    private fun norm(value: String): String = value.lowercase(Locale.ROOT).trim().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    private fun slug(value: String): String = norm(value).replace(' ', '-').replace('/', '-').take(80)
    private fun domain(url: String): String = try {
        URI(url).host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: ""
    } catch (_: URISyntaxException) { "" }

    private companion object {
        val ALLOWED_FEEDBACK_ACTIONS = setOf("more", "less", "hide_source")
    }
}

object ShiftInViewPersonalizationActionRepository : ShiftInViewPersonalizationActionDataSource {
    internal var dataSource: ShiftInViewPersonalizationActionDataSource = ShiftInViewFirebasePersonalizationActionDataSource()
    override fun follow(type: String, label: String, onDone: (Boolean) -> Unit) = dataSource.follow(type, label, onDone)
    override fun unfollow(type: String, label: String, onDone: (Boolean) -> Unit) = dataSource.unfollow(type, label, onDone)
    override fun isFollowing(type: String, label: String, onResult: (Boolean) -> Unit) = dataSource.isFollowing(type, label, onResult)
    override fun loadFollowing(onResult: (List<Triple<String, String, String>>) -> Unit) = dataSource.loadFollowing(onResult)
    override fun saveInterests(topics: List<String>, onboardingComplete: Boolean, onDone: (Boolean) -> Unit) = dataSource.saveInterests(topics, onboardingComplete, onDone)
    override fun isOnboardingComplete(onResult: (Boolean) -> Unit) = dataSource.isOnboardingComplete(onResult)
    override fun recordFeedback(article: ShiftInViewArticleCard, action: String, onDone: (Boolean) -> Unit) = dataSource.recordFeedback(article, action, onDone)
    override fun recordReading(articleId: String) = dataSource.recordReading(articleId)
    override fun blockUser(blockedUid: String, onDone: (Boolean) -> Unit) = dataSource.blockUser(blockedUid, onDone)
    override fun recordEntityVisit(type: String, label: String) = dataSource.recordEntityVisit(type, label)
    override fun loadSinceLastVisit(type: String, label: String, onResult: (List<ShiftInViewTimelineEvent>) -> Unit) = dataSource.loadSinceLastVisit(type, label, onResult)
}
