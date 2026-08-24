package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout

class ShiftInViewCollectionDetailActivity : Activity() {
    private lateinit var host: LinearLayout
    private var collectionId = ""
    private var collectionName = ""
    private var ownerUid = ""
    private val me get() = ShiftInViewSocialRepository.currentUid()
    private var canEditItems = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        collectionId = intent.getStringExtra("collectionId").orEmpty()
        collectionName = intent.getStringExtra("collectionName").orEmpty().ifBlank { ShiftInViewI18n.t(this, "Collection") }
        ownerUid = intent.getStringExtra("ownerUid").orEmpty().ifBlank { me }
        val (root, body) = ShiftInViewUi.detailScreen(this, collectionName, ShiftInViewI18n.t(this, "Developments saved to this collection."))
        finishShiftScreen(root)
        if (collectionId.isBlank()) return
        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Activity log", "Aktivite geçmişi")) {
            startActivity(Intent(this, ShiftInViewCollectionActivityLogActivity::class.java)
                .putExtra("ownerUid", ownerUid).putExtra("collectionId", collectionId).putExtra("collectionName", collectionName))
        })
        ShiftInViewCollectionRepository.loadCollection(ownerUid, collectionId) { collection ->
            canEditItems = ownerUid == me || (collection?.collaboratorUids?.contains(me) == true)
            if (ownerUid == me) {
                body.addView(ShiftInViewUi.quietButton(this, "Collection settings") { settings() }, minOf(2, body.childCount))
                body.addView(ShiftInViewUi.quietButton(this, "Delete collection") { confirmDelete() }, minOf(3, body.childCount))
            }
        }
        host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        load()
    }

    private fun load() {
        host.removeAllViews()
        ShiftInViewCollectionRepository.loadCollectionItemsForOwner(ownerUid, collectionId) { rows ->
            if (rows.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "This collection is empty."), true))
            else rows.forEach { item ->
                val card = ShiftInViewUi.sectionCard(
                    this,
                    ShiftInViewDevelopmentPresentation.title(this, item),
                    "${ShiftInViewI18n.eventType(this, item.eventType)} • ${ShiftInViewUi.signalBand(this, item.signalScore)}"
                )
                card.addView(
                    ShiftInViewArtworkView(this).apply {
                        bind(item.topics.firstOrNull() ?: item.entities.firstOrNull(), item.eventType, item.title)
                        contentDescription = ShiftInViewI18n.t(this@ShiftInViewCollectionDetailActivity, "Editorial visual for this development")
                    },
                    0,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 126)).apply {
                        bottomMargin = ShiftInViewUi.dp(this@ShiftInViewCollectionDetailActivity, 10)
                    }
                )
                val labelRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                ShiftInViewLabels.forLibraryItem(item).forEach { label -> labelRow.addView(ShiftInViewUi.pill(this@ShiftInViewCollectionDetailActivity, label.text, label.tone)) }
                card.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(labelRow) })
                val tags = ShiftInViewTags.typed(item.topics, item.entities, item.eventType, max = 5)
                if (tags.isNotEmpty()) card.addView(ShiftInViewUi.typedTagStrip(this, tags))
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", item.clusterId)) }
                if (canEditItems) card.addView(ShiftInViewUi.quietButton(this, "Remove from collection") { ShiftInViewCollectionRepository.removeFromCollectionForOwner(ownerUid, collectionId, item.clusterId) { if (it) load() } })
                ShiftInViewUi.addCard(host, card, this)
            }
        }
    }

    private fun settings() {
        ShiftInViewCollectionRepository.loadCollections { rows ->
            val current = rows.firstOrNull { it.id == collectionId } ?: return@loadCollections
            val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 8, 28, 0) }
            val name = EditText(this).apply {
                hint = ShiftInViewI18n.t(this@ShiftInViewCollectionDetailActivity, "Collection name")
                setText(current.name)
                maxLines = 1
            }
            val description = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewCollectionDetailActivity, "Description"); setText(current.description); maxLines = 4 }
            wrap.addView(name)
            wrap.addView(description)
            val choices = arrayOf("Private", "Public", "Shared").map { ShiftInViewI18n.t(this, it) }.toTypedArray()
            val selected = when (current.visibility) { "public" -> 1; "shared" -> 2; else -> 0 }
            AlertDialog.Builder(this)
                .setTitle(ShiftInViewI18n.t(this, "Collection visibility"))
                .setView(wrap)
                .setSingleChoiceItems(choices, selected, null)
                .setNeutralButton(ShiftInViewI18n.t(this, "Manage collaborators")) { _, _ -> manageCollaborators() }
                .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
                .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { dialog, _ ->
                    val list = dialog as AlertDialog
                    val which = list.listView.checkedItemPosition
                    val visibility = when (which) { 1 -> "public"; 2 -> "shared"; else -> "private" }
                    ShiftInViewCollectionSettingsRepository.updateCollectionSettings(collectionId, name.text.toString(), visibility, description.text.toString(), current.collaboratorUids) { ok ->
                        if (ok) {
                            collectionName = name.text.toString().trim()
                            shiftToast(ShiftInViewI18n.t(this, "Saved"))
                        } else shiftToast(ShiftInViewI18n.t(this, "Could not save collection settings"))
                    }
                }.show()
        }
    }

    private fun manageCollaborators() {
        val choices = arrayOf(
            ShiftInViewI18n.t(this, "Add collaborator"),
            ShiftInViewI18n.t(this, "Remove collaborator"),
        )
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Manage collaborators"))
            .setItems(choices) { _, which -> if (which == 0) addCollaborator() else removeCollaborator() }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .show()
    }

    private fun addCollaborator() {
        val input = EditText(this).apply { hint = "@handle" }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Add collaborator")).setView(input)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Add")) { _, _ ->
                ShiftInViewCollectionSettingsRepository.addCollaboratorByHandle(collectionId, input.text.toString()) { ok -> shiftToast(ShiftInViewI18n.t(this, if (ok) "Collaborator added" else "Could not add collaborator")) }
            }.show()
    }

    private fun removeCollaborator() {
        val input = EditText(this).apply { hint = "@handle" }
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Remove collaborator")).setView(input)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Remove")) { _, _ ->
                ShiftInViewCollectionSettingsRepository.removeCollaboratorByHandle(collectionId, input.text.toString()) { ok ->
                    shiftToast(ShiftInViewI18n.t(this, if (ok) "Collaborator removed" else "Could not remove collaborator"))
                }
            }.show()
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this).setTitle(ShiftInViewI18n.t(this, "Delete collection?"))
            .setMessage(ShiftInViewI18n.t(this, "Saved developments remain in Saved; only this collection is removed."))
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Delete")) { _, _ -> ShiftInViewCollectionRepository.deleteCollection(collectionId) { ok -> if (ok) finish() else shiftToast(ShiftInViewI18n.t(this, "Could not delete collection")) } }
            .show()
    }
}
