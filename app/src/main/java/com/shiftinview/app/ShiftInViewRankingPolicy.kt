package com.shiftinview.app

/**
 * Named, versioned coefficients for the personalized client ranking layer.
 *
 * These are product heuristics, not learned or statistically calibrated parameters.
 * Raw source count is treated only as a small coverage-breadth hint; independent
 * reporting is evaluated separately by the server-owned intelligence pipeline.
 */
object ShiftInViewRankingPolicy {
    const val MODEL_VERSION = "personalization-v2.2"

    const val INTEREST_MATCH = 2.0
    const val FOLLOW_MATCH = 3.2
    const val SOURCE_FOLLOW_MATCH = 2.6
    const val PRIMARY_SOURCE = 1.3

    const val COVERAGE_BREADTH_PER_SOURCE = 0.12
    const val COVERAGE_BREADTH_CAP = 4L

    const val NEEDS_REVIEW_PENALTY = 1.0
    const val ALREADY_READ_PENALTY = 1.0
    const val FRESHNESS_WINDOW_HOURS = 48.0
    const val FRESHNESS_DIVISOR = 12.0
}
