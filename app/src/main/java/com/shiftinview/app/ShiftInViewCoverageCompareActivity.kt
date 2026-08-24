package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

/** Separates structured supporting/challenging/context coverage without inventing a stance when metadata is absent. */
class ShiftInViewCoverageCompareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clusterId = intent.getStringExtra("clusterId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, "Coverage comparison", ShiftInViewI18n.t(this, "Compare reporting roles and source independence. ShiftInView does not infer political bias from wording."))
        finishShiftScreen(root)
        if (clusterId.isBlank()) return
        ShiftInViewContentRepository.loadCluster(clusterId) { cluster ->
            cluster?.let {
                val meta = ShiftInViewUi.sectionCard(this, ShiftInViewDevelopmentPresentation.title(this, it), "${it.sourceCount} ${ShiftInViewI18n.t(this, "sources")} • ${it.agreementStatus}")
                if (it.agreementNote.isNotBlank()) meta.addView(ShiftInViewUi.bodyText(this, it.agreementNote, true))
                ShiftInViewUi.addCard(body, meta, this)
            }
        }
        ShiftInViewContentRepository.loadClusterArticles(clusterId) { articles ->
            val structured = articles.groupBy { normalizeRole(it.coverageRole) }
            listOf("supporting", "challenging", "context").forEach { role ->
                val rows = structured[role].orEmpty()
                body.addView(ShiftInViewUi.section(this, role.replaceFirstChar(Char::uppercase)))
                if (rows.isEmpty()) {
                    body.addView(ShiftInViewUi.bodyText(this, if (role == "context") ShiftInViewI18n.t(this, "No context-only sources recorded.") else ShiftInViewI18n.t(this, "No structured evidence is available for this role yet."), true))
                }
                rows.forEach { article ->
                    val card = ShiftInViewUi.sectionCard(this, article.sourceName, article.title)
                    if (article.aiGeneratedSummary) card.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "AI-assisted summary"), "neutral"))
                    card.setOnClickListener { startActivity(Intent(this, ShiftInViewArticleDetailActivity::class.java).putExtra("articleId", article.id)) }
                    ShiftInViewUi.addCard(body, card, this)
                }
            }
        }
    }

    private fun normalizeRole(value: String): String = when (value.lowercase()) {
        "support", "supporting", "confirming", "supports" -> "supporting"
        "challenge", "challenging", "contradicting", "disputing", "opposing" -> "challenging"
        else -> "context"
    }
}
