package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout

/** Discussion attached to one public community post, not to the underlying development. */
class ShiftInViewPostDiscussionActivity : Activity() {
    private val shareId by lazy { intent.getStringExtra("shareId").orEmpty() }
    private val shareTitle by lazy { intent.getStringExtra("title").orEmpty() }
    private lateinit var host: LinearLayout
    private lateinit var composer: EditText
    private var replyTo: ShiftInViewPostComment? = null
    private var sortMode = ShiftInViewCommentSortPolicy.Mode.BEST
    private val loadedComments = mutableListOf<ShiftInViewPostComment>()
    private var nextCursor: ShiftInViewCommentCursor? = null
    private val expandedRoots = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Post discussion",
            "This conversation belongs to the reader's post. It is social context and never changes Signal Score."
        )
        finishShiftScreen(root)
        if (shareTitle.isNotBlank()) body.addView(ShiftInViewUi.sectionCard(this, shareTitle, "Community post"))
        host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        composer = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewPostDiscussionActivity, "Write a reply… Type @ to mention someone")
            minLines = 2
            maxLines = 7
        }
        body.addView(composer)
        ShiftInViewLivingUi.addEmojiComposerRow(this, composer, body)
        val actions = ShiftInViewUi.actionRow(this)
        actions.addView(ShiftInViewUi.quietButton(this, "Cancel reply") { replyTo = null; composer.hint = ShiftInViewI18n.t(this, "Write a reply… Type @ to mention someone") }, ShiftInViewUi.actionItemParams(this))
        actions.addView(ShiftInViewUi.button(this, "Post comment") { post() }, ShiftInViewUi.actionItemParams(this))
        body.addView(actions)
        val sort = ShiftInViewUi.actionRow(this)
        sort.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Best", "En iyi")) { sortMode = ShiftInViewCommentSortPolicy.Mode.BEST; load(reset = true) }, ShiftInViewUi.actionItemParams(this))
        sort.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Newest", "En yeni")) { sortMode = ShiftInViewCommentSortPolicy.Mode.NEWEST; load(reset = true) }, ShiftInViewUi.actionItemParams(this))
        body.addView(sort)
        load()
    }

    private fun post() {
        val text = composer.text.toString().trim()
        if (text.isBlank()) return
        val parent = replyTo
        ShiftInViewAccountAccess.requireMember(this, ShiftInViewProductCopy.text(this,
            "Public replies use a persistent reader identity.",
            "Herkese açık yanıtlar kalıcı bir okuyucu kimliği kullanır.")) {
        ShiftInViewSocialRepository.createPostComment(shareId, text, parent?.id.orEmpty(), parent?.authorHandle.orEmpty()) { ok ->
            if (ok) {
                composer.setText("")
                replyTo = null
                composer.hint = ShiftInViewI18n.t(this, "Write a reply… Type @ to mention someone")
                load()
            } else shiftToast(ShiftInViewI18n.t(this, "Could not post comment"))
        }
        }
    }

    private fun load(reset: Boolean = true) {
        if (reset) { loadedComments.clear(); nextCursor = null; expandedRoots.clear() }
        ShiftInViewSocialRepository.loadPostCommentsPage(shareId, if (reset) null else nextCursor, COMMENT_PAGE_SIZE, sortMode) { rows, next ->
            loadedComments += rows.filterNot { row -> loadedComments.any { it.id == row.id } }
            nextCursor = next
            renderLoaded()
        }
    }

    private fun renderLoaded() {
        host.removeAllViews()
        if (loadedComments.isEmpty()) {
            host.addView(ShiftInViewUi.emptyState(this, "No comments yet.", "Start a discussion about this reader's post."))
            return
        }
        val roots = loadedComments.filter { it.parentCommentId.isBlank() }
        val replies = loadedComments.filter { it.parentCommentId.isNotBlank() }.groupBy { it.parentCommentId }
        val sortedRoots = when (sortMode) {
            ShiftInViewCommentSortPolicy.Mode.NEWEST -> roots.sortedByDescending { it.createdAt?.seconds ?: 0L }
            ShiftInViewCommentSortPolicy.Mode.BEST -> roots.sortedByDescending { ShiftInViewCommentSortPolicy.bestScore(it.reactionCounts, it.replyCount, it.createdAt?.seconds ?: 0L) }
        }
        sortedRoots.forEach { root ->
            host.addView(commentCard(root, false))
            val children = replies[root.id].orEmpty().sortedBy { it.createdAt?.seconds ?: 0L }
            val visible = if (root.id in expandedRoots) children else children.take(DEFAULT_VISIBLE_REPLIES)
            visible.forEach { reply ->
                val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ShiftInViewUi.dp(this@ShiftInViewPostDiscussionActivity, 24), 0, 0, 0) }
                wrap.addView(commentCard(reply, true)); host.addView(wrap)
            }
            if (children.size > visible.size) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Show ${children.size-visible.size} more replies", "${children.size-visible.size} yanıt daha göster")) { expandedRoots += root.id; renderLoaded() })
            else if (root.id in expandedRoots && children.size > DEFAULT_VISIBLE_REPLIES) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Collapse replies", "Yanıtları daralt")) { expandedRoots -= root.id; renderLoaded() })
        }
        if (nextCursor != null) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Load older comments", "Daha eski yorumları yükle")) { load(reset = false) })
    }

    private fun editDialog(comment: ShiftInViewPostComment) {
        val input = EditText(this).apply { setText(comment.text); minLines = 2; maxLines = 7 }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Edit comment")).setView(input)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                ShiftInViewSocialRepository.editPostComment(shareId, comment.id, input.text.toString()) { if (it) load() else shiftToast(ShiftInViewI18n.t(this, "Could not edit comment")) }
            }.setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
    }

    private fun commentCard(comment: ShiftInViewPostComment, nested: Boolean): LinearLayout {
        val subtitle = buildString {
            if (comment.authorHandle.isNotBlank()) append("@${comment.authorHandle}")
            if (nested && comment.replyToHandle.isNotBlank()) append(" · ↪ @${comment.replyToHandle}")
        }
        val card = ShiftInViewUi.sectionCard(this, comment.authorName, subtitle)
        val identity = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setOnClickListener {
                startActivity(Intent(this@ShiftInViewPostDiscussionActivity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", comment.authorUid))
            }
        }
        identity.addView(
            ShiftInViewUi.readerAvatar(this, comment.authorName, comment.authorAvatarUrl, 42, comment.authorFrameId),
            LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 42), ShiftInViewUi.dp(this, 42)).apply { marginEnd = ShiftInViewUi.dp(this@ShiftInViewPostDiscussionActivity, 9) },
        )
        identity.addView(
            ShiftInViewUi.bodyText(this, if (comment.authorHandle.isNotBlank()) "@${comment.authorHandle}" else comment.authorName),
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        card.addView(identity, 0)
        card.addView(
            if (comment.status == "deleted") ShiftInViewUi.bodyText(this, "Comment deleted", true)
            else ShiftInViewRichText.view(this, comment.text, comment.mentionHandles, comment.mentionUids)
        )
        if (comment.status == "deleted") return card

        val primary = ShiftInViewUi.actionRow(this)
        primary.addView(ShiftInViewUi.quietButton(this, "Reply") {
            replyTo = comment
            composer.hint = ShiftInViewI18n.t(this, "Reply to @${comment.authorHandle.ifBlank { comment.authorName }}")
            composer.requestFocus()
        }, ShiftInViewUi.actionItemParams(this))
        primary.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Translate", "Çevir")) {
            ShiftInViewTranslationManager.translateText(this, comment.text) { translated, changed ->
                if (changed) AlertDialog.Builder(this).setTitle(ShiftInViewProductCopy.text(this, "Translation", "Çeviri")).setMessage(translated).setPositiveButton("OK", null).show()
                else shiftToast(ShiftInViewProductCopy.text(this, "Already in your language or translation unavailable.", "Zaten dilinde veya çeviri kullanılamıyor."))
            }
        }, ShiftInViewUi.actionItemParams(this))
        card.addView(primary)

        card.addView(ShiftInViewSocialReactionUi.postCommentEvaluation(this, shareId, comment.id, comment.reactionCounts))
        card.addView(ShiftInViewSocialReactionUi.commentReactionRow(this, shareId, comment.id, comment.reactionCounts))

        val moderation = ShiftInViewUi.actionRow(this)
        if (comment.authorUid == ShiftInViewSocialRepository.currentUid()) {
            moderation.addView(ShiftInViewUi.quietButton(this, "Edit") { editDialog(comment) }, ShiftInViewUi.actionItemParams(this))
            moderation.addView(ShiftInViewUi.quietButton(this, "Delete") {
                AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Delete comment"))
                    .setMessage(ShiftInViewProductCopy.text(this, "Replies are preserved as a thread when needed.", "Gerekirse cevap zinciri korunur."))
                    .setPositiveButton(ShiftInViewI18n.t(this, "Delete")) { _, _ -> ShiftInViewSocialRepository.deletePostComment(shareId, comment.id) { load() } }
                    .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null).show()
            }, ShiftInViewUi.actionItemParams(this))
        } else {
            moderation.addView(ShiftInViewUi.quietButton(this, "Report") {
                startActivity(Intent(this, ShiftInViewSafetyCenterActivity::class.java)
                    .putExtra("targetType", "post_comment")
                    .putExtra("targetId", "$shareId/${comment.id}")
                    .putExtra("targetLabel", comment.text.take(120)))
            }, ShiftInViewUi.actionItemParams(this))
        }
        card.addView(moderation)
        return card
    }


    private companion object { const val COMMENT_PAGE_SIZE = 60L; const val DEFAULT_VISIBLE_REPLIES = 2 }

}
