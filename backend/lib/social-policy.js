"use strict";

const crypto = require("node:crypto");

const MENTION_PRIVACY = Object.freeze({
  EVERYONE: "everyone",
  CONNECTIONS: "connections",
  OFF: "off",
});

const MAX_MENTIONS_PER_ITEM = 8;

function cleanText(value, max) {
  return String(value || "").replace(/\s+/g, " ").trim().slice(0, max);
}

function normalizeHandle(value) {
  return cleanText(value, 32)
    .toLowerCase()
    .replace(/^@/, "")
    .replace(/[^a-z0-9_.]/g, "");
}

function normalizeMentionPrivacy(value) {
  const normalized = String(value || "").trim().toLowerCase();
  if (normalized === MENTION_PRIVACY.CONNECTIONS) return MENTION_PRIVACY.CONNECTIONS;
  if (normalized === MENTION_PRIVACY.OFF) return MENTION_PRIVACY.OFF;
  return MENTION_PRIVACY.EVERYONE;
}

function extractMentionHandles(text, max = MAX_MENTIONS_PER_ITEM) {
  const source = String(text || "");
  const output = [];
  const seen = new Set();
  const regex = /(^|[^a-z0-9_.])@([a-z0-9_.]{3,32})/gi;
  let match;
  while ((match = regex.exec(source)) !== null && output.length < max) {
    const handle = normalizeHandle(match[2]).replace(/\.+$/, "");
    if (!handle || seen.has(handle)) continue;
    seen.add(handle);
    output.push(handle);
  }
  return output;
}

function canReceiveMention({
  authorUid,
  targetUid,
  privacy,
  authorFollowsTarget = false,
  targetFollowsAuthor = false,
  blockedEitherDirection = false,
}) {
  if (!authorUid || !targetUid || authorUid === targetUid || blockedEitherDirection) return false;
  const normalized = normalizeMentionPrivacy(privacy);
  if (normalized === MENTION_PRIVACY.OFF) return false;
  if (normalized === MENTION_PRIVACY.EVERYONE) return true;
  return Boolean(authorFollowsTarget && targetFollowsAuthor);
}


function ownedStorageObjectPath(value, uid, root) {
  if (!uid || !root || !value) return "";
  try {
    const u = new URL(String(value || "").trim());
    if (u.protocol !== "https:") return "";
    if (!new Set(["firebasestorage.googleapis.com", "storage.googleapis.com"]).has(u.hostname.toLowerCase())) return "";
    const decodedPath = decodeURIComponent(u.pathname);
    const marker = `${root}/${uid}/`;
    const at = decodedPath.indexOf(marker);
    if (at < 0) return "";
    const objectPath = decodedPath.slice(at);
    if (!objectPath.startsWith(marker) || objectPath.includes("..")) return "";
    return objectPath;
  } catch {
    return "";
  }
}

function isAllowedProfileAvatarUrl(value, uid) {
  if (!uid) return false;
  try {
    const u = new URL(String(value || "").trim());
    if (u.protocol !== "https:") return false;
    if (!new Set(["firebasestorage.googleapis.com", "storage.googleapis.com"]).has(u.hostname.toLowerCase())) return false;
    const decoded = decodeURIComponent(`${u.pathname}${u.search}`);
    return decoded.includes(`profilePhotos/${uid}/`) || decoded.includes(`profilePhotos%2F${uid}%2F`);
  } catch {
    return false;
  }
}

function isAllowedPublicPostMediaUrl(value, uid) {
  return Boolean(ownedStorageObjectPath(value, uid, "publicPostMedia"));
}

function followId(followerUid, targetUid) {
  return `${followerUid}_${targetUid}`;
}

function socialEventReceiptId(kind, eventId) {
  return crypto.createHash("sha256").update(`${kind}:${eventId || "unknown"}`).digest("hex");
}


const POST_REACTIONS = Object.freeze(["useful", "insightful", "curious", "idea", "needs_evidence"]);
const COMMENT_REACTIONS = Object.freeze(["useful", "not_useful", "insightful", "curious", "idea", "needs_evidence"]);

function normalizePostReaction(value) {
  const normalized = cleanText(value, 32).toLowerCase();
  return POST_REACTIONS.includes(normalized) ? normalized : "useful";
}

function normalizeCommentReaction(value) {
  const normalized = cleanText(value, 32).toLowerCase();
  return COMMENT_REACTIONS.includes(normalized) ? normalized : "useful";
}

function reactionDocumentId(uid, parentId, reaction, legacyUseful = false) {
  const kind = cleanText(reaction, 32).toLowerCase() || "useful";
  if (legacyUseful && kind === "useful") return `${uid}_${parentId}`;
  return `${uid}_${parentId}_${kind}`;
}

const POST_FORMATS = Object.freeze(["discussion", "question", "takeaway", "other"]);
const MAX_POST_HASHTAGS = 12;
const MAX_COAUTHORS = 3;

function normalizePostFormat(value) {
  const normalized = cleanText(value, 40).toLowerCase();
  return POST_FORMATS.includes(normalized) ? normalized : "discussion";
}

function normalizeHashtags(value, max = MAX_POST_HASHTAGS) {
  if (!Array.isArray(value)) return [];
  const seen = new Set();
  const out = [];
  for (const raw of value) {
    const tag = cleanText(raw, 48).toLowerCase().replace(/^#/, "").replace(/[^\p{L}\p{N}_.-]+/gu, "");
    if (!tag || seen.has(tag)) continue;
    seen.add(tag); out.push(tag);
    if (out.length >= max) break;
  }
  return out;
}

function normalizeCoAuthorHandles(value, max = MAX_COAUTHORS) {
  if (!Array.isArray(value)) return [];
  return [...new Set(value.map(normalizeHandle).filter(Boolean))].slice(0, max);
}

module.exports = {
  MENTION_PRIVACY,
  MAX_MENTIONS_PER_ITEM,
  cleanText,
  normalizeHandle,
  normalizeMentionPrivacy,
  extractMentionHandles,
  canReceiveMention,
  isAllowedProfileAvatarUrl,
  isAllowedPublicPostMediaUrl,
  ownedStorageObjectPath,
  followId,
  socialEventReceiptId,
  POST_FORMATS,
  MAX_POST_HASHTAGS,
  MAX_COAUTHORS,
  normalizePostFormat,
  normalizeHashtags,
  normalizeCoAuthorHandles,
  POST_REACTIONS,
  COMMENT_REACTIONS,
  normalizePostReaction,
  normalizeCommentReaction,
  reactionDocumentId,
};
