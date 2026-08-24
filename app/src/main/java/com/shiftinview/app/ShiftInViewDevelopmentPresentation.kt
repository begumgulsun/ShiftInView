package com.shiftinview.app

import android.content.Context

object ShiftInViewDevelopmentPresentation {
    fun title(context: Context, cluster: ShiftInViewStoryCluster): String {
        val language = if (ShiftInViewI18n.isTurkish(context)) "tr" else "en"
        return cluster.localizedTitles[language]
            ?: cluster.localizedTitles[language.substringBefore('-')]
            ?: cluster.title
    }

    fun title(context: Context, item: ShiftInViewLibraryItem): String {
        val language = if (ShiftInViewI18n.isTurkish(context)) "tr" else "en"
        return item.localizedTitles[language] ?: item.title
    }

    fun summary(context: Context, cluster: ShiftInViewStoryCluster, fallback: String = ""): String {
        val language = if (ShiftInViewI18n.isTurkish(context)) "tr" else "en"
        return cluster.localizedSummaries[language]
            ?: cluster.localizedSummaries[language.substringBefore('-')]
            ?: fallback
    }
}
