package com.shiftinview.app

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment

/** Top-level Create hub. Creation stays anchored to a real development. */
class ShiftInViewCreateFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val activity = requireActivity()
        val (root, body) = ShiftInViewUi.screen(
            activity,
            "Create",
            if (ShiftInViewExperience.isGuided(activity))
                ShiftInViewProductCopy.text(activity, "Choose something you read, then decide what you want to do with it.", "Okuduğun bir gelişmeyi seç, sonra onunla ne yapmak istediğine karar ver.")
            else "Start from a development: discuss it, share it, organize it or turn it into something to watch."
        )

        if (ShiftInViewAccountAccess.isGuest()) {
            val guest = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Create when you are ready", "Hazır olduğunda katkı yap"),
                ShiftInViewProductCopy.text(activity,
                    "Guest mode keeps reading friction low. Public posts, comments and shared research use a persistent account so people know who they are talking with.",
                    "Misafir modu okumayı kolay tutar. Herkese açık post, yorum ve ortak araştırmada insanların kiminle konuştuğunu bilmesi için kalıcı hesap gerekir.")
            )
            guest.addView(ShiftInViewUi.primaryButton(activity, ShiftInViewProductCopy.text(activity, "Create account without losing guest saves", "Misafir kayıtlarını kaybetmeden hesap oluştur")) {
                startActivity(Intent(activity, ShiftInViewAuthActivity::class.java).putExtra("upgradeGuest", true))
            })
            ShiftInViewUi.addCard(body, guest, activity)
        }

        val hero = ShiftInViewUi.sectionCard(
            activity,
            "Create with context",
            "ShiftInView does not use a blank social-post composer. Every public contribution stays connected to the development that gave it meaning."
        )
        val heroArt = ShiftInViewArtworkView(activity).apply { bind("AI technology community", "Create", "Create with context") }
        hero.addView(heroArt, 0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(activity, 132)).apply {
            bottomMargin = ShiftInViewUi.dp(activity, 12)
        })
        ShiftInViewUi.addCard(body, hero, activity)

        body.addView(ShiftInViewUi.section(activity, "Create independently"))
        val independent = ShiftInViewUi.sectionCard(
            activity,
            "Technology signal",
            "Create a structured reader signal with a source URL, time horizon, expected impact and opportunity/risk. Reader signals stay separate from verified ShiftInView evidence."
        )
        independent.setOnClickListener {
            ShiftInViewAccountAccess.requireMember(activity, ShiftInViewProductCopy.text(activity,
                "Technology Signals are public contributions tied to your identity.",
                "Technology Signal herkese açık ve kimliğine bağlı bir katkıdır.")) {
                startActivity(Intent(activity, ShiftInViewSignalComposerActivity::class.java))
            }
        }
        independent.addView(ShiftInViewUi.quietButton(activity, "Open my reader signals") {
            startActivity(Intent(activity, ShiftInViewReaderSignalsActivity::class.java))
        })
        ShiftInViewUi.addCard(body, independent, activity)

        body.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Open drafts", "Taslakları aç")) {
            startActivity(Intent(activity, ShiftInViewDraftsActivity::class.java))
        })

        body.addView(ShiftInViewUi.section(activity, "Choose a recent development"))
        val recentHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        body.addView(recentHost)
        ShiftInViewLibraryRepository.loadRecent { rows ->
            recentHost.removeAllViews()
            val visible = rows.take(6)
            if (visible.isEmpty()) {
                recentHost.addView(ShiftInViewUi.emptyState(activity, "No recent developments", "Open a development first, then come back here to discuss or share it."))
            } else visible.forEach { item ->
                val card = ShiftInViewUi.sectionCard(activity, ShiftInViewDevelopmentPresentation.title(activity, item), ShiftInViewI18n.eventType(activity, item.eventType))
                card.addView(ShiftInViewArtworkView(activity).apply {
                    bind(item.topics.firstOrNull() ?: item.entities.firstOrNull(), item.eventType, item.title)
                }, 0, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ShiftInViewUi.dp(activity, 124)).apply {
                    bottomMargin = ShiftInViewUi.dp(activity, 10)
                })
                val tags = ShiftInViewTags.typed(item.topics, item.entities, item.eventType, max = 5)
                if (tags.isNotEmpty()) card.addView(ShiftInViewUi.typedTagStrip(activity, tags))
                val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                actions.addView(ShiftInViewUi.quietButton(activity, "Discuss") {
                    ShiftInViewAccountAccess.requireMember(activity, ShiftInViewProductCopy.text(activity, "Public discussion uses a persistent reader identity.", "Herkese açık tartışma kalıcı bir okuyucu kimliği kullanır.")) {
                        startActivity(Intent(activity, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", item.clusterId))
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(ShiftInViewUi.quietButton(activity, "Share") {
                    ShiftInViewAccountAccess.requireMember(activity, ShiftInViewProductCopy.text(activity, "Profile sharing uses a persistent reader identity.", "Profilde paylaşım kalıcı bir okuyucu kimliği kullanır.")) {
                        startActivity(Intent(activity, ShiftInViewShareToProfileActivity::class.java).putExtra("clusterId", item.clusterId))
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f))
                actions.addView(ShiftInViewUi.quietButton(activity, "Collection") {
                    startActivity(Intent(activity, ShiftInViewCollectionPickerActivity::class.java).putExtra("clusterId", item.clusterId))
                }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(actions)
                ShiftInViewUi.addCard(recentHost, card, activity)
            }
        }

        body.addView(ShiftInViewUi.section(activity, "Organize & watch"))
        val tools = listOf(
            Triple("New collection", "Private, public or shared knowledge sets.", Intent(activity, ShiftInViewLibraryActivity::class.java).putExtra("openMode", "collections")),
            Triple("Create watchlist", "Keep a focused feed around selected topics and entities.", Intent(activity, ShiftInViewWatchlistsActivity::class.java)),
            Triple("Ask a watch question", "Track evidence that supports, challenges or adds context to a question.", Intent(activity, ShiftInViewWatchQuestionActivity::class.java)),
            Triple("Open saved", "Return to your private Library, notes and saved view modes.", Intent(activity, ShiftInViewLibraryActivity::class.java)),
        )
        tools.forEach { (title, subtitle, intent) ->
            val card = ShiftInViewUi.sectionCard(activity, title, subtitle)
            card.setOnClickListener { startActivity(intent) }
            ShiftInViewUi.addCard(body, card, activity)
        }
        return root
    }
}

/** Reader/community layer. Social activity is intentionally separate from evidence quality. */
class ShiftInViewCommunityFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val activity = requireActivity()
        val (root, body) = ShiftInViewUi.screen(
            activity,
            "Community",
            "See what readers are discussing and sharing without turning popularity into evidence."
        )

        val rule = ShiftInViewUi.sectionCard(
            activity,
            "Community ≠ Signal",
            "Likes, comments, shares and reader assessments are social context. They never increase or decrease ShiftInView Signal Score."
        )
        rule.addView(ShiftInViewUi.pill(activity, "Social layer", "accent"))
        ShiftInViewUi.addCard(body, rule, activity)

        val contribution = ShiftInViewUi.sectionCard(
            activity,
            ShiftInViewProductCopy.text(activity, "Contribute, don’t just react", "Sadece tepki verme, katkı yap"),
            ShiftInViewProductCopy.text(
                activity,
                "Discuss a development, ask for evidence, or move a question into a Research Room when it deserves deeper work.",
                "Bir gelişmeyi tartış, kanıt iste veya daha derin çalışma gerekiyorsa soruyu Research Room'a taşı.",
            ),
        )
        val contributionActions = ShiftInViewUi.actionRow(activity)
        contributionActions.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Choose a development", "Gelişme seç")) {
            startActivity(Intent(activity, ShiftInViewMainActivity::class.java).putExtra("tab", "today"))
        }, ShiftInViewUi.actionItemParams(activity))
        contributionActions.addView(ShiftInViewUi.quietButton(activity, "Research Rooms") {
            ShiftInViewAccountAccess.requireMember(activity, ShiftInViewProductCopy.text(activity, "Shared Research Rooms use a persistent account.", "Ortak Research Room'lar kalıcı hesap kullanır.")) {
                startActivity(Intent(activity, ShiftInViewResearchRoomsActivity::class.java))
            }
        }, ShiftInViewUi.actionItemParams(activity))
        contribution.addView(contributionActions)
        ShiftInViewUi.addCard(body, contribution, activity)

        val curatorHeader = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        curatorHeader.addView(ShiftInViewUi.section(activity, ShiftInViewProductCopy.text(activity, "Curators worth following", "Takip etmeye değer uzmanlar")), LinearLayout.LayoutParams(0, -2, 1f))
        curatorHeader.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "See spotlights", "Öne çıkanları gör")) {
            startActivity(Intent(activity, ShiftInViewContributorSpotlightsActivity::class.java))
        })
        body.addView(curatorHeader)
        val curatorStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(curatorStrip) })
        ShiftInViewSocialRepository.loadVerifiedExperts { experts ->
            curatorStrip.removeAllViews()
            experts.take(6).forEach { profile ->
                val card = ShiftInViewUi.identityCard(activity, profile.displayName, buildString {
                    if (profile.handle.isNotBlank()) append("@${profile.handle}")
                    if (profile.expertiseAreas.isNotEmpty()) append(" · ${profile.expertiseAreas.take(2).joinToString(" · ")}")
                })
                card.setOnClickListener { startActivity(Intent(activity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                curatorStrip.addView(card, LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 260), LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = ShiftInViewUi.dp(activity, 10) })
            }
        }

        body.addView(ShiftInViewUi.section(activity, "Topics gaining attention"))
        val topicStrip = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            addView(topicStrip)
        })

        body.addView(ShiftInViewUi.section(activity, "Reader technology signals"))
        val readerSignals = ShiftInViewUi.sectionCard(
            activity,
            "Independent reader signals",
            "Create or discover structured technology signals with source, time horizon, expected impact and opportunity/risk. Reader popularity never changes evidence quality."
        )
        readerSignals.addView(ShiftInViewUi.primaryButton(activity, "Open reader signals") {
            startActivity(Intent(activity, ShiftInViewReaderSignalsActivity::class.java))
        })
        ShiftInViewUi.addCard(body, readerSignals, activity)

        body.addView(ShiftInViewUi.section(activity, "Active discussions"))
        val shares = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        body.addView(shares)

        body.addView(ShiftInViewUi.section(activity, "Live & upcoming"))
        val upcoming = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        body.addView(upcoming)

        body.addView(ShiftInViewUi.section(activity, "Readers"))
        body.addView(ShiftInViewUi.quietButton(activity, "Find people") {
            startActivity(Intent(activity, ShiftInViewCommunityActivity::class.java))
        })

        ShiftInViewContentRepository.loadTrends { rows ->
            topicStrip.removeAllViews()
            if (rows.isEmpty()) {
                topicStrip.addView(ShiftInViewUi.bodyText(activity, "No community topics yet.", true))
            } else rows.take(8).forEach { trend ->
                val card = ShiftInViewUi.sectionCard(activity, trend.displayName, if (trend.momentum >= 1.15) "Rising" else "Active")
                card.addView(ShiftInViewArtworkView(activity).apply { bind(trend.displayName, "Trend", trend.displayName) }, 0,
                    LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 210), ShiftInViewUi.dp(activity, 110)).apply { bottomMargin = ShiftInViewUi.dp(activity, 8) })
                card.addView(ShiftInViewUi.bodyText(activity, "${trend.sourceDiversity} sources • ${trend.current7d} recent signals", true))
                card.setOnClickListener { ShiftInViewTags.open(activity, trend.displayName) }
                topicStrip.addView(card, LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 242), LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = ShiftInViewUi.dp(activity, 12)
                })
            }

            upcoming.removeAllViews()
            rows.take(5).forEach { trend ->
                val direction = if (trend.momentum >= 1.15) "Rising" else "Active"
                val card = ShiftInViewUi.sectionCard(activity, trend.displayName, "$direction • ${trend.sourceDiversity} sources")
                card.addView(ShiftInViewUi.pill(activity, if (trend.momentum >= 1.15) "Momentum up" else "Ongoing", if (trend.momentum >= 1.15) "positive" else "neutral"))
                if (trend.explanation.isNotBlank()) card.addView(ShiftInViewUi.bodyText(activity, trend.explanation, true))
                card.setOnClickListener { ShiftInViewTags.open(activity, trend.displayName) }
                ShiftInViewUi.addCard(upcoming, card, activity)
            }
        }

        ShiftInViewSocialRepository.loadRecentPublicShares(30) { rows ->
            shares.removeAllViews()
            if (rows.isEmpty()) {
                shares.addView(ShiftInViewUi.emptyState(activity, "No public shares yet", "Reader shares and discussions will appear here."))
                return@loadRecentPublicShares
            }
            rows.take(12).forEach { share ->
                ShiftInViewUi.addCard(shares, ShiftInViewSocialCard.build(activity, share), activity)
            }
        }
        return root
    }
}
