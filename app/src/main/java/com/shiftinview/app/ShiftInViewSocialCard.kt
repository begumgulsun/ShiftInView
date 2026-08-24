package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu

/** Shared rendering for public development shares: identity, media, context and social actions. */
object ShiftInViewSocialCard {
    fun build(
        activity: Activity,
        share: ShiftInViewPublicShare,
        showReaderAction: Boolean = true,
        onOpen: (() -> Unit)? = null,
        onReader: (() -> Unit)? = null,
    ): LinearLayout {
        val card = ShiftInViewUi.discussionCard(activity, share.title, "")

        val authorRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener {
                onReader?.invoke() ?: activity.startActivity(
                    Intent(activity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", share.uid)
                )
            }
        }
        authorRow.addView(
            ShiftInViewUi.readerAvatar(activity, share.authorName, share.authorAvatarUrl, 56, share.authorFrameId),
            LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 56), ShiftInViewUi.dp(activity, 56)).apply {
                marginEnd = ShiftInViewUi.dp(activity, 10)
            },
        )
        val identity = buildString {
            append(share.authorName)
            if (share.authorHandle.isNotBlank()) append("\n@${share.authorHandle}")
        }
        authorRow.addView(ShiftInViewUi.bodyText(activity, identity), LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(authorRow, 0)

        val meta = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        meta.addView(ShiftInViewUi.pill(activity, ShiftInViewI18n.t(activity, share.format.replaceFirstChar(Char::uppercase)), "accent"))
        if (share.aiAssisted) meta.addView(ShiftInViewUi.pill(activity, ShiftInViewI18n.t(activity, "AI-assisted"), "neutral"))
        if (share.editCount > 0) meta.addView(ShiftInViewUi.pill(activity, ShiftInViewI18n.t(activity, "Edited"), "neutral"))
        card.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(meta) })
        val contributionSignals = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; visibility = View.GONE }
        card.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(contributionSignals) })
        if (share.coAuthorHandles.isNotEmpty()) card.addView(ShiftInViewUi.bodyText(activity, "${ShiftInViewI18n.t(activity, "With")}: ${share.coAuthorHandles.joinToString(", ") { "@$it" }}", true))
        if (share.pendingCoAuthorHandles.isNotEmpty() && share.uid == ShiftInViewSocialRepository.currentUid()) card.addView(ShiftInViewUi.bodyText(activity, "${ShiftInViewI18n.t(activity, "Co-author invites pending")}: ${share.pendingCoAuthorHandles.joinToString(", ") { "@$it" }}", true))
        if (share.updateNote.isNotBlank()) card.addView(ShiftInViewUi.bodyText(activity, "${ShiftInViewI18n.t(activity, "Update")}: ${share.updateNote}", true))

        if (share.note.isNotBlank()) {
            val noteView = ShiftInViewRichText.view(activity, share.note, share.mentionHandles, share.mentionUids)
            card.addView(noteView)
            card.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Translate post", "Paylaşımı çevir")) {
                ShiftInViewTranslationManager.translateText(activity, share.note) { translated, changed ->
                    if (changed) noteView.text = translated else activity.shiftToast(ShiftInViewProductCopy.text(activity, "Already in your language or translation unavailable.", "Zaten dilinde veya çeviri kullanılamıyor."))
                }
            })
        }
        if (share.hashtags.isNotEmpty()) {
            card.addView(ShiftInViewUi.tagStrip(activity, share.hashtags.map { "#$it" }) { label ->
                activity.startActivity(Intent(activity, ShiftInViewHashtagActivity::class.java).putExtra("label", label.removePrefix("#")))
            })
        }

        if (share.mediaUrl.isNotBlank()) {
            val postMedia = ImageView(activity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE; contentDescription = ShiftInViewProductCopy.text(activity, "Reader-attached post image", "Kullanıcının eklediği gönderi görseli") }
            card.addView(postMedia, LinearLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 210)).apply { topMargin = ShiftInViewUi.dp(activity, 8); bottomMargin = ShiftInViewUi.dp(activity, 10) })
            ShiftInViewImageLoader.load(postMedia, share.mediaUrl) { postMedia.visibility = if (it) View.VISIBLE else View.GONE }
        }

        var liveReactionCount = share.postReactionCount
        val liveReactionCounts = share.postReactionCounts.toMutableMap().apply {
            if (!containsKey("useful") && liveReactionCount > 0) put("useful", liveReactionCount)
        }
        var liveRatingCount = share.postRatingCount
        var liveRatingAvg = share.postRatingAvg
        fun postSummary(): String {
            val rating = if (liveRatingCount > 0) " • ★ ${"%.1f".format(liveRatingAvg)}/5 ($liveRatingCount)" else ""
            return "$liveReactionCount ${ShiftInViewI18n.t(activity, "useful")} • ${share.postCommentCount} ${ShiftInViewI18n.t(activity, "comments")}$rating"
        }
        val postStats = ShiftInViewUi.bodyText(activity, postSummary(), true)
        card.addView(postStats)
        val postActions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val postUseful = ShiftInViewUi.quietButton(activity, "Useful") { }
        ShiftInViewSocialRepository.isPostReacted(share.id) { reacted -> postUseful.text = ShiftInViewI18n.t(activity, if (reacted) "Useful ✓" else "Useful") }
        postUseful.setOnClickListener {
            ShiftInViewSocialRepository.togglePostReaction(share.id) { ok, reacted, count ->
                if (ok) {
                    postUseful.text = ShiftInViewI18n.t(activity, if (reacted) "Useful ✓" else "Useful")
                    liveReactionCount = count
                    liveReactionCounts["useful"] = count
                    postStats.text = postSummary()
                }
            }
        }
        postActions.addView(postUseful, LinearLayout.LayoutParams(0, -2, 1f))
        postActions.addView(ShiftInViewUi.quietButton(activity, "Comment") {
            activity.startActivity(Intent(activity, ShiftInViewPostDiscussionActivity::class.java).putExtra("shareId", share.id).putExtra("title", share.title))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val morePostActions = ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "More", "Diğer")) { }
        morePostActions.setOnClickListener { anchor ->
            PopupMenu(activity, anchor).apply {
                menu.add(0, 1, 0, ShiftInViewI18n.t(activity, "Rate post"))
                setOnMenuItemClickListener { item ->
                    if (item.itemId == 1) {
                        val input = EditText(activity).apply {
                            hint = ShiftInViewI18n.t(activity, "Post quality 1–5")
                            inputType = android.text.InputType.TYPE_CLASS_NUMBER
                        }
                        AlertDialog.Builder(activity).setTitle(ShiftInViewI18n.t(activity, "Rate this post"))
                            .setMessage(ShiftInViewI18n.t(activity, "This is a social post-quality rating. It never changes Signal Score or evidence quality."))
                            .setView(input)
                            .setPositiveButton(ShiftInViewI18n.t(activity, "Save")) { _, _ ->
                                val rating = input.text.toString().toIntOrNull()
                                if (rating != null && rating in 1..5) ShiftInViewSocialRepository.setPostRating(share.id, rating) { ok, count, avg ->
                                    if (ok) { liveRatingCount = count; liveRatingAvg = avg; postStats.text = postSummary() }
                                } else android.widget.Toast.makeText(activity, ShiftInViewI18n.t(activity, "Use a rating from 1 to 5."), android.widget.Toast.LENGTH_SHORT).show()
                            }.setNegativeButton(ShiftInViewI18n.t(activity, "Cancel"), null).show()
                        true
                    } else false
                }
                show()
            }
        }
        postActions.addView(morePostActions, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(postActions)
        card.addView(ShiftInViewSocialReactionUi.postReactionRow(activity, share.id, liveReactionCounts) { key, count ->
            liveReactionCounts[key] = count
            if (key == "useful") {
                liveReactionCount = count
                postStats.text = postSummary()
            }
        })
        card.addView(ShiftInViewUi.bodyText(activity, ShiftInViewProductCopy.text(
            activity,
            "Reactions show reader context only. Needs evidence is a constructive flag, not a downvote.",
            "Tepkiler yalnızca okuyucu bağlamını gösterir. Kanıt gerekli yapıcı bir işarettir; eksi oy değildir."
        ), true))

        val intelligenceHost = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (ShiftInViewAppearance.feedDetail(activity) == ShiftInViewAppearance.FeedDetail.RICH) View.VISIBLE else View.GONE
        }
        val contextToggle = ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity,
            if (intelligenceHost.visibility == View.VISIBLE) "Hide development context" else "Development context",
            if (intelligenceHost.visibility == View.VISIBLE) "Gelişme bağlamını gizle" else "Gelişme bağlamı")) { }
        contextToggle.setOnClickListener {
            val opening = intelligenceHost.visibility != View.VISIBLE
            intelligenceHost.visibility = if (opening) View.VISIBLE else View.GONE
            contextToggle.text = ShiftInViewProductCopy.text(activity, if (opening) "Hide development context" else "Development context", if (opening) "Gelişme bağlamını gizle" else "Gelişme bağlamı")
        }
        card.addView(contextToggle)
        card.addView(intelligenceHost)
        ShiftInViewContentRepository.loadCluster(share.clusterId) { cluster ->
            if (cluster == null) return@loadCluster
            contributionSignals.removeAllViews()
            if (cluster.primarySourceAvailable) contributionSignals.addView(ShiftInViewUi.pill(activity, ShiftInViewProductCopy.text(activity, "Primary source available", "Birincil kaynak var"), "positive"))
            if (cluster.sourceCount >= 3L) contributionSignals.addView(ShiftInViewUi.pill(activity, ShiftInViewProductCopy.text(activity, "Multi-source context", "Çok kaynaklı bağlam"), "soft"))
            if (share.updateNote.isNotBlank() || share.editCount > 0L) contributionSignals.addView(ShiftInViewUi.pill(activity, ShiftInViewProductCopy.text(activity, "Updated contribution", "Güncellenmiş katkı"), "neutral"))
            if (share.coAuthorUids.isNotEmpty()) contributionSignals.addView(ShiftInViewUi.pill(activity, ShiftInViewProductCopy.text(activity, "Collaborative", "Ortak katkı"), "accent"))
            contributionSignals.visibility = if (contributionSignals.childCount > 0) View.VISIBLE else View.GONE
            intelligenceHost.removeAllViews()
            val media = FrameLayout(activity)
            val artwork = ShiftInViewArtworkView(activity).apply {
                bind(cluster.topics.firstOrNull() ?: cluster.entities.firstOrNull(), cluster.eventType, cluster.title)
                contentDescription = ShiftInViewI18n.t(activity, "Editorial visual for this development")
            }
            media.addView(artwork, FrameLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 158)))
            val image = ImageView(activity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
            media.addView(image, FrameLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 158)))
            intelligenceHost.addView(media, LinearLayout.LayoutParams(-1, ShiftInViewUi.dp(activity, 158)).apply { bottomMargin = ShiftInViewUi.dp(activity, 10) })
            ShiftInViewContentRepository.loadArticle(cluster.canonicalArticleId) { article ->
                ShiftInViewImageLoader.load(image, article?.imageUrl.orEmpty()) { visible -> image.visibility = if (visible) View.VISIBLE else View.GONE }
            }

            val labelRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            ShiftInViewLabels.forCluster(cluster).take(4).forEach { label -> labelRow.addView(ShiftInViewUi.pill(activity, label.text, label.tone)) }
            intelligenceHost.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(labelRow) })
            val tags = ShiftInViewTags.typed(cluster.topics, cluster.entities, cluster.eventType, max = 6)
            if (tags.isNotEmpty()) intelligenceHost.addView(ShiftInViewUi.typedTagStrip(activity, tags))

            val sourceRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            val sourceName = cluster.sourceNames.firstOrNull().orEmpty()
            if (sourceName.isNotBlank()) {
                sourceRow.addView(ShiftInViewLivingUi.sourceMark(activity, sourceName), LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 34), ShiftInViewUi.dp(activity, 34)).apply { marginEnd = ShiftInViewUi.dp(activity, 9) })
                sourceRow.addView(ShiftInViewUi.bodyText(activity, sourceName), LinearLayout.LayoutParams(0, -2, 1f))
                intelligenceHost.addView(sourceRow)
            }
            val statsView = ShiftInViewUi.bodyText(activity, "${ShiftInViewI18n.t(activity, "Development context")}: ${socialSummary(activity, cluster)}", true)
            intelligenceHost.addView(statsView)
            val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(ShiftInViewUi.quietButton(activity, "Discuss development") {
                activity.startActivity(Intent(activity, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", share.clusterId))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            actions.addView(ShiftInViewUi.quietButton(activity, "Rate development") {
                ShiftInViewCommunityUi.showAssessmentDialog(activity, cluster.id)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            intelligenceHost.addView(actions)
            intelligenceHost.addView(ShiftInViewUi.quietButton(activity, "Less like this") {
                ShiftInViewContentRepository.loadArticle(cluster.canonicalArticleId) { article ->
                    if (article == null) {
                        activity.shiftToast(ShiftInViewProductCopy.text(activity, "Could not update recommendations.", "Öneriler güncellenemedi."))
                    } else {
                        ShiftInViewPersonalizationActionRepository.recordFeedback(article, "less") { ok ->
                            activity.shiftToast(ShiftInViewProductCopy.text(
                                activity,
                                if (ok) "We’ll show fewer similar developments." else "Could not update recommendations.",
                                if (ok) "Benzer gelişmeleri daha az göstereceğiz." else "Öneriler güncellenemedi."
                            ))
                        }
                    }
                }
            })
        }

        val navActions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        navActions.addView(ShiftInViewUi.quietButton(activity, "Open development") {
            onOpen?.invoke() ?: activity.startActivity(Intent(activity, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", share.clusterId))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        if (showReaderAction) {
            navActions.addView(ShiftInViewUi.quietButton(activity, "Open profile") {
                onReader?.invoke() ?: activity.startActivity(Intent(activity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", share.uid))
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        card.addView(navActions)
        if (share.uid != ShiftInViewSocialRepository.currentUid()) {
            card.addView(ShiftInViewUi.quietButton(activity, "Report post") {
                activity.startActivity(Intent(activity, ShiftInViewSafetyCenterActivity::class.java)
                    .putExtra("targetType", "public_share")
                    .putExtra("targetId", share.id)
                    .putExtra("targetLabel", share.title))
            })
        }
        return card
    }

    private fun socialSummary(activity: Activity, cluster: ShiftInViewStoryCluster, reactionOverride: Long? = null): String {
        val reactionCount = reactionOverride ?: cluster.communityReactionCount
        val rating = if (cluster.communityAssessmentCount > 0) {
            " • ★ ${"%.1f".format(cluster.communityImportanceAvg)} ${ShiftInViewI18n.t(activity, "importance")} · ${"%.1f".format(cluster.communityCredibilityAvg)} ${ShiftInViewI18n.t(activity, "credibility")}"
        } else ""
        return "$reactionCount ${ShiftInViewI18n.t(activity, "useful")} • ${cluster.communityCommentCount} ${ShiftInViewI18n.t(activity, "comments")}$rating"
    }
}
