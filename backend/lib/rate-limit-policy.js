"use strict";

function utcDay(ms) {
  return new Date(ms).toISOString().slice(0, 10);
}

function nextRateState(previous, nowMs, minIntervalMs, dailyMax) {
  const lastMs = Number(previous?.lastMs || 0);
  if (lastMs > 0 && nowMs - lastMs < minIntervalMs) {
    return { allowed: false, reason: "too_fast", state: previous || {} };
  }
  const day = utcDay(nowMs);
  const count = previous?.day === day ? Number(previous?.count || 0) + 1 : 1;
  if (count > dailyMax) {
    return { allowed: false, reason: "daily_limit", state: previous || {} };
  }
  return { allowed: true, reason: "ok", state: { day, count, lastMs: nowMs } };
}

module.exports = { utcDay, nextRateState };
