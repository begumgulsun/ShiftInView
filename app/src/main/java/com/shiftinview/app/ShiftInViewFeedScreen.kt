package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.appbar.MaterialToolbar

class ShiftInViewFeedScreen(
    private val activity: Activity,
    title: String,
    subtitle: String,
    onOpen: (ShiftInViewRankedCluster) -> Unit,
    onMore: (ShiftInViewRankedCluster) -> Unit,
    onLess: (ShiftInViewRankedCluster) -> Unit,
    private val onRetry: () -> Unit,
    private val onRefresh: () -> Unit,
    private val onLoadMore: () -> Unit,
    private val onCatchUp: (() -> Unit)? = null,
    private val showBriefing: Boolean = false,
    private val onFollowing: (() -> Unit)? = null,
    private val onForesight: (() -> Unit)? = null,
    private val onNotifications: (() -> Unit)? = null,
    private val showBack: Boolean = false,
) {
    val root = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(ShiftInViewUi.backgroundColor(activity))
    }

    val adapter = ShiftInViewClusterRecyclerAdapter(onOpen, onMore, onLess)

    private val briefingHost = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(ShiftInViewUi.dp(activity, 12), 0, ShiftInViewUi.dp(activity, 12), ShiftInViewUi.dp(activity, 4))
    }

    private val attentionHost = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(ShiftInViewUi.dp(activity, 12), ShiftInViewUi.dp(activity, 6), ShiftInViewUi.dp(activity, 12), 0)
    }
    private val continueHost = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(ShiftInViewUi.dp(activity, 12), 0, ShiftInViewUi.dp(activity, 12), 0)
    }
    private val readerSharesHost = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
        setPadding(ShiftInViewUi.dp(activity, 12), 0, ShiftInViewUi.dp(activity, 12), 0)
    }
    private val privateReadingHost = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        setPadding(ShiftInViewUi.dp(activity, 16), ShiftInViewUi.dp(activity, 6), ShiftInViewUi.dp(activity, 16), ShiftInViewUi.dp(activity, 6))
    }
    private val statusHost = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        visibility = View.GONE
        setPadding(
            ShiftInViewUi.dp(activity, 16),
            ShiftInViewUi.dp(activity, 8),
            ShiftInViewUi.dp(activity, 16),
            ShiftInViewUi.dp(activity, 8),
        )
    }
    private val statusProgress = ProgressBar(activity).apply {
        isIndeterminate = true
        visibility = View.GONE
    }
    private val statusText = TextView(activity).apply {
        textSize = 13f
        setTextColor(ShiftInViewUi.textColor(activity))
    }
    private val stateHost = FrameLayout(activity)
    private val swipeRefresh = SwipeRefreshLayout(activity).apply {
        setOnRefreshListener { onRefresh.invoke() }
    }
    private val skeletons = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(14, 18, 14, 0)
    }
    private val empty = ShiftInViewUi.emptyState(
        activity = activity,
        title = "Nothing new yet",
        detail = "Only material developments appear here; repeated coverage is collapsed."
    )
    private val error = ShiftInViewUi.emptyState(
        activity = activity,
        title = "Couldn’t load developments",
        detail = "Your feed is intact. Check the connection and try again.",
        action = "Try again",
        onAction = onRetry
    )
    private val recycler = RecyclerView(activity).apply {
        layoutManager = LinearLayoutManager(activity)
        adapter = this@ShiftInViewFeedScreen.adapter
        itemAnimator = null
        clipToPadding = false
        setPadding(0, ShiftInViewUi.dp(activity, 8), 0, ShiftInViewUi.dp(activity, 24))
        contentDescription = title
    }

    init {
        val toolbar = MaterialToolbar(activity).apply {
            this.title = "ShiftInView"
            this.subtitle = ""
            setBackgroundColor(ShiftInViewUi.backgroundColor(activity))
            if (showBack) {
                setNavigationIcon(android.R.drawable.ic_media_previous)
                navigationContentDescription = ShiftInViewI18n.t(activity, "Back")
                setNavigationOnClickListener { activity.finish() }
            }
            val refreshTitle = ShiftInViewI18n.t(activity, "Refresh")
            if (onFollowing != null) menu.add(0, 9101, 0, ShiftInViewI18n.t(activity, "Following")).apply {
                setIcon(R.drawable.ic_shiftinview_following); setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
            }
            if (onForesight != null) menu.add(0, 9102, 1, ShiftInViewI18n.t(activity, "Foresight")).apply {
                setIcon(R.drawable.ic_shiftinview_foresight); setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
            }
            if (onNotifications != null) menu.add(0, 9103, 2, ShiftInViewI18n.t(activity, "Notifications")).apply {
                setIcon(R.drawable.ic_shiftinview_notifications); setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
            }
            menu.add(0, 9104, 3, refreshTitle).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            if (onCatchUp != null) menu.add(0, 9105, 4, ShiftInViewI18n.t(activity, "Catch me up")).setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_NEVER)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    9101 -> { onFollowing?.invoke(); true }
                    9102 -> { onForesight?.invoke(); true }
                    9103 -> { onNotifications?.invoke(); true }
                    9104 -> { onRefresh.invoke(); true }
                    9105 -> { onCatchUp?.invoke(); true }
                    else -> false
                }
            }
        }
        root.addView(
            toolbar,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        root.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                ShiftInViewUi.dp(activity, 16),
                ShiftInViewUi.dp(activity, 8),
                ShiftInViewUi.dp(activity, 16),
                ShiftInViewUi.dp(activity, 10),
            )
            addView(TextView(activity).apply {
                text = title
                textSize = 24f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(ShiftInViewUi.textColor(activity))
            })
            addView(TextView(activity).apply {
                text = subtitle
                textSize = 13f
                setTextColor(ShiftInViewUi.mutedColor(activity))
                setLineSpacing(0f, 1.12f)
            })
        }, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(briefingHost, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(attentionHost, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(continueHost, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(readerSharesHost, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(privateReadingHost, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        statusHost.addView(
            statusProgress,
            LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 24), ShiftInViewUi.dp(activity, 24)).apply {
                marginEnd = ShiftInViewUi.dp(activity, 8)
            }
        )
        statusHost.addView(statusText, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(statusHost, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0) return
                val manager = recyclerView.layoutManager as? LinearLayoutManager ?: return
                val lastVisible = manager.findLastVisibleItemPosition()
                val count = adapter.itemCount
                if (count > 0 && lastVisible >= count - 5) onLoadMore.invoke()
            }
        })

        repeat(4) {
            ShiftInViewUi.addCard(skeletons, ShiftInViewUi.skeletonCard(activity), activity)
        }
        stateHost.addView(recycler, FrameLayout.LayoutParams(-1, -1))
        stateHost.addView(skeletons, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        stateHost.addView(empty, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        stateHost.addView(error, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        swipeRefresh.setOnChildScrollUpCallback { _, _ -> recycler.canScrollVertically(-1) }
        swipeRefresh.addView(stateHost, ViewGroup.LayoutParams(-1, -1))
        root.addView(swipeRefresh, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    fun showAttention(items: List<ShiftInViewAttentionItem>, onOpen: (String) -> Unit) {
        attentionHost.removeAllViews()
        if (items.isEmpty()) {
            attentionHost.visibility = View.GONE
            return
        }
        attentionHost.visibility = View.VISIBLE
        attentionHost.addView(ShiftInViewUi.section(activity, "Needs your attention"))
        items.take(4).forEach { item ->
            val card = ShiftInViewUi.sectionCard(activity, item.title, ShiftInViewI18n.t(activity, item.reason))
            card.setOnClickListener { onOpen(item.clusterId) }
            ShiftInViewUi.addCard(attentionHost, card, activity)
        }
    }

    fun showContinue(item: ShiftInViewLibraryItem?, onOpen: (String) -> Unit) {
        continueHost.removeAllViews()
        if (item == null) {
            continueHost.visibility = View.GONE
            return
        }
        continueHost.visibility = View.VISIBLE
        continueHost.addView(
            ShiftInViewUi.quietButton(
                activity,
                ShiftInViewI18n.t(activity, "Continue where you left off") + " · " + ShiftInViewDevelopmentPresentation.title(activity, item),
            ) { onOpen(item.clusterId) }
        )
    }

    fun showReaderShares(rows: List<ShiftInViewPublicShare>, onOpen: (String) -> Unit) {
        readerSharesHost.removeAllViews()
        val share = rows.firstOrNull()
        if (share == null) {
            readerSharesHost.visibility = View.GONE
            return
        }
        readerSharesHost.visibility = View.VISIBLE
        val identity = if (share.authorHandle.isNotBlank()) "@${share.authorHandle}" else share.authorName
        val subtitle = buildString {
            append(ShiftInViewI18n.t(activity, "Shared by"))
            append(" ").append(identity).append(" · ").append(share.title)
            if (share.note.isNotBlank()) append(" · ").append(share.note.take(100))
        }
        val card = ShiftInViewUi.sectionCard(activity, "From readers you follow", subtitle)
        card.setOnClickListener { onOpen(share.clusterId) }
        ShiftInViewUi.addCard(readerSharesHost, card, activity)
    }

    private fun renderBriefing(rows: List<ShiftInViewRankedCluster>) {
        briefingHost.removeAllViews()
        if (!showBriefing || rows.isEmpty()) {
            briefingHost.visibility = View.GONE
            return
        }
        briefingHost.visibility = View.VISIBLE

        briefingHost.addView(TextView(activity).apply {
            text = ShiftInViewProductCopy.text(activity, "Today at a glance", "Bugün bir bakışta")
            textSize = 25f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(ShiftInViewUi.textColor(activity))
            setPadding(0, ShiftInViewUi.dp(activity, 10), 0, 0)
        })
        briefingHost.addView(TextView(activity).apply {
            val date = java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale.getDefault()).format(java.util.Date())
            text = date
            textSize = 13.5f
            setTextColor(ShiftInViewUi.mutedColor(activity))
            setPadding(0, ShiftInViewUi.dp(activity, 2), 0, ShiftInViewUi.dp(activity, 10))
        })

        if (ShiftInViewFirstValueCoach.shouldShow(activity)) {
            val coach = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "What ShiftInView does differently", "ShiftInView neyi farklı yapıyor?"),
                ShiftInViewProductCopy.text(
                    activity,
                    "One development, multiple sources. See what changed, why it matters and whether independent evidence supports it—without turning popularity into truth.",
                    "Tek gelişme, birden fazla kaynak. Ne değiştiğini, neden önemli olduğunu ve bağımsız kanıtların destekleyip desteklemediğini gör; popülerliği doğrulukla karıştırmadan.",
                ),
            )
            val actions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            actions.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "How it works", "Nasıl çalışır?")) {
                activity.startActivity(Intent(activity, ShiftInViewWalkthroughActivity::class.java))
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            actions.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Got it", "Anladım")) {
                ShiftInViewFirstValueCoach.dismiss(activity)
                coach.visibility = View.GONE
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            coach.addView(actions)
            ShiftInViewUi.addCard(briefingHost, coach, activity)
        }

        if (ShiftInViewExperience.isGuided(activity) && ShiftInViewExperience.guidedTips(activity)) {
            val guide = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Step by step", "Adım adım"),
                ShiftInViewProductCopy.text(activity,
                    "1. Open a development.  2. Read the short explanation.  3. Save or follow it if you want ShiftInView to remember what matters to you.",
                    "1. Bir gelişmeyi aç.  2. Kısa açıklamayı oku.  3. Önemliyse Kaydet veya Takip et; ShiftInView senin için neyin önemli olduğunu hatırlasın."),
            )
            val guideActions = ShiftInViewUi.actionRow(activity)
            guideActions.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Show me how", "Bana göster")) {
                activity.startActivity(Intent(activity, ShiftInViewWalkthroughActivity::class.java))
            }, ShiftInViewUi.actionItemParams(activity))
            guideActions.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "I know this now", "Artık biliyorum")) {
                ShiftInViewExperience.setGuidedTips(activity, false)
                guide.visibility = View.GONE
            }, ShiftInViewUi.actionItemParams(activity))
            guide.addView(guideActions)
            ShiftInViewUi.addCard(briefingHost, guide, activity)
        }

        val leadForRoute = rows.maxByOrNull { it.score } ?: rows.firstOrNull()
        if (leadForRoute != null) {
            ShiftInViewDailyRoute.setTarget(activity, leadForRoute.cluster.id)
            val routeState = ShiftInViewDailyRoute.state(activity)
            val route = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Today's route", "Bugünün Rotası"),
                ShiftInViewProductCopy.text(
                    activity,
                    "${routeState.completedCount}/3 cues · any 2 complete it. Built from the day's lead development, not arbitrary chores.",
                    "${routeState.completedCount}/3 adım · 2 tanesi yeterli. Rastgele görevlerden değil, günün ana gelişmesinden oluşur.",
                ),
            )
            route.addView(ShiftInViewUi.quietButton(activity, if (routeState.completed) ShiftInViewProductCopy.text(activity, "Review today's route", "Bugünün rotasını gözden geçir") else ShiftInViewProductCopy.text(activity, "Open today's route", "Bugünün rotasını aç")) {
                activity.startActivity(Intent(activity, ShiftInViewDailyRouteActivity::class.java))
            })
            ShiftInViewUi.addCard(briefingHost, route, activity)
        }

        val shortcutKeys = ShiftInViewAdaptiveHome.preferred(activity)
        if (shortcutKeys.isNotEmpty()) {
            val shortcuts = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Quick access", "Hızlı erişim"),
                ShiftInViewProductCopy.text(activity, "Small shortcuts can adapt to your routine; the feed itself never silently changes because of this.", "Küçük kısayollar rutinine uyum sağlayabilir; bunun yüzünden akışın kendisi sessizce değişmez."),
            )
            val row = ShiftInViewUi.actionRow(activity)
            shortcutKeys.forEach { key ->
                val (label, target) = when (key) {
                    "library" -> ShiftInViewProductCopy.text(activity, "Library", "Kütüphane") to ShiftInViewLibraryActivity::class.java
                    "community" -> ShiftInViewProductCopy.text(activity, "Community", "Topluluk") to ShiftInViewCommunityActivity::class.java
                    "research" -> ShiftInViewProductCopy.text(activity, "Research", "Araştırma") to ShiftInViewResearchRoomsActivity::class.java
                    else -> ShiftInViewProductCopy.text(activity, "Catch me up", "Beni güncelle") to ShiftInViewCatchUpActivity::class.java
                }
                row.addView(ShiftInViewUi.quietButton(activity, label) { activity.startActivity(Intent(activity, target)) }, ShiftInViewUi.actionItemParams(activity))
            }
            shortcuts.addView(row)
            ShiftInViewUi.addCard(briefingHost, shortcuts, activity)
        }

        val highSignal = rows.count { it.cluster.signalScore >= 80.0 }
        val materialChanges = rows.count { it.cluster.materialChangeCount > 0L }
        val fromFollows = rows.count { row -> row.whySeen.contains("follow", ignoreCase = true) }
        val metrics = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            highSignal.toString() to ShiftInViewProductCopy.text(activity, "important now", "şimdi önemli"),
            materialChanges.toString() to ShiftInViewProductCopy.text(activity, "meaningful changes", "anlamlı değişiklik"),
            fromFollows.toString() to ShiftInViewProductCopy.text(activity, "from your follows", "takiplerinden"),
        ).forEachIndexed { index, (value, label) ->
            val metric = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(ShiftInViewUi.dp(activity, 14), ShiftInViewUi.dp(activity, 12), ShiftInViewUi.dp(activity, 12), ShiftInViewUi.dp(activity, 12))
                background = GradientDrawable().apply {
                    cornerRadius = ShiftInViewUi.dp(activity, 18).toFloat()
                    setColor(if (index == 0) Color.rgb(233, 235, 255) else if (index == 1) Color.rgb(246, 238, 249) else Color.rgb(244, 242, 249))
                }
                addView(TextView(activity).apply { text = value; textSize = 22f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.rgb(40, 25, 86)) })
                addView(TextView(activity).apply { text = label; textSize = 12f; setTextColor(Color.rgb(77, 61, 95)) })
            }
            metrics.addView(metric, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { if (index < 2) marginEnd = ShiftInViewUi.dp(activity, 7) })
        }
        briefingHost.addView(metrics)

        // Today's brief uses the strongest current development but keeps the underlying evidence
        // window unchanged. It is a presentation shortcut, not a new ranking signal.
        val lead = rows.maxByOrNull { it.score } ?: rows.first()
        val leadCard = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ShiftInViewUi.dp(activity, 18), ShiftInViewUi.dp(activity, 18), ShiftInViewUi.dp(activity, 18), ShiftInViewUi.dp(activity, 15))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(230, 220, 255), Color.rgb(250, 215, 235))).apply {
                cornerRadius = ShiftInViewUi.dp(activity, 26).toFloat()
            }
            addView(TextView(activity).apply {
                text = "◉  ${ShiftInViewProductCopy.text(activity, "START HERE · 60-SECOND BRIEF", "BURADAN BAŞLA · 60 SANİYELİK ÖZET")}" + if (ShiftInViewSession.isPreview()) "   ${ShiftInViewI18n.t(activity, "PREVIEW")}" else ""
                textSize = 12.5f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.rgb(55, 22, 117))
            })
            addView(TextView(activity).apply {
                text = ShiftInViewDevelopmentPresentation.title(activity, lead.cluster)
                textSize = 21f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.rgb(42, 18, 87)); setPadding(0, ShiftInViewUi.dp(activity, 10), 0, ShiftInViewUi.dp(activity, 6))
            })
            addView(TextView(activity).apply {
                text = ShiftInViewDevelopmentPresentation.summary(activity, lead.cluster, lead.canonical?.summary.orEmpty()).take(260)
                textSize = 14f; setTextColor(Color.rgb(64, 45, 85)); maxLines = 4
            })
            val tags = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            lead.cluster.topics.take(1).forEach { tags.addView(ShiftInViewUi.pill(activity, it, "accent")) }
            val open = ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Catch me up", "Beni güncelle")) { onCatchUp?.invoke() }
            tags.addView(open, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(tags)
        }
        leadCard.setOnClickListener { onCatchUp?.invoke() }
        briefingHost.addView(leadCard, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = ShiftInViewUi.dp(activity, 12) })

        val topicGroups = rows.flatMap { it.cluster.topics }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries.sortedByDescending { it.value }.take(5)
        if (topicGroups.isNotEmpty()) {
            val header = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            header.addView(TextView(activity).apply {
                text = ShiftInViewI18n.t(activity, "Explore by signal space")
                textSize = 18f; setTypeface(typeface, Typeface.BOLD); setTextColor(ShiftInViewUi.textColor(activity))
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            header.addView(ShiftInViewUi.quietButton(activity, "All topics") { activity.startActivity(Intent(activity, ShiftInViewMainActivity::class.java).putExtra("tab", "explore")) })
            briefingHost.addView(header)
            val lane = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            topicGroups.forEach { entry ->
                val topicCard = FrameLayout(activity).apply {
                    val art = ShiftInViewArtworkView(activity).apply {
                        bind(entry.key, "signal-space", entry.key)
                        contentDescription = ShiftInViewI18n.t(activity, "Editorial visual for this development")
                    }
                    addView(art, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    val overlay = LinearLayout(activity).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.BOTTOM
                        setPadding(ShiftInViewUi.dp(activity, 16), ShiftInViewUi.dp(activity, 14), ShiftInViewUi.dp(activity, 16), ShiftInViewUi.dp(activity, 14))
                        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.argb(185, 8, 12, 30))).apply {
                            cornerRadius = ShiftInViewUi.dp(activity, 22).toFloat()
                        }
                        addView(TextView(activity).apply {
                            text = "◈    ${entry.value} ${ShiftInViewI18n.t(activity, "items")}"; textSize = 11.5f; setTextColor(Color.WHITE)
                        })
                        addView(TextView(activity).apply {
                            text = entry.key; textSize = 17f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE); setPadding(0, ShiftInViewUi.dp(activity, 30), 0, 0)
                        })
                    }
                    addView(overlay, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    setOnClickListener { ShiftInViewTags.open(activity, entry.key) }
                }
                lane.addView(topicCard, LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 235), ShiftInViewUi.dp(activity, 135)).apply { marginEnd = ShiftInViewUi.dp(activity, 10) })
            }
            briefingHost.addView(HorizontalScrollView(activity).apply { isHorizontalScrollBarEnabled = false; addView(lane) })
        }
    }

    private fun refreshPrivateReadingIndicator() {
        privateReadingHost.removeAllViews()
        if (!ShiftInViewPrivateReadingSession.isPaused()) {
            privateReadingHost.visibility = View.GONE
            return
        }
        privateReadingHost.visibility = View.VISIBLE
        privateReadingHost.addView(ShiftInViewUi.bodyText(activity, ShiftInViewProductCopy.text(activity,
            "Private reading is on · this session will not tune your recommendations",
            "Özel okuma açık · bu oturum önerilerini değiştirmeyecek"), true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        privateReadingHost.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Turn off", "Kapat")) {
            ShiftInViewPrivateReadingSession.setPaused(false)
            refreshPrivateReadingIndicator()
        })
    }

    fun render(state: ShiftInViewFeedUiState) {
        refreshPrivateReadingIndicator()
        swipeRefresh.isRefreshing = state.refreshing
        swipeRefresh.isEnabled = !state.loadingMore
        val hasRows = state.rows.isNotEmpty()
        val hasError = state.errorMessage.isNotBlank()

        skeletons.visibility = if (state.loading && !hasRows) View.VISIBLE else View.GONE
        error.visibility = if (!state.loading && hasError && !hasRows) View.VISIBLE else View.GONE
        empty.visibility = if (!state.loading && !hasError && !hasRows) View.VISIBLE else View.GONE
        recycler.visibility = if (hasRows) View.VISIBLE else View.GONE
        (empty.getChildAt(1) as? TextView)?.text = ShiftInViewI18n.t(
            activity,
            state.emptyMessage.ifBlank { "Only material developments appear here; repeated coverage is collapsed." },
        )
        (error.getChildAt(1) as? TextView)?.text = ShiftInViewI18n.t(
            activity,
            state.errorMessage.ifBlank { "Your feed is intact. Check the connection and try again." },
        )

        val status = when {
            state.refreshing -> ShiftInViewI18n.t(activity, "Refreshing developments…")
            state.loadingMore -> ShiftInViewI18n.t(activity, "Loading older developments…")
            state.noticeMessage.isNotBlank() -> ShiftInViewI18n.t(activity, state.noticeMessage)
            hasRows && !state.canLoadMore -> ShiftInViewI18n.t(activity, "You’re caught up with the available development window.")
            else -> ""
        }
        statusHost.visibility = if (status.isNotBlank()) View.VISIBLE else View.GONE
        statusProgress.visibility = if (state.refreshing || state.loadingMore) View.VISIBLE else View.GONE
        statusText.text = status

        renderBriefing(state.rows)
        adapter.submitList(state.rows)
    }
}
