"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const e = require("../lib/enrichment");

test("enrichment extracts grounded claims and never rewrites them", () => {
  const raw = {
    title: "NebulaCore previews an AI accelerator",
    summary: "NebulaCore says the accelerator is 20% more efficient in its internal test. It plans to expand the pilot by 2027.",
  };
  const out = e.enrichArticle(raw);
  assert.ok(out.claims.some((x) => x.includes("20% more efficient")));
  assert.ok(out.commitments.some((x) => x.statement.includes("plans to expand")));
  assert.equal(out.semanticEnrichment.grounding.grounded, true);
  for (const claim of out.claims) assert.ok(`${raw.title}\n${raw.summary}`.includes(claim));
});

test("enrichment infers topics/entities conservatively from supplied text", () => {
  const out = e.enrichArticle({
    title: "NebulaCore previews AI accelerator for a training cluster",
    summary: "The company published a benchmark result for the accelerator.",
  });
  assert.ok(out.entities.includes("NebulaCore"));
  assert.ok(out.topics.includes("AI Infrastructure"));
  assert.equal(out.semanticEnrichment.entityInferred, true);
  assert.equal(out.semanticEnrichment.topicInferred, true);
});

test("provided structured fields win over automatic enrichment", () => {
  const out = e.enrichArticle({
    title: "Example launches a robot",
    summary: "Example says it will ship next year.",
    entities: ["Canonical Example"],
    topics: ["Custom Topic"],
    claims: ["Reviewed claim"],
    commitments: [{ statement: "Reviewed commitment", subject: "Canonical Example" }],
  });
  assert.deepEqual(out.entities, ["Canonical Example"]);
  assert.deepEqual(out.topics, ["Custom Topic"]);
  assert.deepEqual(out.claims, ["Reviewed claim"]);
  assert.equal(out.commitments[0].statement, "Reviewed commitment");
  assert.equal(out.semanticEnrichment.generatedClaimCount, 0);
});

test("validation disclosure sentences do not become claims", () => {
  const out = e.enrichArticle({
    title: "AtlasForge reports a cloud test result",
    summary: "AtlasForge says latency fell by 18%. This content is fictional and exists only for ShiftInView validation.",
  });
  assert.equal(out.claims.some((x) => /fictional/i.test(x)), false);
});
