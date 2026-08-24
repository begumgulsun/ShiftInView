package com.shiftinview.app

import android.net.Uri

object ShiftInViewUrlPolicy {
    fun safeExternalUri(raw: String): Uri? {
        val value = raw.trim()
        if (value.length !in 8..4096) return null
        val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
        if (host == "localhost" || host.endsWith(".local") || host == "0.0.0.0" || host == "127.0.0.1" || host == "::1") return null
        return uri
    }
    }
