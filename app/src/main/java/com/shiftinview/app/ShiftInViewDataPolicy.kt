package com.shiftinview.app

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** Pure normalization/mapping helpers shared by Android data sources. */
object ShiftInViewDataPolicy {
    fun strings(value: Any?): List<String> =
        (value as? List<*>)
            ?.mapNotNull { item -> item?.toString()?.trim()?.takeIf(String::isNotBlank) }
            ?: emptyList()

    fun stringMap(value: Any?): Map<String, String> =
        (value as? Map<*, *>)
            ?.mapNotNull { (key, raw) ->
                val k = key?.toString()?.trim().orEmpty()
                val v = raw?.toString()?.trim().orEmpty()
                if (k.isBlank() || v.isBlank()) null else k to v
            }
            ?.toMap()
            ?: emptyMap()

    fun normalizedTargetType(type: String): String = if (type == "entity") "entity" else "topic"

    fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .trim()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    fun slug(value: String): String = normalize(value)
        .replace(' ', '-')
        .replace('/', '-')
        .take(80)

    fun domain(url: String): String = try {
        URI(url).host?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: ""
    } catch (_: URISyntaxException) {
        ""
    }

    fun sourceRank(type: String): Int = when (type) {
        "government" -> 0
        "research" -> 1
        "company_announcement" -> 2
        "primary" -> 3
        else -> 4
    }
}
