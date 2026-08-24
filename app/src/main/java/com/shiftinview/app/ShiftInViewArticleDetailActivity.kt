package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class ShiftInViewArticleDetailActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val articleId = intent.getStringExtra("articleId").orEmpty()
        val (screen, body) = ShiftInViewUi.detailScreen(
            this,
            "Development",
            ShiftInViewI18n.t(this, "Context, evidence, corrections and the original reporting."),
        )
        finishShiftScreen(screen)
        if (articleId.isBlank()) return

        ShiftInViewPersonalizationActionRepository.recordReading(articleId)
        ShiftInViewContentRepository.loadArticle(articleId) { article ->
            if (article == null) {
                body.addView(ShiftInViewUi.bodyText(this, "Article unavailable."))
                return@loadArticle
            }
            renderArticle(body, article)
        }
    }

    private fun renderArticle(body: LinearLayout, article: ShiftInViewArticleCard) {
        val media = FrameLayout(this).apply {
            val art = ShiftInViewArtworkView(this@ShiftInViewArticleDetailActivity).apply {
                bind(article.topics.firstOrNull() ?: article.entities.firstOrNull(), article.eventType, article.title)
                contentDescription = ShiftInViewI18n.t(this@ShiftInViewArticleDetailActivity, "Editorial visual for this development")
            }
            addView(art, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this@ShiftInViewArticleDetailActivity, 190)))
            val image = ImageView(this@ShiftInViewArticleDetailActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
            addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this@ShiftInViewArticleDetailActivity, 190)))
            ShiftInViewImageLoader.load(image, article.imageUrl) { visible -> image.visibility = if (visible) View.VISIBLE else View.GONE }
        }
        body.addView(media, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 190)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewArticleDetailActivity, 14) })
        body.addView(TextView(this).apply {
            text = article.title
            textSize = 23f
            setTextColor(ShiftInViewUi.textColor(this@ShiftInViewArticleDetailActivity))
        })
        body.addView(
            ShiftInViewUi.bodyText(
                this,
                "${ShiftInViewI18n.eventType(this, article.eventType)} • ${article.sourceName} • ${article.sourceType}",
                true,
            )
        )
        if (article.aiGeneratedSummary) body.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "AI-assisted summary"), "neutral"))
        val tags = ShiftInViewTags.typed(article.topics, article.entities, article.eventType, max = 12)
        if (tags.isNotEmpty()) body.addView(ShiftInViewUi.typedTagStrip(this, tags))
        if (article.summary.isNotBlank()) body.addView(ShiftInViewUi.bodyText(this, article.summary))

        body.addView(
            ShiftInViewUi.button(this, "Read original source ↗") {
                openShiftUrl(article.canonicalUrl.ifBlank { article.sourceUrl })
            }
        )
        val sourceActions = ShiftInViewUi.quietButton(this, "Source actions") { }
        sourceActions.setOnClickListener { anchor ->
            val url = article.canonicalUrl.ifBlank { article.sourceUrl }
            android.widget.PopupMenu(this, anchor).apply {
                menu.add(0, 1, 0, ShiftInViewI18n.t(this@ShiftInViewArticleDetailActivity, "Share"))
                menu.add(0, 2, 1, ShiftInViewI18n.t(this@ShiftInViewArticleDetailActivity, "Copy link"))
                setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        1 -> ShiftInViewShare.shareSource(this@ShiftInViewArticleDetailActivity, article.title, url)
                        2 -> ShiftInViewShare.copySourceLink(this@ShiftInViewArticleDetailActivity, url)
                    }
                    true
                }
                show()
            }
        }
        body.addView(sourceActions)
        body.addView(ShiftInViewUi.quietButton(this, "Open source panel") {
            startActivity(Intent(this, ShiftInViewSourcePanelActivity::class.java).putExtra("articleId", article.id))
        })
        addTranslationAction(body, article)
        addCoverageAction(body, article)
        addInsight(body, article)
        addRelated(body, article)
        addSourceIntelligence(body, article)
        addUpdateHistory(body, article)
    }

    private fun addTranslationAction(body: LinearLayout, article: ShiftInViewArticleCard) {
        val tool = ShiftInViewOptionalTranslationBridge.resolve(this)
        if (tool == null || ShiftInViewContentTranslationPolicy.mode(this) != ShiftInViewContentTranslationPolicy.ON_REQUEST) return

        body.addView(ShiftInViewUi.quietButton(this, "Translate content") {
            tool.putExtra("articleId", article.id)
                .putExtra("text", article.summary)
                .putExtra("targetLanguage", if (ShiftInViewI18n.isTurkish(this)) "tr" else "en")
            startActivity(tool)
        })
    }

    private fun addCoverageAction(body: LinearLayout, article: ShiftInViewArticleCard) {
        if (article.clusterId.isBlank()) return
        body.addView(ShiftInViewUi.quietButton(this, "Compare supporting / challenging coverage") {
            startActivity(Intent(this, ShiftInViewCoverageCompareActivity::class.java).putExtra("clusterId", article.clusterId))
        })
    }

    private fun addInsight(body: LinearLayout, article: ShiftInViewArticleCard) {
        body.addView(ShiftInViewUi.section(this, "Why it matters"))
        val insightView = TextView(this).apply {
            text = ShiftInViewI18n.t(this@ShiftInViewArticleDetailActivity, "Loading evidence…")
        }
        body.addView(insightView)
        ShiftInViewContentRepository.loadInsight(article.id) { insight ->
            insightView.text = formatInsight(insight)
        }
    }

    private fun formatInsight(insight: ShiftInViewArticleInsight?): String {
        if (insight == null) {
            return ShiftInViewI18n.t(this, "Not enough evidence for a reliable analysis yet.")
        }
        return listOf(
            "${ShiftInViewI18n.t(this, "What happened").uppercase()}\n${insight.whatHappened}",
            "${ShiftInViewI18n.t(this, "Why it matters").uppercase()}\n${insight.whyItMatters}",
            "${ShiftInViewI18n.t(this, "What changes").uppercase()}\n${insight.whatChanges}",
            "${ShiftInViewI18n.t(this, "What to watch next").uppercase()}\n${insight.whatToWatchNext}",
            "${ShiftInViewI18n.t(this, "Evidence items")}: ${insight.evidenceArticleIds.size}",
        ).joinToString("\n\n")
    }

    private fun addRelated(body: LinearLayout, article: ShiftInViewArticleCard) {
        body.addView(ShiftInViewUi.section(this, "Readers also explored"))
        val relatedHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(relatedHost)
        ShiftInViewContentRepository.loadRelatedArticles(article.id) { rows ->
            rows.take(6).forEach { related ->
                val card = ShiftInViewUi.sectionCard(this, related.title, "${related.sourceName} • ${ShiftInViewI18n.eventType(this, related.eventType)}")
                card.addView(ShiftInViewArtworkView(this).apply {
                    bind(related.topics.firstOrNull() ?: related.entities.firstOrNull(), related.eventType, related.title)
                }, 0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 104)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewArticleDetailActivity, 8) })
                val relatedTags = ShiftInViewTags.typed(related.topics, related.entities, related.eventType, max = 4)
                if (relatedTags.isNotEmpty()) card.addView(ShiftInViewUi.typedTagStrip(this, relatedTags))
                card.setOnClickListener {
                    startActivity(Intent(this, ShiftInViewArticleDetailActivity::class.java).putExtra("articleId", related.id))
                }
                ShiftInViewUi.addCard(relatedHost, card, this)
            }
        }
    }

    private fun addSourceIntelligence(body: LinearLayout, article: ShiftInViewArticleCard) {
        body.addView(ShiftInViewUi.section(this, "Source intelligence"))
        val sourceView = TextView(this).apply {
            text = ShiftInViewI18n.t(this@ShiftInViewArticleDetailActivity, "Loading source profile…")
        }
        body.addView(sourceView)
        ShiftInViewContentRepository.loadSourceProfile(article) { profile ->
            sourceView.text = if (profile == null) {
                "${article.sourceName} • ${article.sourceType}"
            } else {
                val label = ShiftInViewI18n.t(this, "Source transparency")
                "${profile.displayName}\n${profile.domain}\n$label: ${profile.transparencyScore.toInt()}/100"
            }
        }
    }

    private fun addUpdateHistory(body: LinearLayout, article: ShiftInViewArticleCard) {
        body.addView(ShiftInViewUi.section(this, "Corrections & update history"))
        val historyHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(historyHost)
        ShiftInViewContentRepository.loadArticleVersions(article.id) { versions ->
            if (versions.isEmpty()) {
                val message = ShiftInViewI18n.t(this, "No meaningful post-publication changes recorded.")
                historyHost.addView(ShiftInViewUi.bodyText(this, message, true))
            } else {
                versions.forEach { version ->
                    val prefix = ShiftInViewI18n.t(this, "Updated fields")
                    historyHost.addView(
                        ShiftInViewUi.bodyText(this, "$prefix: ${version.changedFields.joinToString(", ")}")
                    )
                }
            }
        }
    }
}
