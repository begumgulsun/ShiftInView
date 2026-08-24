"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { commentEvaluationRatePolicy, commentCommunityQualityScore } = require("../lib/community-quality-policy");

test("comment evaluation uses a restrained account-level anti-abuse throttle", () => {
  const policy = commentEvaluationRatePolicy();
  assert.ok(policy.minIntervalMs >= 500);
  assert.ok(policy.dailyMax <= 300);
  assert.ok(policy.dailyMax >= 50);
});


test("smoothed community score is bounded and confidence-aware", () => {
  const neutral = commentCommunityQualityScore({}, 0);
  const oneHelpful = commentCommunityQualityScore({ useful: 1 }, 0);
  const oneNotHelpful = commentCommunityQualityScore({ not_useful: 1 }, 0);
  const established = commentCommunityQualityScore({ useful: 28, not_useful: 2 }, 6);
  assert.equal(neutral, 50);
  assert.ok(oneHelpful > 50 && oneHelpful < 75);
  assert.ok(oneNotHelpful < 50 && oneNotHelpful > 25);
  assert.ok(established > oneHelpful);
});
