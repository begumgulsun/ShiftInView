package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.TextView

/** Renders verified @mentions and literal #hashtags as discoverable, clickable product links. */
object ShiftInViewRichText {
    private val hashtagRegex = Regex("(?<![\\p{L}\\p{N}_])#([\\p{L}\\p{N}_-]{2,48})")

    fun view(
        activity: Activity,
        text: String,
        mentionHandles: List<String> = emptyList(),
        mentionUids: List<String> = emptyList(),
    ): TextView {
        val span = SpannableString(text)
        val accent = ShiftInViewUi.accentColor(activity)

        mentionHandles.zip(mentionUids).forEach { (handleRaw, uid) ->
            val handle = handleRaw.removePrefix("@").trim()
            if (handle.isBlank() || uid.isBlank()) return@forEach
            Regex("(?<![A-Za-z0-9_])@${Regex.escape(handle)}\\b", RegexOption.IGNORE_CASE)
                .findAll(text).forEach { match ->
                    span.setSpan(object : ClickableSpan() {
                        override fun onClick(widget: View) {
                            activity.startActivity(Intent(activity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", uid))
                        }
                    }, match.range.first, match.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    span.setSpan(ForegroundColorSpan(accent), match.range.first, match.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
        }

        hashtagRegex.findAll(text).forEach { match ->
            val label = match.groupValues[1]
            span.setSpan(object : ClickableSpan() {
                override fun onClick(widget: View) {
                    activity.startActivity(Intent(activity, ShiftInViewHashtagActivity::class.java).putExtra("label", label))
                }
            }, match.range.first, match.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            span.setSpan(ForegroundColorSpan(accent), match.range.first, match.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        return TextView(activity).apply {
            setText(span, TextView.BufferType.SPANNABLE)
            textSize = 15f
            setTextColor(ShiftInViewUi.textColor(activity))
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
            linksClickable = true
            setLineSpacing(0f, 1.12f)
        }
    }

    fun hashtags(text: String): List<String> = hashtagRegex.findAll(text)
        .map { it.groupValues[1].lowercase() }
        .distinct()
        .take(12)
        .toList()
}
