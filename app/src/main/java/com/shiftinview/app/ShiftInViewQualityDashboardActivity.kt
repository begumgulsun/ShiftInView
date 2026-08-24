package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class ShiftInViewQualityDashboardActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Quality & methodology",
            "Measured system health. No benchmark claim is shown until a labeled evaluation dataset exists."
        )
        finishShiftScreen(root)

        body.addView(ShiftInViewUi.section(this, "Pre-release validation status"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "ShiftInView has not been opened to real users yet. Current fixtures and regression results are synthetic and are used only to test product and data paths before external testing.",
                muted = true,
            )
        )

        body.addView(ShiftInViewUi.section(this, "Intelligence pipeline"))
        val metrics = TextView(this).apply {
            text = ShiftInViewI18n.t(this@ShiftInViewQualityDashboardActivity, "Loading quality telemetry…")
            setTextColor(ShiftInViewUi.textColor(this@ShiftInViewQualityDashboardActivity))
        }
        body.addView(metrics)
        loadPipelineMetrics(metrics)

        body.addView(ShiftInViewUi.section(this, "Forecast calibration"))
        val calibration = TextView(this).apply {
            text = ShiftInViewI18n.t(this@ShiftInViewQualityDashboardActivity, "Loading forecast calibration…")
            setTextColor(ShiftInViewUi.textColor(this@ShiftInViewQualityDashboardActivity))
        }
        body.addView(calibration)
        loadForecastCalibration(calibration)

        body.addView(ShiftInViewUi.section(this, "Evaluation rule"))
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "Clustering precision/recall/F1 belongs in the portfolio only after running the included evaluator on a human-labeled dataset. Synthetic smoke fixtures are never reported as benchmark results.",
                muted = true
            )
        )
    }

    private fun loadPipelineMetrics(target: TextView) {
        ShiftInViewIntelligenceRepository.loadQualityMetrics { metrics ->
            target.text = if (metrics == null) {
                ShiftInViewI18n.t(this, "Quality telemetry has not been generated yet.")
            } else {
                listOf(
                    metricLine("Pipeline coverage", "${metrics.pipelineCoveragePct}%"),
                    metricLine("Pipeline failures", "${metrics.pipelineFailurePct}%"),
                    metricLine("Structured-claim coverage", "${metrics.articlesWithStructuredClaimsPct}%"),
                    metricLine("Reviewed/provided claim coverage", "${metrics.articlesWithReviewedClaimsPct}%"),
                    metricLine("Auto-extracted claim coverage", "${metrics.articlesWithAutoExtractedClaimsPct}%"),
                    metricLine("Grounded auto-extraction", "${metrics.articlesWithGroundedAutoClaimsPct}%"),
                    metricLine("Primary/research coverage", "${metrics.articlesWithPrimaryOrResearchSourcePct}%"),
                    metricLine("Clusters needing review", "${metrics.clustersNeedingReviewPct}%"),
                    metricLine("Clusters with primary source", "${metrics.clustersWithPrimaryPct}%"),
                    metricLine("Clusters with comparable consensus", "${metrics.clustersWithConsensusPct}%"),
                    metricLine("Low-confidence agreement", "${metrics.clustersWithLowAgreementConfidencePct}%"),
                    metricLine("Mean source transparency", "${metrics.meanSourceTransparency}/100"),
                    "${ShiftInViewI18n.t(this, "Signal model")}: ${metrics.signalModelVersion} • " +
                        "${ShiftInViewI18n.t(this, "Cluster model")}: ${metrics.clusterModelVersion}"
                ).joinToString("\n")
            }
        }
    }

    private fun loadForecastCalibration(target: TextView) {
        ShiftInViewIntelligenceRepository.loadForecastCalibration { calibration ->
            target.text = if (calibration == null || calibration.count == 0L) {
                ShiftInViewI18n.t(
                    this,
                    "No resolved standardized forecasts yet. ShiftInView will not claim forecast skill without resolved outcomes."
                )
            } else {
                listOf(
                    metricLine("Resolved forecasts", calibration.count.toString()),
                    metricLine(
                        "Brier score",
                        "${calibration.brier ?: "—"} (${ShiftInViewI18n.t(this, "lower is better")})"
                    ),
                    metricLine("Mean predicted probability", calibration.meanConfidence?.toString() ?: "—"),
                    metricLine("Observed base rate", calibration.baseRate?.toString() ?: "—")
                ).joinToString("\n")
            }
        }
    }

    private fun metricLine(label: String, value: String): String =
        "${ShiftInViewI18n.t(this, label)}: $value"
}
