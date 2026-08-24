"use strict";

function clean(value, max = 120) {
  return String(value || "").trim().slice(0, max);
}

function normalize(value) {
  return clean(value, 400)
    .toLowerCase()
    .normalize("NFKD")
    .replace(/\p{M}+/gu, "")
    .replace(/[^\p{L}\p{N}]+/gu, " ")
    .trim();
}

function arrayStrings(value) {
  return Array.isArray(value) ? value.map((x) => clean(x, 100)).filter(Boolean) : [];
}

function savedSearchKey(query) {
  const terms = normalize(query).split(/\s+/).filter((x) => x.length >= 2).sort((a, b) => b.length - a.length);
  return terms[0] ? `p:${terms[0].slice(0, 20)}` : "";
}

function normalizeSavedSearchFilters(raw = {}) {
  const sortCandidate = clean(raw.sort, 20);
  return {
    eventType: clean(raw.eventType, 60),
    topic: clean(raw.topic, 80),
    entity: clean(raw.entity, 80),
    source: clean(raw.source, 120),
    highSignalOnly: raw.highSignalOnly === true,
    primarySourceOnly: raw.primarySourceOnly === true,
    sort: ["relevance", "newest", "signal"].includes(sortCandidate) ? sortCandidate : "relevance",
    hashtag: clean(raw.hashtag, 80),
    dateFrom: clean(raw.dateFrom, 20),
    dateTo: clean(raw.dateTo, 20),
    country: clean(raw.country, 80),
    sector: clean(raw.sector, 80),
    postFormat: clean(raw.postFormat, 30),
    author: clean(raw.author, 80),
    sourceType: clean(raw.sourceType, 60),
    signalMin: Math.max(0, Math.min(100, Number(raw.signalMin || 0) || 0)),
  };
}

function matchesSavedSearch(cluster = {}, sub = {}) {
  const queryTerms = normalize(sub.query).split(/\s+/).filter((x) => x.length >= 2);
  const haystack = normalize([
    cluster.title,
    cluster.eventType,
    ...arrayStrings(cluster.topics),
    ...arrayStrings(cluster.entities),
    ...arrayStrings(cluster.sourceNames),
  ].join(" "));
  if (!queryTerms.every((term) => haystack.includes(term))) return false;
  if (sub.eventType && normalize(cluster.eventType) !== normalize(sub.eventType)) return false;
  if (sub.topic && !arrayStrings(cluster.topics).some((x) => normalize(x).includes(normalize(sub.topic)))) return false;
  if (sub.entity && !arrayStrings(cluster.entities).some((x) => normalize(x).includes(normalize(sub.entity)))) return false;
  if (sub.source && !arrayStrings(cluster.sourceNames).some((x) => normalize(x).includes(normalize(sub.source)))) return false;
  if (sub.highSignalOnly && Number(cluster.signalScore || 0) < 70) return false;
  if (Number(sub.signalMin || 0) > 0 && Number(cluster.signalScore || 0) < Number(sub.signalMin || 0)) return false;
  if (sub.primarySourceOnly && cluster.primarySourceAvailable !== true) return false;
  if (sub.sector && !arrayStrings(cluster.topics).some((x) => normalize(x).includes(normalize(sub.sector))) && !normalize(cluster.eventType).includes(normalize(sub.sector))) return false;
  // Hashtag/author/post-format filters live on publicShares, while country/source-type live on articles.
  // The Android search surface applies those accurately; they are intentionally not used by this
  // cluster-only alert matcher to avoid false-positive notifications.
  return true;
}

module.exports = {
  clean,
  normalize,
  arrayStrings,
  savedSearchKey,
  normalizeSavedSearchFilters,
  matchesSavedSearch,
};
