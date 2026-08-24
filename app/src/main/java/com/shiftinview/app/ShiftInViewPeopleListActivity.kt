package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewPeopleListActivity : Activity() {
    private var nextCursor: String? = null
    private val loadedUids = mutableListOf<String>()
    private lateinit var host: LinearLayout
    private lateinit var targetUid: String
    private lateinit var mode: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetUid = intent.getStringExtra("uid").orEmpty()
        mode = intent.getStringExtra("mode") ?: "followers"
        val (root, body) = ShiftInViewUi.detailScreen(this, if (mode == "following") "Following" else "Followers", ShiftInViewI18n.t(this, "Reader connections are social context and do not affect evidence scoring."))
        finishShiftScreen(root)
        host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        loadPage(reset = true)
    }

    private fun loadPage(reset: Boolean) {
        if (reset) { loadedUids.clear(); nextCursor = null }
        val callback: (List<String>, String?) -> Unit = { rows, next ->
            rows.forEach { if (it !in loadedUids) loadedUids += it }
            nextCursor = next
            render()
        }
        if (mode == "following") ShiftInViewSocialRepository.loadFollowingUidPage(targetUid, if (reset) null else nextCursor, PAGE_SIZE, callback)
        else ShiftInViewSocialRepository.loadFollowerUidPage(targetUid, if (reset) null else nextCursor, PAGE_SIZE, callback)
    }

    private fun render() {
        host.removeAllViews()
        ShiftInViewSocialRepository.loadProfiles(loadedUids) { profiles ->
            if (profiles.isEmpty()) host.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No readers yet."), true))
            profiles.forEach { profile ->
                val card = ShiftInViewUi.sectionCard(this, profile.displayName, if (profile.handle.isNotBlank()) "@${profile.handle}" else "")
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
                row.addView(ShiftInViewUi.readerAvatar(this, profile.displayName, profile.avatarUrl, 56, profile.selectedFrameId), LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 56), ShiftInViewUi.dp(this, 56)).apply { marginEnd = ShiftInViewUi.dp(this@ShiftInViewPeopleListActivity, 10) })
                row.addView(ShiftInViewUi.bodyText(this, profile.bio.ifBlank { profile.role.ifBlank { ShiftInViewI18n.t(this@ShiftInViewPeopleListActivity, "Technology reader") } }, true), LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(row)
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                ShiftInViewUi.addCard(host, card, this)
            }
            if (nextCursor != null) host.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Load more", "Daha fazla yükle")) { loadPage(reset = false) })
        }
    }

    private companion object { const val PAGE_SIZE = 60L }
}
