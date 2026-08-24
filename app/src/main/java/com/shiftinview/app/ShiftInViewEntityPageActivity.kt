package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.HorizontalScrollView
import android.widget.LinearLayout

class ShiftInViewEntityPageActivity : Activity() {
    private lateinit var body: LinearLayout
    private var type = "topic"
    private var label = ""
    private var tab = TAB_OVERVIEW

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        type = intent.getStringExtra("type") ?: "topic"
        label = intent.getStringExtra("label").orEmpty()
        renderShell()
    }

    private fun renderShell() {
        val title = label.ifBlank { ShiftInViewI18n.t(this, "Topic") }
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            title,
            "A calm view of change, evidence and trajectory."
        )
        body = content
        finishShiftScreen(root)

        body.addView(ShiftInViewLivingUi.topicHero(this, title, type))
        addHeaderActions()
        addTabs()

        when (tab) {
            TAB_DEVELOPMENTS -> renderDevelopments()
            TAB_TIMELINE -> renderTimeline()
            else -> renderOverview()
        }
    }

    private fun addHeaderActions() {
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val followButton = ShiftInViewUi.quietButton(this, "Follow") {
            toggleFollow()
        }
        ShiftInViewPersonalizationActionRepository.isFollowing(type, label) { following ->
            followButton.text = ShiftInViewI18n.t(this, if (following) "Following" else "Follow")
            followButton.contentDescription = followButton.text
        }
        actions.addView(
            followButton,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        actions.addView(
            ShiftInViewUi.quietButton(this, "Alert") {
                startActivity(
                    Intent(this, ShiftInViewAlertsActivity::class.java)
                        .putExtra("type", type)
                        .putExtra("label", label)
                )
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        actions.addView(
            ShiftInViewUi.quietButton(this, "Watch question") {
                startActivity(
                    Intent(this, ShiftInViewWatchQuestionActivity::class.java)
                        .putExtra("type", type)
                        .putExtra("label", label)
                )
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )
        body.addView(actions)
    }

    private fun toggleFollow() {
        ShiftInViewPersonalizationActionRepository.isFollowing(type, label) { following ->
            val done = { recreate() }
            if (following) {
                ShiftInViewPersonalizationActionRepository.unfollow(type, label) { done() }
            } else {
                ShiftInViewPersonalizationActionRepository.follow(type, label) { done() }
            }
        }
    }

    private fun addTabs() {
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        listOf(TAB_OVERVIEW, TAB_DEVELOPMENTS, TAB_TIMELINE).forEach { value ->
            val label = when (value) {
                TAB_DEVELOPMENTS -> "Developments"
                TAB_TIMELINE -> "Timeline"
                else -> "Overview"
            }
            val text = if (value == tab) "✓ ${ShiftInViewI18n.t(this, label)}" else label
            tabs.addView(
                ShiftInViewUi.quietButton(this, text) {
                    tab = value
                    renderShell()
                }
            )
        }
        body.addView(
            HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(tabs)
            }
        )
    }

    private fun renderOverview() {
        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        body.addView(grid)

        ShiftInViewContentRepository.loadTrend(label) { trend ->
            trend ?: return@loadTrend
            val sourceLabel = ShiftInViewI18n.t(
                this,
                if (trend.sourceDiversity == 1L) "source" else "sources"
            )
            ShiftInViewUi.addCard(
                grid,
                ShiftInViewUi.metricCard(
                    this,
                    "Momentum",
                    ShiftInViewI18n.status(this, trend.status).uppercase(),
                    "${trend.current7d} • ${trend.sourceDiversity} $sourceLabel"
                ),
                this
            )
        }

        ShiftInViewOriginalityRepository.loadPersistence(label) { persistence ->
            persistence ?: return@loadPersistence
            ShiftInViewUi.addCard(
                grid,
                ShiftInViewUi.metricCard(
                    this,
                    "Persistence",
                    ShiftInViewI18n.status(this, persistence.status).uppercase(),
                    persistence.explanation
                ),
                this
            )
            grid.addView(
                ShiftInViewSparklineView(this).apply {
                    values = persistence.weeklyCounts
                }
            )
        }

        ShiftInViewPersonalizationActionRepository.loadSinceLastVisit(type, label) { events ->
            if (events.isNotEmpty()) {
                ShiftInViewUi.addCard(
                    grid,
                    ShiftInViewUi.metricCard(
                        this,
                        "Since you checked",
                        events.size.toString(),
                        events.take(2).joinToString("\n") { it.title }
                    ) { openCatchUp() },
                    this
                )
            }
            ShiftInViewPersonalizationActionRepository.recordEntityVisit(type, label)
        }

        body.addView(ShiftInViewUi.button(this, "Catch me up") { openCatchUp() })
        addLivingContext()
        addAdditionalContext()
    }


    private fun addLivingContext() {
        val recent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val sources = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Recent developments", "Son gelişmeler")))
        body.addView(recent)
        ShiftInViewContentRepository.loadEntityClusters(type, label) { rows ->
            if (rows.isEmpty()) {
                ShiftInViewLivingUi.addDiscoveryFallback(this, recent, label, onExplore = {
                    startActivity(Intent(this, ShiftInViewAdvancedSearchActivity::class.java).putExtra("query", label))
                }, onFollow = { toggleFollow() })
            } else {
                rows.take(3).forEach { row ->
                    val card = ShiftInViewUi.clusterCard(this, row)
                    card.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", row.cluster.id)) }
                    ShiftInViewUi.addCard(recent, card, this)
                }
                body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Sources covering this", "Bu konuyu takip eden kaynaklar")))
                body.addView(sources)
                rows.mapNotNull { it.canonical }.distinctBy { it.sourceName.lowercase() }.take(5).forEach { article ->
                    val sourceCard = ShiftInViewUi.sectionCard(this, article.sourceName, listOf(article.sourceType, article.sourceCountry).filter(String::isNotBlank).joinToString(" • "))
                    sourceCard.addView(ShiftInViewLivingUi.sourceMark(this, article.sourceName), 0, LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 40), ShiftInViewUi.dp(this, 40)))
                    sourceCard.setOnClickListener { startActivity(Intent(this, ShiftInViewSourcePanelActivity::class.java).putExtra("articleId", article.id)) }
                    ShiftInViewUi.addCard(sources, sourceCard, this)
                }
            }
        }

        val people = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "People on this topic", "Bu konudaki kişiler")))
        body.addView(people)
        ShiftInViewSocialRepository.loadProfilesForInterest(label) { profiles ->
            if (profiles.isEmpty()) {
                people.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "Profiles will appear here as public contributions grow.", "Herkese açık katkılar arttıkça ilgili profiller burada görünecek."), true))
            } else profiles.take(5).forEach { profile ->
                val card = ShiftInViewUi.sectionCard(this, profile.displayName, "@${profile.handle} • ${profile.role}")
                card.addView(ShiftInViewUi.readerAvatar(this, profile.displayName, profile.avatarUrl, 48, profile.selectedFrameId), 0, LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 48), ShiftInViewUi.dp(this, 48)))
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                ShiftInViewUi.addCard(people, card, this)
            }
        }
    }

    private fun openCatchUp() {
        startActivity(
            Intent(this, ShiftInViewCatchUpActivity::class.java)
                .putExtra("type", type)
                .putExtra("label", label)
        )
    }

    private fun addAdditionalContext() {
        val secondary = ShiftInViewUi.sectionCard(
            this,
            "Additional context",
            "Secondary context, shown only when evidence-backed data exists."
        )
        secondary.addView(
            ShiftInViewUi.quietButton(this, "Signal history") {
                startActivity(Intent(this, ShiftInViewSignalHistoryActivity::class.java).putExtra("type", type).putExtra("label", label))
            }
        )
        secondary.addView(
            ShiftInViewUi.quietButton(this, "Explore technology ecosystem") {
                startActivity(
                    Intent(this, ShiftInViewEcosystemActivity::class.java)
                        .putExtra("label", label)
                )
            }
        )
        ShiftInViewFinalQualityRepository.loadEntityMarketContext(label) { rows ->
            if (rows.isNotEmpty()) {
                secondary.addView(
                    ShiftInViewUi.quietButton(this, "Market context") {
                        startActivity(
                            Intent(this, ShiftInViewMarketContextActivity::class.java)
                                .putExtra("label", label)
                        )
                    }
                )
            }
        }
        ShiftInViewUi.addCard(body, secondary, this)
    }

    private fun renderDevelopments() {
        ShiftInViewContentRepository.loadEntityClusters(type, label) { rows ->
            if (rows.isEmpty()) {
                body.addView(
                    ShiftInViewUi.emptyState(
                        this,
                        "No developments yet",
                        "Only materially distinct developments appear here.",
                        ShiftInViewProductCopy.text(this, "Explore related", "İlgili olanları keşfet")
                    ) { startActivity(Intent(this, ShiftInViewAdvancedSearchActivity::class.java).putExtra("query", label)) }
                )
            } else {
                rows.forEach { row ->
                    ShiftInViewUi.addCard(body, ShiftInViewUi.clusterCard(this, row), this)
                }
            }
        }
    }

    private fun renderTimeline() {
        ShiftInViewContentRepository.loadTimeline(type, label) { rows ->
            if (rows.isEmpty()) {
                body.addView(
                    ShiftInViewUi.emptyState(
                        this,
                        "Timeline is still forming",
                        "The timeline builds as evidence-backed developments accumulate."
                    )
                )
            } else {
                rows.take(40).forEach { event ->
                    ShiftInViewUi.addCard(
                        body,
                        ShiftInViewUi.metricCard(
                            this,
                            ShiftInViewI18n.eventType(this, event.eventType),
                            event.title,
                            event.sourceName
                        ) {
                            startActivity(
                                Intent(this, ShiftInViewArticleDetailActivity::class.java)
                                    .putExtra("articleId", event.articleId)
                            )
                        },
                        this
                    )
                }
            }
        }
    }

    private companion object {
        const val TAB_OVERVIEW = "overview"
        const val TAB_DEVELOPMENTS = "developments"
        const val TAB_TIMELINE = "timeline"
    }
}
