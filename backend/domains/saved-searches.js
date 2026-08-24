"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { db, FieldValue } = require("../shared/firebase");
const crypto = require("node:crypto");
const { clean, savedSearchKey, normalizeSavedSearchFilters, matchesSavedSearch, arrayStrings } = require("../lib/saved-search-policy");

function requireAuth(request) {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Sign in required.");
  return request.auth.uid;
}
function idHash(value) { return crypto.createHash("sha256").update(String(value)).digest("hex").slice(0, 24); }

const shiftInViewSaveSearch = onCall(async (request) => {
  const uid = requireAuth(request);
  const searchId = clean(request.data?.searchId, 64) || idHash(JSON.stringify(request.data || {}));
  const query = clean(request.data?.query, 120);
  if (query.length === 1) throw new HttpsError("invalid-argument", "Search query is too short.");
  const filters = normalizeSavedSearchFilters(request.data || {});
  const hasFilter = Object.entries(filters).some(([key, value]) => key !== "sort" && value !== "" && value !== false && value !== 0);
  if (!query && !hasFilter) throw new HttpsError("invalid-argument", "Add a query or at least one filter.");
  const socialOrArticleOnly = Boolean(filters.hashtag || filters.author || filters.postFormat || filters.country || filters.sourceType || filters.dateFrom || filters.dateTo);
  const alertEnabled = request.data?.alertEnabled === true && query.length >= 2 && !socialOrArticleOnly;
  const privateRef = db.doc(`users/${uid}/savedSearches/${searchId}`);
  const indexRef = db.doc(`savedSearchAlertIndex/${uid}_${searchId}`);
  const previous = await privateRef.get();
  const payload = { uid, query, ...filters, alertEnabled, searchKey: savedSearchKey(query), createdAt: previous.exists ? previous.get("createdAt") || FieldValue.serverTimestamp() : FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp() };
  const batch = db.batch();
  batch.set(privateRef, payload, { merge: true });
  if (alertEnabled && payload.searchKey) batch.set(indexRef, { ...payload, searchId }, { merge: true }); else batch.delete(indexRef);
  await batch.commit();
  return { ok: true, searchId };
});

const shiftInViewDeleteSavedSearch = onCall(async (request) => {
  const uid = requireAuth(request);
  const searchId = clean(request.data?.searchId, 64);
  if (!searchId) throw new HttpsError("invalid-argument", "Saved search is required.");
  const batch = db.batch();
  batch.delete(db.doc(`users/${uid}/savedSearches/${searchId}`));
  batch.delete(db.doc(`savedSearchAlertIndex/${uid}_${searchId}`));
  await batch.commit();
  return { ok: true };
});

const shiftInViewSavedSearchMatcher = onDocumentWritten("storyClusters/{clusterId}", async (event) => {
  if (!event.data?.after?.exists) return;
  const cluster = event.data.after.data() || {};
  const keys = arrayStrings(cluster.discoveryKeys).filter((x) => x.startsWith("p:")).slice(0, 12);
  if (!keys.length) return;
  const subscriptions = new Map();
  for (const key of keys) {
    const snap = await db.collection("savedSearchAlertIndex").where("searchKey", "==", key).limit(200).get();
    snap.docs.forEach((doc) => subscriptions.set(doc.id, { id: doc.id, ...doc.data() }));
  }
  const batch = db.batch();
  let count = 0;
  for (const sub of subscriptions.values()) {
    if (!sub.alertEnabled || !sub.uid || !matchesSavedSearch(cluster, sub)) continue;
    const notificationId = `savedsearch_${idHash(`${sub.id}:${event.params.clusterId}`)}`;
    batch.set(db.doc(`users/${sub.uid}/notifications/${notificationId}`), {
      type: "general", systemKind: "saved_search_match", title: "New saved-search match",
      body: `${clean(sub.query, 80)} · ${clean(cluster.title, 180)}`, clusterId: event.params.clusterId,
      savedSearchId: sub.searchId || "", read: false, createdAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    count += 1;
    if (count >= 400) break;
  }
  if (count) await batch.commit();
});

module.exports = { shiftInViewSaveSearch, shiftInViewDeleteSavedSearch, shiftInViewSavedSearchMatcher };
