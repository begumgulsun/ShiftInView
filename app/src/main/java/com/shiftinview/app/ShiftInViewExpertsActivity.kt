package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewExpertsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(this, "Expert profiles", ShiftInViewI18n.t(this, "Verified expertise is a profile credential, not an automatic evidence-quality score."))
        finishShiftScreen(root)
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        ShiftInViewSocialRepository.loadVerifiedExperts { rows ->
            if (rows.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No verified expert profiles are available in this preview."), true))
            rows.forEach { profile ->
                val card = ShiftInViewUi.sectionCard(this, profile.displayName, "@${profile.handle} • ${profile.role}")
                val identity = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
                identity.addView(ShiftInViewUi.readerAvatar(this, profile.displayName, profile.avatarUrl, 56, profile.selectedFrameId), LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 56), ShiftInViewUi.dp(this, 56)).apply { marginEnd = ShiftInViewUi.dp(this@ShiftInViewExpertsActivity, 10) })
                identity.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "Verified expert"), "accent"))
                card.addView(identity)
                if (profile.expertiseAreas.isNotEmpty()) card.addView(ShiftInViewUi.bodyText(this, profile.expertiseAreas.joinToString(" • "), true))
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                ShiftInViewUi.addCard(host, card, this)
            }
        }
    }
}
