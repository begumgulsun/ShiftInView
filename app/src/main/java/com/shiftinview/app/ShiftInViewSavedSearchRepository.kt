package com.shiftinview.app

import com.google.firebase.Timestamp
import com.google.firebase.firestore.SetOptions
import java.security.MessageDigest

object ShiftInViewSavedSearchRepository {
    private val db = ShiftInViewFirebase.db
    private val functions = ShiftInViewFirebase.functions

    private fun uid(): String? = ShiftInViewSession.readableUid()
    private fun idFor(query: String, filters: ShiftInViewSearchFilters): String {
        val seed = listOf(query.trim().lowercase(), filters.eventType, filters.topic, filters.entity, filters.source,
            filters.highSignalOnly.toString(), filters.primarySourceOnly.toString(), filters.sort, filters.hashtag, filters.dateFrom, filters.dateTo,
            filters.country, filters.sector, filters.postFormat, filters.author, filters.sourceType, filters.signalMin.toString()).joinToString("|")
        return MessageDigest.getInstance("SHA-256").digest(seed.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
    }

    fun save(query: String, filters: ShiftInViewSearchFilters, alertEnabled: Boolean, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        val cleanQuery = query.trim().take(120)
        if (cleanQuery.length == 1) return done(false)
        val id = idFor(cleanQuery, filters)
        val data = mapOf(
            "uid" to userId,
            "query" to cleanQuery,
            "eventType" to filters.eventType,
            "topic" to filters.topic,
            "entity" to filters.entity,
            "source" to filters.source,
            "highSignalOnly" to filters.highSignalOnly,
            "primarySourceOnly" to filters.primarySourceOnly,
            "sort" to filters.sort,
            "hashtag" to filters.hashtag,
            "dateFrom" to filters.dateFrom,
            "dateTo" to filters.dateTo,
            "country" to filters.country,
            "sector" to filters.sector,
            "postFormat" to filters.postFormat,
            "author" to filters.author,
            "sourceType" to filters.sourceType,
            "signalMin" to filters.signalMin,
            "alertEnabled" to (alertEnabled && cleanQuery.length >= 2 && filters.hashtag.isBlank() && filters.author.isBlank() && filters.postFormat.isBlank()),
            "updatedAt" to Timestamp.now(),
            "createdAt" to Timestamp.now(),
        )
        if (ShiftInViewSession.isPreview()) {
            db.document("users/$userId/savedSearches/$id").set(data, SetOptions.merge())
            done(true)
            return
        }
        functions.getHttpsCallable("shiftInViewSaveSearch")
            .call(data + mapOf("searchId" to id))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun load(done: (List<ShiftInViewSavedSearch>) -> Unit) {
        val userId = uid() ?: return done(emptyList())
        db.collection("users/$userId/savedSearches").limit(50).get()
            .addOnSuccessListener { snap ->
                done(snap.documents.map { d ->
                    ShiftInViewSavedSearch(
                        id = d.id,
                        query = d.getString("query") ?: "",
                        filters = ShiftInViewSearchFilters(
                            eventType = d.getString("eventType") ?: "",
                            topic = d.getString("topic") ?: "",
                            entity = d.getString("entity") ?: "",
                            source = d.getString("source") ?: "",
                            highSignalOnly = d.getBoolean("highSignalOnly") == true,
                            primarySourceOnly = d.getBoolean("primarySourceOnly") == true,
                            sort = d.getString("sort") ?: "relevance",
                            hashtag = d.getString("hashtag") ?: "",
                            dateFrom = d.getString("dateFrom") ?: "",
                            dateTo = d.getString("dateTo") ?: "",
                            country = d.getString("country") ?: "",
                            sector = d.getString("sector") ?: "",
                            postFormat = d.getString("postFormat") ?: "",
                            author = d.getString("author") ?: "",
                            sourceType = d.getString("sourceType") ?: "",
                            signalMin = d.getDouble("signalMin") ?: (d.getLong("signalMin")?.toDouble() ?: 0.0),
                        ),
                        alertEnabled = d.getBoolean("alertEnabled") == true,
                        createdAt = d.getTimestamp("createdAt"),
                        updatedAt = d.getTimestamp("updatedAt"),
                    )
                }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L })
            }.addOnFailureListener { done(emptyList()) }
    }

    fun delete(searchId: String, done: (Boolean) -> Unit = {}) {
        val userId = uid() ?: return done(false)
        if (ShiftInViewSession.isPreview()) {
            db.document("users/$userId/savedSearches/$searchId").delete(); done(true); return
        }
        functions.getHttpsCallable("shiftInViewDeleteSavedSearch")
            .call(mapOf("searchId" to searchId))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }
}
