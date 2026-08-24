package com.shiftinview.app

/** Pure ranking/filtering rules, separated from Firestore orchestration. */
object ShiftInViewRankingEngine {
    fun isVisible(
        cluster: ShiftInViewStoryCluster,
        article: ShiftInViewArticleCard,
        state: ShiftInViewFeedUserState,
    ): Boolean {
        if (article.authorUid.isNotBlank() && article.authorUid in state.blockedUsers) return false
        if (cluster.sourceNames.isNotEmpty() && cluster.sourceNames.all { ShiftInViewDataPolicy.normalize(it) in state.hiddenSources }) return false
        if (cluster.topics.any { ShiftInViewDataPolicy.normalize(it) in state.mutedTopics }) return false
        if (cluster.entities.any { ShiftInViewDataPolicy.normalize(it) in state.mutedEntities }) return false
        val searchable = ShiftInViewDataPolicy.normalize(listOf(cluster.title, cluster.summary, article.title, article.summary, cluster.topics.joinToString(" "), cluster.entities.joinToString(" ")).joinToString(" "))
        if (state.muteWords.any { word -> word.isNotBlank() && searchable.contains(word) }) return false
        return true
    }

    fun rank(
        cluster: ShiftInViewStoryCluster,
        article: ShiftInViewArticleCard,
        state: ShiftInViewFeedUserState,
        nowSeconds: Long,
    ): ShiftInViewRankedCluster {
        var score = cluster.signalScore + article.importanceScore
        val whyHighSignal = mutableListOf<String>()
        val whySeen = mutableListOf<String>()

        val publishedSeconds = article.publishedAt?.seconds ?: nowSeconds
        val ageHours = (nowSeconds - publishedSeconds).coerceAtLeast(0) / 3_600.0
        score += (ShiftInViewRankingPolicy.FRESHNESS_WINDOW_HOURS - ageHours)
            .coerceAtLeast(0.0) / ShiftInViewRankingPolicy.FRESHNESS_DIVISOR

        val interestMatches = cluster.topics.count { ShiftInViewDataPolicy.normalize(it) in state.interests }
        if (interestMatches > 0) {
            score += interestMatches * ShiftInViewRankingPolicy.INTEREST_MATCH
            whySeen += "matches your interests"
        }
        val followMatches =
            cluster.topics.count { ShiftInViewDataPolicy.normalize(it) in state.followedTopics } +
                cluster.entities.count { ShiftInViewDataPolicy.normalize(it) in state.followedEntities }
        if (followMatches > 0) {
            score += followMatches * ShiftInViewRankingPolicy.FOLLOW_MATCH
            whySeen += "matches what you follow"
        }
        val sourceFollowMatches = cluster.sourceNames.count { ShiftInViewDataPolicy.normalize(it) in state.followedSources }
        if (sourceFollowMatches > 0) {
            score += sourceFollowMatches * ShiftInViewRankingPolicy.SOURCE_FOLLOW_MATCH
            whySeen += "from a source you follow"
        }
        cluster.topics.forEach { score += state.topicWeights[ShiftInViewDataPolicy.normalize(it)] ?: 0.0 }
        cluster.entities.forEach { score += state.entityWeights[ShiftInViewDataPolicy.normalize(it)] ?: 0.0 }
        score += state.eventWeights[ShiftInViewDataPolicy.normalize(cluster.eventType)] ?: 0.0

        val historyTopicAffinity = cluster.topics.sumOf { state.historyTopicWeights[ShiftInViewDataPolicy.normalize(it)] ?: 0.0 }
        val historyEntityAffinity = cluster.entities.sumOf { state.historyEntityWeights[ShiftInViewDataPolicy.normalize(it)] ?: 0.0 }
        val historyBoost = (historyTopicAffinity * 0.35 + historyEntityAffinity * 0.45).coerceAtMost(4.0)
        if (historyBoost > 0.35) {
            score += historyBoost
            whySeen += "similar to what you read"
        }
        val historyAuthorAffinity = article.authorUid.takeIf(String::isNotBlank)?.let { state.historyAuthorWeights[it] } ?: 0.0
        val authorHistoryBoost = (historyAuthorAffinity * 0.4).coerceAtMost(2.5)
        if (authorHistoryBoost > 0.35) {
            score += authorHistoryBoost
            whySeen += "from an author you read often"
        }
        if (cluster.id in state.followedReaderSharedClusterIds) {
            score += 3.0
            whySeen += "shared by a reader you follow"
        }

        val searchable = ShiftInViewDataPolicy.normalize(listOf(cluster.title, cluster.summary, article.title, article.summary, cluster.topics.joinToString(" "), cluster.entities.joinToString(" ")).joinToString(" "))
        val boosted = state.boostWords.count { word -> word.isNotBlank() && searchable.contains(word) }
        if (boosted > 0) {
            score += boosted * 2.0
            whySeen += "matches a boosted keyword"
        }
        if (state.coverageScope == "local" && state.localRegions.isNotEmpty()) {
            val country = ShiftInViewDataPolicy.normalize(article.sourceCountry)
            if (country.isNotBlank() && state.localRegions.any { region -> country.contains(region) || region.contains(country) }) {
                score += 3.0
                whySeen += "matches your local focus"
            }
        }
        if (state.preferPrimaryResearchOfficial && article.sourceType in setOf("primary", "research", "government", "company_announcement")) {
            score += 2.5
            whySeen += "preferred source type"
        }

        if (cluster.primarySourceAvailable) {
            score += ShiftInViewRankingPolicy.PRIMARY_SOURCE
            whyHighSignal += "primary source confirmed"
        }
        if (cluster.sourceCount >= 2) {
            val countedSources = minOf(cluster.sourceCount, ShiftInViewRankingPolicy.COVERAGE_BREADTH_CAP)
            score += countedSources * ShiftInViewRankingPolicy.COVERAGE_BREADTH_PER_SOURCE
            whyHighSignal += "${cluster.sourceCount} sources in coverage"
        }
        when (cluster.agreementStatus) {
            "broad agreement" -> whyHighSignal += "sources broadly agree"
            "mixed" -> whyHighSignal += "sources report conflicting details"
        }
        if (cluster.needsReview) {
            score -= ShiftInViewRankingPolicy.NEEDS_REVIEW_PENALTY
            whyHighSignal += "source grouping still being verified"
        }
        if (cluster.articleIds.any { it in state.readArticleIds }) {
            score -= ShiftInViewRankingPolicy.ALREADY_READ_PENALTY
        } else {
            whyHighSignal += "new to you"
        }
        return ShiftInViewRankedCluster(
            cluster = cluster,
            canonical = article,
            score = score,
            whyHighSignal = whyHighSignal.distinct().take(4),
            whySeen = whySeen.distinct().take(2).joinToString(" • ").ifBlank { "relevant technology development" },
        )
    }
}
