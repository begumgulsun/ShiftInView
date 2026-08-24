"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { isNotificationDisabled } = require("../lib/notification-policy");

test("global push off suppresses every notification", () => {
  assert.equal(isNotificationDisabled({ pushEnabled: false }, { type: "breaking" }), true);
  assert.equal(isNotificationDisabled({ pushEnabled: false }, { systemKind: "mention" }), true);
});

test("granular social switches suppress only their intended system kind", () => {
  assert.equal(isNotificationDisabled({ mentionUpdates: false, followerUpdates: true }, { type: "social", systemKind: "mention" }), true);
  assert.equal(isNotificationDisabled({ mentionUpdates: false, followerUpdates: true }, { type: "social", systemKind: "new_follower" }), false);
  assert.equal(isNotificationDisabled({ followerUpdates: false }, { type: "social", systemKind: "new_follower" }), true);
});

test("recommended defaults keep only high-value and direct notifications on", () => {
  assert.equal(isNotificationDisabled({}, { type: "breaking" }), false);
  assert.equal(isNotificationDisabled({}, { systemKind: "material_change" }), false);
  assert.equal(isNotificationDisabled({}, { type: "social", systemKind: "mention" }), false);
  assert.equal(isNotificationDisabled({}, { type: "social", systemKind: "coauthor_invite" }), false);
  assert.equal(isNotificationDisabled({}, { type: "room" }), true);
  assert.equal(isNotificationDisabled({}, { type: "forecast" }), true);
  assert.equal(isNotificationDisabled({}, { type: "digest" }), true);
  assert.equal(isNotificationDisabled({}, { type: "social" }), true);
  assert.equal(isNotificationDisabled({}, { type: "social", systemKind: "new_follower" }), true);
});

test("saved search, material change and co-author preferences are independent", () => {
  assert.equal(isNotificationDisabled({ savedSearchUpdates: false }, { systemKind: "saved_search_match" }), true);
  assert.equal(isNotificationDisabled({ materialChangeUpdates: false }, { systemKind: "material_change" }), true);
  assert.equal(isNotificationDisabled({ coauthorUpdates: false }, { systemKind: "coauthor_invite" }), true);
  assert.equal(isNotificationDisabled({ coauthorUpdates: false }, { systemKind: "material_change" }), false);
});

test("category-level switches still apply", () => {
  assert.equal(isNotificationDisabled({ roomUpdates: false }, { type: "room" }), true);
  assert.equal(isNotificationDisabled({ forecastUpdates: false }, { type: "forecast" }), true);
  assert.equal(isNotificationDisabled({ digestUpdates: false }, { type: "digest" }), true);
  assert.equal(isNotificationDisabled({}, { type: "breaking" }), false);
});
