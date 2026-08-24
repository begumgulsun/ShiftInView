package com.shiftinview.app

import android.app.Activity
import com.google.android.material.snackbar.Snackbar

object ShiftInViewUndo {
    fun show(activity: Activity, message: String, undo: () -> Unit) {
        val root = activity.findViewById<android.view.View>(android.R.id.content) ?: return
        Snackbar.make(root, ShiftInViewI18n.t(activity, message), Snackbar.LENGTH_LONG)
            .setAction(ShiftInViewI18n.t(activity, "Undo")) { undo() }
            .show()
    }
}
