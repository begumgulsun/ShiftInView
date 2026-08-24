package com.shiftinview.app

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout

/** A single explicit source-transparency destination instead of scattered source metadata. */
class ShiftInViewSourcePanelActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val articleId = intent.getStringExtra("articleId").orEmpty()
        val (root, body) = ShiftInViewUi.detailScreen(this, "Source panel", ShiftInViewI18n.t(this, "Who published this, what kind of source it is, and what metadata ShiftInView can verify."))
        finishShiftScreen(root)
        if (articleId.isBlank()) return
        ShiftInViewContentRepository.loadArticle(articleId) { article ->
            if (article == null) { body.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Source information unavailable."), true)); return@loadArticle }
            val base = ShiftInViewUi.sectionCard(this, article.sourceName, ShiftInViewI18n.t(this, article.sourceType))
            base.addView(ShiftInViewUi.bodyText(this, article.canonicalUrl.ifBlank { article.sourceUrl }, true))
            val sourceActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            sourceActions.addView(ShiftInViewUi.quietButton(this, "Open original source ↗") { openShiftUrl(article.canonicalUrl.ifBlank { article.sourceUrl }) }, LinearLayout.LayoutParams(0, -2, 1f))
            val followHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            sourceActions.addView(followHost, LinearLayout.LayoutParams(0, -2, 1f))
            fun renderSourceFollow(following: Boolean) {
                followHost.removeAllViews()
                followHost.addView(ShiftInViewUi.quietButton(this, if (following) "Following source ✓" else "Follow source") {
                    val action: ((Boolean) -> Unit) -> Unit = if (following) {
                        { done -> ShiftInViewPersonalizationActionRepository.unfollow("source", article.sourceName, done) }
                    } else {
                        { done -> ShiftInViewPersonalizationActionRepository.follow("source", article.sourceName, done) }
                    }
                    action { ok -> if (ok) renderSourceFollow(!following) else shiftToast(ShiftInViewI18n.t(this, "Could not update follow")) }
                })
            }
            ShiftInViewPersonalizationActionRepository.isFollowing("source", article.sourceName) { renderSourceFollow(it) }
            base.addView(sourceActions)
            ShiftInViewUi.addCard(body, base, this)
            ShiftInViewContentRepository.loadSourceProfile(article) { profile ->
                if (profile == null) return@loadSourceProfile
                val card = ShiftInViewUi.sectionCard(this, "Source transparency", "${profile.transparencyScore.toInt()}/100")
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "Metadata completeness")}: ${(profile.metadataCompleteness * 100).toInt()}%"))
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "Structured-claim coverage")}: ${(profile.structuredClaimCoverage * 100).toInt()}%"))
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "Primary-source ratio")}: ${(profile.primaryRatio * 100).toInt()}%"))
                card.addView(ShiftInViewUi.bodyText(this, "${profile.articleCount} ${ShiftInViewI18n.t(this, "indexed articles")} • ${profile.primaryCount} ${ShiftInViewI18n.t(this, "primary-source items")}", true))
                ShiftInViewUi.addCard(body, card, this)
            }
            body.addView(ShiftInViewUi.section(this, "Corrections & updates"))
            val history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(history)
            ShiftInViewContentRepository.loadArticleVersions(article.id) { versions ->
                if (versions.isEmpty()) history.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No meaningful post-publication changes recorded."), true))
                versions.forEach { version -> history.addView(ShiftInViewUi.bodyText(this, "${version.changedFields.joinToString(", ")} • ${ShiftInViewUi.relativeTime(this, version.capturedAt?.toDate()?.time)}")) }
            }
        }
    }
}
