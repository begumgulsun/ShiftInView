"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { discoveryKeys, queryDiscoveryKey, normalizeText } = require("../lib/discovery");

test("discovery index supports prefixes without changing clustering keys", () => {
  const keys = discoveryKeys({
    title: "NVIDIA launches a new robotics platform",
    topics: ["Humanoid Robotics"],
    entities: ["NVIDIA"],
    sourceNames: ["Example Research"],
    eventType: "Product launch",
  });
  assert.equal(keys.includes("p:nv"), true);
  assert.equal(keys.includes("p:nvid"), true);
  assert.equal(keys.includes("p:robot"), true);
  assert.equal(keys.some((key) => key.startsWith("e:")), false);
});

test("query key and unicode normalization are deterministic", () => {
  assert.equal(queryDiscoveryKey("NVID"), "p:nvid");
  assert.equal(normalizeText("Yapay-Zekâ / TÜRKİYE"), "yapay zeka turkiye");
});

test("multi-word discovery chooses the most selective token", () => {
  assert.equal(queryDiscoveryKey("AI infrastructure"), "p:infrastructure");
});
