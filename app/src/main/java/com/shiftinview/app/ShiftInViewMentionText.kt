package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View
import android.widget.TextView

object ShiftInViewMentionText {
    fun view(
        activity: Activity,
        text: String,
        mentionHandles: List<String>,
        mentionUids: List<String>,
    ): TextView {
        val view = ShiftInViewUi.bodyText(activity, text, muted = false)
        val targets = mentionHandles.zip(mentionUids)
            .filter { (handle, uid) -> handle.isNotBlank() && uid.isNotBlank() }
            .associate { (handle, uid) -> handle.lowercase() to uid }
        if (targets.isEmpty()) return view

        val spannable = SpannableString(text)
        val regex = Regex("(^|[^A-Za-z0-9_.])@([A-Za-z0-9_.]{3,32})")
        regex.findAll(text).forEach { match ->
            val handle = match.groupValues[2].trimEnd('.').lowercase()
            val uid = targets[handle] ?: return@forEach
            val atOffset = match.value.indexOf('@')
            if (atOffset < 0) return@forEach
            val start = match.range.first + atOffset
            val end = (start + 1 + handle.length).coerceAtMost(text.length)
            spannable.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    activity.startActivity(
                        Intent(activity, ShiftInViewPublicProfileActivity::class.java)
                            .putExtra("uid", uid)
                    )
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        view.text = spannable
        view.movementMethod = LinkMovementMethod.getInstance()
        view.linksClickable = true
        return view
    }
}
