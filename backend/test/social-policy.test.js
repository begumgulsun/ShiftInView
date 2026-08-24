"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { cleanText, normalizeHandle, followId, socialEventReceiptId, normalizePostFormat, normalizeHashtags, normalizeCoAuthorHandles, isAllowedProfileAvatarUrl, isAllowedPublicPostMediaUrl, ownedStorageObjectPath, normalizePostReaction, normalizeCommentReaction, reactionDocumentId } = require("../lib/social-policy");

test("social text normalization collapses whitespace and caps length", () => {
  assert.equal(cleanText("  hello   world  ", 20), "hello world");
  assert.equal(cleanText("abcdef", 3), "abc");
});

test("public handles are deterministic and limited to safe characters", () => {
  assert.equal(normalizeHandle(" @Maya.Reader_04 "), "maya.reader_04");
  assert.equal(normalizeHandle("@@Béğüm!?"), "bm");
});

test("follow ids preserve direction", () => {
  assert.equal(followId("alice", "bob"), "alice_bob");
  assert.notEqual(followId("alice", "bob"), followId("bob", "alice"));
});

test("social event receipts are stable per event and separated by event kind", () => {
  const a = socialEventReceiptId("comment-created", "evt-123");
  assert.equal(a, socialEventReceiptId("comment-created", "evt-123"));
  assert.notEqual(a, socialEventReceiptId("comment-deleted", "evt-123"));
  assert.match(a, /^[a-f0-9]{64}$/);
});


test("structured post format and collaboration inputs are bounded", () => {
  assert.equal(normalizePostFormat("QUESTION"), "question");
  assert.equal(normalizePostFormat("unknown"), "discussion");
  assert.deepEqual(normalizeHashtags(["#AI", "ai", "#Robotics!", "", "#Quantum"]), ["ai", "robotics", "quantum"]);
  assert.deepEqual(normalizeCoAuthorHandles(["@Alex", "alex", "@Mira", "@Lee", "@Fourth"]), ["alex", "mira", "lee"]);
});

test("profile avatar URLs stay on the signed-in reader storage path", () => {
  assert.equal(isAllowedProfileAvatarUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/profilePhotos%2Falice%2Favatar.jpg?alt=media", "alice"), true);
  assert.equal(isAllowedProfileAvatarUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/profilePhotos%2Fbob%2Favatar.jpg?alt=media", "alice"), false);
  assert.equal(isAllowedProfileAvatarUrl("https://example.com/avatar.jpg", "alice"), false);
});


test("community post media stays on the signed-in reader storage path", () => {
  assert.equal(isAllowedPublicPostMediaUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/publicPostMedia%2Falice%2Fpost.jpg?alt=media", "alice"), true);
  assert.equal(isAllowedPublicPostMediaUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/publicPostMedia%2Fbob%2Fpost.jpg?alt=media", "alice"), false);
  assert.equal(isAllowedPublicPostMediaUrl("https://example.com/post.jpg", "alice"), false);
});


test("owned storage object path parser only returns the signed-in reader path", () => {
  const own = "https://firebasestorage.googleapis.com/v0/b/demo/o/publicPostMedia%2FuserA%2Fpost_1.jpg?alt=media&token=x";
  assert.equal(ownedStorageObjectPath(own, "userA", "publicPostMedia"), "publicPostMedia/userA/post_1.jpg");
  assert.equal(ownedStorageObjectPath(own, "userB", "publicPostMedia"), "");
  assert.equal(ownedStorageObjectPath("https://example.com/publicPostMedia/userA/post.jpg", "userA", "publicPostMedia"), "");
});


test("structured community reactions stay bounded and legacy Useful ids remain compatible", () => {
  assert.equal(normalizePostReaction("INSIGHTFUL"), "insightful");
  assert.equal(normalizePostReaction("needs_evidence"), "needs_evidence");
  assert.equal(normalizePostReaction("downvote"), "useful");
  assert.equal(normalizeCommentReaction("idea"), "idea");
  assert.equal(normalizeCommentReaction("needs_evidence"), "needs_evidence");
  assert.equal(normalizeCommentReaction("not_useful"), "not_useful");
  assert.equal(normalizeCommentReaction("downvote"), "useful");
  assert.equal(reactionDocumentId("reader", "post", "useful", true), "reader_post");
  assert.equal(reactionDocumentId("reader", "post", "curious", true), "reader_post_curious");
});
