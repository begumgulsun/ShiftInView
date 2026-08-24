package com.shiftinview.app

import com.google.firebase.FirebaseApp

/** Distinguishes the closed fictional preview from a real signed-in Firebase session. */
object ShiftInViewSession {
    const val PREVIEW_UID = "preview-reader"

    fun isPreview(): Boolean = runCatching {
        FirebaseApp.getInstance().options.projectId == "shiftinview-preview"
    }.getOrDefault(false)

    fun readableUid(): String? = ShiftInViewFirebase.auth.currentUser?.uid
        ?: PREVIEW_UID.takeIf { isPreview() }

    fun authenticatedUid(): String? = ShiftInViewFirebase.auth.currentUser?.uid
}
