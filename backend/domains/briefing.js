"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { db } = require("../shared/firebase");
const briefing = require("../lib/briefing");

function normalizeText(value) {
  return String(value || "").toLowerCase().normalize("NFKC").replace(/[^\p{L}\p{N}]+/gu, " ").trim();
}
function cleanStrings(value) { return Array.isArray(value) ? value.map((x) => String(x || "").trim()).filter(Boolean) : []; }
async function userState(uid) {
  const [interests, following, hidden, feedback, read, mutes] = await Promise.all([
    db.doc(`users/${uid}/preferences/interests`).get(),
    db.collection(`users/${uid}/following`).get(),
    db.collection(`users/${uid}/hiddenSources`).get(),
    db.collection(`users/${uid}/feedFeedback`).orderBy("createdAt", "desc").limit(200).get(),
    db.collection(`users/${uid}/readingEvents`).orderBy("createdAt", "desc").limit(150).get(),
    db.collection(`users/${uid}/mutedTargets`).limit(100).get(),
  ]);
  const followed = following.docs.map((d) => normalizeText(d.data().label || "")).filter(Boolean);
  const weights = {};
  feedback.docs.forEach((d) => {
    const delta = d.data().action === "more" ? 1.2 : d.data().action === "less" ? -1.8 : 0;
    cleanStrings(d.data().topics).map(normalizeText).forEach((topic) => { weights[topic] = (weights[topic] || 0) + delta; });
  });
  return {
    interests: cleanStrings(interests.data()?.topics).map(normalizeText),
    followed,
    hiddenSources: hidden.docs.flatMap((d) => [d.data().source, d.data().domain]).filter(Boolean).map(normalizeText),
    weights,
    read: new Set(read.docs.map((d) => d.id)),
    mutes: mutes.docs.map((d) => ({ type: String(d.get("type") || ""), label: String(d.get("label") || ""), untilMs: d.get("until")?.toMillis?.() || 0 })),
  };
}
async function candidatesSince(sinceMs, max = 500) {
  const sinceDate = new Date(Math.max(0, sinceMs - 24 * 3600000));
  const clusters = await db.collection("storyClusters").where("updatedAt", ">=", sinceDate).orderBy("updatedAt", "desc").limit(max).get().catch(async () =>
    db.collection("storyClusters").orderBy("updatedAt", "desc").limit(max).get());
  const rows = clusters.docs.map((d) => ({ id: d.id, ...d.data() }));
  const refs = rows.map((c) => c.canonicalArticleId).filter(Boolean).map((id) => db.doc(`articles/${id}`));
  const articles = refs.length ? await db.getAll(...refs) : [];
  const byId = new Map(articles.filter((x) => x.exists).map((x) => [x.id, { id: x.id, ...x.data() }]));
  return rows.map((cluster) => ({ cluster, article: byId.get(cluster.canonicalArticleId) })).filter((x) => x.article);
}
async function selectForUser(uid, sinceMs, limit) {
  const [state, candidates] = await Promise.all([userState(uid), candidatesSince(sinceMs)]);
  return briefing.selectBriefing(candidates, state, { sinceMs, limit });
}

const shiftInViewBuildBriefing = onCall(async (request) => {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");
  const now = Date.now();
  const requested = Number(request.data?.sinceSeconds || 0) * 1000;
  const floor = now - 30 * 86400000;
  const sinceMs = Math.max(floor, Math.min(requested || now - 86400000, now));
  const limit = Math.max(1, Math.min(Number(request.data?.limit || 7), 20));
  const result = await selectForUser(uid, sinceMs, limit);
  return {
    sinceSeconds: Math.floor(sinceMs / 1000),
    untilSeconds: Math.floor(now / 1000),
    eligibleCount: result.eligibleCount,
    clusterIds: result.selected.map((x) => x.cluster.id),
  };
});

module.exports = { shiftInViewBuildBriefing, selectForUser };
