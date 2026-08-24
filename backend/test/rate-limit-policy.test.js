"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { nextRateState } = require("../lib/rate-limit-policy");

const DAY = Date.UTC(2026, 7, 14, 10, 0, 0);

test("social rate policy accepts a first action", () => {
  const result = nextRateState(null, DAY, 4000, 100);
  assert.equal(result.allowed, true);
  assert.equal(result.state.count, 1);
});

test("social rate policy blocks actions that arrive too quickly", () => {
  const previous = nextRateState(null, DAY, 4000, 100).state;
  const result = nextRateState(previous, DAY + 1500, 4000, 100);
  assert.equal(result.allowed, false);
  assert.equal(result.reason, "too_fast");
});

test("social rate policy enforces a daily cap", () => {
  const previous = { day: "2026-08-14", count: 100, lastMs: DAY - 10_000 };
  const result = nextRateState(previous, DAY, 4000, 100);
  assert.equal(result.allowed, false);
  assert.equal(result.reason, "daily_limit");
});

test("social rate policy resets the count on a new UTC day", () => {
  const previous = { day: "2026-08-13", count: 100, lastMs: DAY - 10_000 };
  const result = nextRateState(previous, DAY, 4000, 100);
  assert.equal(result.allowed, true);
  assert.equal(result.state.count, 1);
});
