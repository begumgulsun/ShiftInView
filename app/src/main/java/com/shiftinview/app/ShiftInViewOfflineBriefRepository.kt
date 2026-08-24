package com.shiftinview.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ShiftInViewOfflineBriefRepository {
    data class OfflineBrief(val id: String, val title: String, val text: String, val createdAt: Long)
    private const val PREFS = "shiftinview_offline_briefs"
    private const val KEY = "briefs"

    fun save(context: Context, title: String, text: String): Boolean = runCatching {
        val rows = load(context).toMutableList()
        val id = System.currentTimeMillis().toString()
        rows.add(0, OfflineBrief(id, title.take(120), text.take(12000), System.currentTimeMillis()))
        persist(context, rows.take(20))
        true
    }.getOrDefault(false)

    fun load(context: Context): List<OfflineBrief> = runCatching {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(OfflineBrief(obj.optString("id"), obj.optString("title"), obj.optString("text"), obj.optLong("createdAt")))
            }
        }.sortedByDescending { it.createdAt }
    }.getOrDefault(emptyList())

    fun delete(context: Context, id: String) {
        persist(context, load(context).filterNot { it.id == id })
    }

    private fun persist(context: Context, rows: List<OfflineBrief>) {
        val array = JSONArray()
        rows.forEach { row -> array.put(JSONObject().put("id", row.id).put("title", row.title).put("text", row.text).put("createdAt", row.createdAt)) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, array.toString()).apply()
    }
}
