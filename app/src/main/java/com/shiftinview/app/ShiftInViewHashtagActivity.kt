package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout

/** Dedicated hashtag destination. It bridges literal #tags with topic/entity intelligence. */
class ShiftInViewHashtagActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = intent.getStringExtra("label").orEmpty().removePrefix("#").trim()
        val preferredType = intent.getStringExtra("type").orEmpty().takeIf { it == "topic" || it == "entity" }
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            if (label.isBlank()) "Hashtag" else "#$label",
            ShiftInViewI18n.t(this, "Developments, topics, entities and reader discussion connected to this tag."),
        )
        finishShiftScreen(root)
        if (label.isBlank()) return

        body.addView(ShiftInViewLivingUi.topicHero(this, "#$label", preferredType ?: "topic"))
        val related = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val people = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val destinations = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val community = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(destinations)
        body.addView(ShiftInViewUi.section(this, "Developments"))
        body.addView(results)
        body.addView(ShiftInViewUi.section(this, "Community posts"))
        body.addView(community)
        body.addView(ShiftInViewUi.section(this, "Related topics & entities"))
        body.addView(related)
        body.addView(ShiftInViewUi.section(this, "People talking about this"))
        body.addView(people)

        ShiftInViewProductRepository.searchChecked(label) { load ->
            destinations.removeAllViews()
            results.removeAllViews()
            preferredType?.let { type ->
                destinations.addView(ShiftInViewUi.button(this, if (type == "entity") "Open entity intelligence" else "Open topic intelligence") {
                    startActivity(Intent(this, ShiftInViewEntityPageActivity::class.java).putExtra("type", type).putExtra("label", label))
                })
            }
            val exact = load.suggestions.filter { it.label.equals(label, true) && (preferredType == null || it.type == preferredType) }
            exact.distinctBy { it.type.lowercase() }.forEach { suggestion ->
                destinations.addView(ShiftInViewUi.quietButton(this, "Open ${suggestion.type}: ${suggestion.label}") {
                    startActivity(Intent(this, ShiftInViewEntityPageActivity::class.java)
                        .putExtra("type", suggestion.type)
                        .putExtra("label", suggestion.label))
                })
            }
            load.suggestions.filterNot { it.label.equals(label, true) }.distinctBy { it.type.lowercase() + ":" + it.label.lowercase() }.take(8).forEach { suggestion ->
                related.addView(ShiftInViewUi.quietButton(this, "${suggestion.type.replaceFirstChar(Char::uppercase)} · ${suggestion.label}") {
                    startActivity(Intent(this, ShiftInViewEntityPageActivity::class.java).putExtra("type", suggestion.type).putExtra("label", suggestion.label))
                })
            }
            load.rows.take(30).forEach { row ->
                val card = ShiftInViewUi.clusterCard(this, row)
                card.setOnClickListener {
                    startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", row.cluster.id))
                }
                ShiftInViewUi.addCard(results, card, this)
            }
            if (load.rows.isEmpty()) {
                results.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No matching developments found."), true))
                ShiftInViewLivingUi.addDiscoveryFallback(this, results, label, onExplore = {
                    startActivity(Intent(this, ShiftInViewAdvancedSearchActivity::class.java).putExtra("query", label))
                })
            }
            if (related.childCount == 0) {
                ShiftInViewContentRepository.loadTrends { trends ->
                    trends.filterNot { it.displayName.equals(label, true) }.take(6).forEach { trend ->
                        related.addView(ShiftInViewUi.quietButton(this, trend.displayName) {
                            startActivity(Intent(this, ShiftInViewEntityPageActivity::class.java).putExtra("type", "topic").putExtra("label", trend.displayName))
                        })
                    }
                }
            }
        }

        ShiftInViewSocialRepository.loadProfilesForInterest(label) { profiles ->
            people.removeAllViews()
            if (profiles.isEmpty()) people.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "No public profiles strongly match this topic yet.", "Bu konuyla güçlü biçimde eşleşen herkese açık profil henüz yok."), true))
            profiles.take(6).forEach { profile ->
                val row = ShiftInViewUi.sectionCard(this, profile.displayName, "@${profile.handle} • ${profile.role}")
                row.addView(ShiftInViewUi.readerAvatar(this, profile.displayName, profile.avatarUrl, 48, profile.selectedFrameId), 0, LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 48), ShiftInViewUi.dp(this, 48)))
                row.setOnClickListener { startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                ShiftInViewUi.addCard(people, row, this)
            }
        }

        ShiftInViewSocialRepository.loadSharesForHashtag(label) { shares ->
            community.removeAllViews()
            if (shares.isEmpty()) {
                community.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No public posts use this hashtag yet."), true))
                community.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Start the first discussion", "İlk tartışmayı başlat")) {
                    startActivity(Intent(this, ShiftInViewCommunityActivity::class.java))
                })
            }
            shares.take(30).forEach { share ->
                val card = ShiftInViewUi.sectionCard(this, share.authorName, "@${share.authorHandle} • ${share.format}")
                card.addView(ShiftInViewRichText.view(this, share.note, share.mentionHandles, share.mentionUids))
                card.setOnClickListener { startActivity(Intent(this, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", share.clusterId)) }
                ShiftInViewUi.addCard(community, card, this)
            }
        }
    }
}
