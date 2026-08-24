package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class ShiftInViewSafetyCenterActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = ShiftInViewI18n.t(this, "Safety")

        val targetId = intent.getStringExtra("targetId").orEmpty()
        val targetType = intent.getStringExtra("targetType") ?: "content"
        val targetLabel = intent.getStringExtra("targetLabel").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Safety",
            "Reports are attached to the item you opened; no internal IDs need to be typed."
        )

        body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Community standards & terms", "Topluluk ilkeleri ve kullanım koşulları")) {
            startActivity(Intent(this, ShiftInViewCommunityStandardsActivity::class.java))
        })
        if (targetId.isNotBlank()) {
            renderReportForm(body, targetId, targetType, targetLabel)
        } else {
            renderBlockedUsers(body)
        }
        finishShiftScreen(root)
    }

    private fun renderReportForm(
        body: LinearLayout,
        targetId: String,
        targetType: String,
        targetLabel: String
    ) {
        body.addView(
            TextView(this).apply {
                text = "${ShiftInViewI18n.t(this@ShiftInViewSafetyCenterActivity, "Reporting")}: " +
                    targetLabel.ifBlank { targetType }
                textSize = 17f
                setTextColor(ShiftInViewUi.textColor(this@ShiftInViewSafetyCenterActivity))
            }
        )

        val reasonCodes = listOf(
            "spam",
            "harassment",
            "misinformation",
            "hate_or_abuse",
            "privacy",
            "other"
        )
        val reasonLabels = listOf(
            "Spam",
            "Harassment",
            "Misinformation",
            "Hate or abuse",
            "Privacy",
            "Other"
        ).map { ShiftInViewI18n.t(this, it) }

        val reason = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@ShiftInViewSafetyCenterActivity,
                android.R.layout.simple_spinner_dropdown_item,
                reasonLabels
            )
            minimumHeight = ShiftInViewUi.dp(this@ShiftInViewSafetyCenterActivity, 48)
        }
        val details = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewSafetyCenterActivity, "Optional details")
            minLines = 3
            maxLines = 8
            minHeight = ShiftInViewUi.dp(this@ShiftInViewSafetyCenterActivity, 48)
        }
        body.addView(reason)
        body.addView(details)

        body.addView(
            ShiftInViewUi.button(this, "Submit report") {
                if (!ShiftInViewUserRepository.isSignedIn()) {
                    toast("Sign in first.")
                    return@button
                }
                val reasonCode = reasonCodes.getOrElse(reason.selectedItemPosition) { "other" }
                ShiftInViewUserRepository.submitReport(
                    targetType = targetType,
                    targetId = targetId,
                    targetLabel = targetLabel,
                    reason = reasonCode,
                    details = details.text.toString()
                ) { submitted ->
                    if (submitted) {
                        toast("Report submitted.")
                        finish()
                    } else {
                        toast("Could not submit report.")
                    }
                }
            }
        )

        if (targetType == "user") {
            body.addView(
                ShiftInViewUi.button(this, "Block this user") {
                    ShiftInViewPersonalizationActionRepository.blockUser(targetId) { blocked ->
                        if (blocked) {
                            toast("User blocked.")
                            finish()
                        }
                    }
                }
            )
        }
    }

    private fun renderBlockedUsers(body: LinearLayout) {
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "Open the report action from a development or user context. Your blocked-user list is still available below.",
                muted = true
            )
        )
        body.addView(ShiftInViewUi.section(this, "Blocked users"))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(list)

        if (!ShiftInViewUserRepository.isSignedIn()) {
            list.addView(ShiftInViewUi.bodyText(this, "Sign in first.", muted = true))
            return
        }
        ShiftInViewUserRepository.loadBlockedUserIds { blockedUsers ->
            if (blockedUsers.isEmpty()) {
                list.addView(ShiftInViewUi.bodyText(this, "No blocked users.", muted = true))
            } else {
                blockedUsers.forEach { blockedUid ->
                    list.addView(
                        ShiftInViewUi.button(
                            this,
                            "${ShiftInViewI18n.t(this, "Unblock")} ${blockedUid.take(8)}…"
                        ) {
                            ShiftInViewUserRepository.unblockUser(blockedUid) { unblocked ->
                                if (unblocked) recreate()
                            }
                        }
                    )
                }
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, ShiftInViewI18n.t(this, message), Toast.LENGTH_SHORT).show()
    }
}
