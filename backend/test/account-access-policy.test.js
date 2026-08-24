"use strict";
const test = require("node:test");
const assert = require("node:assert/strict");
const { signInProvider, hasPersistentIdentity } = require("../lib/account-access-policy");

test("anonymous Firebase auth is not treated as a persistent public identity", () => {
  const auth = { uid: "guest-1", token: { firebase: { sign_in_provider: "anonymous" } } };
  assert.equal(signInProvider(auth), "anonymous");
  assert.equal(hasPersistentIdentity(auth), false);
});

test("password and provider accounts are persistent identities", () => {
  assert.equal(hasPersistentIdentity({ uid: "u1", token: { firebase: { sign_in_provider: "password" } } }), true);
  assert.equal(hasPersistentIdentity({ uid: "u2", token: { firebase: { sign_in_provider: "google.com" } } }), true);
});

test("missing auth is not a persistent identity", () => {
  assert.equal(hasPersistentIdentity(null), false);
});
