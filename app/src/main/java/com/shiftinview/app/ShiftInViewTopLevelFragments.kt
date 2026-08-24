package com.shiftinview.app

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider

abstract class ShiftInViewBaseFeedFragment(
    private val mode: ShiftInViewFeedMode
) : Fragment() {
    private lateinit var viewModel: ShiftInViewFeedViewModel
    private lateinit var screen: ShiftInViewFeedScreen

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val activity = requireActivity()
        viewModel = ViewModelProvider(this)[ShiftInViewFeedViewModel::class.java]

        val titleKey = if (mode == ShiftInViewFeedMode.FOR_YOU) "For You" else "Following"
        val subtitleKey = if (mode == ShiftInViewFeedMode.FOR_YOU) {
            if (ShiftInViewExperience.isGuided(activity))
                ShiftInViewProductCopy.text(activity, "The important technology changes, explained simply.", "Önemli teknoloji gelişmeleri, sade anlatımla.")
            else "What changed, why it matters, and where it is going."
        } else {
            if (ShiftInViewExperience.isGuided(activity))
                ShiftInViewProductCopy.text(activity, "Updates from what you chose to follow.", "Takip etmeyi seçtiklerinden gelen güncellemeler.")
            else "Unique developments connected to topics and entities you follow."
        }

        screen = ShiftInViewFeedScreen(
            activity = activity,
            title = ShiftInViewI18n.t(activity, titleKey),
            subtitle = ShiftInViewI18n.t(activity, subtitleKey),
            onOpen = { row ->
                ShiftInViewTelemetry.event(
                    activity,
                    "cluster_open",
                    mapOf("event_type" to row.cluster.eventType.take(80))
                )
                startActivity(
                    Intent(activity, ShiftInViewClusterDetailActivity::class.java)
                        .putExtra("clusterId", row.cluster.id)
                )
            },
            onMore = { row ->
                row.canonical?.let { article ->
                    ShiftInViewPersonalizationActionRepository.recordFeedback(article, "more") { load() }
                }
            },
            onLess = { row ->
                row.canonical?.let { article ->
                    ShiftInViewPersonalizationActionRepository.recordFeedback(article, "less") { load() }
                }
            },
            onRetry = viewModel::retry,
            onRefresh = viewModel::refresh,
            onLoadMore = viewModel::loadMore,
            onCatchUp = if (mode == ShiftInViewFeedMode.FOR_YOU) {
                { startActivity(Intent(activity, ShiftInViewCatchUpActivity::class.java)) }
            } else null,
            showBriefing = mode == ShiftInViewFeedMode.FOR_YOU,
            onFollowing = if (mode == ShiftInViewFeedMode.FOR_YOU) { { startActivity(Intent(activity, ShiftInViewFollowingFeedActivity::class.java)) } } else null,
            onForesight = if (mode == ShiftInViewFeedMode.FOR_YOU && !ShiftInViewExperience.isGuided(activity)) { { startActivity(Intent(activity, ShiftInViewForesightActivity::class.java)) } } else null,
            onNotifications = if (mode == ShiftInViewFeedMode.FOR_YOU) { { startActivity(Intent(activity, ShiftInViewNotificationCenterActivity::class.java)) } } else null,
        )

        viewModel.state.observe(viewLifecycleOwner) { state ->
            screen.render(state)
            ShiftInViewImageLoader.prefetch(
                activity,
                state.rows.take(8).mapNotNull { it.canonical?.imageUrl?.takeIf { url -> url.startsWith("https://") } },
            )
            if (mode == ShiftInViewFeedMode.FOR_YOU) refreshAttention(state.rows)
        }
        if (mode == ShiftInViewFeedMode.FOR_YOU) {
            refreshContinue()
            refreshReaderShares()
        }
        if (viewModel.state.value?.status is ShiftInViewFeedStatus.Idle) load()
        return screen.root
    }

    override fun onResume() {
        super.onResume()
        if (::screen.isInitialized) {
            viewModel.refreshIfStale()
        }
        if (mode == ShiftInViewFeedMode.FOR_YOU && ::screen.isInitialized) {
            refreshContinue()
            refreshReaderShares()
        }
    }

    private fun refreshAttention(rows: List<ShiftInViewRankedCluster>) {
        val activity = activity ?: return
        ShiftInViewAttentionRepository.load(rows) { items ->
            screen.showAttention(items) { clusterId ->
                startActivity(Intent(activity, ShiftInViewClusterDetailActivity::class.java).putExtra("clusterId", clusterId))
            }
        }
    }

    private fun refreshReaderShares() {
        val activity = activity ?: return
        ShiftInViewSocialRepository.loadSharesFromReadersIFollow(limit = 1) { rows ->
            screen.showReaderShares(rows) { clusterId ->
                startActivity(
                    Intent(activity, ShiftInViewClusterDetailActivity::class.java)
                        .putExtra("clusterId", clusterId)
                )
            }
        }
    }

    private fun refreshContinue() {
        val activity = activity ?: return
        ShiftInViewLibraryRepository.loadRecent { rows ->
            screen.showContinue(rows.firstOrNull()) { clusterId ->
                startActivity(
                    Intent(activity, ShiftInViewClusterDetailActivity::class.java)
                        .putExtra("clusterId", clusterId)
                )
            }
        }
    }

    private fun load() {
        if (mode == ShiftInViewFeedMode.FOR_YOU) {
            viewModel.loadForYou()
        } else {
            viewModel.loadFollowing()
        }
    }
}

class ShiftInViewForYouFragment : ShiftInViewBaseFeedFragment(ShiftInViewFeedMode.FOR_YOU)
class ShiftInViewFollowingFragment : ShiftInViewBaseFeedFragment(ShiftInViewFeedMode.FOLLOWING)

class ShiftInViewExploreFragment : Fragment() {
    private lateinit var viewModel: ShiftInViewExploreViewModel
    private val peopleSearchHandler = Handler(Looper.getMainLooper())
    private var voiceInput: ShiftInViewVoiceInput? = null
    private var voiceTarget: EditText? = null
    private val audioPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val activity = activity ?: return@registerForActivityResult
        if (granted) voiceInput?.start()
        else activity.shiftToast(ShiftInViewProductCopy.text(activity, "Microphone permission is needed for voice search.", "Sesli arama için mikrofon izni gerekir."))
    }
    private var pendingPeopleSearch: Runnable? = null
    private var peopleSearchGeneration = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val activity = requireActivity()
        viewModel = ViewModelProvider(this)[ShiftInViewExploreViewModel::class.java]

        val (root, body) = ShiftInViewUi.screen(
            activity,
            "Explore",
            if (ShiftInViewExperience.isGuided(activity))
                ShiftInViewProductCopy.text(activity, "Search technologies, companies, people and news in one place.", "Teknoloji, şirket, kişi ve gelişmeleri tek yerde ara.")
            else "Search companies, technologies, developments, research and sources."
        )
        val query = EditText(activity).apply {
            hint = ShiftInViewI18n.t(activity, "Search ShiftInView")
            minHeight = ShiftInViewUi.dp(activity, 48)
            maxLines = 2
        }
        val suggestions = verticalContainer(activity)
        val searchStatus = TextView(activity).apply {
            textSize = 13f
            setTextColor(ShiftInViewUi.mutedColor(activity))
            visibility = View.GONE
        }
        val results = verticalContainer(activity)
        val people = verticalContainer(activity)
        val trends = verticalContainer(activity)

        val searchRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        searchRow.addView(query, LinearLayout.LayoutParams(0, -2, 1f))
        searchRow.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "🎙 Voice", "🎙 Sesli ara")) {
            voiceTarget = query
            if (voiceInput == null) voiceInput = ShiftInViewVoiceInput(
                activity,
                onText = { spoken -> query.setText(spoken); query.setSelection(spoken.length); ShiftInViewRecentSearches.remember(activity, spoken) },
                onStatus = { message -> activity.shiftToast(message) },
            )
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) voiceInput?.start()
            else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = ShiftInViewUi.dp(activity, 8) })
        body.addView(searchRow)
        body.addView(ShiftInViewUi.bodyText(activity, ShiftInViewProductCopy.text(activity,
            "You can also say a topic, company or question out loud.",
            "İstersen konu, şirket veya sorunu sesli de söyleyebilirsin."), true))
        if (ShiftInViewExperience.isGuided(activity) && ShiftInViewExperience.guidedTips(activity)) {
            val help = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Not sure what to search?", "Ne arayacağını bilmiyor musun?"),
                ShiftInViewProductCopy.text(activity,
                    "Write a technology, company or person. If you are not sure, tap one of the rising topics below and ShiftInView will take you from there.",
                    "Bir teknoloji, şirket veya kişi yaz. Emin değilsen aşağıdaki yükselen konulardan birine dokun; ShiftInView seni oradan yönlendirsin."),
            )
            help.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Turn off these tips", "Bu ipuçlarını kapat")) {
                ShiftInViewExperience.setGuidedTips(activity, false)
                help.visibility = View.GONE
            })
            ShiftInViewUi.addCard(body, help, activity)
        }
        if (!ShiftInViewExperience.isGuided(activity)) {
            val discoveryActions = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            discoveryActions.addView(ShiftInViewUi.quietButton(activity, "Advanced search") {
                startActivity(Intent(activity, ShiftInViewAdvancedSearchActivity::class.java).putExtra("query", query.text.toString()))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            discoveryActions.addView(ShiftInViewUi.quietButton(activity, "Saved searches") {
                startActivity(Intent(activity, ShiftInViewSavedSearchesActivity::class.java))
            }, LinearLayout.LayoutParams(0, -2, 1f))
            body.addView(discoveryActions)
        } else {
            body.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "More search options", "Daha fazla arama seçeneği")) {
                startActivity(Intent(activity, ShiftInViewAdvancedSearchActivity::class.java).putExtra("query", query.text.toString()))
            })
        }
        body.addView(ShiftInViewUi.bodyText(activity, ShiftInViewI18n.t(activity, "Search people with @handle or browse topics with #tag"), true))
        val suggestionHeading = ShiftInViewUi.section(activity, ShiftInViewProductCopy.text(activity, "Topics & companies", "Konular ve şirketler")).apply { visibility = View.GONE }
        val peopleHeading = ShiftInViewUi.section(activity, ShiftInViewProductCopy.text(activity, "People", "Kişiler")).apply { visibility = View.GONE }
        val resultHeading = ShiftInViewUi.section(activity, ShiftInViewProductCopy.text(activity, "Developments", "Gelişmeler")).apply { visibility = View.GONE }
        body.addView(suggestionHeading)
        body.addView(suggestions)
        body.addView(peopleHeading)
        body.addView(people)
        body.addView(searchStatus)
        body.addView(resultHeading)
        body.addView(results)
        body.addView(ShiftInViewUi.quietButton(activity, "Open community") { startActivity(Intent(activity, ShiftInViewCommunityActivity::class.java)) })
        body.addView(ShiftInViewUi.quietButton(activity, "Expert profiles") { startActivity(Intent(activity, ShiftInViewExpertsActivity::class.java)) })
        val shiftingHeader = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        shiftingHeader.addView(ShiftInViewUi.section(activity, ShiftInViewProductCopy.text(activity, "Shifting Now", "Şu Anda Değişenler")), LinearLayout.LayoutParams(0, -2, 1f))
        shiftingHeader.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Visual briefs", "Görsel özetler")) {
            startActivity(Intent(activity, ShiftInViewShiftingNowActivity::class.java))
        })
        body.addView(shiftingHeader)
        body.addView(ShiftInViewUi.bodyText(activity, ShiftInViewProductCopy.text(activity, "Momentum reflects meaningful recent activity, not popularity.", "Momentum yakın dönemdeki anlamlı hareketi gösterir; popülerliği değil."), true))
        body.addView(trends)

        query.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun afterTextChanged(s: Editable?) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val value = s?.toString().orEmpty()
                viewModel.search(value)
                people.removeAllViews()
                peopleHeading.visibility = View.GONE
                pendingPeopleSearch?.let(peopleSearchHandler::removeCallbacks)
                pendingPeopleSearch = null
                val peopleRequest = ++peopleSearchGeneration
                if (value.trim().startsWith("@") && value.trim().length >= 3) {
                    val task = Runnable {
                        ShiftInViewSocialRepository.searchProfiles(value) { profiles ->
                            if (peopleRequest != peopleSearchGeneration) return@searchProfiles
                            people.removeAllViews()
                            peopleHeading.visibility = if (profiles.isEmpty()) View.GONE else View.VISIBLE
                            profiles.forEach { profile ->
                                people.addView(ShiftInViewUi.quietButton(activity, "${profile.displayName} · @${profile.handle}") {
                                    startActivity(Intent(activity, ShiftInViewPublicProfileActivity::class.java).putExtra("uid", profile.uid))
                                })
                            }
                        }
                    }
                    pendingPeopleSearch = task
                    peopleSearchHandler.postDelayed(task, 300L)
                }
            }
        })

        viewModel.state.observe(viewLifecycleOwner) { state ->
            suggestions.removeAllViews()
            results.removeAllViews()
            trends.removeAllViews()
            suggestionHeading.visibility = if (state.suggestions.isEmpty()) View.GONE else View.VISIBLE
            resultHeading.visibility = if (state.rows.isEmpty()) View.GONE else View.VISIBLE

            val statusText = when {
                state.searching -> ShiftInViewI18n.t(activity, "Searching…")
                state.searchMessage.isNotBlank() -> ShiftInViewI18n.t(activity, state.searchMessage)
                state.closestFallback -> ShiftInViewProductCopy.text(
                    activity,
                    "No exact match. Showing the closest developments.",
                    "Tam eşleşme bulunamadı. En yakın gelişmeler gösteriliyor.",
                )
                state.query.length >= 2 && state.rows.isEmpty() && state.suggestions.isEmpty() -> ShiftInViewI18n.t(activity, "No matching developments found.")
                else -> ""
            }
            searchStatus.text = statusText
            searchStatus.visibility = if (statusText.isBlank()) View.GONE else View.VISIBLE

            state.suggestions.forEach { suggestion ->
                val localizedSubtitle = when (suggestion.subtitle) {
                    "Entity", "Topic" -> ShiftInViewI18n.t(activity, suggestion.subtitle)
                    else -> ShiftInViewI18n.status(activity, suggestion.subtitle)
                }
                suggestions.addView(
                    ShiftInViewUi.quietButton(
                        activity,
                        "${suggestion.label} • $localizedSubtitle"
                    ) {
                        startActivity(
                            Intent(activity, ShiftInViewEntityPageActivity::class.java)
                                .putExtra("type", suggestion.type)
                                .putExtra("label", suggestion.label)
                        )
                    }
                )
            }

            state.rows.forEach { row ->
                val card = ShiftInViewUi.clusterCard(activity, row).apply {
                    setOnClickListener {
                        startActivity(
                            Intent(activity, ShiftInViewClusterDetailActivity::class.java)
                                .putExtra("clusterId", row.cluster.id)
                        )
                    }
                }
                ShiftInViewUi.addCard(results, card, activity)
            }

            if (state.trends.isNotEmpty()) {
                trends.addView(ShiftInViewUi.tagStrip(activity, state.trends.map { it.displayName }) { label ->
                    startActivity(
                        Intent(activity, ShiftInViewEntityPageActivity::class.java)
                            .putExtra("type", "topic")
                            .putExtra("label", label)
                    )
                })
                state.trends.take(5).forEach { trend ->
                    val direction = if (trend.momentum >= 1.2) ShiftInViewProductCopy.text(activity, "Accelerating", "Hızlanıyor") else ShiftInViewI18n.status(activity, trend.status)
                    val card = ShiftInViewUi.sectionCard(activity, trend.displayName, "$direction · ${trend.sourceDiversity} ${ShiftInViewI18n.t(activity, "sources")}")
                    card.addView(ShiftInViewUi.pill(activity, ShiftInViewProductCopy.text(activity, "Momentum", "Hareket"), if (trend.momentum >= 1.2) "positive" else "neutral"))
                    card.setOnClickListener { startActivity(Intent(activity, ShiftInViewEntityPageActivity::class.java).putExtra("type", "topic").putExtra("label", trend.displayName)) }
                    trends.addView(card)
                }
            }
        }

        viewModel.loadTrends()
        return root
    }

    override fun onDestroyView() {
        pendingPeopleSearch?.let(peopleSearchHandler::removeCallbacks)
        pendingPeopleSearch = null
        peopleSearchGeneration += 1
        voiceInput?.stop()
        voiceInput = null
        voiceTarget = null
        super.onDestroyView()
    }
}

class ShiftInViewShiftsFragment : Fragment() {
    private lateinit var viewModel: ShiftInViewShiftsViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val activity = requireActivity()
        viewModel = ViewModelProvider(this)[ShiftInViewShiftsViewModel::class.java]

        val (root, body) = ShiftInViewUi.screen(
            activity,
            "Daily & Weekly Shift",
            "Finite briefings built from unique developments and delivered at your preferred local hour."
        )
        val daily = CheckBox(activity).apply {
            text = ShiftInViewI18n.t(activity, "Daily Shift")
            minHeight = ShiftInViewUi.dp(activity, 48)
        }
        val weekly = CheckBox(activity).apply {
            text = ShiftInViewI18n.t(activity, "Weekly Shift")
            minHeight = ShiftInViewUi.dp(activity, 48)
        }
        val hour = EditText(activity).apply {
            hint = ShiftInViewI18n.t(activity, "Delivery hour (0–23)")
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            minHeight = ShiftInViewUi.dp(activity, 48)
            maxLines = 1
            setText("8")
        }
        val zone = TextView(activity)
        val list = verticalContainer(activity)

        listOf<View>(daily, weekly, hour, zone).forEach(body::addView)
        body.addView(
            ShiftInViewUi.button(activity, "Save preferences") {
                val selectedHour = hour.text.toString().toIntOrNull()
                if (selectedHour == null || selectedHour !in 0..23) {
                    activity.shiftToast(ShiftInViewI18n.t(activity, "Enter an hour from 0 to 23."))
                    return@button
                }
                viewModel.save(
                    daily = daily.isChecked,
                    weekly = weekly.isChecked,
                    hour = selectedHour,
                    zone = java.util.TimeZone.getDefault().id
                ) { saved ->
                    activity.shiftToast(ShiftInViewI18n.t(activity, if (saved) "Saved" else "Could not save"))
                }
            }
        )
        body.addView(ShiftInViewUi.section(activity, "Recent digests"))
        body.addView(list)

        viewModel.state.observe(viewLifecycleOwner) { state ->
            state.prefs?.let { preferences ->
                daily.isChecked = preferences.dailyEnabled
                weekly.isChecked = preferences.weeklyEnabled
                hour.setText(preferences.localHour.toString())
                zone.text = ShiftInViewI18n.t(activity, "Time zone: {zone}")
                    .replace("{zone}", preferences.timeZone)
            }

            list.removeAllViews()
            state.digests.forEach { digest ->
                val developmentCount = maxOf(digest.clusterIds.size, digest.articleIds.size)
                list.addView(
                    ShiftInViewUi.quietButton(activity, "${digest.title} • $developmentCount") {
                        startActivity(
                            Intent(activity, ShiftInViewDigestDetailActivity::class.java)
                                .putExtra("digestId", digest.id)
                        )
                    }
                )
            }
        }

        viewModel.load()
        return root
    }
}

class ShiftInViewProfileFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val activity = requireActivity()
        val (root, body) = ShiftInViewUi.screen(
            activity,
            "Your ShiftInView",
            ShiftInViewProductCopy.text(activity,
                "Preferences, reading experience, research tools and account controls.",
                "Tercihler, okuma deneyimi, araştırma araçları ve hesap kontrolleri.")
        )

        val experienceMode = ShiftInViewExperience.mode(activity)
        val experienceCard = ShiftInViewUi.sectionCard(
            activity,
            ShiftInViewProductCopy.text(activity, "Reading experience", "Okuma deneyimi"),
            "${ShiftInViewExperience.title(activity, experienceMode)} · ${ShiftInViewExperience.description(activity, experienceMode)}"
        )
        experienceCard.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Change reading experience", "Okuma deneyimini değiştir")) {
            startActivity(Intent(activity, ShiftInViewReadingExperienceActivity::class.java))
        })
        experienceCard.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Search settings", "Ayarlarda ara")) {
            startActivity(Intent(activity, ShiftInViewSettingsSearchActivity::class.java))
        })
        ShiftInViewUi.addCard(body, experienceCard, activity)

        if (ShiftInViewAccountAccess.isGuest()) {
            val guestCard = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Guest mode", "Misafir modu"),
                ShiftInViewProductCopy.text(activity,
                    "Read, search, translate and save privately. Create an account when you want to publish, comment, follow people or collaborate.",
                    "Oku, ara, çevir ve özel olarak kaydet. Paylaşmak, yorum yapmak, insanları takip etmek veya birlikte araştırmak istediğinde hesap oluştur.")
            )
            guestCard.addView(ShiftInViewUi.primaryButton(activity, ShiftInViewProductCopy.text(activity, "Keep my guest data & create account", "Misafir verilerimi koru ve hesap oluştur")) {
                startActivity(Intent(activity, ShiftInViewAuthActivity::class.java).putExtra("upgradeGuest", true))
            })
            ShiftInViewUi.addCard(body, guestCard, activity)
        }

        val profileSummary = verticalContainer(activity)
        body.addView(profileSummary)
        ShiftInViewSocialRepository.loadMyProfile { profile ->
            profileSummary.removeAllViews()
            if (profile != null) {
                val identity = buildString {
                    if (profile.handle.isNotBlank()) append("@${profile.handle}")
                    if (profile.role.isNotBlank()) { if (isNotBlank()) append(" • "); append(profile.role) }
                }
                val card = ShiftInViewUi.sectionCard(activity, profile.displayName, identity)
                val identityRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                identityRow.addView(ShiftInViewUi.readerAvatar(activity, profile.displayName, profile.avatarUrl, 64, profile.selectedFrameId, profile.dailyThought.isNotBlank()), LinearLayout.LayoutParams(ShiftInViewUi.dp(activity, 64), ShiftInViewUi.dp(activity, 64)).apply { marginEnd = ShiftInViewUi.dp(activity, 12) })
                identityRow.addView(ShiftInViewUi.bodyText(activity, profile.bio.ifBlank { ShiftInViewI18n.t(activity, "Your public reader profile") }, true), LinearLayout.LayoutParams(0, -2, 1f))
                identityRow.setOnClickListener { startActivity(Intent(activity, ShiftInViewPublicProfileActivity::class.java)) }
                card.addView(identityRow)
                card.addView(ShiftInViewUi.bodyText(activity, "${profile.followerCount} ${ShiftInViewI18n.t(activity, "followers")} • ${profile.followingCount} ${ShiftInViewI18n.t(activity, "following")} • ${profile.publicShareCount} ${ShiftInViewI18n.t(activity, "public shares")}", true))
                val quick = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
                quick.addView(ShiftInViewUi.quietButton(activity, "Open profile") { startActivity(Intent(activity, ShiftInViewPublicProfileActivity::class.java)) }, LinearLayout.LayoutParams(0, -2, 1f))
                quick.addView(ShiftInViewUi.quietButton(activity, "Saved") { startActivity(Intent(activity, ShiftInViewLibraryActivity::class.java)) }, LinearLayout.LayoutParams(0, -2, 1f))
                card.addView(quick)
                card.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Profile Studio", "Profil Stüdyosu")) { startActivity(Intent(activity, ShiftInViewProfileStudioActivity::class.java)) })
                ShiftInViewUi.addCard(profileSummary, card, activity)
            }
        }

        val progressSummary = verticalContainer(activity)
        body.addView(progressSummary)
        ShiftInViewProgressRepository.load { progress ->
            progressSummary.removeAllViews()
            val card = ShiftInViewUi.sectionCard(
                activity,
                ShiftInViewProductCopy.text(activity, "Your week", "Bu haftan"),
                ShiftInViewProductCopy.text(activity,
                    "${progress.activeDays7} active days • ${progress.exploredLast7Days} developments • ${progress.uniqueSources7Days} sources",
                    "${progress.activeDays7} aktif gün • ${progress.exploredLast7Days} gelişme • ${progress.uniqueSources7Days} kaynak"),
            )
            card.addView(ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Progress & milestones", "İlerleme ve milestone'lar")) {
                startActivity(Intent(activity, ShiftInViewProgressActivity::class.java))
            })
            ShiftInViewUi.addCard(progressSummary, card, activity)
        }

        val currentLanguageTags = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().toLanguageTags()
        val currentLanguage = when {
            currentLanguageTags.startsWith("tr", true) -> "Türkçe"
            currentLanguageTags.startsWith("en", true) -> "English"
            else -> ShiftInViewI18n.t(activity, "System default")
        }
        val contentLanguage = if (ShiftInViewContentTranslationPolicy.mode(activity) == ShiftInViewContentTranslationPolicy.ON_REQUEST) {
            ShiftInViewI18n.t(activity, "Translate on request when available")
        } else {
            ShiftInViewI18n.t(activity, "Original source language")
        }
        val languageCard = ShiftInViewUi.sectionCard(
            activity,
            "Language & translation",
            "$currentLanguage • $contentLanguage"
        )
        languageCard.addView(ShiftInViewUi.quietButton(activity, "Change language") {
            startActivity(Intent(activity, ShiftInViewLanguageActivity::class.java))
        })
        languageCard.addView(ShiftInViewUi.quietButton(activity, "Review language & starting interests") {
            startActivity(Intent(activity, ShiftInViewOnboardingActivity::class.java))
        })
        ShiftInViewUi.addCard(body, languageCard, activity)

        val socialItems = when (experienceMode) {
            ShiftInViewExperience.Mode.GUIDED -> listOf(
                "Community" to ShiftInViewCommunityActivity::class.java,
                "Public profile" to ShiftInViewPublicProfileActivity::class.java,
                "Notifications" to ShiftInViewNotificationCenterActivity::class.java,
            )
            ShiftInViewExperience.Mode.BALANCED -> listOf(
                "Community" to ShiftInViewCommunityActivity::class.java,
                "Public profile" to ShiftInViewPublicProfileActivity::class.java,
                "Profile Studio" to ShiftInViewProfileStudioActivity::class.java,
                "Notifications" to ShiftInViewNotificationCenterActivity::class.java,
                "Drafts" to ShiftInViewDraftsActivity::class.java,
            )
            ShiftInViewExperience.Mode.EXPERT -> listOf(
                "Community" to ShiftInViewCommunityActivity::class.java,
                "Public profile" to ShiftInViewPublicProfileActivity::class.java,
                "Profile Studio" to ShiftInViewProfileStudioActivity::class.java,
                "Expert profiles" to ShiftInViewExpertsActivity::class.java,
                "Notifications" to ShiftInViewNotificationCenterActivity::class.java,
                "Drafts" to ShiftInViewDraftsActivity::class.java,
                "Mention privacy" to ShiftInViewPrivacyAccountActivity::class.java,
            )
        }
        addGroup(activity, body, "Social", "Your profile, notifications and reader connections.", socialItems)

        val personalizeItems = when (experienceMode) {
            ShiftInViewExperience.Mode.GUIDED -> listOf(
                "Interests" to ShiftInViewOnboardingActivity::class.java,
                "Following" to ShiftInViewFollowingActivity::class.java,
                "Reading experience" to ShiftInViewReadingExperienceActivity::class.java,
                "Language" to ShiftInViewLanguageActivity::class.java,
                "Quick Glance widget" to ShiftInViewWidgetSetupActivity::class.java,
            )
            ShiftInViewExperience.Mode.BALANCED -> listOf(
                "Interests" to ShiftInViewOnboardingActivity::class.java,
                "Following" to ShiftInViewFollowingActivity::class.java,
                "Progress & milestones" to ShiftInViewProgressActivity::class.java,
                "Quick Glance widget" to ShiftInViewWidgetSetupActivity::class.java,
                "Watchlists" to ShiftInViewWatchlistsActivity::class.java,
                "Reading experience" to ShiftInViewReadingExperienceActivity::class.java,
                "Appearance" to ShiftInViewAppearanceActivity::class.java,
                "Language" to ShiftInViewLanguageActivity::class.java,
                "Feed controls" to ShiftInViewFeedControlsActivity::class.java,
            )
            ShiftInViewExperience.Mode.EXPERT -> listOf(
                "Interests" to ShiftInViewOnboardingActivity::class.java,
                "Following" to ShiftInViewFollowingActivity::class.java,
                "Progress & milestones" to ShiftInViewProgressActivity::class.java,
                "Quick Glance widget" to ShiftInViewWidgetSetupActivity::class.java,
                "Watchlists" to ShiftInViewWatchlistsActivity::class.java,
                "Custom alerts" to ShiftInViewAlertsActivity::class.java,
                "Reading experience" to ShiftInViewReadingExperienceActivity::class.java,
                "Appearance" to ShiftInViewAppearanceActivity::class.java,
                "Language" to ShiftInViewLanguageActivity::class.java,
                "Feed controls" to ShiftInViewFeedControlsActivity::class.java,
                "Recommendation controls" to ShiftInViewPersonalizationControlsActivity::class.java,
            )
        }
        addGroup(activity, body, "Personalize", "Control what ShiftInView watches and how it reaches you.", personalizeItems)
        val researchItems = when (experienceMode) {
            ShiftInViewExperience.Mode.GUIDED -> listOf(
                "Library" to ShiftInViewLibraryActivity::class.java,
                "Offline Shift Pack" to ShiftInViewOfflinePackActivity::class.java,
                "How ShiftInView works" to ShiftInViewWalkthroughActivity::class.java,
                "More research tools" to ShiftInViewResearchToolsActivity::class.java,
            )
            ShiftInViewExperience.Mode.BALANCED -> listOf(
                "Library" to ShiftInViewLibraryActivity::class.java,
                "Saved searches" to ShiftInViewSavedSearchesActivity::class.java,
                "Offline Shift Pack" to ShiftInViewOfflinePackActivity::class.java,
                "Watch questions" to ShiftInViewWatchQuestionActivity::class.java,
                "More research tools" to ShiftInViewResearchToolsActivity::class.java,
                "Glossary" to ShiftInViewGlossaryActivity::class.java,
            )
            ShiftInViewExperience.Mode.EXPERT -> listOf(
                "Library" to ShiftInViewLibraryActivity::class.java,
                "Saved searches" to ShiftInViewSavedSearchesActivity::class.java,
                "Advanced search" to ShiftInViewAdvancedSearchActivity::class.java,
                "Research Rooms" to ShiftInViewResearchRoomsActivity::class.java,
                "Forecast Ledger" to ShiftInViewForecastLedgerActivity::class.java,
                "Claim–Evidence Map" to ShiftInViewClaimEvidenceMapsActivity::class.java,
                "Reader signals" to ShiftInViewReaderSignalsActivity::class.java,
                "Offline briefs" to ShiftInViewOfflineBriefsActivity::class.java,
                "Offline Shift Pack" to ShiftInViewOfflinePackActivity::class.java,
                "Watch questions" to ShiftInViewWatchQuestionActivity::class.java,
                "Glossary" to ShiftInViewGlossaryActivity::class.java,
                "Transparency & methodology" to ShiftInViewMethodologyActivity::class.java,
                "How ShiftInView works" to ShiftInViewWalkthroughActivity::class.java,
            )
        }
        addGroup(
            activity,
            body,
            title = ShiftInViewProductCopy.text(activity, "Research", "Araştırma"),
            subtitle = ShiftInViewProductCopy.text(activity,
                "Deeper tools stay available without crowding everyday reading.",
                "Derin araçlar günlük okumayı kalabalıklaştırmadan erişilebilir kalır."),
            items = researchItems
        )
        addGroup(
            activity,
            body,
            title = "Account & safety",
            subtitle = "Private controls live together.",
            items = listOf(
                "Account security" to ShiftInViewAccountSecurityActivity::class.java,
                "Blocked users & safety" to ShiftInViewSafetyCenterActivity::class.java,
                "Privacy & data use" to ShiftInViewPrivacyDataUseActivity::class.java,
                "Privacy, export & account" to ShiftInViewPrivacyAccountActivity::class.java
            )
        )

        body.addView(ShiftInViewUi.bodyText(activity, "ShiftInView ${ShiftInViewVersion.PUBLIC_VERSION}", true))
        return root
    }

    private fun addGroup(
        activity: android.app.Activity,
        body: LinearLayout,
        title: String,
        subtitle: String,
        items: List<Pair<String, Class<out android.app.Activity>>>
    ) {
        val card = ShiftInViewUi.sectionCard(activity, title, ShiftInViewI18n.t(activity, subtitle))
        items.forEach { (label, destination) ->
            card.addView(
                ShiftInViewUi.quietButton(activity, label) {
                    startActivity(Intent(activity, destination))
                }
            )
        }
        ShiftInViewUi.addCard(body, card, activity)
    }
}

private fun verticalContainer(activity: android.app.Activity) = LinearLayout(activity).apply {
    orientation = LinearLayout.VERTICAL
}
