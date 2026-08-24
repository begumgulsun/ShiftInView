"use strict";
const LEASE_MS = 15 * 60 * 1000;
const RETRY_PENDING_MS = 5 * 60 * 1000;

function timestampMs(value) {
  if (!value) return 0;
  if (typeof value.toMillis === "function") return Number(value.toMillis()) || 0;
  if (typeof value.seconds === "number") return value.seconds * 1000;
  const parsed = Date.parse(String(value));
  return Number.isFinite(parsed) ? parsed : 0;
}

function shouldAcquireLease(prior = {}, nowMs = Date.now(), leaseMs = LEASE_MS) {
  if (prior.status === "succeeded") return false;
  const startedAtMs = timestampMs(prior.startedAt);
  const active = prior.status === "processing" && startedAtMs > 0 && nowMs - startedAtMs < leaseMs;
  return !active;
}

function retryPending(article = {}, nowMs = Date.now(), pendingMs = RETRY_PENDING_MS) {
  const failedAtMs = timestampMs(article.pipelineFailedAt);
  const requestedAtMs = timestampMs(article.pipelineRetryRequestedAt);
  return requestedAtMs > 0
    && requestedAtMs >= failedAtMs
    && nowMs - requestedAtMs >= 0
    && nowMs - requestedAtMs < pendingMs;
}

function safeError(error) {
  return {
    code: String(error?.code || error?.name || "pipeline_error").slice(0, 120),
    message: String(error?.message || error || "Unknown pipeline error").replace(/\s+/g, " ").slice(0, 600),
  };
}

module.exports = { LEASE_MS, RETRY_PENDING_MS, timestampMs, shouldAcquireLease, retryPending, safeError };
