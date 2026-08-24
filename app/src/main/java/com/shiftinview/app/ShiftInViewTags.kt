package com.shiftinview.app

import android.app.Activity
import android.content.Intent

data class ShiftInViewTag(val label: String, val type: String)

/** Product-visible topic/entity labels. These are discovery labels, not evidence-quality signals. */
object ShiftInViewTags {
    fun typed(topics: List<String>, entities: List<String>, eventType: String = "", max: Int = 5): List<ShiftInViewTag> {
        val event = eventType.trim()
        return buildList {
            topics.forEach { raw ->
                val label = raw.trim()
                if (label.isNotBlank() && !label.equals(event, ignoreCase = true)) add(ShiftInViewTag(label, "topic"))
            }
            entities.forEach { raw ->
                val label = raw.trim()
                if (label.isNotBlank() && !label.equals(event, ignoreCase = true)) add(ShiftInViewTag(label, "entity"))
            }
        }.distinctBy { "${it.type}:${it.label.lowercase()}" }.take(max)
    }

    /** Backward-compatible label list for low-risk display-only call sites. */
    fun from(topics: List<String>, entities: List<String>, eventType: String = "", max: Int = 5): List<String> =
        typed(topics, entities, eventType, max).map { it.label }.distinctBy { it.lowercase() }.take(max)

    fun open(activity: Activity, tag: ShiftInViewTag) = open(activity, tag.type, tag.label)

    fun open(activity: Activity, type: String, label: String) {
        if (label.isBlank()) return
        val normalizedType = if (type.equals("entity", ignoreCase = true)) "entity" else "topic"
        activity.startActivity(
            Intent(activity, ShiftInViewHashtagActivity::class.java)
                .putExtra("type", normalizedType)
                .putExtra("label", label.trim())
        )
    }

    /** Topic is the safe default only where the source itself is explicitly a topic/trend. */
    fun open(activity: Activity, label: String) = open(activity, "topic", label)
}
