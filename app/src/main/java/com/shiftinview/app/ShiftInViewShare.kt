package com.shiftinview.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

object ShiftInViewShare {
    fun developmentUri(clusterId: String): String =
        "shiftinview://development/${Uri.encode(clusterId)}"

    /**
     * Production sharing prefers the configured public HTTPS preview endpoint so
     * WhatsApp/X/Telegram can render title, summary and image metadata. Closed preview
     * builds fall back to the canonical source URL, then to the app deep link.
     */
    fun portableDevelopmentLink(context: Context, clusterId: String, sourceUrl: String = ""): String {
        val base = runCatching { context.getString(R.string.shiftinview_public_share_base_url).trim().trimEnd('/') }.getOrDefault("")
        if (base.startsWith("https://")) {
            val separator = if (base.contains("?")) "&" else "?"
            return "$base${separator}clusterId=${Uri.encode(clusterId)}"
        }
        return sourceUrl.takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: developmentUri(clusterId)
    }

    fun copyDevelopmentLink(activity: Activity, clusterId: String, sourceUrl: String = "") {
        val link = portableDevelopmentLink(activity, clusterId, sourceUrl)
        copy(activity, link)
        val message = when {
            link.startsWith("shiftinview://") -> "Beta ShiftInView link copied"
            sourceUrl.isNotBlank() && link == sourceUrl -> "Original source link copied"
            else -> "ShiftInView link copied"
        }
        activity.shiftToast(ShiftInViewI18n.t(activity, message))
    }

    fun shareDevelopment(
        activity: Activity,
        title: String,
        clusterId: String,
        sourceUrl: String = "",
        summary: String = "",
    ) {
        val link = portableDevelopmentLink(activity, clusterId, sourceUrl)
        if (link.startsWith("shiftinview://")) {
            activity.shiftToast(ShiftInViewI18n.t(activity, "Beta app link: the recipient needs ShiftInView installed."))
        }
        val text = buildString {
            append(title.trim())
            if (summary.isNotBlank()) {
                append("\n\n")
                append(summary.trim().take(420))
            }
            append("\n\n")
            append(link)
            append("\n")
            append("ShiftInView")
        }
        share(activity, text)
    }

    fun copySourceLink(activity: Activity, url: String) {
        if (url.isBlank()) return
        copy(activity, url)
        activity.shiftToast(ShiftInViewI18n.t(activity, "Link copied"))
    }

    fun shareSource(activity: Activity, title: String, url: String) {
        if (url.isBlank()) return
        share(activity, "$title\n$url")
    }

    private fun copy(context: Context, value: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("ShiftInView", value))
    }

    private fun share(activity: Activity, value: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, value)
        }
        activity.startActivity(
            Intent.createChooser(send, ShiftInViewI18n.t(activity, "Share development"))
        )
    }
}
