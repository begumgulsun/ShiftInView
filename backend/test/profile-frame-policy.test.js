"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { FRAME_IDS, unlockedFrames, normalizeFrameId } = require("../lib/profile-frame-policy");

test("frames are deliberately much rarer than ordinary milestones", () => {
  const low = unlockedFrames({ active30: 19, readingCount: 119, sourceCount: 24, publicPostCount: 12, earlySpotCount: 8 });
  assert.equal(low.size, 0);
  const mature = unlockedFrames({ active30: 24, readingCount: 150, sourceCount: 35, savedCount: 70, publicPostCount: 16, earlySpotCount: 10 });
  assert.equal(mature.has("signal_orbit"), true);
  assert.equal(mature.has("curator_line"), true);
  assert.equal(mature.has("early_eyes_signature"), true);
});

test("verified signature is server-owned rather than grindable", () => {
  assert.equal(unlockedFrames({}, false).has("verified_signature"), false);
  assert.equal(unlockedFrames({}, true).has("verified_signature"), true);
});

test("unknown frames normalize to standard", () => {
  assert.equal(normalizeFrameId("signal_orbit"), "signal_orbit");
  assert.equal(normalizeFrameId("sparkle-shop-frame"), "");
  FRAME_IDS.forEach((id) => assert.equal(normalizeFrameId(id), id));
});

test("daily route frame stays rare even after route achievements unlock", () => {
  const achievementLevel = unlockedFrames({ dailyRouteDayCount: 30, active30: 18, readingCount: 120, sourceCount: 24 });
  assert.equal(achievementLevel.has("shift_compass"), false);
  const longTerm = unlockedFrames({ dailyRouteDayCount: 45, active30: 22, readingCount: 180, sourceCount: 35 });
  assert.equal(longTerm.has("shift_compass"), true);
});
