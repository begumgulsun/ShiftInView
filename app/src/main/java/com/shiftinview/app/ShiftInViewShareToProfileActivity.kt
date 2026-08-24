package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Build
import android.net.Uri
import android.view.View
import android.widget.ImageView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

/** Structured, development-anchored community post composer with drafts, co-authors and edit notes. */
class ShiftInViewShareToProfileActivity : Activity() {
    private var mentionComposer: ShiftInViewMentionComposer? = null
    private lateinit var note: EditText
    private lateinit var hashtags: EditText
    private lateinit var coAuthors: EditText
    private lateinit var updateNote: EditText
    private lateinit var format: Spinner
    private lateinit var aiAssisted: CheckBox
    private var existingShare: ShiftInViewPublicShare? = null
    private var publishedOrUpdated = false
    private var leavingIntentionally = false
    private var attachedMedia: String = ""
    private var pendingMediaUri: Uri? = null
    private lateinit var attachmentPreview: ImageView
    private var predictiveBackCallback: OnBackInvokedCallback? = null
    private val clusterId by lazy { intent.getStringExtra("clusterId").orEmpty() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            predictiveBackCallback = OnBackInvokedCallback { handleBackRequest() }.also { callback ->
                onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            }
        }
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Create",
            ShiftInViewI18n.t(this, "Share a development with context. Community posts are separate from evidence quality."),
        )
        finishShiftScreen(root)

        val formats = listOf("discussion", "question", "takeaway", "other")
        format = Spinner(this).apply {
            adapter = ArrayAdapter(this@ShiftInViewShareToProfileActivity, android.R.layout.simple_spinner_dropdown_item,
                formats.map { ShiftInViewI18n.t(this@ShiftInViewShareToProfileActivity, it.replaceFirstChar(Char::uppercase)) })
        }
        note = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewShareToProfileActivity, "Write your note"); minLines = 4; maxLines = 10 }
        hashtags = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewShareToProfileActivity, "Hashtags, e.g. #AI #Robotics") }
        coAuthors = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewShareToProfileActivity, "Co-authors, e.g. @reader1, @reader2") }
        updateNote = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewShareToProfileActivity, "Update note when editing (optional)") }
        aiAssisted = CheckBox(this).apply { text = ShiftInViewI18n.t(this@ShiftInViewShareToProfileActivity, "AI-assisted writing or editing") }

        body.addView(format)
        body.addView(note)
        ShiftInViewLivingUi.addEmojiComposerRow(this, note, body)
        val mediaActions = ShiftInViewUi.actionRow(this)
        mediaActions.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Add image", "Görsel ekle")) { chooseAttachment() }, ShiftInViewUi.actionItemParams(this))
        mediaActions.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Remove image", "Görseli kaldır")) { attachedMedia = ""; pendingMediaUri = null; renderAttachment() }, ShiftInViewUi.actionItemParams(this))
        body.addView(mediaActions)
        attachmentPreview = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE; contentDescription = ShiftInViewProductCopy.text(this@ShiftInViewShareToProfileActivity, "Post attachment preview", "Gönderi görseli önizlemesi") }
        body.addView(attachmentPreview, LinearLayout.LayoutParams(-1, ShiftInViewUi.dp(this, 180)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewShareToProfileActivity, 10) })
        val suggestions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(suggestions)
        mentionComposer = ShiftInViewMentionComposer(this, note, suggestions)
        body.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Use @mentions for people and #hashtags for discoverable topics."), true))
        body.addView(hashtags)
        body.addView(coAuthors)
        body.addView(aiAssisted)
        body.addView(updateNote)

        val actions = ShiftInViewUi.actionRow(this)
        actions.addView(ShiftInViewUi.quietButton(this, "Save draft") { saveDraft() }, ShiftInViewUi.actionItemParams(this))
        actions.addView(ShiftInViewUi.quietButton(this, "Preview") { showPreview() }, ShiftInViewUi.actionItemParams(this))
        body.addView(actions)
        body.addView(ShiftInViewUi.button(this, "Publish / update") { publish() })
        body.addView(ShiftInViewUi.quietButton(this, "Edit history") {
            existingShare?.let { startActivity(Intent(this, ShiftInViewPostHistoryActivity::class.java).putExtra("shareId", it.id)) }
                ?: shiftToast(ShiftInViewI18n.t(this, "Publish once before viewing edit history"))
        })

        ShiftInViewSocialRepository.loadMyShareForCluster(clusterId) { share ->
            existingShare = share
            if (share != null) {
                note.setText(share.note)
                hashtags.setText(share.hashtags.joinToString(" ") { "#$it" })
                coAuthors.setText(share.coAuthorHandles.joinToString(", ") { "@$it" })
                aiAssisted.isChecked = share.aiAssisted
                attachedMedia = share.mediaUrl
                renderAttachment()
                val index = formats.indexOf(share.format).takeIf { it >= 0 } ?: 0
                format.setSelection(index)
            } else {
                ShiftInViewSocialRepository.loadDraft(clusterId) { draft -> draft?.let(::applyDraft) }
            }
        }
    }

    private fun selectedFormat(): String = listOf("discussion", "question", "takeaway", "other")[format.selectedItemPosition.coerceIn(0, 3)]
    private fun hashtagList(): List<String> = (ShiftInViewRichText.hashtags(note.text.toString()) + ShiftInViewRichText.hashtags(hashtags.text.toString()))
        .map { it.removePrefix("#").lowercase() }.distinct().take(12)
    private fun coAuthorList(): List<String> = Regex("@?([A-Za-z0-9_]{3,32})").findAll(coAuthors.text.toString())
        .map { it.groupValues[1].lowercase() }.distinct().take(3).toList()

    private fun currentDraft() = ShiftInViewPostDraft(
        id = clusterId,
        clusterId = clusterId,
        note = note.text.toString(),
        format = selectedFormat(),
        hashtags = hashtagList(),
        coAuthorHandles = coAuthorList(),
        updateNote = updateNote.text.toString(),
        aiAssisted = aiAssisted.isChecked,
        mediaUrl = pendingMediaUri?.toString() ?: attachedMedia,
    )

    private fun applyDraft(draft: ShiftInViewPostDraft) {
        note.setText(draft.note)
        hashtags.setText(draft.hashtags.joinToString(" ") { "#$it" })
        coAuthors.setText(draft.coAuthorHandles.joinToString(", ") { "@$it" })
        updateNote.setText(draft.updateNote)
        aiAssisted.isChecked = draft.aiAssisted
        if (draft.mediaUrl.isNotBlank()) {
            if (draft.mediaUrl.startsWith("content://")) pendingMediaUri = Uri.parse(draft.mediaUrl) else attachedMedia = draft.mediaUrl
            renderAttachment()
        }
        val formats = listOf("discussion", "question", "takeaway", "other")
        format.setSelection(formats.indexOf(draft.format).takeIf { it >= 0 } ?: 0)
    }

    private fun saveDraft() {
        ShiftInViewSocialRepository.saveDraft(currentDraft()) { ok -> shiftToast(ShiftInViewI18n.t(this, if (ok) "Draft saved" else "Could not save draft")) }
    }

    private fun showPreview() {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 8, 32, 8) }
        wrap.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, selectedFormat().replaceFirstChar(Char::uppercase)), "accent"))
        if (aiAssisted.isChecked) wrap.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "AI-assisted"), "neutral"))
        wrap.addView(ShiftInViewRichText.view(this, note.text.toString()))
        if (attachedMedia.isNotBlank() || pendingMediaUri != null) {
            val image = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            wrap.addView(image, LinearLayout.LayoutParams(-1, ShiftInViewUi.dp(this, 170)))
            ShiftInViewImageLoader.load(image, pendingMediaUri?.toString() ?: attachedMedia) { image.visibility = if (it) View.VISIBLE else View.GONE }
        }
        val tags = hashtagList()
        if (tags.isNotEmpty()) wrap.addView(ShiftInViewUi.tagStrip(this, tags.map { "#$it" }) { label ->
            startActivity(Intent(this, ShiftInViewHashtagActivity::class.java).putExtra("label", label.removePrefix("#")))
        })
        if (coAuthorList().isNotEmpty()) wrap.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "With")}: ${coAuthorList().joinToString(", ") { "@$it" }}", true))
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Post preview")).setView(wrap).setPositiveButton(ShiftInViewI18n.t(this, "Close"), null).show()
    }

    private fun publish() {
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            if (profile == null) {
                shiftToast(ShiftInViewI18n.t(this, "Set up your public profile first"))
                startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java))
                return@loadMyProfile
            }
            publishWithMedia()
        }
    }

    private fun publishWithMedia() {
        val uri = pendingMediaUri
        if (uri != null) {
            ShiftInViewSocialRepository.savePostAttachment(uri, clusterId) { ok, url ->
                if (!ok || url.isNullOrBlank()) { shiftToast(ShiftInViewProductCopy.text(this, "Could not upload image", "Görsel yüklenemedi")); return@savePostAttachment }
                attachedMedia = url
                pendingMediaUri = null
                publishNow()
            }
        } else publishNow()
    }

    private fun publishNow() {
        ShiftInViewSocialRepository.shareOnProfile(
            clusterId = clusterId, note = note.text.toString(), format = selectedFormat(), hashtags = hashtagList(),
            coAuthorHandles = coAuthorList(), updateNote = updateNote.text.toString(), aiAssisted = aiAssisted.isChecked, mediaUrl = attachedMedia,
        ) { ok ->
            if (ok) {
                publishedOrUpdated = true
                ShiftInViewSocialRepository.deleteDraft(clusterId)
                shiftToast(ShiftInViewI18n.t(this, "Public share saved"))
                finish()
            } else shiftToast(ShiftInViewI18n.t(this, "Could not share publicly"))
        }
    }

    private fun chooseAttachment() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "image/*"; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION) }, REQUEST_POST_MEDIA)
    }

    @Deprecated("Document picker callback retained for API 24+ compatibility.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_POST_MEDIA || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        pendingMediaUri = uri
        attachedMedia = ""
        renderAttachment()
    }

    private fun renderAttachment() {
        if (!::attachmentPreview.isInitialized) return
        val value = pendingMediaUri?.toString() ?: attachedMedia
        if (value.isBlank()) { attachmentPreview.visibility = View.GONE; return }
        ShiftInViewImageLoader.load(attachmentPreview, value) { shown -> attachmentPreview.visibility = if (shown) View.VISIBLE else View.GONE }
    }

    private fun hasDraftContent(): Boolean =
        note.text?.isNotBlank() == true || hashtags.text?.isNotBlank() == true ||
            coAuthors.text?.isNotBlank() == true || updateNote.text?.isNotBlank() == true || aiAssisted.isChecked || attachedMedia.isNotBlank() || pendingMediaUri != null

    override fun onPause() {
        super.onPause()
        // Preserve unfinished new posts when the user backgrounds or navigates away.
        // Existing published-post edits remain explicit so an old edit cannot silently shadow the live post.
        if (!leavingIntentionally && !publishedOrUpdated && existingShare == null && clusterId.isNotBlank() && hasDraftContent()) {
            ShiftInViewSocialRepository.saveDraft(currentDraft())
        }
    }


    private fun leaveComposer() {
        leavingIntentionally = true
        finishAfterTransition()
    }

    private fun handleBackRequest() {
        if (publishedOrUpdated || !hasDraftContent()) {
            leaveComposer()
            return
        }
        if (existingShare != null) {
            AlertDialog.Builder(this)
                .setTitle(ShiftInViewI18n.t(this, "Discard unpublished edits?"))
                .setMessage(ShiftInViewI18n.t(this, "Your published post will stay unchanged."))
                .setPositiveButton(ShiftInViewI18n.t(this, "Discard edits")) { _, _ -> leaveComposer() }
                .setNegativeButton(ShiftInViewI18n.t(this, "Keep editing"), null)
                .show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Leave this draft?"))
            .setMessage(ShiftInViewI18n.t(this, "Save it for later or discard it before leaving."))
            .setPositiveButton(ShiftInViewI18n.t(this, "Save draft & leave")) { _, _ ->
                leavingIntentionally = true
                ShiftInViewSocialRepository.saveDraft(currentDraft()) { finishAfterTransition() }
            }
            .setNeutralButton(ShiftInViewI18n.t(this, "Discard draft")) { _, _ ->
                leavingIntentionally = true
                ShiftInViewSocialRepository.deleteDraft(clusterId) { finishAfterTransition() }
            }
            .setNegativeButton(ShiftInViewI18n.t(this, "Keep editing"), null)
            .show()
    }

    @Deprecated("Legacy button/back-key path for Android 12 and below; Android 13+ uses OnBackInvokedDispatcher.")
    override fun onBackPressed() = handleBackRequest()

    private companion object { const val REQUEST_POST_MEDIA = 4301 }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            predictiveBackCallback?.let { onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it) }
            predictiveBackCallback = null
        }
        mentionComposer?.dispose(); mentionComposer = null
        super.onDestroy()
    }
}
