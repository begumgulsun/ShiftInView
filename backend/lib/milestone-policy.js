"use strict";

const ALLOWED_MILESTONE_IDS = new Set([
  "first_shift", "active_5", "active_15", "explorer_10", "explorer_50",
  "sources_5", "sources_15", "saved_10", "community_1", "signal_1",
  "research_1", "forecast_1", "claim_map_1",
  "early_eyes_3", "early_eyes_5", "early_eyes_8", "sources_30", "community_10", "signal_5",
  "research_3", "forecast_5", "claim_map_3",
  "daily_route_5", "daily_route_15", "daily_route_30",
]);

function unlockedMilestones(metrics = {}) {
  const value = (name) => Math.max(0, Number(metrics[name] || 0));
  const unlocked = new Set();
  if (value("active30") >= 1) unlocked.add("first_shift");
  if (value("dailyRouteDayCount") >= 5) unlocked.add("daily_route_5");
  if (value("dailyRouteDayCount") >= 15) unlocked.add("daily_route_15");
  if (value("dailyRouteDayCount") >= 30) unlocked.add("daily_route_30");
  if (value("active30") >= 5) unlocked.add("active_5");
  if (value("active30") >= 15) unlocked.add("active_15");
  if (value("readingCount") >= 10) unlocked.add("explorer_10");
  if (value("readingCount") >= 50) unlocked.add("explorer_50");
  if (value("sourceCount") >= 5) unlocked.add("sources_5");
  if (value("sourceCount") >= 15) unlocked.add("sources_15");
  if (value("savedCount") >= 10) unlocked.add("saved_10");
  if (value("publicPostCount") >= 1) unlocked.add("community_1");
  if (value("readerSignalCount") >= 1) unlocked.add("signal_1");
  if (value("researchRoomCount") >= 1) unlocked.add("research_1");
  if (value("resolvedForecastCount") >= 1) unlocked.add("forecast_1");
  if (value("claimMapCount") >= 1) unlocked.add("claim_map_1");
  if (value("earlySpotCount") >= 3) unlocked.add("early_eyes_3");
  if (value("earlySpotCount") >= 5) unlocked.add("early_eyes_5");
  if (value("earlySpotCount") >= 8) unlocked.add("early_eyes_8");
  if (value("sourceCount") >= 30) unlocked.add("sources_30");
  if (value("publicPostCount") >= 10) unlocked.add("community_10");
  if (value("readerSignalCount") >= 5) unlocked.add("signal_5");
  if (value("researchRoomCount") >= 3) unlocked.add("research_3");
  if (value("resolvedForecastCount") >= 5) unlocked.add("forecast_5");
  if (value("claimMapCount") >= 3) unlocked.add("claim_map_3");
  return unlocked;
}

function normalizePinnedMilestones(values) {
  if (!Array.isArray(values)) return [];
  return [...new Set(values.map((value) => String(value || "").trim()).filter(Boolean))].slice(0, 3);
}

module.exports = { ALLOWED_MILESTONE_IDS, unlockedMilestones, normalizePinnedMilestones };
