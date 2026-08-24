package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.widget.LinearLayout

object ShiftInViewBriefingUi {
    fun speechText(activity: Activity, rows: List<ShiftInViewRankedCluster>, density: ShiftInViewBriefingDensity): String =
        rows.take(density.maxItems).joinToString(". ") { row ->
            val title = ShiftInViewDevelopmentPresentation.title(activity, row.cluster)
            val summary = ShiftInViewDevelopmentPresentation.summary(activity, row.cluster, row.canonical?.summary.orEmpty()).take(220)
            listOf(title, summary).filter(String::isNotBlank).joinToString(". ")
        }
    fun densityTitle(activity: Activity, density: ShiftInViewBriefingDensity): String = when (density) {
        ShiftInViewBriefingDensity.QUICK -> ShiftInViewI18n.t(activity, "Quick · ~1 min")
        ShiftInViewBriefingDensity.STANDARD -> ShiftInViewI18n.t(activity, "Standard · ~3 min")
        ShiftInViewBriefingDensity.DEEP -> ShiftInViewI18n.t(activity, "Deep · ~5–7 min")
    }

    fun densityDescription(activity: Activity, density: ShiftInViewBriefingDensity): String = when (density) {
        ShiftInViewBriefingDensity.QUICK -> ShiftInViewI18n.t(activity, "Only the most important developments. Fewer items, minimal detail.")
        ShiftInViewBriefingDensity.STANDARD -> ShiftInViewI18n.t(activity, "A balanced catch-up with more developments and key context.")
        ShiftInViewBriefingDensity.DEEP -> ShiftInViewI18n.t(activity, "The broadest catch-up with more developments, evidence context and what to watch.")
    }

    fun renderRows(
        activity: Activity,
        host: LinearLayout,
        rows: List<ShiftInViewRankedCluster>,
        density: ShiftInViewBriefingDensity,
    ) {
        host.removeAllViews()
        rows.forEachIndexed { index, row ->
            val cluster = row.cluster
            val summaryLimit = when (density) {
                ShiftInViewBriefingDensity.QUICK -> 120
                ShiftInViewBriefingDensity.STANDARD -> 220
                ShiftInViewBriefingDensity.DEEP -> 320
            }
            val detail = buildList {
                ShiftInViewDevelopmentPresentation.summary(activity, cluster, row.canonical?.summary.orEmpty()).trim().takeIf(String::isNotBlank)?.let { add(it.take(summaryLimit)) }
                if (density != ShiftInViewBriefingDensity.QUICK) {
                    val sourceLabel = ShiftInViewI18n.t(activity, if (cluster.sourceCount == 1L) "source" else "sources")
                    add("${ShiftInViewUi.signalBand(activity, cluster.signalScore)} • ${cluster.sourceCount} $sourceLabel")
                }
                if (density == ShiftInViewBriefingDensity.DEEP) {
                    row.whyHighSignal.take(2).takeIf { it.isNotEmpty() }?.let { reasons ->
                        add(reasons.joinToString(" • ") { ShiftInViewI18n.t(activity, it) })
                    }
                }
            }.joinToString("\n")

            val card = ShiftInViewUi.sectionCard(
                activity,
                "${index + 1}. ${ShiftInViewDevelopmentPresentation.title(activity, cluster)}",
                detail,
            )
            val presentationLocale = if (ShiftInViewI18n.isTurkish(activity)) "tr" else "en"
            if (cluster.localizedTitles[presentationLocale].isNullOrBlank()) {
                ShiftInViewTranslationManager.translatePresentation(activity, cluster.title, cluster.summary) { translated ->
                    (card.getChildAt(0) as? android.widget.TextView)?.text = "${index + 1}. ${translated.title}"
                }
            }
            card.setOnClickListener {
                activity.startActivity(
                    Intent(activity, ShiftInViewClusterDetailActivity::class.java)
                        .putExtra("clusterId", cluster.id)
                )
            }
            val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(ShiftInViewUi.quietButton(activity, "Save") {
                ShiftInViewLibraryRepository.save(cluster) { ok -> if (ok) activity.shiftToast(ShiftInViewI18n.t(activity, "Saved")) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            val followLabel = cluster.entities.firstOrNull() ?: cluster.topics.firstOrNull()
            if (!followLabel.isNullOrBlank()) {
                actions.addView(ShiftInViewUi.quietButton(activity, "Follow") {
                    val type = if (cluster.entities.contains(followLabel)) "entity" else "topic"
                    ShiftInViewPersonalizationActionRepository.follow(type, followLabel) { ok -> if (ok) activity.shiftToast(ShiftInViewI18n.t(activity, "Following")) }
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            cluster.topics.firstOrNull()?.let { topic ->
                actions.addView(ShiftInViewUi.quietButton(activity, "Mute") {
                    ShiftInViewMuteRepository.mute("topic", topic, 7) { ok -> if (ok) activity.shiftToast(ShiftInViewI18n.t(activity, "Topic muted for 7 days")) }
                }, LinearLayout.LayoutParams(0, -2, 1f))
            }
            card.addView(actions)
            ShiftInViewUi.addCard(host, card, activity)
        }
    }
}
