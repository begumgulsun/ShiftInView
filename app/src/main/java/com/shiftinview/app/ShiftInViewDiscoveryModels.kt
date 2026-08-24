package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewSearchFilters(
    val eventType: String = "",
    val topic: String = "",
    val entity: String = "",
    val source: String = "",
    val highSignalOnly: Boolean = false,
    val primarySourceOnly: Boolean = false,
    val sort: String = "relevance", // relevance | newest | signal
    val hashtag: String = "",
    val dateFrom: String = "", // yyyy-MM-dd
    val dateTo: String = "",   // yyyy-MM-dd
    val country: String = "",
    val sector: String = "",
    val postFormat: String = "",
    val author: String = "",
    val sourceType: String = "",
    val signalMin: Double = 0.0,
) {
    fun apply(rows: List<ShiftInViewRankedCluster>): List<ShiftInViewRankedCluster> {
        val fromMs = parseDay(dateFrom, endOfDay = false)
        val toMs = parseDay(dateTo, endOfDay = true)
        val filtered = rows.filter { row ->
            val c = row.cluster
            val a = row.canonical
            val publishedMs = (a?.publishedAt?.seconds ?: c.updatedAt?.seconds ?: 0L) * 1000L
            (eventType.isBlank() || c.eventType.equals(eventType, true)) &&
                (topic.isBlank() || c.topics.any { it.contains(topic, true) }) &&
                (entity.isBlank() || c.entities.any { it.contains(entity, true) }) &&
                (source.isBlank() || c.sourceNames.any { it.contains(source, true) } || a?.sourceName?.contains(source, true) == true) &&
                (country.isBlank() || a?.sourceCountry?.contains(country, true) == true) &&
                (sector.isBlank() || c.topics.any { it.contains(sector, true) } || c.eventType.contains(sector, true)) &&
                (sourceType.isBlank() || a?.sourceType?.replace('_',' ')?.contains(sourceType.replace('_',' '), true) == true) &&
                (fromMs == null || publishedMs >= fromMs) &&
                (toMs == null || publishedMs <= toMs) &&
                (signalMin <= 0.0 || c.signalScore >= signalMin) &&
                (!highSignalOnly || c.signalScore >= 70.0) &&
                (!primarySourceOnly || c.primarySourceAvailable || a?.sourceType?.lowercase() in setOf("primary", "government", "research", "company_announcement"))
        }
        return when (sort.lowercase()) {
            "newest" -> filtered.sortedByDescending { it.cluster.updatedAt?.seconds ?: it.canonical?.publishedAt?.seconds ?: 0L }
            "signal" -> filtered.sortedByDescending { it.cluster.signalScore }
            else -> filtered
        }
    }

    private fun parseDay(value: String, endOfDay: Boolean): Long? {
        if (value.isBlank()) return null
        return runCatching {
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }
            val base = parser.parse(value.trim())?.time ?: return null
            if (endOfDay) base + 86_399_999L else base
        }.getOrNull()
    }
}

data class ShiftInViewSavedSearch(
    val id: String,
    val query: String,
    val filters: ShiftInViewSearchFilters = ShiftInViewSearchFilters(),
    val alertEnabled: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)
