package com.shiftinview.app

import kotlin.math.roundToInt

/** Pure policy for comment quality feedback. Deliberately independent from Signal Score. */
object ShiftInViewCommentEvaluationPolicy {
    private const val PRIOR_HELPFUL = 2.0
    private const val PRIOR_NOT_HELPFUL = 2.0

    fun helpfulPercent(helpful: Long, notHelpful: Long): Int {
        val up = helpful.coerceAtLeast(0L).toDouble()
        val down = notHelpful.coerceAtLeast(0L).toDouble()
        return (((up + PRIOR_HELPFUL) / (up + down + PRIOR_HELPFUL + PRIOR_NOT_HELPFUL)) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    }

    fun helpfulPercent(counts: Map<String, Long>): Int = helpfulPercent(
        helpful = counts["useful"] ?: 0L,
        notHelpful = counts["not_useful"] ?: 0L,
    )
}
