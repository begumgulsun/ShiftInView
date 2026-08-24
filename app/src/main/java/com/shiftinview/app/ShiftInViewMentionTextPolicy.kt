package com.shiftinview.app

data class ShiftInViewMentionToken(
    val start: Int,
    val end: Int,
    val query: String,
)

data class ShiftInViewMentionReplacement(
    val text: String,
    val cursor: Int,
)

/** Pure mention parsing so composer behaviour can be unit tested without Android/Firebase. */
object ShiftInViewMentionTextPolicy {
    private val allowedQuery = Regex("^[A-Za-z0-9_.]{0,32}$")

    fun tokenAtCursor(text: String, cursor: Int): ShiftInViewMentionToken? {
        val safeCursor = cursor.coerceIn(0, text.length)
        if (safeCursor == 0) return null
        var queryStart = safeCursor
        while (queryStart > 0 && text[queryStart - 1].let { it.isLetterOrDigit() || it == '_' || it == '.' }) {
            queryStart -= 1
        }
        val at = queryStart - 1
        if (at < 0 || text[at] != '@') return null
        if (at > 0 && text[at - 1].let { it.isLetterOrDigit() || it == '_' || it == '.' }) return null
        val query = text.substring(queryStart, safeCursor)
        if (!allowedQuery.matches(query)) return null
        return ShiftInViewMentionToken(start = at, end = safeCursor, query = query.lowercase())
    }

    fun replaceCurrentToken(text: String, cursor: Int, handle: String): ShiftInViewMentionReplacement? {
        val token = tokenAtCursor(text, cursor) ?: return null
        val normalizedHandle = handle.trim().removePrefix("@").lowercase()
        if (normalizedHandle.length !in 3..32 || !Regex("^[a-z0-9_.]+$").matches(normalizedHandle)) return null
        val replacement = "@$normalizedHandle "
        val result = text.replaceRange(token.start, token.end, replacement)
        return ShiftInViewMentionReplacement(result, token.start + replacement.length)
    }
}
