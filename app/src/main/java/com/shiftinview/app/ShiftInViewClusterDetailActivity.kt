package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.RatingBar
import android.widget.TextView

class ShiftInViewClusterDetailActivity : Activity() {
    private lateinit var body: LinearLayout
    private var wideCompanion: LinearLayout? = null
    private var clusterId: String = ""
    private var cluster: ShiftInViewStoryCluster? = null
    private var focusSection: String = ""
    private var inlineMentionComposer: ShiftInViewMentionComposer? = null
    private val speech by lazy { ShiftInViewBriefingSpeech(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clusterId = intent.getStringExtra("clusterId").orEmpty()
        focusSection = intent.getStringExtra("focusSection").orEmpty()
        val (screen, content) = ShiftInViewUi.detailScreen(
            this,
            "Development",
            ShiftInViewI18n.t(this, "A concise view first. Open a section only when you want the evidence underneath it."),
        )
        if (ShiftInViewLargeScreen.isWide(this)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setBaselineAligned(false)
            }
            val main = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            val companion = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 14), 0, 0, 0)
            }
            row.addView(main, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.65f))
            row.addView(companion, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            content.addView(row)
            body = main
            wideCompanion = companion
        } else {
            body = content
        }
        finishShiftScreen(screen)
        render()
    }

    private fun openDeepDive(section: String) {
        startActivity(
            Intent(this, ShiftInViewIntelligenceDeepDiveActivity::class.java)
                .putExtra("clusterId", clusterId)
                .putExtra("section", section)
        )
    }

    private fun render() {
        ShiftInViewContentRepository.loadCluster(clusterId) { loaded ->
            if (loaded == null) {
                body.addView(ShiftInViewUi.bodyText(this, "Development unavailable."))
                return@loadCluster
            }
            cluster = loaded
            if (!ShiftInViewPrivateReadingSession.isPaused()) ShiftInViewDailyRoute.mark(this, ShiftInViewDailyRoute.Cue.READ, loaded.id)
            inlineMentionComposer?.dispose()
            inlineMentionComposer = null
            body.removeAllViews()
            wideCompanion?.removeAllViews()
            val media = FrameLayout(this).apply {
                val art = ShiftInViewArtworkView(this@ShiftInViewClusterDetailActivity).apply { bind(loaded.topics.firstOrNull(), loaded.eventType, loaded.title) }
                addView(art, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 210)))
                val image = ImageView(this@ShiftInViewClusterDetailActivity).apply { scaleType = ImageView.ScaleType.CENTER_CROP; visibility = View.GONE }
                addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 210)))
                ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article ->
                    ShiftInViewImageLoader.load(image, article?.imageUrl.orEmpty()) { visible -> image.visibility = if (visible) View.VISIBLE else View.GONE }
                }
            }
            body.addView(media, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 210)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 14) })
            val labelStrip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            ShiftInViewLabels.forCluster(loaded).take(8).forEach { label -> labelStrip.addView(ShiftInViewUi.pill(this@ShiftInViewClusterDetailActivity, label.text, label.tone)) }
            body.addView(android.widget.HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(labelStrip) })
            val titleView = TextView(this).apply {
                text = ShiftInViewDevelopmentPresentation.title(this@ShiftInViewClusterDetailActivity, loaded)
                textSize = 23f
                setTextColor(ShiftInViewUi.textColor(this@ShiftInViewClusterDetailActivity))
            }
            body.addView(titleView)
            val presentationLocale = if (ShiftInViewI18n.isTurkish(this)) "tr" else "en"
            if (loaded.localizedTitles[presentationLocale].isNullOrBlank()) {
                ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article ->
                    ShiftInViewTranslationManager.translatePresentation(this, loaded.title, loaded.summary) { translated -> titleView.text = translated.title }
                }
            }
            val sourceLabel = ShiftInViewI18n.t(this, if (loaded.sourceCount == 1L) "source" else "sources")
            body.addView(
                ShiftInViewUi.bodyText(
                    this,
                    "${ShiftInViewI18n.eventType(this, loaded.eventType)} • ${ShiftInViewUi.signalBand(this, loaded.signalScore)} • ${loaded.sourceCount} $sourceLabel",
                    true,
                )
            )
            val visibleTags = ShiftInViewTags.typed(loaded.topics, loaded.entities, loaded.eventType, max = 12)
            if (visibleTags.isNotEmpty()) body.addView(ShiftInViewUi.typedTagStrip(this, visibleTags))
            val groupingLabel = when {
                loaded.needsReview -> ShiftInViewI18n.t(this, "Needs review")
                loaded.cohesionScore >= 0.78 -> ShiftInViewI18n.status(this, "high")
                loaded.cohesionScore >= 0.60 -> ShiftInViewI18n.status(this, "medium")
                else -> ShiftInViewI18n.status(this, "low")
            }
            body.addView(
                ShiftInViewUi.bodyText(
                    this,
                    "${ShiftInViewI18n.t(this, "Grouping confidence")}: $groupingLabel",
                    true,
                )
            )
            renderIntelligenceSnapshot(loaded)
            if (focusSection == "change") {
                body.addView(
                    ShiftInViewUi.bodyText(
                        this,
                        ShiftInViewI18n.t(this, "Opened from an update notification. What changed is shown first."),
                        true,
                    )
                )
            }
            addDevelopmentActions(loaded)
            addSinceYouReadThis(loaded)
            renderDeepAnalysis(loaded, startExpanded = focusSection in setOf("change", "evidence", "signal", "outlook"))
            renderCommunity(loaded)
            renderRelatedDevelopments(loaded)
            renderSecondaryActions()
            renderWideCompanion(loaded)
        }
    }

    private fun addDevelopmentActions(loaded: ShiftInViewStoryCluster) {
        val primary = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        primary.addView(
            ShiftInViewUi.button(this, "Save") {
                ShiftInViewLibraryRepository.save(loaded) { ok ->
                    if (ok) ShiftInViewDailyRoute.mark(this, ShiftInViewDailyRoute.Cue.DECIDE, loaded.id)
                    shiftToast(ShiftInViewI18n.t(this, if (ok) "Saved" else "Sign in to save"))
                }
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        primary.addView(
            ShiftInViewUi.quietButton(this, "Discussion") {
                startActivity(Intent(this, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", loaded.id))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        primary.addView(
            ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Listen", "Dinle")) { listenToDevelopment(loaded) },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        body.addView(primary)

        val actions = ShiftInViewUi.quietButton(this, "More actions") { }
        actions.setOnClickListener { anchor -> showDevelopmentActions(anchor, loaded) }
        body.addView(actions)
    }

    private fun listenToDevelopment(loaded: ShiftInViewStoryCluster) {
        ShiftInViewContentRepository.loadInsight(loaded.canonicalArticleId) { insight ->
            val parts = mutableListOf<String>()
            parts += ShiftInViewDevelopmentPresentation.title(this, loaded)
            val summary = ShiftInViewDevelopmentPresentation.summary(this, loaded, loaded.summary)
            if (summary.isNotBlank()) parts += ShiftInViewProductCopy.text(this, "What happened. $summary", "Ne oldu. $summary")
            insight?.whyItMatters?.takeIf { it.isNotBlank() }?.let { parts += ShiftInViewProductCopy.text(this, "Why it matters. $it", "Neden önemli. $it") }
            insight?.whatChanges?.takeIf { it.isNotBlank() }?.let { parts += ShiftInViewProductCopy.text(this, "What changes. $it", "Ne değişiyor. $it") }
            insight?.whatToWatchNext?.takeIf { it.isNotBlank() }?.let { parts += ShiftInViewProductCopy.text(this, "What to watch next. $it", "Sırada ne var. $it") }
            speech.speak(parts.joinToString("\n\n"))
        }
    }

    private fun renderWideCompanion(loaded: ShiftInViewStoryCluster) {
        val pane = wideCompanion ?: return
        pane.removeAllViews()
        pane.addView(
            ShiftInViewUi.sectionCard(this, ShiftInViewProductCopy.text(this, "At a glance", "Bir bakışta")).apply {
                addView(ShiftInViewUi.bodyText(this@ShiftInViewClusterDetailActivity, ShiftInViewDevelopmentPresentation.title(this@ShiftInViewClusterDetailActivity, loaded)))
                addView(ShiftInViewUi.bodyText(this@ShiftInViewClusterDetailActivity, ShiftInViewDevelopmentPresentation.summary(this@ShiftInViewClusterDetailActivity, loaded, loaded.summary), true))
                addView(ShiftInViewUi.bodyText(this@ShiftInViewClusterDetailActivity, "${ShiftInViewUi.signalBand(this@ShiftInViewClusterDetailActivity, loaded.signalScore)} • ${loaded.sourceCount} ${ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, if (loaded.sourceCount == 1L) "source" else "sources")}", true))
            }
        )
        val quick = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        quick.addView(ShiftInViewUi.button(this, ShiftInViewProductCopy.text(this, "Save", "Kaydet")) {
            ShiftInViewLibraryRepository.save(loaded) { ok ->
                if (ok) ShiftInViewDailyRoute.mark(this, ShiftInViewDailyRoute.Cue.DECIDE, loaded.id)
                shiftToast(ShiftInViewI18n.t(this, if (ok) "Saved" else "Sign in to save"))
            }
        })
        quick.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Listen", "Dinle")) { listenToDevelopment(loaded) })
        quick.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Discussion", "Tartışma")) {
            startActivity(Intent(this, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", loaded.id))
        })
        pane.addView(quick)
        if (loaded.topics.isNotEmpty()) {
            pane.addView(ShiftInViewUi.sectionTitle(this, ShiftInViewProductCopy.text(this, "Topics", "Konular")))
            pane.addView(ShiftInViewUi.typedTagStrip(this, ShiftInViewTags.typed(loaded.topics, loaded.entities, loaded.eventType, max = 8)))
        }
        pane.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "On larger screens, quick context stays beside the full reading flow so you can scan without losing your place.", "Büyük ekranda hızlı bağlam ana okuma akışının yanında kalır; yerini kaybetmeden göz atabilirsin."), true))
    }

    private fun showDevelopmentActions(anchor: View, loaded: ShiftInViewStoryCluster) {
        PopupMenu(this, anchor).apply {
            menu.add(0, 1, 0, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Save development"))
            menu.add(0, 2, 1, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Add to collection"))

            val shareMenu = menu.addSubMenu(ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Share"))
            shareMenu.add(0, 3, 0, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Share"))
            shareMenu.add(0, 4, 1, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Copy link"))
            shareMenu.add(0, 5, 2, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Share as image"))
            shareMenu.add(0, 6, 3, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Save summary card"))
            shareMenu.add(0, 9, 4, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Share on my profile"))
            shareMenu.add(0, 12, 5, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Export development PDF"))

            val personalizeMenu = menu.addSubMenu(ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Personalize"))
            personalizeMenu.add(0, 7, 0, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Meaningful-change alerts"))
            loaded.topics.firstOrNull()?.let { personalizeMenu.add(0, 8, 1, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Mute this topic…")) }

            val researchMenu = menu.addSubMenu(ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Research"))
            researchMenu.add(0, 13, 0, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Add to Research Room"))
            researchMenu.add(0, 14, 1, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Add to Claim–Evidence Map"))

            menu.add(0, 10, 4, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Discussion"))
            menu.add(0, 11, 5, ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Something looks wrong"))
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> ShiftInViewLibraryRepository.save(loaded) { ok ->
                        if (ok) {
                            ShiftInViewDailyRoute.mark(this@ShiftInViewClusterDetailActivity, ShiftInViewDailyRoute.Cue.DECIDE, loaded.id)
                            shiftToast(ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Saved"))
                        }
                    }
                    2 -> startActivity(
                        Intent(this@ShiftInViewClusterDetailActivity, ShiftInViewCollectionPickerActivity::class.java)
                            .putExtra("clusterId", loaded.id)
                    )
                    3 -> ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article ->
                        ShiftInViewShare.shareDevelopment(
                            this@ShiftInViewClusterDetailActivity,
                            ShiftInViewDevelopmentPresentation.title(this@ShiftInViewClusterDetailActivity, loaded),
                            loaded.id,
                            article?.canonicalUrl.orEmpty(),
                            ShiftInViewDevelopmentPresentation.summary(this@ShiftInViewClusterDetailActivity, loaded, article?.summary.orEmpty()),
                        )
                    }
                    4 -> ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article ->
                        ShiftInViewShare.copyDevelopmentLink(this@ShiftInViewClusterDetailActivity, loaded.id, article?.canonicalUrl.orEmpty())
                    }
                    5 -> ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article -> ShiftInViewShareCard.share(this@ShiftInViewClusterDetailActivity, loaded, article?.summary.orEmpty(), article?.canonicalUrl.orEmpty()) }
                    6 -> ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article -> ShiftInViewShareCard.save(this@ShiftInViewClusterDetailActivity, loaded, article?.summary.orEmpty()) }
                    7 -> ShiftInViewMaterialAlertRepository.toggle(loaded.id) { ok, enabled -> if (ok) shiftToast(ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, if (enabled) "Meaningful-change alerts enabled" else "Meaningful-change alerts disabled")) }
                    8 -> loaded.topics.firstOrNull()?.let { topic -> showMuteOptions(topic) }
                    9 -> startActivity(Intent(this@ShiftInViewClusterDetailActivity, ShiftInViewShareToProfileActivity::class.java).putExtra("clusterId", loaded.id))
                    10 -> startActivity(Intent(this@ShiftInViewClusterDetailActivity, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", loaded.id))
                    11 -> startActivity(Intent(this@ShiftInViewClusterDetailActivity, ShiftInViewIntelligenceFeedbackActivity::class.java).putExtra("clusterId", loaded.id))
                    12 -> ShiftInViewContentRepository.loadArticle(loaded.canonicalArticleId) { article ->
                        if (article == null) ShiftInViewPdfExporter.chooseDestination(this@ShiftInViewClusterDetailActivity, loaded, null, null)
                        else ShiftInViewContentRepository.loadInsight(article.id) { insight -> ShiftInViewPdfExporter.chooseDestination(this@ShiftInViewClusterDetailActivity, loaded, article, insight) }
                    }
                    13 -> startActivity(Intent(this@ShiftInViewClusterDetailActivity, ShiftInViewResearchRoomsActivity::class.java)
                        .putExtra("attachClusterId", loaded.id).putExtra("attachTitle", ShiftInViewDevelopmentPresentation.title(this@ShiftInViewClusterDetailActivity, loaded)))
                    14 -> startActivity(Intent(this@ShiftInViewClusterDetailActivity, ShiftInViewClaimEvidenceMapsActivity::class.java)
                        .putExtra("attachClusterId", loaded.id).putExtra("attachTitle", ShiftInViewDevelopmentPresentation.title(this@ShiftInViewClusterDetailActivity, loaded)))
                }
                true
            }
            show()
        }
    }

    private fun showMuteOptions(topic: String) {
        val labels = arrayOf(
            ShiftInViewI18n.t(this, "7 days"),
            ShiftInViewI18n.t(this, "30 days"),
            ShiftInViewI18n.t(this, "Until I unmute"),
        )
        android.app.AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Mute this topic…"))
            .setItems(labels) { _, which ->
                val days = when (which) { 0 -> 7; 1 -> 30; else -> null }
                val confirmation = when (which) {
                    0 -> "Topic muted for 7 days"
                    1 -> "Topic muted for 30 days"
                    else -> "Topic muted"
                }
                ShiftInViewMuteRepository.mute("topic", topic, days) { ok ->
                    if (ok) ShiftInViewUndo.show(this, confirmation) { ShiftInViewMuteRepository.unmute("topic", topic) }
                }
            }
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .show()
    }

    private fun addSinceYouReadThis(loaded: ShiftInViewStoryCluster) {
        ShiftInViewLibraryRepository.recordViewed(loaded) { previous ->
            if (previous == null) return@recordViewed
            ShiftInViewLibraryRepository.loadMaterialChangesSince(loaded.id, previous) { changes ->
                if (changes.isEmpty()) return@loadMaterialChangesSince
                val card = ShiftInViewUi.sectionCard(
                    this,
                    "Updated since you last viewed",
                    ShiftInViewI18n.t(this, "{count} meaningful change(s) since your previous view.").replace("{count}", changes.size.toString()),
                )
                changes.take(3).forEach { change ->
                    card.addView(ShiftInViewUi.bodyText(this, "• ${ShiftInViewMaterialChangePresenter.summary(this, change.kinds, change.summary)}", true))
                }
                body.addView(card, minOf(3, body.childCount))
            }
        }
    }


    private fun renderIntelligenceSnapshot(loaded: ShiftInViewStoryCluster) {
        val summary = loaded.summary.trim()
        if (summary.isNotBlank()) {
            val card = ShiftInViewUi.sectionCard(this, "What happened", ShiftInViewDevelopmentPresentation.summary(this, loaded, summary))
            ShiftInViewUi.addCard(body, card, this)
        }
        ShiftInViewContentRepository.loadInsight(loaded.canonicalArticleId) { insight ->
            if (insight == null) return@loadInsight
            val card = ShiftInViewUi.sectionCard(this, "Why it matters")
            if (insight.whyItMatters.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this, insight.whyItMatters))
            if (insight.whatChanges.isNotBlank()) {
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "What changes").uppercase()}\n${insight.whatChanges}", true))
            }
            if (insight.whatToWatchNext.isNotBlank()) {
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "What to watch next").uppercase()}\n${insight.whatToWatchNext}", true))
            }
            ShiftInViewUi.addCard(body, card, this)
        }
    }

    private fun renderDeepAnalysis(loaded: ShiftInViewStoryCluster, startExpanded: Boolean) {
        val wrapper = ShiftInViewUi.sectionCard(
            this,
            ShiftInViewProductCopy.text(this, "Deep analysis", "Derin analiz"),
            ShiftInViewProductCopy.text(
                this,
                "Open evidence, change history, signal dynamics and outlook only when you need the deeper layer.",
                "Kanıt, değişim geçmişi, sinyal dinamikleri ve görünümü yalnız daha derine inmek istediğinde aç."
            )
        )
        val host = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = if (startExpanded) View.VISIBLE else View.GONE
        }
        val toggle = ShiftInViewUi.quietButton(this, if (startExpanded) "Hide deep analysis" else "Open deep analysis") { }
        toggle.setOnClickListener {
            val opening = host.visibility != View.VISIBLE
            host.visibility = if (opening) View.VISIBLE else View.GONE
            toggle.text = ShiftInViewI18n.t(this, if (opening) "Hide deep analysis" else "Open deep analysis")
        }
        wrapper.addView(toggle)
        wrapper.addView(host)
        ShiftInViewUi.addCard(body, wrapper, this)
        renderChangeCard(host)
        renderEvidenceCard(host)
        val signalCopy = ShiftInViewPremiumExperience.metricCopy(this, "signal")
        ShiftInViewUi.addCard(
            host,
            ShiftInViewUi.metricCard(
                this,
                signalCopy.title,
                ShiftInViewUi.signalBand(this, loaded.signalScore),
                "${signalCopy.detail} · ${signalCopy.technicalName}",
            ) { openDeepDive("signal") },
            this,
        )
        renderOutlookCard(host)
    }

    private fun renderRelatedDevelopments(loaded: ShiftInViewStoryCluster) {
        body.addView(ShiftInViewUi.section(this, "Related developments"))
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(host)
        val topicKeys = loaded.topics.map { it.lowercase().trim() }.toSet()
        val entityKeys = loaded.entities.map { it.lowercase().trim() }.toSet()
        ShiftInViewContentRepository.loadClusters { rows ->
            val related = rows.asSequence()
                .filter { it.id != loaded.id }
                .map { candidate ->
                    val topicOverlap = candidate.topics.count { it.lowercase().trim() in topicKeys }
                    val entityOverlap = candidate.entities.count { it.lowercase().trim() in entityKeys }
                    Triple(candidate, topicOverlap * 2 + entityOverlap * 3, candidate.signalScore)
                }
                .filter { it.second > 0 }
                .sortedWith(compareByDescending<Triple<ShiftInViewStoryCluster, Int, Double>> { it.second }.thenByDescending { it.third })
                .take(4)
                .map { it.first }
                .toList()
            if (related.isEmpty()) {
                host.addView(ShiftInViewUi.bodyText(this, "No strongly related development is available yet.", true))
                return@loadClusters
            }
            related.forEach { candidate ->
                val card = ShiftInViewUi.sectionCard(this, ShiftInViewDevelopmentPresentation.title(this, candidate), "${ShiftInViewUi.signalBand(this, candidate.signalScore)} • ${candidate.sourceCount} ${ShiftInViewI18n.t(this, "sources")}")
                card.addView(ShiftInViewArtworkView(this).apply {
                    bind(candidate.topics.firstOrNull() ?: candidate.entities.firstOrNull(), candidate.eventType, candidate.title)
                }, 0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(this, 120)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 10) })
                val tags = ShiftInViewTags.typed(candidate.topics, candidate.entities, candidate.eventType, max = 5)
                if (tags.isNotEmpty()) card.addView(ShiftInViewUi.typedTagStrip(this, tags))
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", candidate.id)) }
                ShiftInViewUi.addCard(host, card, this)
            }
        }
    }

    private fun renderChangeCard(host: LinearLayout = body) {
        val copy = ShiftInViewPremiumExperience.metricCopy(this, "change")
        val card = ShiftInViewUi.metricCard(
            this,
            copy.title,
            ShiftInViewI18n.t(this, "Loading…"),
            "${copy.detail} · ${copy.technicalName}",
        ) { openDeepDive("change") }
        ShiftInViewUi.addCard(host, card, this)
        ShiftInViewOriginalityRepository.loadLongitudinalConsistency(clusterId) { result ->
            val comparisonCount = result?.comparisons?.size ?: 0
            (card.getChildAt(1) as? TextView)?.text = if (comparisonCount == 0) {
                ShiftInViewI18n.t(this, "No material cross-story change")
            } else {
                "$comparisonCount ${ShiftInViewI18n.t(this, "material changes")}" 
            }
        }
    }

    private fun renderEvidenceCard(host: LinearLayout = body) {
        val copy = ShiftInViewPremiumExperience.metricCopy(this, "evidence")
        val card = ShiftInViewUi.metricCard(
            this,
            copy.title,
            ShiftInViewI18n.t(this, "Loading…"),
            "${copy.detail} · ${copy.technicalName}",
        ) { openDeepDive("evidence") }
        ShiftInViewUi.addCard(host, card, this)
        ShiftInViewOriginalityRepository.loadSourceIndependence(clusterId) { result ->
            (card.getChildAt(1) as? TextView)?.text = if (result == null) {
                ShiftInViewI18n.t(this, "Evidence map still forming")
            } else {
                "${result.independentChains} ${ShiftInViewI18n.t(this, "estimated independent chains")}" 
            }
        }
    }

    private fun renderOutlookCard(host: LinearLayout = body) {
        val copy = ShiftInViewPremiumExperience.metricCopy(this, "outlook")
        val card = ShiftInViewUi.metricCard(
            this,
            copy.title,
            ShiftInViewI18n.t(this, "Loading…"),
            "${copy.detail} · ${copy.technicalName}",
        ) { openDeepDive("outlook") }
        ShiftInViewUi.addCard(host, card, this)
        ShiftInViewOriginalityRepository.loadTrajectoryBreak(clusterId) { result ->
            (card.getChildAt(1) as? TextView)?.text = if (result?.breakDetected == true) {
                ShiftInViewI18n.t(this, "Trajectory break detected")
            } else {
                ShiftInViewI18n.t(this, "No major trajectory break flagged")
            }
        }
    }

    private fun renderCommunity(loaded: ShiftInViewStoryCluster) {
        val card = ShiftInViewUi.sectionCard(
            this,
            "Community",
            ShiftInViewI18n.t(this, "Reader reactions and assessments are social context only; they never change Signal Score."),
        )

        val statsText = ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Loading reader activity…"), true)
        card.addView(statsText)
        val reactionButton = ShiftInViewUi.quietButton(this, "Useful") { }
        val assessmentButton = ShiftInViewUi.quietButton(this, "Rate importance & credibility") { showCommunityAssessmentDialog(loaded.id) }
        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actionRow.addView(reactionButton, LinearLayout.LayoutParams(0, -2, 1f))
        actionRow.addView(assessmentButton, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(actionRow)

        ShiftInViewSocialRepository.isReacted(loaded.id) { reacted ->
            reactionButton.text = ShiftInViewI18n.t(this, if (reacted) "Useful ✓" else "Useful")
        }
        reactionButton.setOnClickListener {
            ShiftInViewSocialRepository.toggleReaction(loaded.id) { ok, reacted, count ->
                if (ok) {
                    reactionButton.text = ShiftInViewI18n.t(this, if (reacted) "Useful ✓" else "Useful")
                    reactionButton.contentDescription = reactionButton.text
                    loadCommunityStatsInto(statsText, loaded.id, countOverride = count)
                } else shiftToast(ShiftInViewI18n.t(this, "Could not update reaction"))
            }
        }
        loadCommunityStatsInto(statsText, loaded.id)

        ShiftInViewSocialRepository.loadRecentSharers(loaded.id) { sharers ->
            if (sharers.isNotEmpty()) {
                val names = sharers.take(3).joinToString(", ") { if (it.authorHandle.isNotBlank()) "@${it.authorHandle}" else it.authorName }
                card.addView(ShiftInViewUi.bodyText(this, "${ShiftInViewI18n.t(this, "Shared publicly by")} $names", true))
            }
        }
        card.addView(ShiftInViewUi.section(this, "Join the discussion"))
        val commentInput = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewClusterDetailActivity, "Write a comment… Type @ to mention someone")
            minHeight = ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 52)
            maxLines = 5
        }
        val mentionSuggestions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(commentInput)
        card.addView(mentionSuggestions)
        inlineMentionComposer?.dispose()
        inlineMentionComposer = ShiftInViewMentionComposer(this, commentInput, mentionSuggestions)
        val commentActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        commentActions.addView(ShiftInViewUi.button(this, "Post comment") {
            val text = commentInput.text?.toString().orEmpty().trim()
            if (text.isBlank()) {
                shiftToast(ShiftInViewI18n.t(this, "Write a comment first."))
            } else {
                ShiftInViewAccountAccess.requireMember(this, ShiftInViewProductCopy.text(this,
                    "Public comments use a persistent reader identity.",
                    "Herkese açık yorumlar kalıcı bir okuyucu kimliği kullanır.")) {
                ShiftInViewSocialRepository.createComment(loaded.id, text) { ok ->
                    if (ok) {
                        commentInput.setText("")
                        shiftToast(ShiftInViewI18n.t(this, "Comment posted"))
                        render()
                    } else shiftToast(ShiftInViewI18n.t(this, "Could not post comment"))
                }
                }
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        commentActions.addView(ShiftInViewUi.quietButton(this, "All comments") {
            startActivity(Intent(this, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", loaded.id))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(commentActions)

        ShiftInViewUserRepository.loadBlockedUserIds { blocked ->
            ShiftInViewSocialRepository.loadComments(loaded.id) { comments ->
                val visible = comments.filterNot { it.authorUid in blocked }.take(2)
                if (visible.isNotEmpty()) {
                    card.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Discussion preview"), true))
                    visible.forEach { comment ->
                        val author = if (comment.authorHandle.isNotBlank()) "@${comment.authorHandle}" else comment.authorName
                        val commentCard = ShiftInViewUi.sectionCard(this, author)
                        commentCard.addView(ShiftInViewRichText.view(this, comment.text, comment.mentionHandles, comment.mentionUids))
                        commentCard.setOnClickListener {
                            startActivity(Intent(this, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", loaded.id).putExtra("commentId", comment.id))
                        }
                        card.addView(commentCard)
                    }
                }
            }
        }
        ShiftInViewUi.addCard(body, card, this)
    }

    override fun onDestroy() {
        inlineMentionComposer?.dispose()
        inlineMentionComposer = null
        speech.shutdown()
        super.onDestroy()
    }

    private fun loadCommunityStatsInto(view: TextView, clusterId: String, countOverride: Long? = null) {
        ShiftInViewSocialRepository.loadCommunityStats(clusterId) { stats ->
            val reactionCount = countOverride ?: stats.reactionCount
            val assessment = if (stats.assessmentCount > 0) {
                " • ${stats.assessmentCount} ${ShiftInViewI18n.t(this, "assessments")} · ${ShiftInViewI18n.t(this, "importance")} ${"%.1f".format(stats.importanceAvg)} · ${ShiftInViewI18n.t(this, "credibility")} ${"%.1f".format(stats.credibilityAvg)}"
            } else ""
            view.text = "${reactionCount} ${ShiftInViewI18n.t(this, "useful")} • ${stats.saveCount} ${ShiftInViewI18n.t(this, "saves")} • ${stats.publicShareCount} ${ShiftInViewI18n.t(this, "public shares")} • ${stats.commentCount} ${ShiftInViewI18n.t(this, "comments")}$assessment"
        }
    }

    private fun showCommunityAssessmentDialog(clusterId: String) {
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 24), 0, ShiftInViewUi.dp(this@ShiftInViewClusterDetailActivity, 24), 0)
        }
        wrap.addView(ShiftInViewUi.bodyText(this, "Community assessment is a reader opinion layer. It does not affect Signal Score.", true))
        wrap.addView(ShiftInViewUi.bodyText(this, "Importance"))
        val importance = RatingBar(this, null, android.R.attr.ratingBarStyleSmall).apply { numStars = 5; stepSize = 1f; rating = 4f }
        wrap.addView(importance)
        wrap.addView(ShiftInViewUi.bodyText(this, "Credibility"))
        val credibility = RatingBar(this, null, android.R.attr.ratingBarStyleSmall).apply { numStars = 5; stepSize = 1f; rating = 4f }
        wrap.addView(credibility)
        ShiftInViewSocialRepository.loadMyCommunityAssessment(clusterId) { previous ->
            previous?.let { importance.rating = it.importance.toFloat(); credibility.rating = it.credibility.toFloat() }
        }
        android.app.AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Community assessment"))
            .setView(wrap)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                ShiftInViewSocialRepository.submitCommunityAssessment(clusterId, importance.rating.toDouble(), credibility.rating.toDouble()) { ok ->
                    shiftToast(ShiftInViewI18n.t(this, if (ok) "Assessment saved" else "Could not save assessment"))
                }
            }.show()
    }

    private fun renderSecondaryActions() {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(
            ShiftInViewUi.quietButton(this, "As‑Of View") {
                startActivity(Intent(this, ShiftInViewAsOfViewActivity::class.java).putExtra("clusterId", clusterId))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        row.addView(
            ShiftInViewUi.quietButton(this, "Analysis Lens") {
                startActivity(Intent(this, ShiftInViewAnalysisLensActivity::class.java).putExtra("clusterId", clusterId))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        body.addView(row)
        val evidenceTools = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        evidenceTools.addView(ShiftInViewUi.quietButton(this, "Compare coverage") {
            ShiftInViewDailyRoute.mark(this, ShiftInViewDailyRoute.Cue.CONTEXT, clusterId)
            startActivity(Intent(this, ShiftInViewCoverageCompareActivity::class.java).putExtra("clusterId", clusterId))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        evidenceTools.addView(ShiftInViewUi.quietButton(this, "Source panel") {
            val canonicalId = cluster?.canonicalArticleId.orEmpty()
            if (canonicalId.isNotBlank()) {
                ShiftInViewDailyRoute.mark(this, ShiftInViewDailyRoute.Cue.CONTEXT, clusterId)
                startActivity(Intent(this, ShiftInViewSourcePanelActivity::class.java).putExtra("articleId", canonicalId))
            }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        body.addView(evidenceTools)
        body.addView(ShiftInViewUi.quietButton(this, "Add this development to a Watch Question") {
            startActivity(Intent(this, ShiftInViewWatchQuestionActivity::class.java).putExtra("clusterId", clusterId))
        })
        body.addView(ShiftInViewUi.quietButton(this, "How ShiftInView reaches these assessments") {
            startActivity(Intent(this, ShiftInViewMethodologyActivity::class.java))
        })
    }
    @Deprecated("Deprecated in Android; retained for the document picker on API 24+.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (ShiftInViewPdfExporter.handleResult(this, requestCode, resultCode, data)) return
        super.onActivityResult(requestCode, resultCode, data)
    }

}
