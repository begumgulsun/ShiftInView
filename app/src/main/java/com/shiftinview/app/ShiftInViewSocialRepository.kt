package com.shiftinview.app

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions

object ShiftInViewSocialRepository {
    private val auth = ShiftInViewFirebase.auth
    private val db = ShiftInViewFirebase.db
    private val functions = ShiftInViewFirebase.functions
    private fun uid(): String? = auth.currentUser?.uid
    fun currentUid(): String = ShiftInViewSession.readableUid().orEmpty()

    fun loadProfile(targetUid: String, done: (ShiftInViewPublicProfile?) -> Unit) {
        if (targetUid.isBlank()) return done(null)
        db.document("publicProfiles/$targetUid").get()
            .addOnSuccessListener { doc ->
                if (!doc.exists() || doc.getString("status") == "suspended") done(null) else done(
                    ShiftInViewPublicProfile(
                        uid = targetUid,
                        displayName = doc.getString("displayName") ?: "Reader",
                        handle = doc.getString("handle") ?: "",
                        bio = doc.getString("bio") ?: "",
                        avatarUrl = doc.getString("avatarUrl") ?: "",
                        followerCount = doc.getLong("followerCount") ?: 0L,
                        followingCount = doc.getLong("followingCount") ?: 0L,
                        publicShareCount = doc.getLong("publicShareCount") ?: 0L,
                        role = doc.getString("role") ?: "",
                        location = doc.getString("location") ?: "",
                        interests = stringList(doc.get("interests")),
                        websiteUrl = doc.getString("websiteUrl") ?: "",
                        githubUrl = doc.getString("githubUrl") ?: "",
                        linkedinUrl = doc.getString("linkedinUrl") ?: "",
                        allowFollow = doc.getBoolean("allowFollow") ?: true,
                        discoverable = doc.getBoolean("discoverable") ?: true,
                        showFollowCounts = doc.getBoolean("showFollowCounts") ?: true,
                        showContributionStats = doc.getBoolean("showContributionStats") ?: true,
                        expertiseAreas = stringList(doc.get("expertiseAreas")),
                        expertVerified = doc.getBoolean("expertVerified") == true,
                        pinnedMilestones = stringList(doc.get("pinnedMilestones")),
                        coverTheme = doc.getString("coverTheme") ?: "",
                        coverUrl = doc.getString("coverUrl") ?: "",
                        dailyThought = activeDailyThought(doc),
                        dailyThoughtTopic = if (activeDailyThought(doc).isNotBlank()) doc.getString("dailyThoughtTopic") ?: "" else "",
                        dailyThoughtExpiresAt = doc.getTimestamp("dailyThoughtExpiresAt"),
                        currentFocus = doc.getString("currentFocus") ?: "",
                        askMeAbout = stringList(doc.get("askMeAbout")),
                        selectedFrameId = doc.getString("selectedFrameId") ?: "",
                        showcaseItems = showcaseList(doc.get("showcaseItems")),
                    )
                )
            }
            .addOnFailureListener { done(null) }
    }

    fun loadMyProfile(done: (ShiftInViewPublicProfile?) -> Unit) = loadProfile(ShiftInViewSession.readableUid().orEmpty(), done)

    fun updateMyProfile(
        displayName: String,
        handle: String,
        bio: String,
        avatarUrl: String,
        role: String,
        location: String,
        interests: List<String>,
        websiteUrl: String,
        githubUrl: String,
        linkedinUrl: String,
        allowFollow: Boolean,
        discoverable: Boolean,
        showFollowCounts: Boolean,
        showContributionStats: Boolean,
        expertiseAreas: List<String> = emptyList(),
        coverTheme: String = "",
        done: (Boolean, String?) -> Unit,
    ) {
        if (ShiftInViewSession.isPreview()) {
            val previewUid = ShiftInViewSession.PREVIEW_UID
            db.document("publicProfiles/$previewUid").set(mapOf(
                "uid" to previewUid, "displayName" to displayName.trim(), "handle" to handle.trim().lowercase().removePrefix("@"),
                "bio" to bio.trim(), "avatarUrl" to avatarUrl.trim(), "role" to role.trim(), "location" to location.trim(), "interests" to interests.take(6),
                "websiteUrl" to websiteUrl.trim(), "githubUrl" to githubUrl.trim(), "linkedinUrl" to linkedinUrl.trim(),
                "allowFollow" to allowFollow, "discoverable" to discoverable, "showFollowCounts" to showFollowCounts,
                "showContributionStats" to showContributionStats, "expertiseAreas" to expertiseAreas.take(8), "coverTheme" to coverTheme.trim().take(40), "status" to "active"
            ), com.google.firebase.firestore.SetOptions.merge())
            done(true, null); return
        }
        if (uid() == null) return done(false, "Sign in required")
        functions.getHttpsCallable("shiftInViewUpdatePublicProfile")
            .call(mapOf(
                "displayName" to displayName,
                "handle" to handle,
                "bio" to bio,
                "avatarUrl" to avatarUrl,
                "role" to role,
                "location" to location,
                "interests" to interests.take(6),
                "websiteUrl" to websiteUrl,
                "githubUrl" to githubUrl,
                "linkedinUrl" to linkedinUrl,
                "allowFollow" to allowFollow,
                "discoverable" to discoverable,
                "showFollowCounts" to showFollowCounts,
                "showContributionStats" to showContributionStats,
                "expertiseAreas" to expertiseAreas.take(8),
                "coverTheme" to coverTheme.trim().take(40),
            ))
            .addOnSuccessListener { done(true, null) }
            .addOnFailureListener { done(false, it.message) }
    }

    fun saveProfileAvatar(uri: Uri, done: (Boolean, String?) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, "Sign in required")
        if (ShiftInViewSession.isPreview()) {
            db.document("publicProfiles/$userId").set(
                mapOf("avatarUrl" to uri.toString(), "updatedAt" to com.google.firebase.Timestamp.now()),
                com.google.firebase.firestore.SetOptions.merge(),
            )
            done(true, uri.toString())
            return
        }
        val ref = ShiftInViewFirebase.storage.reference.child("profilePhotos/$userId/avatar.jpg")
        ref.putFile(uri)
            .continueWithTask { task ->
                if (!task.isSuccessful) throw (task.exception ?: IllegalStateException("Upload failed"))
                ref.downloadUrl
            }
            .addOnSuccessListener { download ->
                functions.getHttpsCallable("shiftInViewUpdateProfileAvatar")
                    .call(mapOf("avatarUrl" to download.toString()))
                    .addOnSuccessListener { done(true, download.toString()) }
                    .addOnFailureListener { done(false, it.message) }
            }
            .addOnFailureListener { done(false, it.message) }
    }

    fun saveProfileCover(uri: Uri, done: (Boolean, String?) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, "Sign in required")
        if (ShiftInViewSession.isPreview()) {
            db.document("publicProfiles/$userId").set(
                mapOf("coverUrl" to uri.toString(), "updatedAt" to com.google.firebase.Timestamp.now()),
                com.google.firebase.firestore.SetOptions.merge(),
            )
            done(true, uri.toString())
            return
        }
        val ref = ShiftInViewFirebase.storage.reference.child("profilePhotos/$userId/cover.jpg")
        ref.putFile(uri)
            .continueWithTask { task ->
                if (!task.isSuccessful) throw (task.exception ?: IllegalStateException("Upload failed"))
                ref.downloadUrl
            }
            .addOnSuccessListener { download ->
                functions.getHttpsCallable("shiftInViewUpdateProfileCover")
                    .call(mapOf("coverUrl" to download.toString()))
                    .addOnSuccessListener { done(true, download.toString()) }
                    .addOnFailureListener { done(false, it.message) }
            }
            .addOnFailureListener { done(false, it.message) }
    }

    fun updatePinnedMilestones(ids: List<String>, done: (Boolean) -> Unit) {
        val clean = ids.map(String::trim).filter(String::isNotBlank).distinct().take(3)
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        if (ShiftInViewSession.isPreview()) {
            db.document("publicProfiles/$userId").set(
                mapOf("pinnedMilestones" to clean, "updatedAt" to com.google.firebase.Timestamp.now()),
                com.google.firebase.firestore.SetOptions.merge(),
            ).addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        if (uid() == null) return done(false)
        functions.getHttpsCallable("shiftInViewUpdatePinnedMilestones")
            .call(mapOf("milestoneIds" to clean))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun updateDailyLens(thought: String, topic: String, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val cleanThought = thought.trim().take(ShiftInViewDailyLensPolicy.MAX_TEXT)
        val cleanTopic = topic.trim().take(ShiftInViewDailyLensPolicy.MAX_TOPIC).takeIf { cleanThought.isNotBlank() }.orEmpty()
        if (ShiftInViewSession.isPreview()) {
            val payload = if (cleanThought.isBlank()) mapOf<String, Any>(
                "dailyThought" to "", "dailyThoughtTopic" to "", "dailyThoughtExpiresAt" to com.google.firebase.Timestamp(java.util.Date(0)),
                "updatedAt" to com.google.firebase.Timestamp.now(),
            ) else mapOf(
                "dailyThought" to cleanThought, "dailyThoughtTopic" to cleanTopic,
                "dailyThoughtExpiresAt" to com.google.firebase.Timestamp(java.util.Date(System.currentTimeMillis() + 24L * 60 * 60 * 1000)),
                "updatedAt" to com.google.firebase.Timestamp.now(),
            )
            db.document("publicProfiles/$userId").set(payload, com.google.firebase.firestore.SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        if (uid() == null) return done(false)
        functions.getHttpsCallable("shiftInViewUpdateDailyLens")
            .call(mapOf("dailyThought" to cleanThought, "dailyThoughtTopic" to cleanTopic))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun updateProfileIdentity(currentFocus: String, askMeAbout: List<String>, selectedFrameId: String, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val focus = currentFocus.trim().take(80)
        val ask = askMeAbout.map(String::trim).filter(String::isNotBlank).distinct().take(3)
        val frame = selectedFrameId.trim().take(60)
        if (!ShiftInViewProfileIdentityPolicy.isKnown(frame)) return done(false)
        if (ShiftInViewSession.isPreview()) {
            ShiftInViewProgressRepository.load { progress ->
                loadMyProfile { profile ->
                    if (profile == null || !ShiftInViewProfileIdentityPolicy.unlocked(frame, progress, profile.expertVerified)) return@loadMyProfile done(false)
                    db.document("publicProfiles/$userId").set(mapOf(
                        "currentFocus" to focus, "askMeAbout" to ask, "selectedFrameId" to frame,
                        "updatedAt" to com.google.firebase.Timestamp.now(),
                    ), com.google.firebase.firestore.SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful) }
                }
            }
            return
        }
        if (uid() == null) return done(false)
        functions.getHttpsCallable("shiftInViewUpdateProfileIdentity")
            .call(mapOf("currentFocus" to focus, "askMeAbout" to ask, "selectedFrameId" to frame))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun updateProfileShowcase(items: List<ShiftInViewProfileShowcaseItem>, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val clean = items.distinctBy { "${it.type}:${it.id}" }.take(3)
        if (ShiftInViewSession.isPreview()) {
            db.document("publicProfiles/$userId").set(mapOf(
                "showcaseItems" to clean.map { mapOf("type" to it.type, "id" to it.id, "title" to it.title.take(160), "targetId" to it.targetId) },
                "updatedAt" to com.google.firebase.Timestamp.now(),
            ), com.google.firebase.firestore.SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        if (uid() == null) return done(false)
        functions.getHttpsCallable("shiftInViewUpdateProfileShowcase")
            .call(mapOf("items" to clean.map { mapOf("type" to it.type, "id" to it.id) }))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun disableMyPublicProfile(done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) { done(true); return }
        if (uid() == null) return done(false)
        functions.getHttpsCallable("shiftInViewDisablePublicProfile")
            .call()
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun isFollowing(targetUid: String, done: (Boolean) -> Unit) {
        val me = ShiftInViewSession.readableUid() ?: return done(false)
        db.document("userFollows/${me}_${targetUid}").get()
            .addOnSuccessListener { done(it.exists()) }
            .addOnFailureListener { done(false) }
    }

    fun toggleFollow(targetUid: String, done: (Boolean, Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            val me = ShiftInViewSession.PREVIEW_UID
            val ref = db.document("userFollows/${me}_${targetUid}")
            ref.get().addOnCompleteListener { task ->
                val exists = task.isSuccessful && task.result?.exists() == true
                if (exists) ref.delete() else ref.set(mapOf("followerUid" to me, "targetUid" to targetUid, "createdAt" to com.google.firebase.Timestamp.now()))
                done(true, !exists)
            }; return
        }
        if (uid() == null) return done(false, false)
        functions.getHttpsCallable("shiftInViewToggleUserFollow")
            .call(mapOf("targetUid" to targetUid))
            .addOnSuccessListener { result ->
                val map = result.data as? Map<*, *>
                done(true, map?.get("following") as? Boolean ?: false)
            }
            .addOnFailureListener { done(false, false) }
    }

    fun resolveHandle(handle: String, done: (String?) -> Unit) {
        val normalized = handle.trim().lowercase().removePrefix("@")
        if (normalized.isBlank()) return done(null)
        db.document("profileHandles/$normalized").get()
            .addOnSuccessListener { done(it.getString("uid")) }
            .addOnFailureListener { done(null) }
    }

    fun createComment(
        clusterId: String,
        text: String,
        parentCommentId: String = "",
        replyToHandle: String = "",
        done: (Boolean) -> Unit,
    ) {
        val clean = text.trim().take(2000)
        if (clean.isBlank()) return done(false)
        if (ShiftInViewSession.isPreview()) {
            val handles = Regex("(?<![A-Za-z0-9_])@([A-Za-z0-9_]{2,32})").findAll(clean).map { it.groupValues[1].lowercase() }.distinct().take(8).toList()
            ShiftInViewMentionPreviewPolicy.resolveAllowedHandles(ShiftInViewSession.PREVIEW_UID, handles) { allowed ->
                val id = "preview-comment-${System.currentTimeMillis()}"
                db.document("storyClusters/$clusterId/comments/$id").set(mapOf(
                    "authorUid" to ShiftInViewSession.PREVIEW_UID, "authorName" to "Preview Reader", "authorHandle" to "previewreader",
                    "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_preview",
                    "authorFrameId" to "",
                    "text" to clean, "status" to "active", "createdAt" to com.google.firebase.Timestamp.now(),
                    "updatedAt" to com.google.firebase.Timestamp.now(),
                    "parentCommentId" to parentCommentId, "replyToHandle" to replyToHandle.removePrefix("@"),
                    "likeCount" to 0L, "reactionCounts" to emptyMap<String, Long>(), "replyCount" to 0L,
                    "mentionHandles" to allowed.map { it.handle }, "mentionUids" to allowed.map { it.uid }
                ))
                updatePreviewCommunityCount(clusterId, "commentCount", +1)
                done(true)
            }
            return
        }
        functions.getHttpsCallable("shiftInViewCreateComment")
            .call(mapOf("clusterId" to clusterId, "text" to text, "parentCommentId" to parentCommentId, "replyToHandle" to replyToHandle))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun deleteComment(clusterId: String, commentId: String, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            db.document("storyClusters/$clusterId/comments/$commentId").delete()
            updatePreviewCommunityCount(clusterId, "commentCount", -1)
            done(true)
            return
        }
        functions.getHttpsCallable("shiftInViewDeleteComment")
            .call(mapOf("clusterId" to clusterId, "commentId" to commentId))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun loadComments(clusterId: String, done: (List<ShiftInViewComment>) -> Unit) =
        loadCommentsPage(clusterId, null, 120) { rows, _ -> done(rows) }

    fun loadCommentsPage(
        clusterId: String,
        cursor: ShiftInViewCommentCursor? = null,
        limit: Long = 60,
        mode: ShiftInViewCommentSortPolicy.Mode = ShiftInViewCommentSortPolicy.Mode.NEWEST,
        done: (List<ShiftInViewComment>, ShiftInViewCommentCursor?) -> Unit,
    ) {
        val effectiveMode = if (ShiftInViewSession.isPreview()) ShiftInViewCommentSortPolicy.Mode.NEWEST else mode
        var query: Query = if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST) {
            db.collection("storyClusters/$clusterId/comments")
                .orderBy("communityQualityScore", Query.Direction.DESCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
        } else {
            db.collection("storyClusters/$clusterId/comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
        }
        if (cursor != null) query = if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST) {
            query.startAfter(cursor.qualityScore, cursor.createdAt, cursor.id)
        } else query.startAfter(cursor.createdAt, cursor.id)
        val bounded = limit.coerceIn(20, 100)
        query.limit(bounded).get()
            .addOnSuccessListener { snap ->
                val rows = snap.documents.filter { it.getString("status") == "active" }.map { doc ->
                    ShiftInViewComment(
                        id = doc.id,
                        authorUid = doc.getString("authorUid") ?: "",
                        authorName = doc.getString("authorName") ?: "Reader",
                        authorHandle = doc.getString("authorHandle") ?: "",
                        authorAvatarUrl = doc.getString("authorAvatarUrl") ?: "",
                        authorFrameId = doc.getString("authorFrameId") ?: "",
                        text = doc.getString("text") ?: "",
                        createdAt = doc.getTimestamp("createdAt"),
                        updatedAt = doc.getTimestamp("updatedAt"),
                        mentionUids = stringList(doc.get("mentionUids")),
                        mentionHandles = stringList(doc.get("mentionHandles")),
                        parentCommentId = doc.getString("parentCommentId") ?: "",
                        replyToHandle = doc.getString("replyToHandle") ?: "",
                        likeCount = doc.getLong("likeCount") ?: 0L,
                        reactionCounts = reactionMap(doc.get("reactionCounts"), doc.getLong("likeCount") ?: 0L),
                        replyCount = doc.getLong("replyCount") ?: 0L,
                        edited = doc.getBoolean("edited") == true,
                    )
                }
                val last = snap.documents.lastOrNull()
                val next = last?.getTimestamp("createdAt")?.let { ts ->
                    ShiftInViewCommentCursor(ts, last.id, last.getDouble("communityQualityScore") ?: 50.0)
                }?.takeIf { snap.documents.size.toLong() >= bounded }
                done(rows, next)
            }
            .addOnFailureListener {
                // Before the one-time quality-score backfill runs, preserve access by falling back to newest.
                if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST && cursor == null) loadCommentsPage(clusterId, null, limit, ShiftInViewCommentSortPolicy.Mode.NEWEST, done)
                else done(emptyList(), null)
            }
    }

    fun shareOnProfile(
        clusterId: String,
        note: String,
        format: String = "discussion",
        hashtags: List<String> = ShiftInViewRichText.hashtags(note),
        coAuthorHandles: List<String> = emptyList(),
        updateNote: String = "",
        aiAssisted: Boolean = false,
        mediaUrl: String = "",
        done: (Boolean) -> Unit,
    ) {
        if (ShiftInViewSession.isPreview()) {
            ShiftInViewContentRepository.loadCluster(clusterId) { cluster ->
                if (cluster == null) { done(false); return@loadCluster }
                val id = "${ShiftInViewSession.PREVIEW_UID}_${clusterId}"
                val clean = note.trim().take(1000)
                val handles = Regex("(?<![A-Za-z0-9_])@([A-Za-z0-9_]{2,32})").findAll(clean).map { it.groupValues[1].lowercase() }.distinct().take(8).toList()
                val shareRef = db.document("publicShares/$id")
                shareRef.get().addOnCompleteListener { existingTask ->
                    val existed = existingTask.result?.exists() == true
                    ShiftInViewMentionPreviewPolicy.resolveAllowedHandles(ShiftInViewSession.PREVIEW_UID, handles) { allowed ->
                        val now = com.google.firebase.Timestamp.now()
                        shareRef.set(mapOf(
                            "uid" to ShiftInViewSession.PREVIEW_UID, "clusterId" to clusterId, "title" to cluster.title,
                            "note" to clean, "authorName" to "Preview Reader", "authorHandle" to "previewreader", "authorAvatarUrl" to "android.resource://com.shiftinview.app/drawable/shiftinview_avatar_preview", "authorFrameId" to "",
                            "format" to format, "hashtags" to hashtags.map { it.removePrefix("#").lowercase() }.distinct().take(12),
                            "coAuthorHandles" to coAuthorHandles.map { it.removePrefix("@").lowercase() }.distinct().take(3),
                            "coAuthorUids" to emptyList<String>(), "updateNote" to updateNote.trim().take(240),
                            "aiAssisted" to aiAssisted, "mediaUrl" to mediaUrl.trim().take(800), "editCount" to ((existingTask.result?.getLong("editCount") ?: 0L) + if (existed) 1 else 0),
                            "createdAt" to (existingTask.result?.getTimestamp("createdAt") ?: now), "updatedAt" to now,
                            "mentionUids" to allowed.map { it.uid }, "mentionHandles" to allowed.map { it.handle }
                        ), com.google.firebase.firestore.SetOptions.merge())
                        if (!existed) updatePreviewCommunityCount(clusterId, "publicShareCount", +1)
                        done(true)
                    }
                }
            }; return
        }
        functions.getHttpsCallable("shiftInViewCreatePublicShare")
            .call(mapOf(
                "clusterId" to clusterId, "note" to note, "format" to format, "hashtags" to hashtags,
                "coAuthorHandles" to coAuthorHandles, "updateNote" to updateNote, "aiAssisted" to aiAssisted, "mediaUrl" to mediaUrl.trim().take(800)
            ))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun savePostAttachment(uri: Uri, clusterId: String, done: (Boolean, String?) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, null)
        if (ShiftInViewSession.isPreview()) { done(true, uri.toString()); return }
        val safeCluster = clusterId.replace(Regex("[^A-Za-z0-9._-]"), "_").take(120).ifBlank { "post" }
        val ref = ShiftInViewFirebase.storage.reference.child("publicPostMedia/$userId/${safeCluster}_${System.currentTimeMillis()}.jpg")
        ref.putFile(uri).continueWithTask { task ->
            if (!task.isSuccessful) throw (task.exception ?: IllegalStateException("Upload failed"))
            ref.downloadUrl
        }.addOnSuccessListener { done(true, it.toString()) }.addOnFailureListener { done(false, null) }
    }

    fun respondToCoAuthorInvite(shareId: String, accept: Boolean, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) { done(true); return }
        functions.getHttpsCallable("shiftInViewRespondCoAuthorInvite")
            .call(mapOf("shareId" to shareId, "accept" to accept))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun removeProfileShare(clusterId: String, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            db.collection("publicShares").whereEqualTo("uid", ShiftInViewSession.PREVIEW_UID).whereEqualTo("clusterId", clusterId).get()
                .addOnSuccessListener { snap ->
                    val removed = snap.documents.isNotEmpty()
                    snap.documents.forEach { it.reference.delete() }
                    if (removed) updatePreviewCommunityCount(clusterId, "publicShareCount", -1)
                    done(true)
                }
                .addOnFailureListener { done(false) }
            return
        }
        functions.getHttpsCallable("shiftInViewRemovePublicShare")
            .call(mapOf("clusterId" to clusterId))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun loadMyShareForCluster(clusterId: String, done: (ShiftInViewPublicShare?) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(null)
        db.collection("publicShares")
            .whereEqualTo("uid", userId)
            .whereEqualTo("clusterId", clusterId)
            .limit(1)
            .get()
            .addOnSuccessListener { snap -> done(snap.documents.firstOrNull()?.let(::publicShareFromDocument)) }
            .addOnFailureListener { done(null) }
    }

    fun loadSharesForProfile(targetUid: String, done: (List<ShiftInViewPublicShare>) -> Unit) {
        db.collection("publicShares")
            .whereEqualTo("uid", targetUid)
            .limit(50)
            .get()
            .addOnSuccessListener { snap ->
                done(snap.documents.map(::publicShareFromDocument)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L })
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadRecentPublicShares(limit: Int = 30, done: (List<ShiftInViewPublicShare>) -> Unit) {
        db.collection("publicShares")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(limit.coerceIn(1, 60).toLong())
            .get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::publicShareFromDocument).filter { it.clusterId.isNotBlank() }) }
            .addOnFailureListener {
                // Legacy rows may not yet have updatedAt.
                db.collection("publicShares").orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(limit.coerceIn(1, 60).toLong()).get()
                    .addOnSuccessListener { snap -> done(snap.documents.map(::publicShareFromDocument).filter { it.clusterId.isNotBlank() }) }
                    .addOnFailureListener { done(emptyList()) }
            }
    }

    fun loadSharesFromReadersIFollow(limit: Int = 2, done: (List<ShiftInViewPublicShare>) -> Unit) {
        if (ShiftInViewSession.isPreview()) { loadRecentPublicShares(limit, done); return }
        val me = uid() ?: return done(emptyList())
        db.collection("userFollows")
            .whereEqualTo("followerUid", me)
            .limit(90)
            .get()
            .addOnSuccessListener { follows ->
                val targets = follows.documents.mapNotNull { it.getString("targetUid") }.distinct()
                if (targets.isEmpty()) return@addOnSuccessListener done(emptyList())
                val rows = mutableListOf<ShiftInViewPublicShare>()
                val chunks = targets.chunked(30)
                var pending = chunks.size
                chunks.forEach { chunk ->
                    db.collection("publicShares").whereIn("uid", chunk).limit(60).get()
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) task.result?.documents?.forEach { rows += publicShareFromDocument(it) }
                            pending -= 1
                            if (pending == 0) done(rows.distinctBy { it.id }
                                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                                .take(limit.coerceIn(1, 6)))
                        }
                }
            }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadRecentSharers(clusterId: String, done: (List<ShiftInViewPublicShare>) -> Unit) {
        db.collection("publicShares")
            .whereEqualTo("clusterId", clusterId)
            .limit(30)
            .get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::publicShareFromDocument)
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }) }
            .addOnFailureListener { done(emptyList()) }
    }

    private fun updatePreviewCommunityCount(clusterId: String, key: String, delta: Long) {
        if (!ShiftInViewSession.isPreview() || clusterId.isBlank()) return
        val ref = db.document("storyClusters/$clusterId")
        ref.get().addOnCompleteListener { task ->
            val stats = task.result?.get("communityStats") as? Map<*, *> ?: emptyMap<Any, Any>()
            val current = ((stats[key] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
            val updated = stats.mapKeys { it.key.toString() }.toMutableMap().apply { put(key, (current + delta).coerceAtLeast(0L)) }
            ref.set(mapOf("communityStats" to updated), com.google.firebase.firestore.SetOptions.merge())
        }
    }

    fun isReacted(clusterId: String, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        db.document("developmentReactions/${userId}_${clusterId}").get()
            .addOnSuccessListener { done(it.exists()) }
            .addOnFailureListener { done(false) }
    }

    fun toggleReaction(clusterId: String, done: (Boolean, Boolean, Long) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, false, 0L)
        if (ShiftInViewSession.isPreview()) {
            val ref = db.document("developmentReactions/${userId}_${clusterId}")
            ref.get().addOnCompleteListener { task ->
                val currently = task.result?.exists() == true
                if (currently) ref.delete() else ref.set(mapOf(
                    "uid" to userId, "clusterId" to clusterId, "reaction" to "useful", "createdAt" to com.google.firebase.Timestamp.now()
                ))
                val clusterRef = db.document("storyClusters/$clusterId")
                clusterRef.get().addOnCompleteListener { clusterTask ->
                    val stats = clusterTask.result?.get("communityStats") as? Map<*, *> ?: emptyMap<Any, Any>()
                    fun n(key: String) = ((stats[key] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                    val nextCount = (n("reactionCount") + if (currently) -1 else 1).coerceAtLeast(0L)
                    val updated = stats.mapKeys { it.key.toString() }.toMutableMap().apply { put("reactionCount", nextCount) }
                    clusterRef.set(mapOf("communityStats" to updated), com.google.firebase.firestore.SetOptions.merge())
                    done(true, !currently, nextCount)
                }
            }
            return
        }
        if (uid() == null) return done(false, false, 0L)
        functions.getHttpsCallable("shiftInViewToggleDevelopmentReaction")
            .call(mapOf("clusterId" to clusterId))
            .addOnSuccessListener { result ->
                val map = result.data as? Map<*, *>
                done(true, map?.get("reacted") as? Boolean ?: false, (map?.get("reactionCount") as? Number)?.toLong() ?: 0L)
            }
            .addOnFailureListener { done(false, false, 0L) }
    }

    fun loadMyCommunityAssessment(clusterId: String, done: (ShiftInViewCommunityAssessment?) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(null)
        db.document("communityAssessments/${userId}_${clusterId}").get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) done(null) else done(ShiftInViewCommunityAssessment(
                    importance = doc.getDouble("importance") ?: 0.0,
                    credibility = doc.getDouble("credibility") ?: 0.0,
                ))
            }
            .addOnFailureListener { done(null) }
    }

    fun submitCommunityAssessment(clusterId: String, importance: Double, credibility: Double, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val imp = importance.coerceIn(1.0, 5.0)
        val cred = credibility.coerceIn(1.0, 5.0)
        if (ShiftInViewSession.isPreview()) {
            val assessmentRef = db.document("communityAssessments/${userId}_${clusterId}")
            assessmentRef.get().addOnCompleteListener { previousTask ->
                val previous = previousTask.result
                val hadPrevious = previous?.exists() == true
                val previousImportance = previous?.getDouble("importance") ?: 0.0
                val previousCredibility = previous?.getDouble("credibility") ?: 0.0
                assessmentRef.set(mapOf(
                    "uid" to userId, "clusterId" to clusterId, "importance" to imp, "credibility" to cred,
                    "updatedAt" to com.google.firebase.Timestamp.now(),
                ))
                val clusterRef = db.document("storyClusters/$clusterId")
                clusterRef.get().addOnCompleteListener { clusterTask ->
                    val stats = clusterTask.result?.get("communityStats") as? Map<*, *> ?: emptyMap<Any, Any>()
                    fun n(key: String) = ((stats[key] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                    fun d(key: String) = (stats[key] as? Number)?.toDouble() ?: 0.0
                    val oldCount = n("assessmentCount")
                    val nextCount = if (hadPrevious) oldCount.coerceAtLeast(1L) else oldCount + 1L
                    val oldImpTotal = d("importanceAvg") * oldCount
                    val oldCredTotal = d("credibilityAvg") * oldCount
                    val nextImpTotal = if (hadPrevious) oldImpTotal - previousImportance + imp else oldImpTotal + imp
                    val nextCredTotal = if (hadPrevious) oldCredTotal - previousCredibility + cred else oldCredTotal + cred
                    val updated = stats.mapKeys { it.key.toString() }.toMutableMap().apply {
                        put("assessmentCount", nextCount)
                        put("importanceAvg", if (nextCount > 0) nextImpTotal / nextCount else 0.0)
                        put("credibilityAvg", if (nextCount > 0) nextCredTotal / nextCount else 0.0)
                    }
                    clusterRef.set(mapOf("communityStats" to updated), com.google.firebase.firestore.SetOptions.merge())
                    done(true)
                }
            }
            return
        }
        if (uid() == null) return done(false)
        functions.getHttpsCallable("shiftInViewSubmitCommunityAssessment")
            .call(mapOf("clusterId" to clusterId, "importance" to imp, "credibility" to cred))
            .addOnSuccessListener { done(true) }
            .addOnFailureListener { done(false) }
    }

    fun loadCommunityStats(clusterId: String, done: (ShiftInViewCommunityStats) -> Unit) {
        db.document("storyClusters/$clusterId").get()
            .addOnSuccessListener { doc ->
                val stats = doc.get("communityStats") as? Map<*, *> ?: emptyMap<Any, Any>()
                fun n(key: String) = ((stats[key] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                done(ShiftInViewCommunityStats(
                    saveCount = n("saveCount"),
                    commentCount = n("commentCount"),
                    publicShareCount = n("publicShareCount"),
                    reactionCount = n("reactionCount"),
                    assessmentCount = n("assessmentCount"),
                    importanceAvg = (stats["importanceAvg"] as? Number)?.toDouble() ?: 0.0,
                    credibilityAvg = (stats["credibilityAvg"] as? Number)?.toDouble() ?: 0.0,
                ))
            }
            .addOnFailureListener { done(ShiftInViewCommunityStats()) }
    }

    fun searchProfiles(query: String, done: (List<ShiftInViewPublicProfile>) -> Unit) {
        val q = query.trim().lowercase().removePrefix("@")
        if (q.length < 2) return done(emptyList())
        db.collection("publicProfiles").orderBy("handle").startAt(q).endAt(q + "\uf8ff").limit(10).get()
            .addOnSuccessListener { snap ->
                done(snap.documents.filter { it.getString("status") != "suspended" && it.getBoolean("discoverable") != false }.map { doc ->
                    ShiftInViewPublicProfile(
                        uid = doc.id,
                        displayName = doc.getString("displayName") ?: "Reader",
                        handle = doc.getString("handle") ?: "",
                        bio = doc.getString("bio") ?: "",
                        avatarUrl = doc.getString("avatarUrl") ?: "",
                        followerCount = doc.getLong("followerCount") ?: 0,
                        followingCount = doc.getLong("followingCount") ?: 0,
                        publicShareCount = doc.getLong("publicShareCount") ?: 0,
                        role = doc.getString("role") ?: "",
                        location = doc.getString("location") ?: "",
                        interests = stringList(doc.get("interests")),
                        websiteUrl = doc.getString("websiteUrl") ?: "",
                        githubUrl = doc.getString("githubUrl") ?: "",
                        linkedinUrl = doc.getString("linkedinUrl") ?: "",
                        allowFollow = doc.getBoolean("allowFollow") ?: true,
                        discoverable = doc.getBoolean("discoverable") ?: true,
                        showFollowCounts = doc.getBoolean("showFollowCounts") ?: true,
                        showContributionStats = doc.getBoolean("showContributionStats") ?: true,
                        expertiseAreas = stringList(doc.get("expertiseAreas")),
                        expertVerified = doc.getBoolean("expertVerified") == true,
                        pinnedMilestones = stringList(doc.get("pinnedMilestones")),
                        coverTheme = doc.getString("coverTheme") ?: "",
                        coverUrl = doc.getString("coverUrl") ?: "",
                        dailyThought = activeDailyThought(doc),
                        dailyThoughtTopic = if (activeDailyThought(doc).isNotBlank()) doc.getString("dailyThoughtTopic") ?: "" else "",
                        dailyThoughtExpiresAt = doc.getTimestamp("dailyThoughtExpiresAt"),
                        currentFocus = doc.getString("currentFocus") ?: "",
                        askMeAbout = stringList(doc.get("askMeAbout")),
                        selectedFrameId = doc.getString("selectedFrameId") ?: "",
                        showcaseItems = showcaseList(doc.get("showcaseItems")),
                    )
                })
            }.addOnFailureListener { done(emptyList()) }
    }

    fun loadVerifiedExperts(done: (List<ShiftInViewPublicProfile>) -> Unit) {
        db.collection("publicProfiles").whereEqualTo("expertVerified", true).limit(40).get()
            .addOnSuccessListener { snap -> done(snap.documents.filter { it.getString("status") != "suspended" }.map { doc ->
                ShiftInViewPublicProfile(
                    uid = doc.id, displayName = doc.getString("displayName") ?: "Reader", handle = doc.getString("handle") ?: "",
                    bio = doc.getString("bio") ?: "", avatarUrl = doc.getString("avatarUrl") ?: "", followerCount = doc.getLong("followerCount") ?: 0, followingCount = doc.getLong("followingCount") ?: 0,
                    publicShareCount = doc.getLong("publicShareCount") ?: 0, role = doc.getString("role") ?: "", location = doc.getString("location") ?: "",
                    interests = stringList(doc.get("interests")), websiteUrl = doc.getString("websiteUrl") ?: "", githubUrl = doc.getString("githubUrl") ?: "",
                    linkedinUrl = doc.getString("linkedinUrl") ?: "", allowFollow = doc.getBoolean("allowFollow") ?: true, discoverable = doc.getBoolean("discoverable") ?: true,
                    showFollowCounts = doc.getBoolean("showFollowCounts") ?: true, showContributionStats = doc.getBoolean("showContributionStats") ?: true,
                    expertiseAreas = stringList(doc.get("expertiseAreas")), expertVerified = true,
                    pinnedMilestones = stringList(doc.get("pinnedMilestones")),
                    coverTheme = doc.getString("coverTheme") ?: "",
                    coverUrl = doc.getString("coverUrl") ?: "",
                        dailyThought = activeDailyThought(doc),
                        dailyThoughtTopic = if (activeDailyThought(doc).isNotBlank()) doc.getString("dailyThoughtTopic") ?: "" else "",
                        dailyThoughtExpiresAt = doc.getTimestamp("dailyThoughtExpiresAt"),
                        currentFocus = doc.getString("currentFocus") ?: "",
                        askMeAbout = stringList(doc.get("askMeAbout")),
                        selectedFrameId = doc.getString("selectedFrameId") ?: "",
                        showcaseItems = showcaseList(doc.get("showcaseItems")),
                )
            }) }.addOnFailureListener { done(emptyList()) }
    }

    fun loadFollowerUids(targetUid: String, done: (List<String>) -> Unit) =
        loadFollowerUidPage(targetUid, null, 100) { rows, _ -> done(rows) }

    fun loadFollowingUids(targetUid: String, done: (List<String>) -> Unit) =
        loadFollowingUidPage(targetUid, null, 100) { rows, _ -> done(rows) }

    fun loadFollowerUidPage(targetUid: String, afterDocumentId: String?, limit: Long = 60, done: (List<String>, String?) -> Unit) {
        var query: Query = db.collection("userFollows")
            .whereEqualTo("targetUid", targetUid)
            .orderBy(FieldPath.documentId())
        if (!afterDocumentId.isNullOrBlank()) query = query.startAfter(afterDocumentId)
        query.limit(limit.coerceIn(20, 100)).get().addOnSuccessListener { snap ->
            val rows = snap.documents.mapNotNull { it.getString("followerUid") }
            val next = snap.documents.lastOrNull()?.id?.takeIf { snap.documents.size.toLong() >= limit.coerceIn(20, 100) }
            done(rows, next)
        }.addOnFailureListener { done(emptyList(), null) }
    }

    fun loadFollowingUidPage(targetUid: String, afterDocumentId: String?, limit: Long = 60, done: (List<String>, String?) -> Unit) {
        var query: Query = db.collection("userFollows")
            .whereEqualTo("followerUid", targetUid)
            .orderBy(FieldPath.documentId())
        if (!afterDocumentId.isNullOrBlank()) query = query.startAfter(afterDocumentId)
        query.limit(limit.coerceIn(20, 100)).get().addOnSuccessListener { snap ->
            val rows = snap.documents.mapNotNull { it.getString("targetUid") }
            val next = snap.documents.lastOrNull()?.id?.takeIf { snap.documents.size.toLong() >= limit.coerceIn(20, 100) }
            done(rows, next)
        }.addOnFailureListener { done(emptyList(), null) }
    }

    fun loadProfilesForInterest(label: String, done: (List<ShiftInViewPublicProfile>) -> Unit) {
        val clean = ShiftInViewDataPolicy.normalize(label.removePrefix("#"))
        if (clean.isBlank()) return done(emptyList())
        db.collection("publicProfiles").limit(40).get()
            .addOnSuccessListener { snap ->
                val profiles = snap.documents.filter { doc ->
                    doc.getString("status") != "suspended" && doc.getBoolean("discoverable") != false &&
                        (stringList(doc.get("interests")) + stringList(doc.get("expertiseAreas")) + listOf(doc.getString("role").orEmpty()))
                            .any { value ->
                                val n = ShiftInViewDataPolicy.normalize(value)
                                n == clean || n.contains(clean) || clean.contains(n).takeIf { n.length >= 4 } == true
                            }
                }.map { doc ->
                    ShiftInViewPublicProfile(
                        uid = doc.id, displayName = doc.getString("displayName") ?: "Reader", handle = doc.getString("handle") ?: "",
                        bio = doc.getString("bio") ?: "", avatarUrl = doc.getString("avatarUrl") ?: "", followerCount = doc.getLong("followerCount") ?: 0L,
                        followingCount = doc.getLong("followingCount") ?: 0L, publicShareCount = doc.getLong("publicShareCount") ?: 0L, role = doc.getString("role") ?: "",
                        location = doc.getString("location") ?: "", interests = stringList(doc.get("interests")), websiteUrl = doc.getString("websiteUrl") ?: "",
                        githubUrl = doc.getString("githubUrl") ?: "", linkedinUrl = doc.getString("linkedinUrl") ?: "", allowFollow = doc.getBoolean("allowFollow") ?: true,
                        discoverable = doc.getBoolean("discoverable") ?: true, showFollowCounts = doc.getBoolean("showFollowCounts") ?: true,
                        showContributionStats = doc.getBoolean("showContributionStats") ?: true, expertiseAreas = stringList(doc.get("expertiseAreas")),
                        expertVerified = doc.getBoolean("expertVerified") == true, pinnedMilestones = stringList(doc.get("pinnedMilestones")), coverTheme = doc.getString("coverTheme") ?: "", coverUrl = doc.getString("coverUrl") ?: "",
                        dailyThought = activeDailyThought(doc),
                        dailyThoughtTopic = if (activeDailyThought(doc).isNotBlank()) doc.getString("dailyThoughtTopic") ?: "" else "",
                        dailyThoughtExpiresAt = doc.getTimestamp("dailyThoughtExpiresAt"),
                        currentFocus = doc.getString("currentFocus") ?: "",
                        askMeAbout = stringList(doc.get("askMeAbout")),
                        selectedFrameId = doc.getString("selectedFrameId") ?: "",
                        showcaseItems = showcaseList(doc.get("showcaseItems")),
                    )
                }.sortedWith(compareByDescending<ShiftInViewPublicProfile> { it.expertVerified }.thenByDescending { it.publicShareCount })
                done(profiles.take(8))
            }.addOnFailureListener { done(emptyList()) }
    }

    fun loadProfiles(uids: List<String>, done: (List<ShiftInViewPublicProfile>) -> Unit) {
        val clean = uids.distinct().filter(String::isNotBlank)
        if (clean.isEmpty()) return done(emptyList())
        val rows = mutableListOf<ShiftInViewPublicProfile>()
        var pending = clean.chunked(30).size
        clean.chunked(30).forEach { chunk ->
            db.collection("publicProfiles").whereIn(FieldPath.documentId(), chunk).get()
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) task.result?.documents?.filter { it.getString("status") != "suspended" }?.forEach { doc ->
                        rows += ShiftInViewPublicProfile(
                            uid = doc.id,
                            displayName = doc.getString("displayName") ?: "Reader",
                            handle = doc.getString("handle") ?: "",
                            bio = doc.getString("bio") ?: "",
                                avatarUrl = doc.getString("avatarUrl") ?: "",
                                followerCount = doc.getLong("followerCount") ?: 0,
                            followingCount = doc.getLong("followingCount") ?: 0,
                            publicShareCount = doc.getLong("publicShareCount") ?: 0,
                            role = doc.getString("role") ?: "",
                            location = doc.getString("location") ?: "",
                            interests = stringList(doc.get("interests")),
                            websiteUrl = doc.getString("websiteUrl") ?: "",
                            githubUrl = doc.getString("githubUrl") ?: "",
                            linkedinUrl = doc.getString("linkedinUrl") ?: "",
                            allowFollow = doc.getBoolean("allowFollow") ?: true,
                            discoverable = doc.getBoolean("discoverable") ?: true,
                            showFollowCounts = doc.getBoolean("showFollowCounts") ?: true,
                            showContributionStats = doc.getBoolean("showContributionStats") ?: true,
                            expertiseAreas = stringList(doc.get("expertiseAreas")),
                            expertVerified = doc.getBoolean("expertVerified") == true,
                            pinnedMilestones = stringList(doc.get("pinnedMilestones")),
                            coverTheme = doc.getString("coverTheme") ?: "",
                            coverUrl = doc.getString("coverUrl") ?: "",
                        dailyThought = activeDailyThought(doc),
                        dailyThoughtTopic = if (activeDailyThought(doc).isNotBlank()) doc.getString("dailyThoughtTopic") ?: "" else "",
                        dailyThoughtExpiresAt = doc.getTimestamp("dailyThoughtExpiresAt"),
                        currentFocus = doc.getString("currentFocus") ?: "",
                        askMeAbout = stringList(doc.get("askMeAbout")),
                        selectedFrameId = doc.getString("selectedFrameId") ?: "",
                        showcaseItems = showcaseList(doc.get("showcaseItems")),
                        )
                    }
                    pending -= 1
                    if (pending == 0) done(rows)
                }
        }
    }


    fun toggleCommentLike(clusterId: String, commentId: String, reaction: String = "useful", done: (Boolean, Boolean, Long) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, false, 0L)
        val normalized = normalizeCommentReaction(reaction)
        if (ShiftInViewSession.isPreview()) {
            val parentKey = "${clusterId}_${commentId}"
            val id = reactionDocumentId(userId, parentKey, normalized, legacyUseful = true)
            val likeRef = db.document("commentLikes/$id")
            val opposite = oppositeQualityReaction(normalized)
            val oppositeRef = opposite?.let { db.document("commentLikes/${reactionDocumentId(userId, parentKey, it, legacyUseful = true)}") }
            val commentRef = db.document("storyClusters/$clusterId/comments/$commentId")
            likeRef.get().addOnCompleteListener { task ->
                val selected = task.result?.exists() == true
                val continueWithComment: (Boolean) -> Unit = { oppositeSelected ->
                    commentRef.get().addOnCompleteListener { commentTask ->
                        val doc = commentTask.result
                        val counts = longMap(doc?.get("reactionCounts")).toMutableMap()
                        val legacyUseful = (doc?.getLong("likeCount") ?: 0L).coerceAtLeast(0L)
                        if (!counts.containsKey("useful")) counts["useful"] = legacyUseful
                        val current = (counts[normalized] ?: 0L).coerceAtLeast(0L)
                        val reacted = !selected
                        val next = (current + if (reacted) 1 else -1).coerceAtLeast(0L)
                        counts[normalized] = next
                        if (reacted) {
                            likeRef.set(mapOf("uid" to userId, "clusterId" to clusterId, "commentId" to commentId, "reaction" to normalized, "createdAt" to com.google.firebase.Timestamp.now()))
                            if (oppositeSelected && opposite != null && oppositeRef != null) {
                                oppositeRef.delete()
                                counts[opposite] = ((counts[opposite] ?: 0L) - 1L).coerceAtLeast(0L)
                            }
                        } else likeRef.delete()
                        val update = mutableMapOf<String, Any>("reactionCounts" to counts, "updatedAt" to com.google.firebase.Timestamp.now(), "likeCount" to (counts["useful"] ?: 0L))
                        commentRef.set(update, com.google.firebase.firestore.SetOptions.merge())
                        done(true, reacted, next)
                    }
                }
                if (oppositeRef == null) continueWithComment(false)
                else oppositeRef.get().addOnCompleteListener { continueWithComment(it.result?.exists() == true) }
            }; return
        }
        functions.getHttpsCallable("shiftInViewToggleCommentLike")
            .call(mapOf("clusterId" to clusterId, "commentId" to commentId, "reaction" to normalized))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *>
                done(true, data?.get("reacted") == true || data?.get("liked") == true, (data?.get("count") as? Number)?.toLong() ?: (data?.get("likeCount") as? Number)?.toLong() ?: 0L)
            }.addOnFailureListener { done(false, false, 0L) }
    }

    fun isCommentLiked(clusterId: String, commentId: String, done: (Boolean) -> Unit) =
        isCommentReactionSelected(clusterId, commentId, "useful", done)

    fun isCommentReactionSelected(clusterId: String, commentId: String, reaction: String, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val normalized = normalizeCommentReaction(reaction)
        val id = reactionDocumentId(userId, "${clusterId}_${commentId}", normalized, legacyUseful = true)
        db.document("commentLikes/$id").get().addOnSuccessListener { done(it.exists()) }.addOnFailureListener { done(false) }
    }


    fun editComment(clusterId: String, commentId: String, text: String, done: (Boolean) -> Unit) {
        val clean = text.trim().take(2000)
        if (clean.isBlank()) return done(false)
        if (ShiftInViewSession.isPreview()) {
            db.document("storyClusters/$clusterId/comments/$commentId").set(mapOf(
                "text" to clean, "updatedAt" to com.google.firebase.Timestamp.now(), "edited" to true
            ), com.google.firebase.firestore.SetOptions.merge())
            done(true); return
        }
        functions.getHttpsCallable("shiftInViewEditComment").call(mapOf("clusterId" to clusterId, "commentId" to commentId, "text" to clean))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }


    /** Resolves optional social filters without requiring a brittle multi-field composite index. */
    fun loadShareClusterIdsForFilters(hashtag: String, author: String, format: String, done: (Set<String>?) -> Unit) {
        val requests = mutableListOf<Pair<String, String>>()
        val tag = hashtag.trim().removePrefix("#").lowercase()
        val handle = author.trim().removePrefix("@").lowercase()
        val fmt = format.trim().lowercase()
        if (tag.isNotBlank()) requests += "hashtag" to tag
        if (handle.isNotBlank()) requests += "author" to handle
        if (fmt.isNotBlank()) requests += "format" to fmt
        if (requests.isEmpty()) return done(null)
        val sets = mutableListOf<Set<String>>()
        fun next(index: Int) {
            if (index >= requests.size) {
                done(sets.reduceOrNull { a, b -> a.intersect(b) } ?: emptySet())
                return
            }
            val (kind, value) = requests[index]
            val query = when (kind) {
                "hashtag" -> db.collection("publicShares").whereArrayContains("hashtags", value)
                "author" -> db.collection("publicShares").whereEqualTo("authorHandle", value)
                else -> db.collection("publicShares").whereEqualTo("format", value)
            }
            query.limit(150).get().addOnSuccessListener { snap ->
                sets += snap.documents.mapNotNull { it.getString("clusterId") }.toSet()
                next(index + 1)
            }.addOnFailureListener { done(emptySet()) }
        }
        next(0)
    }

    fun loadSharesForHashtag(label: String, done: (List<ShiftInViewPublicShare>) -> Unit) {
        val tag = label.removePrefix("#").trim().lowercase()
        if (tag.isBlank()) return done(emptyList())
        db.collection("publicShares").whereArrayContains("hashtags", tag).limit(50).get()
            .addOnSuccessListener { snap -> done(snap.documents.map(::publicShareFromDocument).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }) }
            .addOnFailureListener { done(emptyList()) }
    }

    fun loadPostRevisions(shareId: String, done: (List<ShiftInViewPostRevision>) -> Unit) {
        db.collection("publicShares/$shareId/revisions").orderBy("capturedAt", Query.Direction.DESCENDING).limit(30).get()
            .addOnSuccessListener { snap ->
                done(snap.documents.map { d -> ShiftInViewPostRevision(
                    id = d.id, note = d.getString("note") ?: "", format = d.getString("format") ?: "discussion",
                    hashtags = stringList(d.get("hashtags")), coAuthorHandles = stringList(d.get("coAuthorHandles")),
                    updateNote = d.getString("updateNote") ?: "", aiAssisted = d.getBoolean("aiAssisted") == true, capturedAt = d.getTimestamp("capturedAt")
                ) })
            }.addOnFailureListener { done(emptyList()) }
    }

    fun saveDraft(draft: ShiftInViewPostDraft, done: (Boolean) -> Unit = {}) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val id = draft.id.ifBlank { if (draft.clusterId.isBlank()) "draft_${System.currentTimeMillis()}" else draft.clusterId }
        db.document("users/$userId/postDrafts/$id").set(mapOf(
            "clusterId" to draft.clusterId, "note" to draft.note.take(1000), "format" to draft.format,
            "hashtags" to draft.hashtags.take(12), "coAuthorHandles" to draft.coAuthorHandles.take(3),
            "updateNote" to draft.updateNote.take(240), "aiAssisted" to draft.aiAssisted, "mediaUrl" to draft.mediaUrl.take(1200), "updatedAt" to com.google.firebase.Timestamp.now()
        ), com.google.firebase.firestore.SetOptions.merge()).addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }

    fun loadDraft(clusterId: String, done: (ShiftInViewPostDraft?) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(null)
        val id = clusterId.ifBlank { return done(null) }
        db.document("users/$userId/postDrafts/$id").get().addOnSuccessListener { d ->
            if (!d.exists()) done(null) else done(ShiftInViewPostDraft(
                id = d.id, clusterId = d.getString("clusterId") ?: clusterId, note = d.getString("note") ?: "",
                format = d.getString("format") ?: "discussion", hashtags = stringList(d.get("hashtags")),
                coAuthorHandles = stringList(d.get("coAuthorHandles")), updateNote = d.getString("updateNote") ?: "",
                aiAssisted = d.getBoolean("aiAssisted") == true, mediaUrl = d.getString("mediaUrl") ?: "", updatedAt = d.getTimestamp("updatedAt")
            ))
        }.addOnFailureListener { done(null) }
    }

    fun deleteDraft(draftId: String, done: (Boolean) -> Unit = {}) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        db.document("users/$userId/postDrafts/$draftId").delete().addOnCompleteListener { done(it.isSuccessful || ShiftInViewSession.isPreview()) }
    }


    fun loadPostComments(shareId: String, done: (List<ShiftInViewPostComment>) -> Unit) =
        loadPostCommentsPage(shareId, null, 80) { rows, _ -> done(rows) }

    fun loadPostCommentsPage(
        shareId: String,
        cursor: ShiftInViewCommentCursor? = null,
        limit: Long = 60,
        mode: ShiftInViewCommentSortPolicy.Mode = ShiftInViewCommentSortPolicy.Mode.NEWEST,
        done: (List<ShiftInViewPostComment>, ShiftInViewCommentCursor?) -> Unit,
    ) {
        if (shareId.isBlank()) return done(emptyList(), null)
        val effectiveMode = if (ShiftInViewSession.isPreview()) ShiftInViewCommentSortPolicy.Mode.NEWEST else mode
        var query: Query = if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST) {
            db.collection("publicShares/$shareId/comments")
                .orderBy("communityQualityScore", Query.Direction.DESCENDING)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
        } else {
            db.collection("publicShares/$shareId/comments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .orderBy(FieldPath.documentId(), Query.Direction.DESCENDING)
        }
        if (cursor != null) query = if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST) query.startAfter(cursor.qualityScore, cursor.createdAt, cursor.id) else query.startAfter(cursor.createdAt, cursor.id)
        val bounded = limit.coerceIn(20, 100)
        query.limit(bounded).get().addOnSuccessListener { snap ->
            val rows = snap.documents.map { d ->
                ShiftInViewPostComment(
                    id = d.id, authorUid = d.getString("authorUid").orEmpty(), authorName = d.getString("authorName") ?: "Reader",
                    authorHandle = d.getString("authorHandle").orEmpty(), authorAvatarUrl = d.getString("authorAvatarUrl").orEmpty(), authorFrameId = d.getString("authorFrameId").orEmpty(),
                    text = d.getString("text").orEmpty(), parentCommentId = d.getString("parentCommentId").orEmpty(),
                    replyToHandle = d.getString("replyToHandle").orEmpty(), mentionUids = stringList(d.get("mentionUids")),
                    mentionHandles = stringList(d.get("mentionHandles")), likeCount = d.getLong("likeCount") ?: 0L,
                    reactionCounts = reactionMap(d.get("reactionCounts"), d.getLong("likeCount") ?: 0L),
                    replyCount = d.getLong("replyCount") ?: 0L, status = d.getString("status") ?: "active", createdAt = d.getTimestamp("createdAt"), updatedAt = d.getTimestamp("updatedAt")
                )
            }
            val last = snap.documents.lastOrNull()
            val next = last?.getTimestamp("createdAt")?.let { ts -> ShiftInViewCommentCursor(ts, last.id, last.getDouble("communityQualityScore") ?: 50.0) }
                ?.takeIf { snap.documents.size.toLong() >= bounded }
            done(rows, next)
        }.addOnFailureListener {
            if (effectiveMode == ShiftInViewCommentSortPolicy.Mode.BEST && cursor == null) loadPostCommentsPage(shareId, null, limit, ShiftInViewCommentSortPolicy.Mode.NEWEST, done)
            else done(emptyList(), null)
        }
    }

    fun createPostComment(shareId: String, text: String, parentCommentId: String = "", replyToHandle: String = "", done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val clean = text.trim().take(1200)
        if (clean.isBlank()) return done(false)
        if (ShiftInViewSession.isPreview()) {
            loadMyProfile { profile ->
                val id = java.util.UUID.randomUUID().toString()
                db.document("publicShares/$shareId/comments/$id").set(mapOf(
                    "authorUid" to userId, "authorName" to (profile?.displayName ?: "Preview Reader"), "authorHandle" to (profile?.handle ?: "previewreader"),
                    "authorAvatarUrl" to (profile?.avatarUrl ?: ""), "authorFrameId" to (profile?.selectedFrameId ?: ""), "text" to clean, "parentCommentId" to parentCommentId,
                    "replyToHandle" to replyToHandle, "status" to "active", "likeCount" to 0L, "reactionCounts" to emptyMap<String, Long>(), "replyCount" to 0L, "communityQualityScore" to 50.0,
                    "mentionUids" to emptyList<String>(), "mentionHandles" to Regex("(?<![A-Za-z0-9_])@([A-Za-z0-9_]{2,32})").findAll(clean).map { it.groupValues[1].lowercase() }.distinct().take(8).toList(), "createdAt" to com.google.firebase.Timestamp.now(), "updatedAt" to com.google.firebase.Timestamp.now()
                )).addOnCompleteListener {
                    val ref = db.document("publicShares/$shareId")
                    ref.get().addOnSuccessListener { doc ->
                        val stats = (doc.get("socialStats") as? Map<*, *>)?.mapKeys { e -> e.key.toString() }?.toMutableMap() ?: mutableMapOf()
                        stats["commentCount"] = ((stats["commentCount"] as? Number)?.toLong() ?: 0L) + 1L
                        ref.set(mapOf("socialStats" to stats), com.google.firebase.firestore.SetOptions.merge())
                    }
                    done(true)
                }
            }; return
        }
        functions.getHttpsCallable("shiftInViewCreatePostComment").call(mapOf("shareId" to shareId, "text" to clean, "parentCommentId" to parentCommentId, "replyToHandle" to replyToHandle))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun editPostComment(shareId: String, commentId: String, text: String, done: (Boolean) -> Unit) {
        val clean = text.trim().take(1200)
        if (clean.isBlank()) return done(false)
        if (ShiftInViewSession.isPreview()) {
            db.document("publicShares/$shareId/comments/$commentId").set(mapOf("text" to clean, "edited" to true, "updatedAt" to com.google.firebase.Timestamp.now()), com.google.firebase.firestore.SetOptions.merge())
                .addOnCompleteListener { done(it.isSuccessful) }
            return
        }
        functions.getHttpsCallable("shiftInViewEditPostComment").call(mapOf("shareId" to shareId, "commentId" to commentId, "text" to clean))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun deletePostComment(shareId: String, commentId: String, done: (Boolean) -> Unit) {
        if (ShiftInViewSession.isPreview()) {
            db.document("publicShares/$shareId/comments/$commentId").delete().addOnCompleteListener { done(true) }; return
        }
        functions.getHttpsCallable("shiftInViewDeletePostComment").call(mapOf("shareId" to shareId, "commentId" to commentId))
            .addOnSuccessListener { done(true) }.addOnFailureListener { done(false) }
    }

    fun isPostCommentLiked(shareId: String, commentId: String, done: (Boolean) -> Unit) =
        isPostCommentReactionSelected(shareId, commentId, "useful", done)

    fun isPostCommentReactionSelected(shareId: String, commentId: String, reaction: String, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val normalized = normalizeCommentReaction(reaction)
        val id = reactionDocumentId(userId, "${shareId}_${commentId}", normalized, legacyUseful = true)
        db.document("postCommentLikes/$id").get().addOnSuccessListener { done(it.exists()) }.addOnFailureListener { done(false) }
    }

    fun togglePostCommentLike(shareId: String, commentId: String, reaction: String = "useful", done: (Boolean, Boolean, Long) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, false, 0L)
        val normalized = normalizeCommentReaction(reaction)
        if (ShiftInViewSession.isPreview()) {
            val parentKey = "${shareId}_${commentId}"
            val id = reactionDocumentId(userId, parentKey, normalized, legacyUseful = true)
            val likeRef = db.document("postCommentLikes/$id")
            val opposite = oppositeQualityReaction(normalized)
            val oppositeRef = opposite?.let { db.document("postCommentLikes/${reactionDocumentId(userId, parentKey, it, legacyUseful = true)}") }
            val commentRef = db.document("publicShares/$shareId/comments/$commentId")
            likeRef.get().addOnSuccessListener { selected ->
                val continueWithComment: (Boolean) -> Unit = { oppositeSelected ->
                    commentRef.get().addOnSuccessListener { comment ->
                        val counts = longMap(comment.get("reactionCounts")).toMutableMap()
                        val legacyUseful = (comment.getLong("likeCount") ?: 0L).coerceAtLeast(0L)
                        if (!counts.containsKey("useful")) counts["useful"] = legacyUseful
                        val current = (counts[normalized] ?: 0L).coerceAtLeast(0L)
                        val reacted = !selected.exists()
                        val count = (current + if (reacted) 1 else -1).coerceAtLeast(0L)
                        counts[normalized] = count
                        if (reacted) {
                            likeRef.set(mapOf("uid" to userId, "shareId" to shareId, "commentId" to commentId, "reaction" to normalized, "createdAt" to com.google.firebase.Timestamp.now()))
                            if (oppositeSelected && opposite != null && oppositeRef != null) {
                                oppositeRef.delete()
                                counts[opposite] = ((counts[opposite] ?: 0L) - 1L).coerceAtLeast(0L)
                            }
                        } else likeRef.delete()
                        val update = mutableMapOf<String, Any>("reactionCounts" to counts, "updatedAt" to com.google.firebase.Timestamp.now(), "likeCount" to (counts["useful"] ?: 0L))
                        commentRef.set(update, com.google.firebase.firestore.SetOptions.merge()).addOnCompleteListener { done(true, reacted, count) }
                    }
                }
                if (oppositeRef == null) continueWithComment(false)
                else oppositeRef.get().addOnCompleteListener { continueWithComment(it.result?.exists() == true) }
            }; return
        }
        functions.getHttpsCallable("shiftInViewTogglePostCommentLike").call(mapOf("shareId" to shareId, "commentId" to commentId, "reaction" to normalized))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *> ?: emptyMap<Any, Any>()
                done(true, data["reacted"] == true || data["liked"] == true, (data["count"] as? Number)?.toLong() ?: 0L)
            }.addOnFailureListener { done(false, false, 0L) }
    }


    fun setPostRating(shareId: String, rating: Int, done: (Boolean, Long, Double) -> Unit) {
        if (rating !in 1..5) return done(false, 0L, 0.0)
        if (ShiftInViewSession.isPreview()) return done(true, 1L, rating.toDouble())
        functions.getHttpsCallable("shiftInViewSetPostRating").call(mapOf("shareId" to shareId, "rating" to rating))
            .addOnSuccessListener { result -> val data=result.data as? Map<*,*> ?: emptyMap<Any,Any>(); done(true, (data["count"] as? Number)?.toLong() ?: 0L, (data["average"] as? Number)?.toDouble() ?: 0.0) }
            .addOnFailureListener { done(false, 0L, 0.0) }
    }

    fun isPostReacted(shareId: String, done: (Boolean) -> Unit) =
        isPostReactionSelected(shareId, "useful", done)

    fun isPostReactionSelected(shareId: String, reaction: String, done: (Boolean) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false)
        val normalized = normalizePostReaction(reaction)
        val id = reactionDocumentId(userId, shareId, normalized, legacyUseful = true)
        db.document("postReactions/$id").get().addOnSuccessListener { done(it.exists()) }.addOnFailureListener { done(false) }
    }

    fun togglePostReaction(shareId: String, reaction: String = "useful", done: (Boolean, Boolean, Long) -> Unit) {
        val userId = ShiftInViewSession.readableUid() ?: return done(false, false, 0L)
        val normalized = normalizePostReaction(reaction)
        if (ShiftInViewSession.isPreview()) {
            val id = reactionDocumentId(userId, shareId, normalized, legacyUseful = true)
            val ref = db.document("postReactions/$id")
            ref.get().addOnCompleteListener { task ->
                val selected = task.result?.exists() == true
                val reacted = !selected
                if (reacted) ref.set(mapOf("uid" to userId, "shareId" to shareId, "reaction" to normalized, "createdAt" to com.google.firebase.Timestamp.now())) else ref.delete()
                val shareRef = db.document("publicShares/$shareId")
                shareRef.get().addOnSuccessListener { doc ->
                    val stats = (doc.get("socialStats") as? Map<*, *>)?.mapKeys { e -> e.key.toString() }?.toMutableMap() ?: mutableMapOf()
                    val counts = longMap(stats["reactionCounts"]).toMutableMap()
                    val legacyUseful = ((stats["reactionCount"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                    val current = (counts[normalized] ?: if (normalized == "useful") legacyUseful else 0L).coerceAtLeast(0L)
                    val count = (current + if (reacted) 1 else -1).coerceAtLeast(0L)
                    counts[normalized] = count
                    stats["reactionCounts"] = counts
                    stats["reactionTotal"] = counts.values.sum()
                    if (normalized == "useful") stats["reactionCount"] = count
                    shareRef.set(mapOf("socialStats" to stats), com.google.firebase.firestore.SetOptions.merge())
                    done(true, reacted, count)
                }
            }; return
        }
        functions.getHttpsCallable("shiftInViewTogglePostReaction").call(mapOf("shareId" to shareId, "reaction" to normalized))
            .addOnSuccessListener { result ->
                val data = result.data as? Map<*, *> ?: emptyMap<Any, Any>()
                done(true, data["reacted"] == true, (data["count"] as? Number)?.toLong() ?: 0L)
            }.addOnFailureListener { done(false, false, 0L) }
    }

    private fun normalizePostReaction(value: String): String = when (value.trim().lowercase()) {
        "insightful", "curious", "idea", "needs_evidence" -> value.trim().lowercase()
        else -> "useful"
    }

    private fun normalizeCommentReaction(value: String): String = when (value.trim().lowercase()) {
        "insightful", "curious", "idea", "needs_evidence", "not_useful" -> value.trim().lowercase()
        else -> "useful"
    }

    private fun oppositeQualityReaction(value: String): String? = when (value) {
        "useful" -> "not_useful"
        "not_useful" -> "useful"
        else -> null
    }

    private fun reactionDocumentId(uid: String, parent: String, reaction: String, legacyUseful: Boolean): String =
        if (legacyUseful && reaction == "useful") "${uid}_${parent}" else "${uid}_${parent}_${reaction}"


    private fun activeDailyThought(doc: com.google.firebase.firestore.DocumentSnapshot): String {
        val text = doc.getString("dailyThought").orEmpty()
        val expires = doc.getTimestamp("dailyThoughtExpiresAt")?.toDate()?.time ?: 0L
        return if (text.isNotBlank() && expires > System.currentTimeMillis()) text else ""
    }

    private fun showcaseList(value: Any?): List<ShiftInViewProfileShowcaseItem> =
        (value as? List<*>)?.mapNotNull { raw ->
            val row = raw as? Map<*, *> ?: return@mapNotNull null
            val type = row["type"]?.toString().orEmpty()
            val id = row["id"]?.toString().orEmpty()
            val title = row["title"]?.toString().orEmpty()
            val targetId = row["targetId"]?.toString().orEmpty().ifBlank { id }
            if (type.isBlank() || id.isBlank()) null else ShiftInViewProfileShowcaseItem(type, id, title.ifBlank { "Showcase" }, targetId)
        }?.take(3).orEmpty()

    private fun publicShareFromDocument(doc: com.google.firebase.firestore.DocumentSnapshot) = ShiftInViewPublicShare(
        id = doc.id, uid = doc.getString("uid") ?: "", clusterId = doc.getString("clusterId") ?: "", title = doc.getString("title") ?: "Development",
        note = doc.getString("note") ?: "", authorName = doc.getString("authorName") ?: "Reader", authorHandle = doc.getString("authorHandle") ?: "",
        authorAvatarUrl = doc.getString("authorAvatarUrl") ?: "", authorFrameId = doc.getString("authorFrameId") ?: "", createdAt = doc.getTimestamp("createdAt"), updatedAt = doc.getTimestamp("updatedAt"), mentionUids = stringList(doc.get("mentionUids")),
        mentionHandles = stringList(doc.get("mentionHandles")), format = doc.getString("format") ?: "discussion", hashtags = stringList(doc.get("hashtags")),
        coAuthorUids = stringList(doc.get("coAuthorUids")), coAuthorHandles = stringList(doc.get("coAuthorHandles")), pendingCoAuthorHandles = stringList(doc.get("pendingCoAuthorHandles")), updateNote = doc.getString("updateNote") ?: "",
        editCount = doc.getLong("editCount") ?: 0L, aiAssisted = doc.getBoolean("aiAssisted") == true, mediaUrl = doc.getString("mediaUrl") ?: "",
        postCommentCount = ((doc.get("socialStats") as? Map<*, *>)?.get("commentCount") as? Number)?.toLong() ?: 0L,
        postReactionCount = ((doc.get("socialStats") as? Map<*, *>)?.get("reactionCount") as? Number)?.toLong() ?: 0L,
        postReactionCounts = longMap((doc.get("socialStats") as? Map<*, *>)?.get("reactionCounts")),
        postRatingCount = ((doc.get("socialStats") as? Map<*, *>)?.get("ratingCount") as? Number)?.toLong() ?: 0L,
        postRatingAvg = ((doc.get("socialStats") as? Map<*, *>)?.get("ratingAvg") as? Number)?.toDouble() ?: 0.0
    )

    private fun reactionMap(value: Any?, legacyUseful: Long): Map<String, Long> =
        longMap(value).toMutableMap().apply {
            if (!containsKey("useful") && legacyUseful > 0L) put("useful", legacyUseful.coerceAtLeast(0L))
        }

    private fun longMap(value: Any?): Map<String, Long> =
        (value as? Map<*, *>)?.mapNotNull { (key, raw) ->
            val name = key?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            name to ((raw as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
        }?.toMap() ?: emptyMap()

    private fun stringList(value: Any?): List<String> =
        (value as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

}
