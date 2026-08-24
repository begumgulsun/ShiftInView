"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { ALLOWED_MILESTONE_IDS, unlockedMilestones, normalizePinnedMilestones } = require("../lib/milestone-policy");

test("milestones reward knowledge habits without points or consecutive streaks", () => {
  const unlocked = unlockedMilestones({ active30: 5, readingCount: 12, sourceCount: 6, savedCount: 3 });
  assert.equal(unlocked.has("active_5"), true);
  assert.equal(unlocked.has("explorer_10"), true);
  assert.equal(unlocked.has("sources_5"), true);
  assert.equal(unlocked.has("active_15"), false);
});

test("contribution milestones unlock only from matching contribution evidence", () => {
  const unlocked = unlockedMilestones({ publicPostCount: 1, researchRoomCount: 1, resolvedForecastCount: 0 });
  assert.equal(unlocked.has("community_1"), true);
  assert.equal(unlocked.has("research_1"), true);
  assert.equal(unlocked.has("forecast_1"), false);
});

test("pinned milestone requests are de-duplicated and capped at three", () => {
  const normalized = normalizePinnedMilestones(["first_shift", "first_shift", "sources_5", "research_1", "claim_map_1"]);
  assert.deepEqual(normalized, ["first_shift", "sources_5", "research_1"]);
  normalized.forEach((id) => assert.equal(ALLOWED_MILESTONE_IDS.has(id), true));
});


test("early discovery achievements progress in stages without unlocking a frame by themselves", () => {
  const three = unlockedMilestones({ earlySpotCount: 3 });
  assert.equal(three.has("early_eyes_3"), true);
  assert.equal(three.has("early_eyes_5"), false);
  const five = unlockedMilestones({ earlySpotCount: 5 });
  assert.equal(five.has("early_eyes_5"), true);
  assert.equal(five.has("early_eyes_8"), false);
  const eight = unlockedMilestones({ earlySpotCount: 8 });
  assert.equal(eight.has("early_eyes_8"), true);
});

test("today's route milestones reward repeated current-awareness without streak pressure", () => {
  const five = unlockedMilestones({ dailyRouteDayCount: 5 });
  assert.equal(five.has("daily_route_5"), true);
  assert.equal(five.has("daily_route_15"), false);
  const thirty = unlockedMilestones({ dailyRouteDayCount: 30 });
  assert.equal(thirty.has("daily_route_30"), true);
});
