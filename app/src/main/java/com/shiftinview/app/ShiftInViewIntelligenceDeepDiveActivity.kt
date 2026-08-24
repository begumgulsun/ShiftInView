package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout

class ShiftInViewIntelligenceDeepDiveActivity : Activity() {
    private lateinit var body: LinearLayout

    private val clusterId by lazy { intent.getStringExtra("clusterId").orEmpty() }
    private val sectionName by lazy { intent.getStringExtra("section") ?: SECTION_CHANGE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = when (sectionName) {
            SECTION_EVIDENCE -> "Evidence"
            SECTION_SIGNAL -> "Signal"
            SECTION_OUTLOOK -> "Outlook"
            else -> "What changed"
        }
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            title,
            "Deep-dive evidence appears only when structured data exists."
        )
        body = content
        finishShiftScreen(root)

        body.addView(ShiftInViewUi.quietButton(this, "Report an analysis issue") {
            startActivity(android.content.Intent(this, ShiftInViewIntelligenceFeedbackActivity::class.java).putExtra("clusterId", clusterId))
        })

        when (sectionName) {
            SECTION_EVIDENCE -> renderEvidence()
            SECTION_SIGNAL -> renderSignal()
            SECTION_OUTLOOK -> renderOutlook()
            else -> renderChange()
        }
    }

    private fun heading(title: String) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(ShiftInViewUi.section(this, title), LinearLayout.LayoutParams(0, -2, 1f))
        if (ShiftInViewTermHelp.has(title)) row.addView(ShiftInViewUi.quietButton(this, "ⓘ") { ShiftInViewTermHelp.show(this, title) })
        body.addView(row)
    }

    private fun paragraph(text: String) {
        body.addView(ShiftInViewUi.bodyText(this, text))
    }

    private fun card(title: String, value: String, detail: String = "") {
        ShiftInViewUi.addCard(
            body,
            ShiftInViewUi.metricCard(this, title, value, detail),
            this
        )
    }

    private fun renderChange() {
        ShiftInViewIntelligenceRepository.loadInformationDeltas(clusterId) { deltas ->
            if (deltas.isNotEmpty()) {
                heading("Material changes")
                deltas.take(5).forEach { delta ->
                    val summary = delta.summary.ifBlank {
                        delta.novelClaims.take(3).joinToString(" • ")
                    }
                    card("Δ", summary)
                }
            }
        }

        ShiftInViewOriginalityRepository.loadLongitudinalConsistency(clusterId) { result ->
            if (result != null && result.comparisons.isNotEmpty()) {
                heading("Across earlier developments")
                result.comparisons.take(6).forEach { comparison ->
                    card(
                        comparison.changeTypes.joinToString(" · ") { ShiftInViewI18n.status(this, it) },
                        comparison.currentClaim,
                        "← ${comparison.previousClaim}"
                    )
                }
            }
        }

        ShiftInViewOriginalityRepository.loadKnowledgeFreshness(clusterId) { rows ->
            val needsAttention = rows.filter { it.status != "current" }
            if (needsAttention.isNotEmpty()) {
                heading("Knowledge that needs attention")
                needsAttention.take(6).forEach { row ->
                    card(ShiftInViewI18n.status(this, row.status).uppercase(), row.claim)
                }
            }
        }

        ShiftInViewOriginalityRepository.loadQuestions(clusterId) { rows ->
            val open = rows.filter { it.status != "resolved" }
            if (open.isNotEmpty()) {
                heading("Still unresolved")
                open.take(6).forEach { question -> card("?", question.question) }
            }
        }
    }

    private fun renderEvidence() {
        ShiftInViewOriginalityRepository.loadSourceIndependence(clusterId) { result ->
            result ?: return@loadSourceIndependence
            heading("Source independence")
            card(
                "Independent chains",
                "${result.independentChains}/${result.totalSources}",
                "${ShiftInViewI18n.t(this, "Attribution coverage")} " +
                    "${(result.attributionCoverage * 100).toInt()}%"
            )
        }

        ShiftInViewIntelligenceRepository.loadConsensusHistory(clusterId) { rows ->
            if (rows.isNotEmpty()) {
                heading("Consensus movement")
                rows.take(5).forEach { row ->
                    card(row.drift.uppercase(), row.status, row.note)
                }
            }
        }

        ShiftInViewOriginalityRepository.loadNarrativeEvolution(clusterId) { result ->
            if (result != null && result.transitions.isNotEmpty()) {
                heading("Narrative evolution")
                result.transitions.takeLast(5).forEach { transition ->
                    card(
                        ShiftInViewI18n.status(this, transition.from),
                        "→ ${ShiftInViewI18n.status(this, transition.to)}"
                    )
                }
            }
        }

        ShiftInViewOriginalityRepository.loadAlternativeExplanations(clusterId) { result ->
            if (result != null && result.hypotheses.isNotEmpty()) {
                heading("Alternative explanations")
                result.hypotheses.forEach { hypothesis ->
                    val detail = "${hypothesis.evidenceFor.size} ${ShiftInViewI18n.t(this, "supporting")} • " +
                        "${hypothesis.evidenceAgainst.size} ${ShiftInViewI18n.t(this, "challenging")}"
                    card(hypothesis.label, ShiftInViewI18n.status(this, hypothesis.status), detail)
                }
            }
        }

        ShiftInViewOriginalityRepository.loadEvidenceGaps(clusterId) { rows ->
            if (rows.isNotEmpty()) {
                heading("Evidence gaps")
                rows.take(7).forEach { gap ->
                    card(ShiftInViewI18n.status(this, gap.severity).uppercase(), ShiftInViewI18n.status(this, gap.type), gap.explanation)
                }
            }
        }
    }

    private fun renderSignal() {
        ShiftInViewOriginalityRepository.loadInformationYield(clusterId) { result ->
            if (result != null) {
                heading("Information yield")
                card(
                    ShiftInViewI18n.status(this, result.label).uppercase(),
                    "${result.uniqueNovelClaims}/${result.articleCount}",
                    result.explanation
                )
            }
        }

        ShiftInViewOriginalityRepository.loadAttentionInformationGap(clusterId) { result ->
            if (result != null) {
                heading("Attention vs information")
                card(ShiftInViewI18n.status(this, result.label), result.explanation)
                if (result.whatWouldChangeAssessment.isNotEmpty()) {
                    heading("What would change this assessment?")
                    result.whatWouldChangeAssessment.forEach(::paragraph)
                }
            }
        }

        ShiftInViewContentRepository.loadCluster(clusterId) { cluster ->
            val label = cluster?.topics?.firstOrNull()
                ?: cluster?.entities?.firstOrNull().orEmpty()
            if (label.isBlank()) return@loadCluster

            ShiftInViewOriginalityRepository.loadPersistence(label) { persistence ->
                persistence ?: return@loadPersistence
                heading("Persistence")
                card(ShiftInViewI18n.status(this, persistence.status).uppercase(), persistence.explanation)
                body.addView(
                    ShiftInViewSparklineView(this).apply {
                        values = persistence.weeklyCounts
                    }
                )
            }
        }
    }

    private fun renderOutlook() {
        ShiftInViewOriginalityRepository.loadSurpriseAudit(clusterId) { result ->
            if (result != null && result.status != "insufficient_data") {
                heading("Expected vs observed")
                card("Expected", result.expected)
                card("Observed", result.observed, ShiftInViewI18n.status(this, result.divergence))
                if (result.missingEvidence.isNotEmpty()) {
                    heading("What was missing?")
                    result.missingEvidence.forEach(::paragraph)
                }
            }
        }

        ShiftInViewOriginalityRepository.loadTrajectoryBreak(clusterId) { result ->
            if (result?.breakDetected == true) {
                heading("Trajectory break")
                result.reasons.forEach(::paragraph)
            }
        }

        ShiftInViewOriginalityRepository.loadCommitments(clusterId) { rows ->
            if (rows.isNotEmpty()) {
                heading("Commitments & expectation gaps")
                rows.take(8).forEach { commitment ->
                    card(
                        commitment.subject.ifBlank { commitment.category },
                        ShiftInViewI18n.status(this, commitment.status),
                        commitment.statement
                    )
                }
            }
        }

        ShiftInViewOriginalityRepository.loadImpactChain(clusterId) { rows ->
            if (rows.isNotEmpty()) {
                heading("Evidence-backed impact")
                rows.take(7).forEach { impact ->
                    card(
                        "${impact.from} → ${impact.to}",
                        impact.relation,
                        ShiftInViewI18n.t(this, ShiftInViewUi.confidenceBand(impact.confidence))
                    )
                }
            }
        }

        ShiftInViewFinalQualityRepository.loadClusterMarketContext(clusterId) { rows ->
            if (rows.isNotEmpty()) {
                heading("Market context")
                rows.take(5).forEach { market ->
                    val move = market.changePct?.let { value ->
                        (if (value >= 0) "+" else "") + "%.2f%%".format(value)
                    } ?: "—"
                    card(
                        market.assetSymbol.ifBlank { market.assetName },
                        move,
                        "${market.windowLabel} • ${ShiftInViewI18n.t(this, "Temporal association; no causal claim")}"
                    )
                }
            }
        }
    }

    private companion object {
        const val SECTION_CHANGE = "change"
        const val SECTION_EVIDENCE = "evidence"
        const val SECTION_SIGNAL = "signal"
        const val SECTION_OUTLOOK = "outlook"
    }
}
