package com.shiftinview.app

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import com.google.android.material.chip.Chip

/**
 * Calm social-quality signals for posts and comments.
 * Reader feedback never changes factual confidence, evidence quality or Signal Score.
 */
object ShiftInViewSocialReactionUi {
    private data class ReactionSpec(val key: String, val en: String, val tr: String)

    private val postSpecs = listOf(
        ReactionSpec("insightful", "Insightful", "Ufuk açıcı"),
        ReactionSpec("curious", "👀", "👀"),
        ReactionSpec("idea", "💡", "💡"),
        ReactionSpec("needs_evidence", "Needs evidence", "Kanıt gerekli"),
    )

    /** Helpful/not-helpful are rendered as one calm percentage, so the remaining chips are contextual. */
    private val commentContextSpecs = listOf(
        ReactionSpec("insightful", "Insightful", "Ufuk açıcı"),
        ReactionSpec("curious", "👀", "👀"),
        ReactionSpec("idea", "💡", "💡"),
        ReactionSpec("needs_evidence", "Needs evidence", "Kanıt gerekli"),
    )

    fun postReactionRow(
        activity: Activity,
        shareId: String,
        initialCounts: Map<String, Long>,
        onChanged: ((String, Long) -> Unit)? = null,
    ): HorizontalScrollView = reactionRow(
        activity = activity,
        specs = postSpecs,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewSocialRepository.isPostReactionSelected(shareId, key, done) },
        toggle = { key, done -> ShiftInViewSocialRepository.togglePostReaction(shareId, key, done) },
        onChanged = onChanged,
    )

    fun postCommentEvaluation(
        activity: Activity,
        shareId: String,
        commentId: String,
        initialCounts: Map<String, Long>,
        onChanged: (() -> Unit)? = null,
    ): LinearLayout = evaluationBlock(
        activity = activity,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewSocialRepository.isPostCommentReactionSelected(shareId, commentId, key, done) },
        toggle = { key, done -> ShiftInViewSocialRepository.togglePostCommentLike(shareId, commentId, key, done) },
        onChanged = onChanged,
    )

    fun developmentCommentEvaluation(
        activity: Activity,
        clusterId: String,
        commentId: String,
        initialCounts: Map<String, Long>,
        onChanged: (() -> Unit)? = null,
    ): LinearLayout = evaluationBlock(
        activity = activity,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewSocialRepository.isCommentReactionSelected(clusterId, commentId, key, done) },
        toggle = { key, done -> ShiftInViewSocialRepository.toggleCommentLike(clusterId, commentId, key, done) },
        onChanged = onChanged,
    )

    fun readerSignalCommentEvaluation(
        activity: Activity,
        signalId: String,
        commentId: String,
        initialCounts: Map<String, Long>,
        onChanged: (() -> Unit)? = null,
    ): LinearLayout = evaluationBlock(
        activity = activity,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewReaderSignalRepository.isCommentReactionSelected(signalId, commentId, key, done) },
        toggle = { key, done -> ShiftInViewReaderSignalRepository.toggleCommentReaction(signalId, commentId, key, done) },
        onChanged = onChanged,
    )

    fun commentReactionRow(
        activity: Activity,
        shareId: String,
        commentId: String,
        initialCounts: Map<String, Long>,
        onChanged: ((String, Long) -> Unit)? = null,
    ): HorizontalScrollView = reactionRow(
        activity = activity,
        specs = commentContextSpecs,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewSocialRepository.isPostCommentReactionSelected(shareId, commentId, key, done) },
        toggle = { key, done -> ShiftInViewSocialRepository.togglePostCommentLike(shareId, commentId, key, done) },
        onChanged = onChanged,
    )

    fun developmentCommentReactionRow(
        activity: Activity,
        clusterId: String,
        commentId: String,
        initialCounts: Map<String, Long>,
        onChanged: ((String, Long) -> Unit)? = null,
    ): HorizontalScrollView = reactionRow(
        activity = activity,
        specs = commentContextSpecs,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewSocialRepository.isCommentReactionSelected(clusterId, commentId, key, done) },
        toggle = { key, done -> ShiftInViewSocialRepository.toggleCommentLike(clusterId, commentId, key, done) },
        onChanged = onChanged,
    )

    fun readerSignalCommentReactionRow(
        activity: Activity,
        signalId: String,
        commentId: String,
        initialCounts: Map<String, Long>,
        onChanged: ((String, Long) -> Unit)? = null,
    ): HorizontalScrollView = reactionRow(
        activity = activity,
        specs = commentContextSpecs,
        initialCounts = initialCounts,
        isSelected = { key, done -> ShiftInViewReaderSignalRepository.isCommentReactionSelected(signalId, commentId, key, done) },
        toggle = { key, done -> ShiftInViewReaderSignalRepository.toggleCommentReaction(signalId, commentId, key, done) },
        onChanged = onChanged,
    )

    private fun evaluationBlock(
        activity: Activity,
        initialCounts: Map<String, Long>,
        isSelected: (String, (Boolean) -> Unit) -> Unit,
        toggle: (String, (Boolean, Boolean, Long) -> Unit) -> Unit,
        onChanged: (() -> Unit)?,
    ): LinearLayout {
        val counts = initialCounts.toMutableMap()
        if (!counts.containsKey("useful")) counts["useful"] = 0L
        if (!counts.containsKey("not_useful")) counts["not_useful"] = 0L
        val selected = mutableMapOf("useful" to false, "not_useful" to false)

        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, ShiftInViewUi.dp(activity, 3), 0, ShiftInViewUi.dp(activity, 4))
        }
        val scoreChip = Chip(activity).apply {
            isClickable = true
            isCheckable = false
            textSize = 12f
            chipStrokeWidth = 0f
            setTextColor(ShiftInViewUi.textColor(activity))
            contentDescription = ShiftInViewProductCopy.text(activity, "General evaluation. Tap to learn how it works.", "Genel değerlendirme. Nasıl çalıştığını öğrenmek için dokun.")
        }
        val voteRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; visibility = android.view.View.GONE }
        val evaluateButton = ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Evaluate", "Değerlendir")) { }
        val helpfulButton = ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Helpful", "Yararlı")) { }
        val notHelpfulButton = ShiftInViewUi.quietButton(activity, ShiftInViewProductCopy.text(activity, "Not helpful", "Yararlı değil")) { }

        fun refresh() {
            val total = (counts["useful"] ?: 0L) + (counts["not_useful"] ?: 0L)
            val pct = ShiftInViewCommentEvaluationPolicy.helpfulPercent(counts)
            scoreChip.text = if (total <= 0L) {
                ShiftInViewProductCopy.text(activity, "General evaluation · new", "Genel değerlendirme · yeni")
            } else {
                ShiftInViewProductCopy.text(activity, "General evaluation · $pct% helpful", "Genel değerlendirme · %$pct yararlı")
            }
            val rgb = when {
                total <= 0L -> ShiftInViewUi.mutedColor(activity)
                pct >= 68 -> Color.rgb(40, 139, 105)
                pct >= 45 -> ShiftInViewUi.accentColor(activity)
                else -> Color.rgb(190, 132, 45)
            }
            scoreChip.chipBackgroundColor = ColorStateList.valueOf(Color.argb(34, Color.red(rgb), Color.green(rgb), Color.blue(rgb)))
            helpfulButton.text = ShiftInViewProductCopy.text(activity, if (selected["useful"] == true) "Helpful ✓" else "Helpful", if (selected["useful"] == true) "Yararlı ✓" else "Yararlı")
            notHelpfulButton.text = ShiftInViewProductCopy.text(activity, if (selected["not_useful"] == true) "Not helpful ✓" else "Not helpful", if (selected["not_useful"] == true) "Yararlı değil ✓" else "Yararlı değil")
        }

        fun applyToggle(key: String) {
            val opposite = if (key == "useful") "not_useful" else "useful"
            val oppositeWasSelected = selected[opposite] == true
            toggle(key) { ok, active, count ->
                if (ok) {
                    counts[key] = count
                    selected[key] = active
                    if (active && oppositeWasSelected) {
                        selected[opposite] = false
                        counts[opposite] = ((counts[opposite] ?: 0L) - 1L).coerceAtLeast(0L)
                    }
                    refresh()
                    onChanged?.invoke()
                }
            }
        }

        scoreChip.setOnClickListener {
            val total = (counts["useful"] ?: 0L) + (counts["not_useful"] ?: 0L)
            val pct = ShiftInViewCommentEvaluationPolicy.helpfulPercent(counts)
            val detail = buildString {
                append(ShiftInViewProductCopy.text(
                    activity,
                    "General evaluation summarizes Helpful and Not helpful feedback with a neutral starting point, so one early vote never appears as 100%.",
                    "Genel değerlendirme, Yararlı ve Yararlı değil geri bildirimlerini nötr bir başlangıçla dengeler; bu yüzden ilk tek oy hiçbir zaman %100 gibi görünmez."
                ))
                append("\n\n")
                append(ShiftInViewProductCopy.text(
                    activity,
                    "Needs evidence and the other reactions are shown separately. This is reader feedback — not factual accuracy, credibility, evidence quality or Signal Score.",
                    "Kanıt gerekli ve diğer tepkiler ayrı gösterilir. Bu, okuyucu geri bildirimidir; doğruluk, güvenilirlik, kanıt kalitesi veya Signal Score değildir."
                ))
                if (total > 0L) {
                    append("\n\n")
                    append(ShiftInViewProductCopy.text(activity, "Current smoothed result: $pct% helpful.", "Mevcut dengelenmiş sonuç: %$pct yararlı."))
                }
            }
            AlertDialog.Builder(activity)
                .setTitle(ShiftInViewProductCopy.text(activity, "How General evaluation works", "Genel değerlendirme nasıl çalışır?"))
                .setMessage(detail)
                .setPositiveButton(ShiftInViewProductCopy.text(activity, "Got it", "Anladım"), null)
                .show()
        }
        helpfulButton.setOnClickListener { applyToggle("useful") }
        notHelpfulButton.setOnClickListener { applyToggle("not_useful") }
        voteRow.addView(helpfulButton, LinearLayout.LayoutParams(0, -2, 1f))
        voteRow.addView(notHelpfulButton, LinearLayout.LayoutParams(0, -2, 1f))
        evaluateButton.setOnClickListener {
            val opening = voteRow.visibility != android.view.View.VISIBLE
            voteRow.visibility = if (opening) android.view.View.VISIBLE else android.view.View.GONE
            evaluateButton.text = ShiftInViewProductCopy.text(activity, if (opening) "Close evaluation" else "Evaluate", if (opening) "Değerlendirmeyi kapat" else "Değerlendir")
        }
        val headlineRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        headlineRow.addView(scoreChip, LinearLayout.LayoutParams(0, -2, 1f))
        headlineRow.addView(evaluateButton)
        container.addView(headlineRow)
        container.addView(voteRow)

        refresh()
        isSelected("useful") { active -> selected["useful"] = active; refresh() }
        isSelected("not_useful") { active -> selected["not_useful"] = active; refresh() }
        return container
    }

    private fun reactionRow(
        activity: Activity,
        specs: List<ReactionSpec>,
        initialCounts: Map<String, Long>,
        isSelected: (String, (Boolean) -> Unit) -> Unit,
        toggle: (String, (Boolean, Boolean, Long) -> Unit) -> Unit,
        onChanged: ((String, Long) -> Unit)?,
    ): HorizontalScrollView {
        val counts = initialCounts.toMutableMap()
        val scroll = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = android.view.View.OVER_SCROLL_NEVER
            contentDescription = ShiftInViewProductCopy.text(activity, "Reader reactions", "Okuyucu tepkileri")
        }
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ShiftInViewUi.dp(activity, 4), 0, ShiftInViewUi.dp(activity, 4))
        }
        val reactionChips = mutableListOf<Chip>()
        val reactChip = Chip(activity).apply {
            isClickable = true
            isCheckable = false
            text = ShiftInViewProductCopy.text(activity, "React", "Tepki ver")
            textSize = 11.5f
            chipMinHeight = ShiftInViewUi.dp(activity, 36).toFloat()
            chipStrokeWidth = 0f
            chipBackgroundColor = ColorStateList.valueOf(ShiftInViewUi.softSurfaceColor(activity))
            setTextColor(ShiftInViewUi.accentColor(activity))
        }
        row.addView(reactChip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = ShiftInViewUi.dp(activity, 6) })
        specs.forEach { spec ->
            var selected = false
            val chip = Chip(activity).apply {
                isClickable = true
                isCheckable = false
                visibility = android.view.View.GONE
                textSize = 11.5f
                chipMinHeight = ShiftInViewUi.dp(activity, 36).toFloat()
                chipStrokeWidth = 0f
                setTextColor(ShiftInViewUi.textColor(activity))
                updateReactionChip(activity, this, spec, counts[spec.key] ?: 0L, false)
            }
            reactionChips += chip
            isSelected(spec.key) { active ->
                selected = active
                updateReactionChip(activity, chip, spec, counts[spec.key] ?: 0L, active)
            }
            chip.setOnClickListener {
                toggle(spec.key) { ok, active, count ->
                    if (ok) {
                        selected = active
                        counts[spec.key] = count
                        updateReactionChip(activity, chip, spec, count, selected)
                        onChanged?.invoke(spec.key, count)
                    }
                }
            }
            row.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = ShiftInViewUi.dp(activity, 6)
            })
        }
        reactChip.setOnClickListener {
            val opening = reactionChips.firstOrNull()?.visibility != android.view.View.VISIBLE
            reactionChips.forEach { it.visibility = if (opening) android.view.View.VISIBLE else android.view.View.GONE }
            reactChip.text = ShiftInViewProductCopy.text(activity, if (opening) "Close reactions" else "React", if (opening) "Tepkileri kapat" else "Tepki ver")
        }
        scroll.addView(row)
        return scroll
    }

    private fun updateReactionChip(activity: Activity, chip: Chip, spec: ReactionSpec, count: Long, selected: Boolean) {
        val label = ShiftInViewProductCopy.text(activity, spec.en, spec.tr)
        chip.text = buildString {
            append(label)
            if (count > 0) append(" ").append(count)
            if (selected) append(" ✓")
        }
        val base = if (selected) ShiftInViewUi.accentColor(activity) else ShiftInViewUi.softSurfaceColor(activity)
        chip.chipBackgroundColor = ColorStateList.valueOf(
            if (selected) Color.argb(34, Color.red(base), Color.green(base), Color.blue(base)) else base
        )
        chip.contentDescription = chip.text
    }
}
