"use strict";

function cleanStrings(value) {
  return Array.isArray(value) ? value.map((x) => String(x || "").trim()).filter(Boolean) : [];
}
function normalizeText(value) {
  return String(value || "").toLowerCase().normalize("NFKC").replace(/[^\p{L}\p{N}]+/gu, " ").trim();
}
function timestampMs(value) {
  if (!value) return 0;
  if (typeof value.toMillis === "function") return value.toMillis();
  if (typeof value.seconds === "number") return value.seconds * 1000;
  if (value instanceof Date) return value.getTime();
  const n = Number(value); return Number.isFinite(n) ? n : 0;
}
function domainOf(value) {
  try { return new URL(String(value || "")).hostname.replace(/^www\./, ""); } catch (_) { return ""; }
}
function materialTimestamp(cluster) {
  return timestampMs(cluster.lastMaterialChangeAt || cluster.createdAt || cluster.updatedAt || cluster.lastPublishedAt);
}
function isMaterial(cluster, sinceMs) {
  const created = timestampMs(cluster.createdAt || cluster.firstPublishedAt);
  const materialAt = materialTimestamp(cluster);
  const score = Number(cluster.materialityScore || 0);
  const newDevelopment = created >= sinceMs && Number(cluster.signalScore || 0) >= 3;
  return (materialAt >= sinceMs && score >= 0.2) || newDevelopment;
}
function allSourcesHidden(cluster, hidden) {
  const sources = [...cleanStrings(cluster.sourceNames), ...cleanStrings(cluster.sourceDomains)].map(normalizeText);
  return sources.length > 0 && sources.every((source) => hidden.includes(source));
}
function isMuted(cluster, state, nowMs) {
  const active = (state.mutes || []).filter((row) => !row.untilMs || row.untilMs > nowMs);
  const topics = new Set(active.filter((row) => row.type === "topic").map((row) => normalizeText(row.label)));
  const entities = new Set(active.filter((row) => row.type === "entity").map((row) => normalizeText(row.label)));
  return cleanStrings(cluster.topics).some((x) => topics.has(normalizeText(x))) || cleanStrings(cluster.entities).some((x) => entities.has(normalizeText(x)));
}
function score(item, state, nowMs) {
  const { article, cluster } = item;
  const topics = cleanStrings(article.topics).map(normalizeText);
  const entities = cleanStrings(article.entities).map(normalizeText);
  const matches = topics.filter((t) => state.interests.includes(t) || state.followed.includes(t)).length + entities.filter((e) => state.followed.includes(e)).length;
  const feedback = topics.reduce((sum, topic) => sum + (state.weights[topic] || 0), 0);
  const importance = Number(article.importanceScore || article.signalScore || 0);
  const ageHours = Math.max(0, (nowMs - timestampMs(article.publishedAt || article.createdAt)) / 3600000);
  const freshness = Math.max(0, 48 - ageHours) / 16;
  const primary = cluster.primarySourceAvailable === true ? 1.5 : 0;
  const independent = Math.min(Number(cluster.independentReportingChains || 0), 6) * 0.45;
  const materiality = Math.min(1, Math.max(0, Number(cluster.materialityScore || 0))) * 5;
  const readPenalty = state.read.has(article.id) ? -1.5 : 0;
  const reviewPenalty = cluster.needsReview === true ? -1 : 0;
  return matches * 4 + feedback + importance + freshness + primary + independent + materiality + readPenalty + reviewPenalty;
}
function diversify(ranked, limit) {
  const selected = [], topicCounts = {}, sourceCounts = {};
  for (const item of ranked) {
    const topics = cleanStrings(item.article.topics).map(normalizeText);
    const main = topics[0] || "other";
    const domain = domainOf(item.article.sourceUrl || item.article.url) || normalizeText(item.article.sourceName || "");
    if ((topicCounts[main] || 0) >= 2) continue;
    if ((sourceCounts[domain] || 0) >= 2 && ranked.length > limit) continue;
    selected.push(item);
    topicCounts[main] = (topicCounts[main] || 0) + 1;
    sourceCounts[domain] = (sourceCounts[domain] || 0) + 1;
    if (selected.length >= limit) break;
  }
  return selected;
}
function selectBriefing(candidates, state, options = {}) {
  const nowMs = Number(options.nowMs || Date.now());
  const sinceMs = Number(options.sinceMs || nowMs - 86400000);
  const limit = Math.max(1, Math.min(Number(options.limit || 7), 20));
  const eligible = candidates
    .filter((item) => item && item.cluster && item.article)
    .filter((item) => !item.cluster.mergedInto)
    .filter((item) => materialTimestamp(item.cluster) >= sinceMs || timestampMs(item.cluster.createdAt) >= sinceMs)
    .filter((item) => isMaterial(item.cluster, sinceMs))
    .filter((item) => !allSourcesHidden(item.cluster, state.hiddenSources || []))
    .filter((item) => !isMuted(item.cluster, state, nowMs))
    .map((item) => ({ ...item, briefingScore: score(item, state, nowMs) }))
    .sort((a, b) => b.briefingScore - a.briefingScore);
  return { eligibleCount: eligible.length, selected: diversify(eligible, limit) };
}

module.exports = { selectBriefing, isMaterial, materialTimestamp, score };
