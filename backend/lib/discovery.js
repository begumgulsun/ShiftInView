"use strict";

function normalizeText(value) {
  return String(value || "")
    .toLowerCase()
    .normalize("NFKD")
    .replace(/\p{M}+/gu, "")
    .replace(/[^\p{L}\p{N}]+/gu, " ")
    .trim();
}

function wordPrefixes(value, min = 2, max = 20) {
  const words = normalizeText(value).split(/\s+/).filter(Boolean);
  const keys = [];
  words.forEach((word) => {
    const cap = Math.min(word.length, max);
    for (let length = min; length <= cap; length += 1) {
      keys.push(`p:${word.slice(0, length)}`);
    }
  });
  return keys;
}

/**
 * Compact prefix index for product discovery/search. It is intentionally
 * separate from clustering searchKeys: search vocabulary must never alter
 * cluster candidate selection.
 */
function discoveryKeys({ title, topics, entities, sourceNames, eventType } = {}) {
  const values = [
    title,
    ...(Array.isArray(topics) ? topics : []),
    ...(Array.isArray(entities) ? entities : []),
    ...(Array.isArray(sourceNames) ? sourceNames : []),
    eventType,
  ];
  return Array.from(new Set(values.flatMap((value) => wordPrefixes(value))))
    .filter((key) => key.length > 3)
    .slice(0, 160);
}

function queryDiscoveryKey(query) {
  const words = normalizeText(query).split(/\s+/).filter((word) => word.length >= 2);
  const selective = words.sort((a, b) => b.length - a.length)[0] || "";
  return selective ? `p:${selective.slice(0, 20)}` : "";
}

module.exports = { normalizeText, wordPrefixes, discoveryKeys, queryDiscoveryKey };
