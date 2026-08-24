package com.shiftinview.app

import java.text.Normalizer
import java.util.Locale

/** Pure global-search normalization/matching policy, independent from Firebase and ranking. */
object ShiftInViewSearchPolicy {
    fun normalize(value: String): String = Normalizer.normalize(
        value.lowercase(Locale.ROOT),
        Normalizer.Form.NFKD,
    )
        .replace(Regex("\\p{M}+"), "")
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    fun discoveryQueryKey(query: String): String {
        val selective = normalize(query).split(' ')
            .filter { it.length >= 2 }
            .maxByOrNull { it.length }
            .orEmpty()
        return if (selective.isBlank()) "" else "p:${selective.take(20)}"
    }


    /** Lightweight lexical closeness for helpful fallback results when exact search is empty. */
    fun similarityScore(
        title: String,
        eventType: String,
        topics: List<String>,
        entities: List<String>,
        sourceNames: List<String>,
        query: String,
    ): Double {
        val queryTerms = normalize(query).split(' ').filter { it.length >= 2 }.distinct()
        if (queryTerms.isEmpty()) return 0.0
        val fields = listOf(title, eventType).plus(topics).plus(entities).plus(sourceNames).map(::normalize)
        val haystack = fields.joinToString(" ")
        var score = 0.0
        queryTerms.forEach { term ->
            score += when {
                fields.any { it == term } -> 1.0
                fields.any { it.startsWith(term) || term.startsWith(it) } -> 0.8
                haystack.contains(term) -> 0.65
                fields.any { field -> field.split(' ').any { token -> token.startsWith(term.take(3)) || term.startsWith(token.take(3)) } } -> 0.35
                fields.any { field -> field.split(' ').any { token -> typoClose(token, term) } } -> 0.28
                else -> 0.0
            }
        }
        return (score / queryTerms.size).coerceIn(0.0, 1.0)
    }


    private fun typoClose(a: String, b: String): Boolean {
        if (a.length < 4 || b.length < 4) return false
        val maxDistance = if (maxOf(a.length, b.length) >= 8) 2 else 1
        return editDistance(a, b, maxDistance) <= maxDistance
    }

    /** Bounded Levenshtein used only for small search tokens, so typo tolerance stays cheap. */
    private fun editDistance(a: String, b: String, cutoff: Int): Int {
        if (kotlin.math.abs(a.length - b.length) > cutoff) return cutoff + 1
        var prev = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val cur = IntArray(b.length + 1)
            cur[0] = i + 1
            var rowMin = cur[0]
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                cur[j + 1] = minOf(cur[j] + 1, prev[j + 1] + 1, prev[j] + cost)
                rowMin = minOf(rowMin, cur[j + 1])
            }
            if (rowMin > cutoff) return cutoff + 1
            prev = cur
        }
        return prev[b.length]
    }

    fun matches(
        title: String,
        eventType: String,
        topics: List<String>,
        entities: List<String>,
        sourceNames: List<String>,
        normalizedQuery: String,
    ): Boolean {
        val terms = normalize(normalizedQuery).split(' ').filter { it.length >= 2 }
        if (terms.isEmpty()) return false
        val haystack = listOf(title, eventType)
            .plus(topics)
            .plus(entities)
            .plus(sourceNames)
            .joinToString(" ") { normalize(it) }
        return terms.all(haystack::contains)
    }
}
