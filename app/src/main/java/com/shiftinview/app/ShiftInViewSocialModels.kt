package com.shiftinview.app

import com.google.firebase.Timestamp

data class ShiftInViewPublicProfile(
    val uid: String,
    val displayName: String,
    val handle: String,
    val bio: String,
    val avatarUrl: String = "",
    val followerCount: Long,
    val followingCount: Long,
    val publicShareCount: Long,
    val role: String = "",
    val location: String = "",
    val interests: List<String> = emptyList(),
    val websiteUrl: String = "",
    val githubUrl: String = "",
    val linkedinUrl: String = "",
    val allowFollow: Boolean = true,
    val discoverable: Boolean = true,
    val showFollowCounts: Boolean = true,
    val showContributionStats: Boolean = true,
    /** Self-declared domains are editable by the reader. Verification is server-owned. */
    val expertiseAreas: List<String> = emptyList(),
    val expertVerified: Boolean = false,
    /** Optional self-chosen milestone IDs shown publicly. Computed progress itself stays private. */
    val pinnedMilestones: List<String> = emptyList(),
    /** Optional semantic cover theme used as a fallback when no reader-selected cover image exists. */
    val coverTheme: String = "",
    /** Optional reader-owned profile cover image. */
    val coverUrl: String = "",
    /** Short-lived public thought; hidden client-side after expiry even before scheduled cleanup. */
    val dailyThought: String = "",
    val dailyThoughtTopic: String = "",
    val dailyThoughtExpiresAt: Timestamp? = null,
    /** Persistent lightweight identity cues, intentionally separate from credibility. */
    val currentFocus: String = "",
    val askMeAbout: List<String> = emptyList(),
    /** Rare, server-validated prestige frame. Achievements are deliberately more common. */
    val selectedFrameId: String = "",
    /** Up to three owner-curated public artifacts. */
    val showcaseItems: List<ShiftInViewProfileShowcaseItem> = emptyList(),
)

data class ShiftInViewComment(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String = "",
    val authorFrameId: String = "",
    val text: String,
    val createdAt: Timestamp?,
    val updatedAt: Timestamp? = null,
    val mentionUids: List<String> = emptyList(),
    val mentionHandles: List<String> = emptyList(),
    val parentCommentId: String = "",
    val replyToHandle: String = "",
    val likeCount: Long = 0L,
    /** Helpful/not-helpful plus restrained contextual reactions; shown as a smoothed general evaluation, never a karma score. */
    val reactionCounts: Map<String, Long> = emptyMap(),
    val replyCount: Long = 0L,
    val edited: Boolean = false,
)

data class ShiftInViewPublicShare(
    val id: String,
    val uid: String,
    val clusterId: String,
    val title: String,
    val note: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String = "",
    val authorFrameId: String = "",
    val createdAt: Timestamp?,
    val updatedAt: Timestamp? = null,
    val mentionUids: List<String> = emptyList(),
    val mentionHandles: List<String> = emptyList(),
    /** Structured community-post format: discussion, question, takeaway or other. */
    val format: String = "discussion",
    /** Explicit hashtags are stored separately from development topics/entities. */
    val hashtags: List<String> = emptyList(),
    /** Co-authorship requires explicit accepted collaborator UIDs. */
    val coAuthorUids: List<String> = emptyList(),
    val coAuthorHandles: List<String> = emptyList(),
    val pendingCoAuthorHandles: List<String> = emptyList(),
    val updateNote: String = "",
    val editCount: Long = 0L,
    val aiAssisted: Boolean = false,
    /** Optional reader-attached image; visual context only and never evidence. */
    val mediaUrl: String = "",
    /** Social popularity for this specific community post; never used by Signal Score. */
    val postCommentCount: Long = 0L,
    val postReactionCount: Long = 0L,
    /** Per-reaction social context. Popularity never affects Signal Score. */
    val postReactionCounts: Map<String, Long> = emptyMap(),
    val postRatingCount: Long = 0L,
    val postRatingAvg: Double = 0.0,
)




data class ShiftInViewCommentCursor(
    val createdAt: Timestamp,
    val id: String,
    val qualityScore: Double = 50.0,
)

data class ShiftInViewPostComment(
    val id: String,
    val authorUid: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarUrl: String = "",
    val authorFrameId: String = "",
    val text: String,
    val parentCommentId: String = "",
    val replyToHandle: String = "",
    val mentionUids: List<String> = emptyList(),
    val mentionHandles: List<String> = emptyList(),
    val likeCount: Long = 0L,
    /** Helpful/not-helpful plus restrained contextual reactions; shown as a smoothed general evaluation, never a karma score. */
    val reactionCounts: Map<String, Long> = emptyMap(),
    val replyCount: Long = 0L,
    val status: String = "active",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

data class ShiftInViewPostRevision(
    val id: String,
    val note: String,
    val format: String,
    val hashtags: List<String>,
    val coAuthorHandles: List<String>,
    val updateNote: String,
    val aiAssisted: Boolean,
    val capturedAt: Timestamp?,
)

data class ShiftInViewPostDraft(
    val id: String,
    val clusterId: String,
    val note: String,
    val format: String = "discussion",
    val hashtags: List<String> = emptyList(),
    val coAuthorHandles: List<String> = emptyList(),
    val pendingCoAuthorHandles: List<String> = emptyList(),
    val updateNote: String = "",
    val aiAssisted: Boolean = false,
    val mediaUrl: String = "",
    val updatedAt: Timestamp? = null,
)

data class ShiftInViewCommunityStats(
    val saveCount: Long = 0L,
    val commentCount: Long = 0L,
    val publicShareCount: Long = 0L,
    val reactionCount: Long = 0L,
    val assessmentCount: Long = 0L,
    val importanceAvg: Double = 0.0,
    val credibilityAvg: Double = 0.0,
)

data class ShiftInViewCommunityAssessment(
    val importance: Double = 0.0,
    val credibility: Double = 0.0,
)

data class ShiftInViewAttentionItem(
    val clusterId: String,
    val title: String,
    val reason: String,
    val priority: Double,
)
