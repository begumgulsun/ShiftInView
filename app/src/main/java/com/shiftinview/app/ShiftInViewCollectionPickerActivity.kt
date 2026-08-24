package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.EditText
import android.widget.LinearLayout

class ShiftInViewCollectionPickerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clusterId = intent.getStringExtra("clusterId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Add to collection",
            ShiftInViewI18n.t(this, "Choose your own collection or one shared with you."),
        )
        finishShiftScreen(root)
        if (clusterId.isBlank()) return

        ShiftInViewLibraryRepository.loadCluster(clusterId) { cluster ->
            if (cluster == null) return@loadCluster
            val input = EditText(this).apply {
                hint = ShiftInViewI18n.t(this@ShiftInViewCollectionPickerActivity, "New collection name")
                minHeight = ShiftInViewUi.dp(this@ShiftInViewCollectionPickerActivity, 48)
                maxLines = 1
            }
            body.addView(input)
            body.addView(ShiftInViewUi.button(this, "Create & add") {
                ShiftInViewCollectionRepository.createCollection(input.text.toString()) { id ->
                    if (id == null) shiftToast(ShiftInViewI18n.t(this, "Could not create collection"))
                    else ShiftInViewCollectionRepository.addToCollection(id, cluster) { ok ->
                        if (ok) { shiftToast(ShiftInViewI18n.t(this, "Added to collection")); finish() }
                        else shiftToast(ShiftInViewI18n.t(this, "Could not add to collection"))
                    }
                }
            })

            body.addView(ShiftInViewUi.section(this, "Collections"))
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(list)
            ShiftInViewCollectionRepository.loadCollections { own ->
                ShiftInViewCollectionRepository.loadSharedWithMe { shared ->
                    val rows = (own + shared).distinctBy { "${it.ownerUid}:${it.id}" }
                    if (rows.isEmpty()) list.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No collections yet."), true))
                    rows.forEach { collection ->
                        val prefix = if (collection.ownerUid == ShiftInViewSocialRepository.currentUid()) "" else "${ShiftInViewI18n.t(this, "Shared")} · "
                        list.addView(ShiftInViewUi.quietButton(this, "$prefix${collection.name}") {
                            ShiftInViewCollectionRepository.addToCollectionForOwner(collection.ownerUid, collection.id, cluster) { ok ->
                                if (ok) { shiftToast(ShiftInViewI18n.t(this, "Added to collection")); finish() }
                                else shiftToast(ShiftInViewI18n.t(this, "Could not add to collection"))
                            }
                        })
                    }
                }
            }
        }
    }
}
