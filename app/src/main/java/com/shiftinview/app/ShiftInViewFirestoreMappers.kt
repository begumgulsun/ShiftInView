package com.shiftinview.app

import com.google.firebase.firestore.DocumentSnapshot

object ShiftInViewFirestoreMappers {
    fun article(document: DocumentSnapshot) = ShiftInViewArticleCard(
        id = document.id,
        title = document.getString("title") ?: "Untitled",
        summary = document.getString("summary") ?: "",
        sourceName = document.getString("sourceName") ?: "Unknown source",
        sourceType = document.getString("sourceType") ?: "secondary",
        sourceUrl = document.getString("sourceUrl") ?: "",
        canonicalUrl = document.getString("canonicalUrl") ?: document.getString("sourceUrl") ?: "",
        authorUid = document.getString("authorUid") ?: "",
        publishedAt = document.getTimestamp("publishedAt"),
        topics = ShiftInViewDataPolicy.strings(document.get("topics")),
        entities = ShiftInViewDataPolicy.strings(document.get("entities")),
        eventType = document.getString("eventType") ?: "Development",
        importanceScore = document.getDouble("importanceScore") ?: 0.0,
        clusterId = document.getString("clusterId") ?: "",
        titleTranslations = ShiftInViewDataPolicy.stringMap(document.get("titleTranslations")),
        summaryTranslations = ShiftInViewDataPolicy.stringMap(document.get("summaryTranslations")),
        imageUrl = document.getString("imageUrl") ?: document.getString("thumbnailUrl") ?: "",
        coverageRole = document.getString("coverageRole") ?: document.getString("evidenceRole") ?: document.getString("stance") ?: "context",
        aiGeneratedSummary = document.getBoolean("aiGeneratedSummary") == true || document.getBoolean("aiAssisted") == true,
        sourceCountry = document.getString("sourceCountry") ?: document.getString("country") ?: "",
    )

    fun cluster(document: DocumentSnapshot) = ShiftInViewStoryCluster(
        id = document.id,
        canonicalArticleId = document.getString("canonicalArticleId") ?: "",
        title = document.getString("title") ?: "Development",
        summary = document.getString("summary") ?: "",
        articleIds = ShiftInViewDataPolicy.strings(document.get("articleIds")),
        sourceNames = ShiftInViewDataPolicy.strings(document.get("sourceNames")),
        sourceCount = document.getLong("sourceCount") ?: 0L,
        topics = ShiftInViewDataPolicy.strings(document.get("topics")),
        entities = ShiftInViewDataPolicy.strings(document.get("entities")),
        primarySourceAvailable = document.getBoolean("primarySourceAvailable") == true,
        eventType = document.getString("eventType") ?: "Development",
        agreementStatus = document.getString("agreementStatus") ?: "insufficient data",
        agreementNote = document.getString("agreementNote") ?: "",
        signalScore = document.getDouble("signalScore") ?: 0.0,
        updatedAt = document.getTimestamp("updatedAt"),
        cohesionScore = document.getDouble("cohesionScore") ?: 1.0,
        needsReview = document.getBoolean("needsReview") == true,
        localizedTitles = ShiftInViewDataPolicy.stringMap(document.get("localizedTitles")),
        localizedSummaries = ShiftInViewDataPolicy.stringMap(document.get("localizedSummaries")),
        lastMaterialChangeAt = document.getTimestamp("lastMaterialChangeAt"),
        lastMaterialChangeSummary = document.getString("lastMaterialChangeSummary") ?: "",
        lastMaterialChangeKinds = ShiftInViewDataPolicy.strings(document.get("lastMaterialChangeKinds")),
        materialityScore = document.getDouble("materialityScore") ?: 0.0,
        materialChangeCount = document.getLong("materialChangeCount") ?: 0L,
        independentReportingChains = document.getLong("independentReportingChains") ?: 0L,
        communityReactionCount = ((document.get("communityStats") as? Map<*, *>)?.get("reactionCount") as? Number)?.toLong() ?: 0L,
        communityCommentCount = ((document.get("communityStats") as? Map<*, *>)?.get("commentCount") as? Number)?.toLong() ?: 0L,
        communitySaveCount = ((document.get("communityStats") as? Map<*, *>)?.get("saveCount") as? Number)?.toLong() ?: 0L,
        communityShareCount = ((document.get("communityStats") as? Map<*, *>)?.get("publicShareCount") as? Number)?.toLong() ?: 0L,
        communityAssessmentCount = ((document.get("communityStats") as? Map<*, *>)?.get("assessmentCount") as? Number)?.toLong() ?: 0L,
        communityImportanceAvg = ((document.get("communityStats") as? Map<*, *>)?.get("importanceAvg") as? Number)?.toDouble() ?: 0.0,
        communityCredibilityAvg = ((document.get("communityStats") as? Map<*, *>)?.get("credibilityAvg") as? Number)?.toDouble() ?: 0.0,
    )

    fun trend(document: DocumentSnapshot, fallbackLabel: String = document.id) = ShiftInViewTrend(
        id = document.id,
        displayName = document.getString("displayName") ?: fallbackLabel,
        status = document.getString("status") ?: "steady",
        current7d = document.getLong("current7d") ?: 0,
        previous7d = document.getLong("previous7d") ?: 0,
        momentum = document.getDouble("momentum") ?: 0.0,
        sourceDiversity = document.getLong("sourceDiversity") ?: 0,
        explanation = document.getString("explanation") ?: "",
    )
}
