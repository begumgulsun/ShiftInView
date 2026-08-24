package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class ShiftInViewCoAuthorInviteActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shareId = intent.getStringExtra("shareId").orEmpty()
        val clusterId = intent.getStringExtra("clusterId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, "Co-author invitation", ShiftInViewI18n.t(this, "Accepting adds your profile to this public development post. Evidence quality remains unchanged."))
        finishShiftScreen(root)
        body.addView(ShiftInViewUi.button(this, "Accept") { respond(shareId, true, clusterId) })
        body.addView(ShiftInViewUi.quietButton(this, "Decline") { respond(shareId, false, clusterId) })
        if (clusterId.isNotBlank()) body.addView(ShiftInViewUi.quietButton(this, "Open development") { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", clusterId)) })
    }
    private fun respond(shareId: String, accept: Boolean, clusterId: String) {
        ShiftInViewSocialRepository.respondToCoAuthorInvite(shareId, accept) { ok ->
            shiftToast(ShiftInViewI18n.t(this, if (ok) (if (accept) "Co-author invitation accepted" else "Co-author invitation declined") else "Could not update invitation"))
            if (ok) finish()
        }
    }
}
