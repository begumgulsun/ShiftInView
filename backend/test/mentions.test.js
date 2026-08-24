"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {
  MENTION_PRIVACY,
  extractMentionHandles,
  normalizeMentionPrivacy,
  canReceiveMention,
} = require("../lib/social-policy");

test("extractMentionHandles normalizes, de-duplicates and caps mentions", () => {
  const handles = extractMentionHandles("Hi @Alice, @bob_dev and again @ALICE plus @charlie. @delta @echo @foxtrot @golf @hotel @india");
  assert.deepEqual(handles, ["alice", "bob_dev", "charlie", "delta", "echo", "foxtrot", "golf", "hotel"]);
});

test("mention privacy defaults safely to everyone for legacy users", () => {
  assert.equal(normalizeMentionPrivacy(undefined), MENTION_PRIVACY.EVERYONE);
  assert.equal(normalizeMentionPrivacy("connections"), MENTION_PRIVACY.CONNECTIONS);
  assert.equal(normalizeMentionPrivacy("off"), MENTION_PRIVACY.OFF);
});

test("connections privacy requires mutual follow", () => {
  const base = { authorUid: "a", targetUid: "b", privacy: "connections" };
  assert.equal(canReceiveMention({ ...base, authorFollowsTarget: true, targetFollowsAuthor: false }), false);
  assert.equal(canReceiveMention({ ...base, authorFollowsTarget: true, targetFollowsAuthor: true }), true);
});

test("off, self mentions and blocked relationships never notify", () => {
  assert.equal(canReceiveMention({ authorUid: "a", targetUid: "b", privacy: "off" }), false);
  assert.equal(canReceiveMention({ authorUid: "a", targetUid: "a", privacy: "everyone" }), false);
  assert.equal(canReceiveMention({ authorUid: "a", targetUid: "b", privacy: "everyone", blockedEitherDirection: true }), false);
});
