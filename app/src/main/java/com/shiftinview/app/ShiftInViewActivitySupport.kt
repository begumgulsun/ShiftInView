package com.shiftinview.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.view.View
import android.widget.Toast

internal fun Activity.shiftToast(message: String) {
    Toast.makeText(this, ShiftInViewI18n.t(this, message), Toast.LENGTH_SHORT).show()
}

internal fun Activity.finishShiftScreen(view: View) {
    ShiftInViewI18n.localizeTree(view)
    setContentView(view)
    ShiftInViewDeviceQa.prepareActivity(this, view)
}

internal fun Activity.openShiftUrl(url: String) {
    val uri = ShiftInViewUrlPolicy.safeExternalUri(url)
        ?: return shiftToast(ShiftInViewI18n.t(this, "Source URL is unavailable or unsafe."))

    try {
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: ActivityNotFoundException) {
        shiftToast(ShiftInViewI18n.t(this, "Could not open source."))
    } catch (_: SecurityException) {
        shiftToast(ShiftInViewI18n.t(this, "Could not open source."))
    }
}
