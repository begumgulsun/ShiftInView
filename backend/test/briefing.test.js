"use strict";
const assert = require("node:assert/strict");
const test = require("node:test");
const briefing = require("../lib/briefing");

function ts(ms){ return { toMillis(){ return ms; } }; }
const now = 2_000_000_000_000;
const state = { interests:["ai"], followed:[], hiddenSources:[], weights:{}, read:new Set(), mutes:[] };

test("briefing excludes repeated non-material coverage", () => {
  const candidates = [
    { cluster:{id:"noise", updatedAt:ts(now-1000), lastMaterialChangeAt:ts(now-1000), materialityScore:.05, topics:["AI"], sourceNames:["A"], signalScore:8}, article:{id:"a", topics:["AI"], entities:[], publishedAt:ts(now-1000), importanceScore:8, sourceName:"A"}},
    { cluster:{id:"change", updatedAt:ts(now-1000), lastMaterialChangeAt:ts(now-1000), materialityScore:.7, materialChangeCount:1, topics:["AI"], sourceNames:["B"], signalScore:7, independentReportingChains:3}, article:{id:"b", topics:["AI"], entities:[], publishedAt:ts(now-1000), importanceScore:7, sourceName:"B"}},
  ];
  const result = briefing.selectBriefing(candidates, state, { sinceMs:now-10_000, nowMs:now, limit:5 });
  assert.deepEqual(result.selected.map(x=>x.cluster.id), ["change"]);
});

test("briefing mutes presentation without changing evidence storage", () => {
  const muted = {...state, mutes:[{type:"topic",label:"AI",untilMs:now+10000}]};
  const candidates=[{ cluster:{id:"change",updatedAt:ts(now),lastMaterialChangeAt:ts(now),materialityScore:.8,topics:["AI"],sourceNames:["B"],signalScore:7},article:{id:"b",topics:["AI"],entities:[],publishedAt:ts(now),importanceScore:7,sourceName:"B"}}];
  assert.equal(briefing.selectBriefing(candidates, muted, {sinceMs:now-1000,nowMs:now,limit:5}).selected.length,0);
});
