"use strict";

/**
 * Comment evaluation is intentionally slower and more bounded than lightweight emoji reactions.
 * One account should never be able to spray hundreds of Helpful/Not helpful votes in minutes.
 * This is an anti-abuse throttle, not a credibility weighting system.
 */
const COMMENT_EVALUATION_MIN_INTERVAL_MS = 500;
const COMMENT_EVALUATION_DAILY_MAX = 300;


function commentCommunityQualityScore(reactionCounts = {}, replyCount = 0) {
  const useful = Math.max(0, Number(reactionCounts.useful || 0));
  const notUseful = Math.max(0, Number(reactionCounts.not_useful || 0));
  // Beta(2,2) prior: one vote never becomes 0%/100%. This is community helpfulness, not truth.
  const helpfulPercent = ((useful + 2) / (useful + notUseful + 4)) * 100;
  const confidence = Math.log(1 + useful + notUseful) * 4;
  const discussion = Math.log(1 + Math.max(0, Number(replyCount || 0))) * 2;
  return Math.round((helpfulPercent + confidence + discussion) * 1000) / 1000;
}

function commentEvaluationRatePolicy() {
  return { minIntervalMs: COMMENT_EVALUATION_MIN_INTERVAL_MS, dailyMax: COMMENT_EVALUATION_DAILY_MAX };
}

module.exports = {
  COMMENT_EVALUATION_MIN_INTERVAL_MS,
  COMMENT_EVALUATION_DAILY_MAX,
  commentEvaluationRatePolicy,
  commentCommunityQualityScore,
};
