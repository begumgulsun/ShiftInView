package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class ShiftInViewCommentsActivity : Activity() {
    private val clusterId by lazy { intent.getStringExtra("clusterId").orEmpty() }
    private val focusCommentId by lazy { intent.getStringExtra("commentId").orEmpty() }
    private lateinit var list: LinearLayout
    private lateinit var input: EditText
    private lateinit var replyContext: TextView
    private var mentionComposer: ShiftInViewMentionComposer? = null
    private var sortMode = ShiftInViewCommentSortPolicy.Mode.BEST
    private val loadedComments = mutableListOf<ShiftInViewComment>()
    private var nextCursor: ShiftInViewCommentCursor? = null
    private val expandedRoots = mutableSetOf<String>()
    private var replyParentId: String = ""
    private var replyHandle: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Discussion",
            ShiftInViewI18n.t(this, "Reader discussion is separate from evidence and never changes Signal Score."),
        )
        finishShiftScreen(root)

        ShiftInViewContentRepository.loadCluster(clusterId) { cluster ->
            cluster ?: return@loadCluster
            val context = ShiftInViewUi.sectionCard(this, ShiftInViewDevelopmentPresentation.title(this, cluster),
                "${ShiftInViewUi.signalBand(this, cluster.signalScore)} • ${cluster.sourceCount} ${ShiftInViewI18n.t(this, if (cluster.sourceCount == 1L) "source" else "sources")}")
            context.addView(ShiftInViewArtworkView(this).apply { bind(cluster.topics.firstOrNull() ?: cluster.entities.firstOrNull(), cluster.eventType, cluster.title) },
                0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 118)))
            val tags = ShiftInViewTags.typed(cluster.topics, cluster.entities, cluster.eventType, max = 8)
            if (tags.isNotEmpty()) context.addView(ShiftInViewUi.typedTagStrip(this, tags))
            context.addView(ShiftInViewUi.quietButton(this, "Open development") {
                startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", cluster.id))
            })
            body.addView(context, 0)
        }

        replyContext = ShiftInViewUi.bodyText(this, "", true).apply { visibility = android.view.View.GONE }
        body.addView(replyContext)
        input = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewCommentsActivity, "Add a comment"); minLines = 2; maxLines = 6 }
        body.addView(input)
        ShiftInViewLivingUi.addEmojiComposerRow(this, input, body)
        val mentionSuggestions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(mentionSuggestions)
        mentionComposer = ShiftInViewMentionComposer(this, input, mentionSuggestions)
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Type @ to mention a reader. Use #hashtags to link a discussion topic."), true))
        val composerActions = ShiftInViewUi.actionRow(this)
        composerActions.addView(ShiftInViewUi.button(this, "Post") { post() }, ShiftInViewUi.actionItemParams(this))
        composerActions.addView(ShiftInViewUi.quietButton(this, "Cancel reply") { clearReply() }, ShiftInViewUi.actionItemParams(this))
        body.addView(composerActions)

        val sortRow = ShiftInViewUi.actionRow(this)
        sortRow.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Best", "En iyi")) { sortMode = ShiftInViewCommentSortPolicy.Mode.BEST; load(resetWindow = true) }, ShiftInViewUi.actionItemParams(this))
        sortRow.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Newest", "En yeni")) { sortMode = ShiftInViewCommentSortPolicy.Mode.NEWEST; load(resetWindow = true) }, ShiftInViewUi.actionItemParams(this))
        body.addView(sortRow)
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
            "Best uses the community helpfulness signal and conversation depth; it is not a truth score.",
            "En iyi sıralaması topluluk yararlılık sinyalini ve tartışma derinliğini kullanır; doğruluk puanı değildir."), true))
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(list)
        load()
    }

    private fun post() {
        ShiftInViewAccountAccess.requireMember(this, ShiftInViewProductCopy.text(this,
            "Public comments use a persistent reader identity.",
            "Herkese açık yorumlar kalıcı bir okuyucu kimliği kullanır.")) {
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            if (profile == null) {
                shiftToast(ShiftInViewI18n.t(this, "Set up your public profile first"))
                startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java))
            } else ShiftInViewSocialRepository.createComment(
                clusterId = clusterId,
                text = input.text.toString(),
                parentCommentId = replyParentId,
                replyToHandle = replyHandle,
            ) { ok ->
                if (ok) { input.setText(""); clearReply(); load() }
                else shiftToast(ShiftInViewI18n.t(this, "Could not post comment"))
            }
        }
        }
    }

    private fun startReply(comment: ShiftInViewComment) {
        replyParentId = comment.parentCommentId.ifBlank { comment.id }
        replyHandle = comment.authorHandle
        replyContext.text = ShiftInViewI18n.t(this, "Replying to") + " @${comment.authorHandle.ifBlank { comment.authorName }}"
        replyContext.visibility = android.view.View.VISIBLE
        input.hint = ShiftInViewI18n.t(this, "Write a reply")
        input.requestFocus()
    }

    private fun clearReply() {
        replyParentId = ""; replyHandle = ""
        replyContext.visibility = android.view.View.GONE
        input.hint = ShiftInViewI18n.t(this, "Add a comment")
    }

    private fun load(resetWindow: Boolean = true) {
        if (resetWindow) {
            loadedComments.clear()
            nextCursor = null
            expandedRoots.clear()
        }
        ShiftInViewUserRepository.loadBlockedUserIds { blocked ->
            ShiftInViewSocialRepository.loadCommentsPage(clusterId, if (resetWindow) null else nextCursor, COMMENT_PAGE_SIZE, sortMode) { rows, next ->
                loadedComments += rows.filterNot { it.authorUid in blocked }.filterNot { existing -> loadedComments.any { it.id == existing.id } }
                nextCursor = next
                renderLoaded()
            }
        }
    }

    private fun renderLoaded() {
        list.removeAllViews()
        val me = ShiftInViewSocialRepository.currentUid()
        val roots = loadedComments.filter { it.parentCommentId.isBlank() }
        val replies = loadedComments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
        val sortedRoots = when (sortMode) {
            ShiftInViewCommentSortPolicy.Mode.NEWEST -> roots.sortedByDescending { it.createdAt?.seconds ?: 0L }
            ShiftInViewCommentSortPolicy.Mode.BEST -> roots.sortedByDescending {
                ShiftInViewCommentSortPolicy.bestScore(it.reactionCounts, it.replyCount, it.createdAt?.seconds ?: 0L)
            }
        }
        if (sortedRoots.isEmpty() && loadedComments.isEmpty()) list.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No comments yet."), true))
        sortedRoots.forEach { root ->
            renderComment(root, false, me)
            val childRows = replies[root.id].orEmpty().sortedBy { it.createdAt?.seconds ?: 0L }
            val visibleReplies = if (root.id in expandedRoots) childRows else childRows.take(DEFAULT_VISIBLE_REPLIES)
            visibleReplies.forEach { renderComment(it, true, me) }
            if (childRows.size > visibleReplies.size) {
                list.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this,
                    "Show ${childRows.size - visibleReplies.size} more replies",
                    "${childRows.size - visibleReplies.size} yanıt daha göster")) { expandedRoots += root.id; renderLoaded() })
            } else if (root.id in expandedRoots && childRows.size > DEFAULT_VISIBLE_REPLIES) {
                list.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Collapse replies", "Yanıtları daralt")) { expandedRoots -= root.id; renderLoaded() })
            }
        }
        // Keep orphan replies visible rather than losing context while older pages load.
        val rootIds = roots.map { it.id }.toSet()
        loadedComments.filter { it.parentCommentId.isNotBlank() && it.parentCommentId !in rootIds }.forEach { renderComment(it, true, me) }
        if (nextCursor != null) list.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Load older comments", "Daha eski yorumları yükle")) { load(resetWindow = false) })
        else if (loadedComments.isNotEmpty()) list.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "All comments loaded."), true))
    }

    private fun renderComment(comment: ShiftInViewComment, isReply: Boolean, me: String) {
        val author = if (comment.authorHandle.isNotBlank()) "${comment.authorName} · @${comment.authorHandle}" else comment.authorName
        val card = ShiftInViewUi.sectionCard(this, if (isReply) "↳ ${ShiftInViewI18n.t(this, "Reply")}" else ShiftInViewI18n.t(this, "Comment"),
            buildString {
                if (comment.edited) append(ShiftInViewI18n.t(this@ShiftInViewCommentsActivity, "Edited"))
                if (comment.replyToHandle.isNotBlank()) { if (isNotBlank()) append(" • "); append("↪ @${comment.replyToHandle}") }
            })
        val identityRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener {
                startActivity(Intent(this@ShiftInViewCommentsActivity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", comment.authorUid))
            }
        }
        identityRow.addView(ShiftInViewUi.readerAvatar(this, comment.authorName, comment.authorAvatarUrl, 48, comment.authorFrameId), LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 48), ShiftInViewUi.dp(this, 48)).apply { marginEnd = ShiftInViewUi.dp(this@ShiftInViewCommentsActivity, 10) })
        identityRow.addView(ShiftInViewUi.bodyText(this, author), LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(identityRow, 0)
        if (comment.id == focusCommentId) card.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "You were mentioned here"), "accent"))
        card.addView(ShiftInViewRichText.view(this, comment.text, comment.mentionHandles, comment.mentionUids))
        val actions = ShiftInViewUi.actionRow(this)
        actions.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Translate", "Çevir")) {
            ShiftInViewTranslationManager.translateText(this, comment.text) { translated, changed ->
                if (changed) AlertDialog.Builder(this).setTitle(ShiftInViewProductCopy.text(this, "Translation", "Çeviri")).setMessage(translated).setPositiveButton("OK", null).show()
                else shiftToast(ShiftInViewProductCopy.text(this, "Already in your language or translation unavailable.", "Zaten dilinde veya çeviri kullanılamıyor."))
            }
        }, ShiftInViewUi.actionItemParams(this))
        actions.addView(ShiftInViewUi.quietButton(this, "Reply") { startReply(comment) }, ShiftInViewUi.actionItemParams(this))
        actions.addView(ShiftInViewUi.quietButton(this, "Profile") {
            startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", comment.authorUid))
        }, ShiftInViewUi.actionItemParams(this))
        card.addView(actions)
        card.addView(ShiftInViewSocialReactionUi.developmentCommentEvaluation(this, clusterId, comment.id, comment.reactionCounts))
        card.addView(ShiftInViewSocialReactionUi.developmentCommentReactionRow(this, clusterId, comment.id, comment.reactionCounts))
        if (comment.authorUid == me) {
            val own = ShiftInViewUi.actionRow(this)
            own.addView(ShiftInViewUi.quietButton(this, "Edit") { edit(comment) }, ShiftInViewUi.actionItemParams(this))
            own.addView(ShiftInViewUi.quietButton(this, "Delete") { ShiftInViewSocialRepository.deleteComment(clusterId, comment.id) { if (it) load() } }, ShiftInViewUi.actionItemParams(this))
            card.addView(own)
        } else {
            card.addView(ShiftInViewUi.quietButton(this, "Report") {
                startActivity(Intent(this, ShiftInViewSafetyCenterActivity::class.java)
                    .putExtra("targetType", "comment").putExtra("targetId", "$clusterId/${comment.id}").putExtra("targetLabel", comment.text.take(160)))
            })
        }
        ShiftInViewUi.addCard(list, card, this)
    }

    private fun edit(comment: ShiftInViewComment) {
        val field = EditText(this).apply { setText(comment.text); minLines = 3 }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Edit comment")).setView(field)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                ShiftInViewSocialRepository.editComment(clusterId, comment.id, field.text.toString()) { if (it) load(resetWindow = false) }
            }.show()
    }

    override fun onDestroy() { mentionComposer?.dispose(); mentionComposer = null; super.onDestroy() }

    private companion object { const val COMMENT_PAGE_SIZE = 60L; const val DEFAULT_VISIBLE_REPLIES = 2 }
}
