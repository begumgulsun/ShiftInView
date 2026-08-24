package com.shiftinview.app

import android.app.Activity
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.chip.ChipGroup

class ShiftInViewClusterRecyclerAdapter(
    private val onOpen: (ShiftInViewRankedCluster) -> Unit,
    private val onMore: (ShiftInViewRankedCluster) -> Unit,
    private val onLess: (ShiftInViewRankedCluster) -> Unit,
) : ListAdapter<ShiftInViewRankedCluster, ShiftInViewClusterRecyclerAdapter.Holder>(Diff) {

    /** Ephemeral per-card expansion; intentionally does not mutate the user's global feed preference. */
    private val expandedIds = mutableSetOf<String>()

    object Diff : DiffUtil.ItemCallback<ShiftInViewRankedCluster>() {
        override fun areItemsTheSame(oldItem: ShiftInViewRankedCluster, newItem: ShiftInViewRankedCluster): Boolean =
            oldItem.cluster.id == newItem.cluster.id

        override fun areContentsTheSame(oldItem: ShiftInViewRankedCluster, newItem: ShiftInViewRankedCluster): Boolean =
            oldItem == newItem
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val card: MaterialCardView = view.findViewById(R.id.shiftinview_card)
        val media: FrameLayout = view.findViewById(R.id.shiftinview_media_container)
        val sourceMark: TextView = view.findViewById(R.id.shiftinview_source_mark)
        val eyebrow: TextView = view.findViewById(R.id.shiftinview_eyebrow)
        val title: TextView = view.findViewById(R.id.shiftinview_title)
        val summary: TextView = view.findViewById(R.id.shiftinview_summary)
        val labels: ChipGroup = view.findViewById(R.id.shiftinview_labels)
        val chips: ChipGroup = view.findViewById(R.id.shiftinview_chips)
        val artwork: ShiftInViewArtworkView = view.findViewById(R.id.shiftinview_artwork)
        val image: ImageView = view.findViewById(R.id.shiftinview_image)
        val socialMeta: TextView = view.findViewById(R.id.shiftinview_social_meta)
        val usefulQuick: TextView = view.findViewById(R.id.shiftinview_useful_quick)
        val saveQuick: TextView = view.findViewById(R.id.shiftinview_save_quick)
        val discussQuick: TextView = view.findViewById(R.id.shiftinview_discuss_quick)
        val rateQuick: TextView = view.findViewById(R.id.shiftinview_rate_quick)
        val why: TextView = view.findViewById(R.id.shiftinview_why_seen)
        val detailToggle: TextView = view.findViewById(R.id.shiftinview_detail_toggle)
        val actionRow: LinearLayout = view.findViewById(R.id.shiftinview_action_row)
        val menu: TextView = view.findViewById(R.id.shiftinview_menu)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder = Holder(
        LayoutInflater.from(parent.context).inflate(R.layout.shiftinview_item_cluster, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = getItem(position)
        val cluster = row.cluster
        val canonical = row.canonical
        val activity = holder.card.context as Activity

        val sourceName = canonical?.sourceName ?: cluster.sourceNames.firstOrNull().orEmpty()
        val initials = sourceName.split(Regex("\\s+")).filter(String::isNotBlank).take(2).joinToString("") { it.first().uppercase() }.take(2).ifBlank { "S" }
        holder.sourceMark.text = initials
        holder.sourceMark.setTextColor(ShiftInViewUi.textColor(activity))
        holder.sourceMark.background = ShiftInViewUi.roundedBackground(activity, ShiftInViewUi.softSurfaceColor(activity), 10)
        holder.sourceMark.contentDescription = ShiftInViewProductCopy.text(activity, "$sourceName source", "$sourceName kaynağı")

        val detailMode = ShiftInViewAppearance.feedDetail(activity)
        val expanded = cluster.id in expandedIds
        val effectiveMode = if (expanded) ShiftInViewAppearance.FeedDetail.RICH else detailMode
        val showMedia = when (effectiveMode) {
            ShiftInViewAppearance.FeedDetail.RICH -> true
            ShiftInViewAppearance.FeedDetail.BALANCED -> cluster.signalScore >= 82.0 || canonical?.imageUrl?.startsWith("https://") == true
            ShiftInViewAppearance.FeedDetail.MINIMAL -> canonical?.imageUrl?.startsWith("https://") == true && cluster.signalScore >= 90.0
        }
        holder.media.visibility = if (showMedia) View.VISIBLE else View.GONE

        holder.eyebrow.text = buildString {
            append(ShiftInViewI18n.eventType(activity, cluster.eventType).uppercase())
            append(" • ")
            append(ShiftInViewUi.relativeTime(activity, canonical?.publishedAt?.toDate()?.time))
        }
        holder.eyebrow.setTextColor(ShiftInViewUi.mutedColor(activity))
        holder.title.text = ShiftInViewDevelopmentPresentation.title(activity, cluster)
        holder.title.setTextColor(ShiftInViewUi.textColor(activity))
        androidx.core.view.ViewCompat.setAccessibilityHeading(holder.title, true)
        holder.card.contentDescription = ShiftInViewProductCopy.text(
            activity,
            "Open development: ${holder.title.text}. Source: $sourceName.",
            "Gelişmeyi aç: ${holder.title.text}. Kaynak: $sourceName.",
        )

        val compactActions = ShiftInViewDeviceQa.isCompact(activity)
        holder.actionRow.orientation = if (compactActions) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        for (i in 0 until holder.actionRow.childCount) {
            val child = holder.actionRow.getChildAt(i)
            child.layoutParams = LinearLayout.LayoutParams(
                if (compactActions) ViewGroup.LayoutParams.MATCH_PARENT else 0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                if (compactActions) 0f else 1f,
            )
        }

        val summary = ShiftInViewDevelopmentPresentation.summary(activity, cluster, canonical?.summary.orEmpty()).take(280)
        holder.summary.text = summary
        holder.summary.maxLines = if (effectiveMode == ShiftInViewAppearance.FeedDetail.RICH) 3 else 2
        holder.summary.visibility = if (summary.isBlank() || effectiveMode == ShiftInViewAppearance.FeedDetail.MINIMAL) View.GONE else View.VISIBLE
        holder.summary.setTextColor(ShiftInViewUi.textColor(activity))
        val localeKey = if (ShiftInViewI18n.isTurkish(activity)) "tr" else "en"
        if (cluster.localizedTitles[localeKey].isNullOrBlank()) {
            ShiftInViewTranslationManager.translatePresentation(activity, cluster.title, cluster.summary) { translated ->
                if (holder.bindingAdapterPosition != RecyclerView.NO_POSITION && getItem(holder.bindingAdapterPosition).cluster.id == cluster.id) {
                    holder.title.text = translated.title
                    if (cluster.summary.isNotBlank()) {
                        holder.summary.text = translated.summary.take(280)
                        holder.summary.visibility = if (translated.summary.isBlank() || effectiveMode == ShiftInViewAppearance.FeedDetail.MINIMAL) View.GONE else View.VISIBLE
                    }
                }
            }
        }

        holder.artwork.bind(cluster.topics.firstOrNull(), cluster.eventType, cluster.title)
        val articleImageUrl = canonical?.imageUrl.orEmpty()
        val allowArticleImage = ShiftInViewVisualQualityPolicy.allowArticleImage(articleImageUrl, position, currentList)
        ShiftInViewImageLoader.load(holder.image, if (allowArticleImage) articleImageUrl else "") { visible ->
            holder.image.visibility = if (visible) View.VISIBLE else View.GONE
        }

        holder.labels.removeAllViews()
        val labelLimit = when (effectiveMode) {
            ShiftInViewAppearance.FeedDetail.MINIMAL -> 1
            ShiftInViewAppearance.FeedDetail.BALANCED -> 2
            ShiftInViewAppearance.FeedDetail.RICH -> 8
        }
        ShiftInViewLabels.forCluster(cluster).take(labelLimit).forEach { label ->
            holder.labels.addView(ShiftInViewUi.pill(activity, label.text, label.tone))
        }
        holder.labels.visibility = if (holder.labels.childCount == 0) View.GONE else View.VISIBLE

        holder.chips.removeAllViews()
        val sourceLabel = ShiftInViewI18n.t(activity, if (cluster.sourceCount == 1L) "source" else "sources")
        holder.chips.addView(ShiftInViewUi.pill(activity, "${cluster.sourceCount} $sourceLabel"))
        canonical?.sourceType?.takeIf(String::isNotBlank)?.let { type ->
            val sourceTypeLabel = when (type) {
                "primary" -> "Primary source"
                "research" -> "Research source"
                "government" -> "Official source"
                "company_announcement" -> "Company announcement"
                else -> "Secondary source"
            }
            holder.chips.addView(ShiftInViewUi.pill(activity, sourceTypeLabel, if (type == "primary" || type == "research" || type == "government") "positive" else "neutral"))
        }
        val tagLimit = when (effectiveMode) {
            ShiftInViewAppearance.FeedDetail.MINIMAL -> 0
            ShiftInViewAppearance.FeedDetail.BALANCED -> 1
            ShiftInViewAppearance.FeedDetail.RICH -> 4
        }
        if (tagLimit > 0) ShiftInViewTags.typed(cluster.topics, cluster.entities, cluster.eventType, max = tagLimit).forEach { tag ->
            holder.chips.addView(ShiftInViewUi.tagChip(activity, tag.label) { ShiftInViewTags.open(activity, tag) })
        }
        holder.chips.visibility = if (effectiveMode == ShiftInViewAppearance.FeedDetail.MINIMAL) View.GONE else View.VISIBLE

        val reasonLines = ShiftInViewPremiumExperience.reasonLines(activity, row.whySeen)
        val localizedWhy = reasonLines.joinToString(" • ")
        holder.why.text = if (localizedWhy.isBlank()) "" else ShiftInViewProductCopy.text(activity, "Why this: $localizedWhy", "Bunu görme nedenin: $localizedWhy")
        holder.why.visibility = if (localizedWhy.isBlank() || effectiveMode != ShiftInViewAppearance.FeedDetail.RICH) View.GONE else View.VISIBLE
        holder.why.setTextColor(ShiftInViewUi.mutedColor(activity))
        holder.why.isClickable = localizedWhy.isNotBlank()
        holder.why.setOnClickListener {
            if (reasonLines.isEmpty()) return@setOnClickListener
            val message = reasonLines.joinToString("\n") { "• $it" } + "\n\n" + ShiftInViewProductCopy.text(
                activity,
                "These are recommendation reasons, not evidence or credibility signals.",
                "Bunlar öneri nedenleridir; kanıt veya güvenilirlik sinyali değildir.",
            )
            android.app.AlertDialog.Builder(activity)
                .setTitle(ShiftInViewProductCopy.text(activity, "Why you’re seeing this", "Bunu neden görüyorsun?"))
                .setMessage(message)
                .setNegativeButton(ShiftInViewI18n.t(activity, "Close"), null)
                .setPositiveButton(ShiftInViewProductCopy.text(activity, "Personalization controls", "Kişiselleştirme kontrolleri")) { _, _ ->
                    activity.startActivity(Intent(activity, ShiftInViewPersonalizationControlsActivity::class.java))
                }.show()
        }

        val ratingSummary = if (cluster.communityAssessmentCount > 0) {
            " • ★ ${"%.1f".format(cluster.communityImportanceAvg)} ${ShiftInViewI18n.t(activity, "importance")} · ${"%.1f".format(cluster.communityCredibilityAvg)} ${ShiftInViewI18n.t(activity, "credibility")}"
        } else ""
        holder.socialMeta.text = "${cluster.communityReactionCount} ${ShiftInViewI18n.t(activity, "useful")} • ${cluster.communityCommentCount} ${ShiftInViewI18n.t(activity, "comments")}$ratingSummary"
        holder.socialMeta.setTextColor(ShiftInViewUi.mutedColor(activity))
        holder.socialMeta.visibility = if (effectiveMode == ShiftInViewAppearance.FeedDetail.MINIMAL) View.GONE else View.VISIBLE
        holder.rateQuick.visibility = if (effectiveMode == ShiftInViewAppearance.FeedDetail.RICH) View.VISIBLE else View.GONE
        holder.detailToggle.text = ShiftInViewI18n.t(activity, if (expanded) "Less details" else "More details")
        holder.detailToggle.contentDescription = holder.detailToggle.text
        holder.detailToggle.setTextColor(ShiftInViewUi.accentColor(activity))
        holder.detailToggle.visibility = if (detailMode == ShiftInViewAppearance.FeedDetail.RICH) View.GONE else View.VISIBLE
        holder.detailToggle.setOnClickListener {
            if (cluster.id in expandedIds) expandedIds.remove(cluster.id) else expandedIds.add(cluster.id)
            holder.bindingAdapterPosition.takeIf { it != RecyclerView.NO_POSITION }?.let(::notifyItemChanged)
        }

        holder.card.setOnClickListener { onOpen(row) }
        holder.usefulQuick.text = ShiftInViewI18n.t(activity, "Useful")
        holder.usefulQuick.contentDescription = holder.usefulQuick.text
        holder.usefulQuick.setTextColor(ShiftInViewUi.accentColor(activity))
        ShiftInViewSocialRepository.isReacted(cluster.id) { reacted ->
            if (holder.bindingAdapterPosition != RecyclerView.NO_POSITION && getItem(holder.bindingAdapterPosition).cluster.id == cluster.id) {
                holder.usefulQuick.text = ShiftInViewI18n.t(activity, if (reacted) "Useful ✓" else "Useful")
            }
        }
        holder.usefulQuick.setOnClickListener {
            ShiftInViewPremiumExperience.haptic(holder.usefulQuick)
            ShiftInViewSocialRepository.toggleReaction(cluster.id) { ok, reacted, count ->
                if (ok) {
                    holder.usefulQuick.text = ShiftInViewI18n.t(activity, if (reacted) "Useful ✓" else "Useful")
                    val rating = if (cluster.communityAssessmentCount > 0) {
                        " • ★ ${"%.1f".format(cluster.communityImportanceAvg)} ${ShiftInViewI18n.t(activity, "importance")} · ${"%.1f".format(cluster.communityCredibilityAvg)} ${ShiftInViewI18n.t(activity, "credibility")}"
                    } else ""
                    holder.socialMeta.text = "$count ${ShiftInViewI18n.t(activity, "useful")} • ${cluster.communityCommentCount} ${ShiftInViewI18n.t(activity, "comments")}$rating"
                }
            }
        }
        holder.discussQuick.text = ShiftInViewI18n.t(activity, "Comment")
        holder.discussQuick.contentDescription = holder.discussQuick.text
        holder.discussQuick.setTextColor(ShiftInViewUi.accentColor(activity))
        holder.discussQuick.setOnClickListener {
            activity.startActivity(Intent(activity, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", cluster.id))
        }
        holder.rateQuick.text = ShiftInViewI18n.t(activity, "Rate")
        holder.rateQuick.contentDescription = holder.rateQuick.text
        holder.rateQuick.setTextColor(ShiftInViewUi.accentColor(activity))
        holder.rateQuick.setOnClickListener {
            ShiftInViewCommunityUi.showAssessmentDialog(activity, cluster.id) {
                ShiftInViewSocialRepository.loadCommunityStats(cluster.id) { stats ->
                    holder.socialMeta.text = "${stats.reactionCount} ${ShiftInViewI18n.t(activity, "useful")} • ${stats.commentCount} ${ShiftInViewI18n.t(activity, "comments")} • ★ ${"%.1f".format(stats.importanceAvg)} ${ShiftInViewI18n.t(activity, "importance")} · ${"%.1f".format(stats.credibilityAvg)} ${ShiftInViewI18n.t(activity, "credibility")}"
                }
            }
        }
        holder.saveQuick.text = ShiftInViewI18n.t(activity, "Save")
        holder.saveQuick.contentDescription = holder.saveQuick.text
        holder.saveQuick.setTextColor(ShiftInViewUi.accentColor(activity))
        holder.saveQuick.setOnClickListener {
            ShiftInViewPremiumExperience.haptic(holder.saveQuick)
            ShiftInViewLibraryRepository.save(cluster) { ok ->
                if (ok) {
                    val tip = ShiftInViewPremiumExperience.contextualTip(activity, "save")
                    activity.shiftToast(tip ?: ShiftInViewI18n.t(activity, "Saved"))
                }
            }
        }
        holder.menu.contentDescription = ShiftInViewI18n.t(activity, "Development actions")
        holder.menu.setOnClickListener { anchor -> showActions(activity, anchor, row, canonical) }
        ShiftInViewUi.fadeIn(holder.card)
    }

    private fun showActions(
        activity: Activity,
        anchor: View,
        row: ShiftInViewRankedCluster,
        canonical: ShiftInViewArticleCard?,
    ) {
        PopupMenu(anchor.context, anchor).apply {
            menu.add(0, ACTION_SAVE, 0, ShiftInViewI18n.t(activity, "Save development"))
            menu.add(0, ACTION_COLLECTION, 1, ShiftInViewI18n.t(activity, "Add to collection"))

            val shareMenu = menu.addSubMenu(ShiftInViewI18n.t(activity, "Share"))
            shareMenu.add(0, ACTION_SHARE, 0, ShiftInViewI18n.t(activity, "Share"))
            shareMenu.add(0, ACTION_COPY, 1, ShiftInViewI18n.t(activity, "Copy link"))
            shareMenu.add(0, ACTION_SHARE_IMAGE, 2, ShiftInViewI18n.t(activity, "Share as image"))
            shareMenu.add(0, ACTION_SAVE_IMAGE, 3, ShiftInViewI18n.t(activity, "Save summary card"))
            shareMenu.add(0, ACTION_PROFILE_SHARE, 4, ShiftInViewI18n.t(activity, "Share on my profile"))

            val personalizeMenu = menu.addSubMenu(ShiftInViewI18n.t(activity, "Personalize"))
            personalizeMenu.add(0, ACTION_MORE, 0, ShiftInViewI18n.t(activity, "More like this"))
            personalizeMenu.add(0, ACTION_LESS, 1, ShiftInViewI18n.t(activity, "Less like this"))
            personalizeMenu.add(0, ACTION_MATERIAL_ALERT, 2, ShiftInViewI18n.t(activity, "Meaningful-change alerts"))
            row.cluster.topics.firstOrNull()?.let { personalizeMenu.add(0, ACTION_MUTE_7D, 3, ShiftInViewI18n.t(activity, "Mute this topic…")) }
            if (canonical != null) personalizeMenu.add(0, ACTION_HIDE_SOURCE, 4, ShiftInViewI18n.t(activity, "Hide this source"))

            menu.add(0, ACTION_DISCUSSION, 4, ShiftInViewI18n.t(activity, "Discussion"))

            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    ACTION_SAVE -> ShiftInViewLibraryRepository.save(row.cluster) { ok ->
                        if (ok) activity.shiftToast(ShiftInViewI18n.t(activity, "Saved"))
                    }
                    ACTION_COLLECTION -> activity.startActivity(
                        Intent(activity, ShiftInViewCollectionPickerActivity::class.java)
                            .putExtra("clusterId", row.cluster.id)
                    )
                    ACTION_SHARE -> ShiftInViewShare.shareDevelopment(activity, ShiftInViewDevelopmentPresentation.title(activity, row.cluster), row.cluster.id, canonical?.canonicalUrl.orEmpty(), ShiftInViewDevelopmentPresentation.summary(activity, row.cluster, canonical?.summary.orEmpty()))
                    ACTION_COPY -> ShiftInViewShare.copyDevelopmentLink(activity, row.cluster.id, canonical?.canonicalUrl.orEmpty())
                    ACTION_MORE -> onMore(row)
                    ACTION_LESS -> onLess(row)
                    ACTION_SHARE_IMAGE -> ShiftInViewShareCard.share(activity, row.cluster, canonical?.summary.orEmpty(), canonical?.canonicalUrl.orEmpty())
                    ACTION_SAVE_IMAGE -> ShiftInViewShareCard.save(activity, row.cluster, canonical?.summary.orEmpty())
                    ACTION_MATERIAL_ALERT -> ShiftInViewMaterialAlertRepository.toggle(row.cluster.id) { ok, enabled -> if (ok) activity.shiftToast(ShiftInViewI18n.t(activity, if (enabled) "Meaningful-change alerts enabled" else "Meaningful-change alerts disabled")) }
                    ACTION_PROFILE_SHARE -> activity.startActivity(Intent(activity, ShiftInViewShareToProfileActivity::class.java).putExtra("clusterId", row.cluster.id))
                    ACTION_DISCUSSION -> activity.startActivity(Intent(activity, ShiftInViewCommentsActivity::class.java).putExtra("clusterId", row.cluster.id))
                    ACTION_MUTE_7D -> row.cluster.topics.firstOrNull()?.let { topic -> showMuteOptions(activity, topic) }
                    ACTION_HIDE_SOURCE -> canonical?.let { hideSource(activity, row, it) }
                }
                true
            }
            show()
        }
    }

    private fun showMuteOptions(activity: Activity, topic: String) {
        val labels = arrayOf(
            ShiftInViewI18n.t(activity, "7 days"),
            ShiftInViewI18n.t(activity, "30 days"),
            ShiftInViewI18n.t(activity, "Until I unmute"),
        )
        android.app.AlertDialog.Builder(activity)
            .setTitle(ShiftInViewI18n.t(activity, "Mute this topic…"))
            .setItems(labels) { _, which ->
                val days = when (which) { 0 -> 7; 1 -> 30; else -> null }
                val confirmation = when (which) {
                    0 -> "Topic muted for 7 days"
                    1 -> "Topic muted for 30 days"
                    else -> "Topic muted"
                }
                ShiftInViewMuteRepository.mute("topic", topic, days) { ok ->
                    if (ok) ShiftInViewUndo.show(activity, confirmation) { ShiftInViewMuteRepository.unmute("topic", topic) }
                }
            }
            .setNegativeButton(ShiftInViewI18n.t(activity, "Cancel"), null)
            .show()
    }

    private fun hideSource(activity: Activity, row: ShiftInViewRankedCluster, article: ShiftInViewArticleCard) {
        ShiftInViewPersonalizationActionRepository.recordFeedback(article, "hide_source") { ok ->
            if (!ok) return@recordFeedback
            val previous = currentList.toList()
            submitList(previous.filterNot { it.cluster.id == row.cluster.id })
            ShiftInViewUndo.show(activity, "Source hidden") {
                ShiftInViewPersonalizationRepository.unhideSourceByName(article.sourceName) { restored -> if (restored) submitList(previous) }
            }
        }
    }

    private companion object {
        const val ACTION_SAVE = 1
        const val ACTION_COLLECTION = 2
        const val ACTION_SHARE = 3
        const val ACTION_COPY = 4
        const val ACTION_MORE = 5
        const val ACTION_LESS = 6
        const val ACTION_HIDE_SOURCE = 7
        const val ACTION_SHARE_IMAGE = 8
        const val ACTION_SAVE_IMAGE = 9
        const val ACTION_MATERIAL_ALERT = 10
        const val ACTION_MUTE_7D = 11
        const val ACTION_PROFILE_SHARE = 12
        const val ACTION_DISCUSSION = 13
    }
}
