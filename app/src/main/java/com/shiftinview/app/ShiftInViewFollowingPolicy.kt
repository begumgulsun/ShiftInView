package com.shiftinview.app

import java.util.Locale

/** Pure matching policy so Following correctness can be regression-tested without Firebase. */
object ShiftInViewFollowingPolicy {
    fun matches(
        topics: List<String>,
        entities: List<String>,
        sources: List<String>,
        followedTopics: Set<String>,
        followedEntities: Set<String>,
        followedSources: Set<String>,
    ): Boolean {
        if (followedTopics.isEmpty() && followedEntities.isEmpty() && followedSources.isEmpty()) return false
        return topics.any { normalize(it) in followedTopics } ||
            entities.any { normalize(it) in followedEntities } ||
            sources.any { normalize(it) in followedSources }
    }

    fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .trim()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
}
