package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup

class ShiftInViewDigestDetailActivity : Activity() {
    private lateinit var host: LinearLayout
    private var density = ShiftInViewBriefingDensity.STANDARD
    private var clusterRows: List<ShiftInViewRankedCluster> = emptyList()
    private lateinit var speech: ShiftInViewBriefingSpeech

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        speech = ShiftInViewBriefingSpeech(this)
        val id = intent.getStringExtra("digestId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Shift briefing",
            ShiftInViewI18n.t(this, "One briefing engine, with the amount of detail you choose."),
        )
        finishShiftScreen(root)
        if (id.isBlank()) return

        body.addView(buildDensityGroup())
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                ShiftInViewI18n.t(this, "Changing depth changes how much detail is shown, not the digest period."),
                true,
            )
        )
        host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        body.addView(ShiftInViewUi.quietButton(this, "Listen to briefing") { speech.speak(ShiftInViewBriefingUi.speechText(this, clusterRows, density)) })
        body.addView(ShiftInViewUi.quietButton(this, "Save briefing offline") {
            val text = ShiftInViewBriefingUi.speechText(this, clusterRows, density)
            val label = title?.toString()?.takeIf { it.isNotBlank() } ?: ShiftInViewI18n.t(this, "Shift briefing")
            val ok = text.isNotBlank() && ShiftInViewOfflineBriefRepository.save(this, label, text)
            shiftToast(ShiftInViewI18n.t(this, if (ok) "Briefing saved offline" else "Nothing to save yet"))
        })

        ShiftInViewDigestRepository.loadDigest(id) { digest ->
            if (digest == null) return@loadDigest
            title = when (digest.kind) {
                "daily" -> ShiftInViewI18n.t(this, "Daily Shift")
                "weekly" -> ShiftInViewI18n.t(this, "Weekly Shift")
                else -> digest.title
            }
            if (digest.clusterIds.isNotEmpty()) loadClusters(digest.clusterIds)
            else renderArticleFallback(digest.articleIds)
        }
    }

    private fun buildDensityGroup(): RadioGroup = RadioGroup(this).apply {
        orientation = LinearLayout.HORIZONTAL
        ShiftInViewBriefingDensity.values().forEach { value ->
            addView(RadioButton(this@ShiftInViewDigestDetailActivity).apply {
                text = ShiftInViewBriefingUi.densityTitle(this@ShiftInViewDigestDetailActivity, value)
                isChecked = value == density
                minHeight = ShiftInViewUi.dp(this@ShiftInViewDigestDetailActivity, 48)
                setOnClickListener { density = value; renderClusters() }
            })
        }
    }

    private fun loadClusters(ids: List<String>) {
        if (ids.isEmpty()) return
        val ordered = arrayOfNulls<ShiftInViewRankedCluster>(ids.size)
        var pending = ids.size
        ids.forEachIndexed { index, id ->
            ShiftInViewContentRepository.loadCluster(id) { cluster ->
                if (cluster != null) {
                    ordered[index] = ShiftInViewRankedCluster(
                        cluster = cluster,
                        canonical = null,
                        score = cluster.signalScore,
                        whyHighSignal = emptyList(),
                        whySeen = "",
                    )
                }
                pending -= 1
                if (pending == 0) {
                    clusterRows = ordered.filterNotNull()
                    renderClusters()
                }
            }
        }
    }

    private fun renderClusters() {
        if (!::host.isInitialized || clusterRows.isEmpty()) return
        ShiftInViewBriefingUi.renderRows(this, host, clusterRows.take(density.maxItems), density)
    }

    override fun onDestroy() { speech.shutdown(); super.onDestroy() }

    private fun renderArticleFallback(ids: List<String>) {
        host.removeAllViews()
        ids.take(density.maxItems).forEachIndexed { index, articleId ->
            ShiftInViewContentRepository.loadArticle(articleId) { article ->
                if (article != null) {
                    host.addView(
                        ShiftInViewUi.quietButton(this, "${index + 1}. ${article.title}") {
                            startActivity(
                                Intent(this, ShiftInViewArticleDetailActivity::class.java)
                                    .putExtra("articleId", article.id)
                            )
                        }
                    )
                }
            }
        }
    }
}
