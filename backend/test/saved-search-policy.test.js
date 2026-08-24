"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {
  savedSearchKey,
  normalizeSavedSearchFilters,
  matchesSavedSearch,
} = require("../lib/saved-search-policy");

test("saved search keys are deterministic and based on the strongest query term", () => {
  assert.equal(savedSearchKey("AI robotics"), "p:robotics");
  assert.equal(savedSearchKey("  AI  robotics  "), "p:robotics");
});

test("saved search filters reject unknown sort values", () => {
  assert.deepEqual(normalizeSavedSearchFilters({ sort: "random", highSignalOnly: true }), {
    eventType: "", topic: "", entity: "", source: "", highSignalOnly: true, primarySourceOnly: false, sort: "relevance",
    hashtag: "", dateFrom: "", dateTo: "", country: "", sector: "", postFormat: "", author: "", sourceType: "", signalMin: 0,
  });
});

test("saved search matching applies query and structured filters", () => {
  const cluster = {
    title: "Robotics lab releases an AI manipulation model",
    eventType: "release",
    topics: ["Artificial Intelligence", "Robotics"],
    entities: ["NebulaCore"],
    sourceNames: ["NebulaCore Research"],
    signalScore: 82,
    primarySourceAvailable: true,
  };
  assert.equal(matchesSavedSearch(cluster, { query: "robotics AI", topic: "robotics", highSignalOnly: true, primarySourceOnly: true }), true);
  assert.equal(matchesSavedSearch(cluster, { query: "robotics AI", entity: "other company" }), false);
  assert.equal(matchesSavedSearch(cluster, { query: "quantum" }), false);
});


test("saved search filters normalize the restored historical scope", () => {
  const normalized = normalizeSavedSearchFilters({
    hashtag: "#AI", dateFrom: "2026-08-01", dateTo: "2026-08-16", country: "Türkiye",
    sector: "Robotics", postFormat: "question", author: "@reader", sourceType: "research", signalMin: 73,
  });
  assert.equal(normalized.hashtag, "#AI");
  assert.equal(normalized.dateFrom, "2026-08-01");
  assert.equal(normalized.country, "Türkiye");
  assert.equal(normalized.postFormat, "question");
  assert.equal(normalized.signalMin, 73);
});

test("saved search signal minimum participates in cluster matching", () => {
  assert.equal(matchesSavedSearch({ title: "AI release", signalScore: 74 }, { query: "AI", signalMin: 75 }), false);
  assert.equal(matchesSavedSearch({ title: "AI release", signalScore: 75 }, { query: "AI", signalMin: 75 }), true);
});
