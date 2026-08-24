package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.os.Bundle
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.ArrayAdapter

class ShiftInViewPublicProfileActivity : Activity() {
    private var targetUid: String = ""
    private val focusShareId by lazy { intent.getStringExtra("shareId").orEmpty() }
    private lateinit var body: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        targetUid = intent.getStringExtra("uid").orEmpty().ifBlank { ShiftInViewSocialRepository.currentUid() }
        val (root, content) = ShiftInViewUi.detailScreen(
            this,
            "Profile",
            ShiftInViewI18n.t(this, "Public identity, collections and shared developments."),
        )
        body = content
        finishShiftScreen(root)
        render()
    }

    private fun render() {
        body.removeAllViews()
        ShiftInViewSocialRepository.loadProfile(targetUid) { profile ->
            if (profile == null) {
                val me = ShiftInViewSocialRepository.currentUid()
                if (targetUid == me) {
                    body.addView(
                        ShiftInViewUi.emptyState(
                            this,
                            "Set up your public profile",
                            "Choose a display name and handle before sharing publicly.",
                            "Set up",
                        ) { editProfile(null) }
                    )
                } else {
                    body.addView(ShiftInViewUi.emptyState(this, "Profile unavailable", "This reader has not created a public profile."))
                }
                return@loadProfile
            }

            val me = ShiftInViewSocialRepository.currentUid()
            val isOwner = targetUid == me

            body.addView(ShiftInViewLivingUi.profileHero(this, profile))
            if (profile.expertVerified) body.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "Verified expert"), "accent"))
            if (profile.dailyThought.isNotBlank()) {
                val lens = ShiftInViewUi.sectionCard(
                    this,
                    ShiftInViewProductCopy.text(this, "24h Lens", "24 Saatlik Bakış"),
                    profile.dailyThought,
                )
                if (profile.dailyThoughtTopic.isNotBlank()) lens.addView(ShiftInViewUi.pill(this, profile.dailyThoughtTopic, "accent"))
                lens.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this,
                    "Fresh for today · disappears automatically",
                    "Bugün için güncel · otomatik olarak kaybolur"), true))
                ShiftInViewUi.addCard(body, lens, this)
            }
            if (profile.currentFocus.isNotBlank() || profile.askMeAbout.isNotEmpty()) {
                val live = ShiftInViewUi.sectionCard(
                    this,
                    ShiftInViewProductCopy.text(this, "Now", "Şu an"),
                    ShiftInViewProductCopy.text(this, "A lightweight snapshot of what this reader is exploring now.", "Bu okurun şu sıralar neyi araştırdığını gösteren hafif bir profil katmanı."),
                )
                if (profile.currentFocus.isNotBlank()) live.addView(ShiftInViewUi.pill(this, "🔭 ${profile.currentFocus}", "accent"))
                profile.askMeAbout.take(3).forEach { live.addView(ShiftInViewUi.pill(this, "💬 ${ShiftInViewProductCopy.text(this, "Ask me about", "Bana şunu sor")}: $it", "soft")) }
                ShiftInViewUi.addCard(body, live, this)
            }
            body.addView(
                ShiftInViewUi.identityCard(this, profile.displayName, buildString {
                    if (profile.handle.isNotBlank()) append("@${profile.handle}\n")
                    if (profile.bio.isNotBlank()) append(profile.bio).append("\n")
                    if (profile.role.isNotBlank()) append(profile.role).append("\n")
                    if (profile.location.isNotBlank()) append(profile.location).append("\n")
                    if (profile.interests.isNotEmpty()) append(profile.interests.joinToString(" • ")).append("\n")
                    if (profile.expertiseAreas.isNotEmpty()) append("${ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Expertise")}: ${profile.expertiseAreas.joinToString(" • ")}\n")
                    if (isOwner || profile.showContributionStats) {
                        append("${profile.publicShareCount} ${ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "public shares")}")
                    }
                }.trim())
            )

            if (isOwner || profile.showFollowCounts) addFollowCounts(profile)
            if (profile.pinnedMilestones.isNotEmpty()) {
                val milestoneCard = ShiftInViewUi.sectionCard(
                    this,
                    ShiftInViewProductCopy.text(this, "Milestones", "Milestone'lar"),
                    ShiftInViewProductCopy.text(this, "Self-chosen contribution milestones — not a credibility score.", "Kullanıcının seçtiği katkı milestone'larıdır — güvenilirlik puanı değildir."),
                )
                profile.pinnedMilestones.take(3).mapNotNull(ShiftInViewProgressRepository::definition).forEach { definition ->
                    milestoneCard.addView(ShiftInViewUi.pill(this, if (ShiftInViewI18n.isTurkish(this)) definition.titleTr else definition.titleEn, "accent"))
                }
                ShiftInViewUi.addCard(body, milestoneCard, this)
            }
            if (profile.showcaseItems.isNotEmpty()) {
                body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Showcase", "Vitrin")))
                profile.showcaseItems.take(3).forEach { item ->
                    val card = ShiftInViewUi.sectionCard(
                        this,
                        item.title,
                        when (item.type) {
                            "public_share" -> ShiftInViewProductCopy.text(this, "Featured Community contribution", "Öne çıkan Community katkısı")
                            "reader_signal" -> ShiftInViewProductCopy.text(this, "Featured technology signal", "Öne çıkan teknoloji sinyali")
                            "collection" -> ShiftInViewProductCopy.text(this, "Featured public collection", "Öne çıkan public koleksiyon")
                            else -> ShiftInViewProductCopy.text(this, "Featured profile item", "Öne çıkan profil öğesi")
                        },
                    )
                    card.setOnClickListener { openShowcaseItem(item) }
                    ShiftInViewUi.addCard(body, card, this)
                }
            }
            addProfileLinks(profile)
            body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Activity & contributions", "Aktivite ve katkılar")) {
                startActivity(Intent(this, ShiftInViewProfileTimelineActivity::class.java).putExtra("profileUid", targetUid))
            })
            if (isOwner) {
                body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Contribution impact", "Katkı etkisi")) {
                    startActivity(Intent(this, ShiftInViewContributionImpactActivity::class.java))
                })
            }
            val insightHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(insightHost)
            ShiftInViewReaderInsights.load(profile, targetUid) { insights ->
                insightHost.removeAllViews()
                val insightCard = ShiftInViewUi.sectionCard(
                    this,
                    ShiftInViewI18n.t(this, "Reader insights"),
                    ShiftInViewI18n.t(this, "Based only on recent public sharing behavior; followers and likes do not affect these insights."),
                )
                if (insights.isEmpty()) {
                    insightCard.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "Not enough public activity yet."), true))
                } else {
                    insights.take(4).forEach { insight ->
                        val detail = if (ShiftInViewI18n.isTurkish(this) && insight.detailTr.isNotBlank()) insight.detailTr else ShiftInViewI18n.t(this, insight.detail)
                        val row = ShiftInViewUi.sectionCard(this, ShiftInViewI18n.t(this, insight.title), detail)
                        insightCard.addView(row)
                    }
                }
                ShiftInViewPremiumExperience.addWhyFollowCard(this, insightHost, profile, insights)
                ShiftInViewUi.addCard(insightHost, insightCard, this)
            }

            if (isOwner) {
                body.addView(ShiftInViewUi.button(this, ShiftInViewProductCopy.text(this, "Open Profile Studio", "Profil Stüdyosunu aç")) {
                    startActivity(Intent(this, ShiftInViewProfileStudioActivity::class.java))
                })
                body.addView(ShiftInViewUi.quietButton(this, "Change profile photo") { chooseProfilePhoto() })
                body.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Change cover image", "Kapak görselini değiştir")) { chooseProfileCover() })
                body.addView(ShiftInViewUi.quietButton(this, "Edit public profile") { editProfile(profile) })
                body.addView(ShiftInViewUi.quietButton(this, "Disable public profile") { confirmDisableProfile() })
            } else {
                if (profile.allowFollow) {
                    ShiftInViewSocialRepository.isFollowing(targetUid) { following -> addFollowButton(following) }
                } else {
                    body.addView(
                        ShiftInViewUi.bodyText(
                            this,
                            ShiftInViewI18n.t(this, "This reader is not accepting new followers."),
                            true,
                        )
                    )
                }
                body.addView(
                    ShiftInViewUi.quietButton(this, "Report or block reader") {
                        startActivity(
                            Intent(this, ShiftInViewSafetyCenterActivity::class.java)
                                .putExtra("targetType", "user")
                                .putExtra("targetId", targetUid)
                                .putExtra("targetLabel", profile.displayName)
                        )
                    },
                    minOf(4, body.childCount),
                )
            }

            body.addView(ShiftInViewUi.section(this, "Public collections"))
            val collections = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(collections)
            ShiftInViewCollectionRepository.loadCollectionsForOwner(targetUid, publicOnly = true) { rows ->
                if (rows.isEmpty()) collections.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No public collections yet."), true))
                rows.forEach { collection ->
                    val card = ShiftInViewUi.sectionCard(this, collection.name, "${collection.itemCount} ${ShiftInViewProductCopy.text(this, "items", "öğe")}")
                    card.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Open collection", "Koleksiyonu aç")) {
                        startActivity(
                            Intent(this, ShiftInViewCollectionDetailActivity::class.java)
                                .putExtra("collectionId", collection.id)
                                .putExtra("collectionName", collection.name)
                                .putExtra("ownerUid", targetUid)
                        )
                    })
                    if (isOwner) addShowcaseAction(card, profile, ShiftInViewProfileShowcaseItem("collection", collection.id, collection.name, collection.id))
                    ShiftInViewUi.addCard(collections, card, this)
                }
            }

            body.addView(ShiftInViewUi.section(this, "Reader technology signals"))
            val readerSignals = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(readerSignals)
            ShiftInViewReaderSignalRepository.loadByOwner(targetUid) { rows ->
                if (rows.isEmpty()) readerSignals.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No reader signals yet."), true))
                rows.take(20).forEach { signal ->
                    val card = ShiftInViewUi.sectionCard(
                        this, signal.title,
                        buildString { append(signal.category.ifBlank { "Technology" }); if (signal.timeHorizon.isNotBlank()) append(" • ${signal.timeHorizon}"); append(" • ${signal.reactionCount} useful • ${signal.commentCount} comments") }
                    )
                    if (signal.summary.isNotBlank()) card.addView(ShiftInViewUi.bodyText(this, signal.summary.take(220)))
                    card.addView(ShiftInViewUi.quietButton(this, ShiftInViewProductCopy.text(this, "Open signal", "Sinyali aç")) {
                        startActivity(Intent(this, ShiftInViewReaderSignalDetailActivity::class.java).putExtra("signalId", signal.id))
                    })
                    if (isOwner) addShowcaseAction(card, profile, ShiftInViewProfileShowcaseItem("reader_signal", signal.id, signal.title, signal.id))
                    ShiftInViewUi.addCard(readerSignals, card, this)
                }
            }

            val highlights = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(ShiftInViewUi.section(this, ShiftInViewProductCopy.text(this, "Profile highlight", "Profil öne çıkanı")))
            body.addView(highlights)
            body.addView(ShiftInViewUi.section(this, "Shared developments"))
            val shares = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            body.addView(shares)
            ShiftInViewSocialRepository.loadSharesForProfile(targetUid) { rows ->
                rows.firstOrNull()?.let { highlight ->
                    ShiftInViewUi.addCard(highlights, ShiftInViewSocialCard.build(this, highlight, showReaderAction = false), this)
                } ?: highlights.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "Highlights appear after the first public contribution.", "İlk herkese açık katkıdan sonra öne çıkanlar burada görünür."), true))
                if (rows.isEmpty()) shares.addView(ShiftInViewUi.bodyText(this, ShiftInViewI18n.t(this, "No public shares yet."), true))
                rows.take(30).forEach { share ->
                    val card = ShiftInViewSocialCard.build(
                        activity = this,
                        share = share,
                        showReaderAction = false,
                    )
                    if (share.id == focusShareId) {
                        card.addView(ShiftInViewUi.pill(this, ShiftInViewI18n.t(this, "You were mentioned here"), "accent"), 0)
                    }
                    if (isOwner) {
                        val ownerActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                        ownerActions.addView(ShiftInViewUi.quietButton(this, "Edit share") {
                            startActivity(Intent(this, ShiftInViewShareToProfileActivity::class.java).putExtra("clusterId", share.clusterId))
                        }, LinearLayout.LayoutParams(0, -2, 1f))
                        ownerActions.addView(ShiftInViewUi.quietButton(this, "Remove from profile") {
                            ShiftInViewSocialRepository.removeProfileShare(share.clusterId) { ok ->
                                if (ok) render() else shiftToast(ShiftInViewI18n.t(this, "Could not remove share"))
                            }
                        }, LinearLayout.LayoutParams(0, -2, 1f))
                        card.addView(ownerActions)
                        addShowcaseAction(card, profile, ShiftInViewProfileShowcaseItem("public_share", share.id, share.title, share.clusterId))
                    }
                    ShiftInViewUi.addCard(shares, card, this)
                }
            }
        }
    }

    private fun addShowcaseAction(host: LinearLayout, profile: ShiftInViewPublicProfile, item: ShiftInViewProfileShowcaseItem) {
        val key = "${item.type}:${item.id}"
        val existing = profile.showcaseItems
        val inShowcase = existing.any { "${it.type}:${it.id}" == key }
        host.addView(ShiftInViewUi.quietButton(this, if (inShowcase)
            ShiftInViewProductCopy.text(this, "Remove from Showcase", "Vitrinden çıkar")
        else ShiftInViewProductCopy.text(this, "Add to Showcase", "Vitrine ekle")) {
            val next = if (inShowcase) existing.filterNot { "${it.type}:${it.id}" == key } else {
                if (existing.size >= 3) {
                    shiftToast(ShiftInViewProductCopy.text(this, "Showcase can hold up to 3 items.", "Vitrinde en fazla 3 öğe olabilir.")); return@quietButton
                }
                existing + item
            }
            ShiftInViewSocialRepository.updateProfileShowcase(next) { ok -> if (ok) render() else shiftToast(ShiftInViewI18n.t(this, "Could not save")) }
        })
    }

    private fun openShowcaseItem(item: ShiftInViewProfileShowcaseItem) {
        when (item.type) {
            "public_share" -> startActivity(Intent(this, ShiftInViewPostDiscussionActivity::class.java).putExtra("shareId", item.id).putExtra("title", item.title))
            "reader_signal" -> startActivity(Intent(this, ShiftInViewReaderSignalDetailActivity::class.java).putExtra("signalId", item.targetId))
            "collection" -> startActivity(Intent(this, ShiftInViewCollectionDetailActivity::class.java).putExtra("collectionId", item.targetId).putExtra("collectionName", item.title).putExtra("ownerUid", targetUid))
        }
    }

    private fun addFollowCounts(profile: ShiftInViewPublicProfile) {
        val counts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        counts.addView(
            ShiftInViewUi.quietButton(this, "${profile.followerCount} ${ShiftInViewI18n.t(this, "followers")}") {
                startActivity(Intent(this, ShiftInViewPeopleListActivity::class.java).putExtra("uid", targetUid).putExtra("mode", "followers"))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        counts.addView(
            ShiftInViewUi.quietButton(this, "${profile.followingCount} ${ShiftInViewI18n.t(this, "following")}") {
                startActivity(Intent(this, ShiftInViewPeopleListActivity::class.java).putExtra("uid", targetUid).putExtra("mode", "following"))
            },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        body.addView(counts)
    }

    private fun addProfileLinks(profile: ShiftInViewPublicProfile) {
        if (profile.websiteUrl.isNotBlank()) addExternalLink("Open website", profile.websiteUrl)
        if (profile.githubUrl.isNotBlank()) addExternalLink("Open GitHub", profile.githubUrl)
        if (profile.linkedinUrl.isNotBlank()) addExternalLink("Open LinkedIn", profile.linkedinUrl)
    }

    private fun addExternalLink(label: String, url: String) {
        body.addView(ShiftInViewUi.quietButton(this, label) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { shiftToast(ShiftInViewI18n.t(this, "Could not open link")) }
        })
    }

    private fun addFollowButton(current: Boolean) {
        val label = if (current) "Following" else "Follow reader"
        body.addView(ShiftInViewUi.button(this, label) {
            ShiftInViewAccountAccess.requireMember(this, ShiftInViewProductCopy.text(this,
                "Following people uses a persistent reader identity.",
                "Kişileri takip etmek kalıcı bir okuyucu kimliği kullanır.")) {
                ShiftInViewSocialRepository.loadMyProfile { myProfile ->
                    if (myProfile == null) {
                        shiftToast(ShiftInViewI18n.t(this, "Set up your public profile first"))
                        startActivity(Intent(this, ShiftInViewPublicProfileActivity::class.java))
                    } else {
                        ShiftInViewSocialRepository.toggleFollow(targetUid) { ok, _ ->
                            if (ok) render() else shiftToast(ShiftInViewI18n.t(this, "Could not update follow"))
                        }
                    }
                }
            }
        }, minOf(2, body.childCount))
    }

    private fun confirmDisableProfile() {
        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Disable public profile?"))
            .setMessage(ShiftInViewI18n.t(this, "Your private Library stays intact. Public shares, comments and reader-follow connections will be removed."))
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Disable")) { _, _ ->
                ShiftInViewSocialRepository.disableMyPublicProfile { ok ->
                    if (ok) render() else shiftToast(ShiftInViewI18n.t(this, "Could not disable public profile"))
                }
            }
            .show()
    }

    private fun editProfile(profile: ShiftInViewPublicProfile?) {
        val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 12, 32, 0) }
        val name = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Display name"); setText(profile?.displayName.orEmpty()) }
        val handle = EditText(this).apply { hint = "@handle"; setText(profile?.handle.orEmpty()) }
        val bio = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Bio"); setText(profile?.bio.orEmpty()); maxLines = 4 }
        val role = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Role or area"); setText(profile?.role.orEmpty()) }
        val location = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Location (optional)"); setText(profile?.location.orEmpty()) }
        val interests = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Interests (up to 6, comma separated)"); setText(profile?.interests?.joinToString(", ").orEmpty()) }
        val expertise = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Expertise areas (up to 8, comma separated)"); setText(profile?.expertiseAreas?.joinToString(", ").orEmpty()) }
        val coverOptions = listOf("Automatic", "AI", "Robotics", "Security", "Semiconductors", "Quantum", "Space", "Biotechnology", "Climate Tech", "Cloud", "Data", "Mobility")
        val coverTheme = Spinner(this).apply {
            adapter = ArrayAdapter(this@ShiftInViewPublicProfileActivity, android.R.layout.simple_spinner_dropdown_item, coverOptions.map { ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, it) })
            val current = profile?.coverTheme.orEmpty()
            setSelection(coverOptions.indexOfFirst { it.equals(current, true) }.takeIf { it >= 0 } ?: 0)
            contentDescription = ShiftInViewProductCopy.text(this@ShiftInViewPublicProfileActivity, "Fallback cover style", "Yedek kapak stili")
        }
        val website = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "Website URL"); setText(profile?.websiteUrl.orEmpty()) }
        val github = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "GitHub URL"); setText(profile?.githubUrl.orEmpty()) }
        val linkedin = EditText(this).apply { hint = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, "LinkedIn URL"); setText(profile?.linkedinUrl.orEmpty()) }
        val allowFollow = privacyCheck("Allow people to follow me", profile?.allowFollow ?: true)
        val discoverable = privacyCheck("Show my profile in people search", profile?.discoverable ?: true)
        val showFollowCounts = privacyCheck("Show follower and following counts", profile?.showFollowCounts ?: true)
        val showContributionStats = privacyCheck("Show contribution statistics", profile?.showContributionStats ?: true)
        listOf(name, handle, bio, role, location, interests, expertise).forEach(wrap::addView)
        wrap.addView(ShiftInViewUi.bodyText(this, ShiftInViewProductCopy.text(this, "Fallback cover style (used when no cover image is uploaded)", "Yedek kapak stili (kapak görseli yüklenmediyse kullanılır)"), true))
        wrap.addView(coverTheme)
        listOf(website, github, linkedin, allowFollow, discoverable, showFollowCounts, showContributionStats).forEach(wrap::addView)

        AlertDialog.Builder(this)
            .setTitle(ShiftInViewI18n.t(this, "Public profile"))
            .setView(wrap)
            .setNegativeButton(ShiftInViewI18n.t(this, "Cancel"), null)
            .setPositiveButton(ShiftInViewI18n.t(this, "Save")) { _, _ ->
                ShiftInViewSocialRepository.updateMyProfile(
                    displayName = name.text.toString(),
                    handle = handle.text.toString(),
                    bio = bio.text.toString(),
                    avatarUrl = profile?.avatarUrl.orEmpty(),
                    role = role.text.toString(),
                    location = location.text.toString(),
                    interests = interests.text.toString().split(",").map { it.trim() }.filter { it.isNotBlank() }.take(6),
                    websiteUrl = website.text.toString().trim(),
                    githubUrl = github.text.toString().trim(),
                    linkedinUrl = linkedin.text.toString().trim(),
                    allowFollow = allowFollow.isChecked,
                    discoverable = discoverable.isChecked,
                    showFollowCounts = showFollowCounts.isChecked,
                    showContributionStats = showContributionStats.isChecked,
                    expertiseAreas = expertise.text.toString().split(",").map { it.trim() }.filter { it.isNotBlank() }.take(8),
                    coverTheme = coverOptions.getOrNull(coverTheme.selectedItemPosition).orEmpty().takeUnless { it == "Automatic" }.orEmpty(),
                ) { ok, error ->
                    if (ok) render() else shiftToast(error ?: ShiftInViewI18n.t(this, "Could not save"))
                }
            }
            .show()
    }

    private fun chooseProfilePhoto() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_PROFILE_PHOTO)
    }

    private fun chooseProfileCover() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, REQUEST_PROFILE_COVER)
    }

    @Deprecated("Deprecated in Android; retained for the profile photo document picker on API 24+.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || requestCode !in setOf(REQUEST_PROFILE_PHOTO, REQUEST_PROFILE_COVER)) return
        val uri = data?.data ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (requestCode == REQUEST_PROFILE_COVER) {
            ShiftInViewSocialRepository.saveProfileCover(uri) { ok, _ ->
                if (ok) { shiftToast(ShiftInViewProductCopy.text(this, "Cover image updated", "Kapak görseli güncellendi")); render() }
                else shiftToast(ShiftInViewProductCopy.text(this, "Could not update cover image", "Kapak görseli güncellenemedi"))
            }
        } else {
            ShiftInViewSocialRepository.saveProfileAvatar(uri) { ok, _ ->
                if (ok) { shiftToast(ShiftInViewI18n.t(this, "Profile photo updated")); render() }
                else shiftToast(ShiftInViewI18n.t(this, "Could not update profile photo"))
            }
        }
    }

    private fun privacyCheck(label: String, checked: Boolean) = CheckBox(this).apply {
        text = ShiftInViewI18n.t(this@ShiftInViewPublicProfileActivity, label)
        isChecked = checked
        minHeight = ShiftInViewUi.dp(this@ShiftInViewPublicProfileActivity, 48)
    }

    private companion object {
        const val REQUEST_PROFILE_PHOTO = 4101
        const val REQUEST_PROFILE_COVER = 4102
    }

}
