"use strict";

const FRAME_IDS = new Set([
  "signal_orbit",
  "curator_line",
  "research_arc",
  "forecast_compass",
  "early_eyes_signature",
  "verified_signature",
  "shift_compass",
]);

function n(metrics, key) { return Math.max(0, Number(metrics?.[key] || 0)); }

function unlockedFrames(metrics = {}, expertVerified = false) {
  const out = new Set();
  if (n(metrics, "active30") >= 20 && n(metrics, "readingCount") >= 120 && n(metrics, "sourceCount") >= 25) out.add("signal_orbit");
  if (n(metrics, "savedCount") >= 60 && n(metrics, "sourceCount") >= 30 && n(metrics, "publicPostCount") >= 8) out.add("curator_line");
  if (n(metrics, "researchRoomCount") >= 4 && n(metrics, "claimMapCount") >= 4 && n(metrics, "sourceCount") >= 25) out.add("research_arc");
  if (n(metrics, "resolvedForecastCount") >= 10 && n(metrics, "active30") >= 18) out.add("forecast_compass");
  if (n(metrics, "earlySpotCount") >= 10 && n(metrics, "publicPostCount") >= 15 && n(metrics, "active30") >= 22) out.add("early_eyes_signature");
  if (n(metrics, "dailyRouteDayCount") >= 45 && n(metrics, "readingCount") >= 150 && n(metrics, "sourceCount") >= 30 && n(metrics, "active30") >= 20) out.add("shift_compass");
  if (expertVerified === true) out.add("verified_signature");
  return out;
}

function normalizeFrameId(value) {
  const id = String(value || "").trim().slice(0, 60);
  return id && FRAME_IDS.has(id) ? id : "";
}

module.exports = { FRAME_IDS, unlockedFrames, normalizeFrameId };
