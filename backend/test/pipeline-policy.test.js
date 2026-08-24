"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const p = require("../lib/pipeline-policy");

test("pipeline event does not reacquire a completed receipt", () => {
  assert.equal(p.shouldAcquireLease({ status: "succeeded" }, 10_000), false);
});

test("pipeline event does not race an active lease", () => {
  const prior = { status: "processing", startedAt: { toMillis: () => 9_000 } };
  assert.equal(p.shouldAcquireLease(prior, 10_000, 5_000), false);
});

test("failed or stale receipts are retryable", () => {
  assert.equal(p.shouldAcquireLease({ status: "failed" }, 10_000), true);
  const stale = { status: "processing", startedAt: { toMillis: () => 1_000 } };
  assert.equal(p.shouldAcquireLease(stale, 10_000, 5_000), true);
});

test("pipeline errors are bounded before persistence", () => {
  const row = p.safeError({ code: "boom", message: "x".repeat(900) });
  assert.equal(row.code, "boom");
  assert.equal(row.message.length, 600);
});


test("failed article retry is suppressed while a request is still pending", () => {
  const article = {
    pipelineFailedAt: { toMillis: () => 10_000 },
    pipelineRetryRequestedAt: { toMillis: () => 12_000 },
  };
  assert.equal(p.retryPending(article, 13_000, 5_000), true);
});

test("failed article can be retried after a newer failure or expired pending window", () => {
  const failedAgain = {
    pipelineFailedAt: { toMillis: () => 20_000 },
    pipelineRetryRequestedAt: { toMillis: () => 12_000 },
  };
  assert.equal(p.retryPending(failedAgain, 21_000, 5_000), false);
  const lostRequest = {
    pipelineFailedAt: { toMillis: () => 10_000 },
    pipelineRetryRequestedAt: { toMillis: () => 12_000 },
  };
  assert.equal(p.retryPending(lostRequest, 18_000, 5_000), false);
});
