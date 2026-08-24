package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout

/** Reader discovery surface. Social activity stays separate from evidence quality. */
class ShiftInViewCommunityActivity : Activity() {
    private lateinit var people: LinearLayout
    private lateinit var topics: LinearLayout
    private lateinit var shares: LinearLayout
    private val handler = Handler(Looper.getMainLooper())
    private var pendingSearch: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ShiftInViewAdaptiveHome.record(this, "community")
        val (root, body) = ShiftInViewUi.detailScreen(
            this,
            "Community",
            "Follow reader conversations and public shares without mixing popularity into Signal Score."
        )
        val rule = ShiftInViewUi.sectionCard(
            this,
            "Community ≠ Signal",
            "Likes, comments, shares and reader assessments are social context. They never increase or decrease ShiftInView Signal Score."
        )
        rule.addView(ShiftInViewUi.pill(this, "Social layer", "accent"))
        ShiftInViewUi.addCard(body, rule, this)

        body.addView(ShiftInViewUi.section(this, "Find people"))
        val search = EditText(this).apply {
            hint = ShiftInViewI18n.t(this@ShiftInViewCommunityActivity, "Search people with @handle")
            minHeight = ShiftInViewUi.dp(this@ShiftInViewCommunityActivity, 48)
            maxLines = 1
        }
        people = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(search)
        body.addView(people)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                pendingSearch?.let(handler::removeCallbacks)
                val query = s?.toString().orEmpty().trim()
                people.removeAllViews()
                if (query.removePrefix("@").length < 2) return
                val task = Runnable {
                    ShiftInViewSocialRepository.searchProfiles(query) { rows ->
                        people.removeAllViews()
                        rows.forEach { profile ->
                            val subtitle = buildString {
                                if (profile.handle.isNotBlank()) append("@${profile.handle}")
                                if (profile.role.isNotBlank()) { if (isNotBlank()) append(" • "); append(profile.role) }
                            }
                            val card = ShiftInViewUi.sectionCard(this@ShiftInViewCommunityActivity, profile.displayName, subtitle)
                            val row = LinearLayout(this@ShiftInViewCommunityActivity).apply { orientation = LinearLayout.HORIZONTAL }
                            row.addView(ShiftInViewUi.readerAvatar(this@ShiftInViewCommunityActivity, profile.displayName, profile.avatarUrl, 56, profile.selectedFrameId, profile.dailyThought.isNotBlank()), LinearLayout.LayoutParams(ShiftInViewUi.dp(this@ShiftInViewCommunityActivity, 56), ShiftInViewUi.dp(this@ShiftInViewCommunityActivity, 56)))
                            row.addView(ShiftInViewUi.bodyText(this@ShiftInViewCommunityActivity, profile.bio.ifBlank { ShiftInViewI18n.t(this@ShiftInViewCommunityActivity, "Technology reader") }, true), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                            card.addView(row)
                            if (profile.dailyThought.isNotBlank()) {
                                card.addView(ShiftInViewUi.bodyText(this@ShiftInViewCommunityActivity, ShiftInViewProductCopy.text(
                                    this@ShiftInViewCommunityActivity,
                                    "24h Lens · ${profile.dailyThought.take(90)}",
                                    "24 Saatlik Bakış · ${profile.dailyThought.take(90)}"
                                ), true))
                            }
                            card.setOnClickListener { startActivity(Intent(this@ShiftInViewCommunityActivity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid)) }
                            ShiftInViewUi.addCard(people, card, this@ShiftInViewCommunityActivity)
                        }
                    }
                }
                pendingSearch = task
                handler.postDelayed(task, 300L)
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        body.addView(ShiftInViewUi.section(this, "Topics gaining attention"))
        topics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        body.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(topics) })

        body.addView(ShiftInViewUi.section(this, "Recent public shares"))
        shares = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(shares)
        finishShiftScreen(root)
        load()
    }

    override fun onDestroy() {
        pendingSearch?.let(handler::removeCallbacks)
        super.onDestroy()
    }

    private fun load() {
        topics.removeAllViews()
        ShiftInViewContentRepository.loadTrends { rows ->
            if (rows.isEmpty()) {
                topics.addView(ShiftInViewUi.bodyText(this, "No community topics yet.", true))
            } else rows.take(8).forEach { trend ->
                val card = ShiftInViewUi.sectionCard(this, trend.displayName, ShiftInViewI18n.status(this, trend.status))
                card.addView(ShiftInViewArtworkView(this).apply { bind(trend.displayName, "Trend", trend.displayName) }, 0,
                    LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 190), ShiftInViewUi.dp(this, 100)).apply { bottomMargin = ShiftInViewUi.dp(this@ShiftInViewCommunityActivity, 8) })
                card.setOnClickListener { ShiftInViewTags.open(this, "topic", trend.displayName) }
                topics.addView(card, LinearLayout.LayoutParams(ShiftInViewUi.dp(this, 220), LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = ShiftInViewUi.dp(this@ShiftInViewCommunityActivity, 10) })
            }
        }

        shares.removeAllViews()
        ShiftInViewSocialRepository.loadRecentPublicShares(30) { rows ->
            if (rows.isEmpty()) {
                shares.addView(ShiftInViewUi.bodyText(this, "No public shares yet.", true))
                return@loadRecentPublicShares
            }
            rows.forEach { share -> ShiftInViewUi.addCard(shares, ShiftInViewSocialCard.build(this, share), this) }
        }
    }
}
