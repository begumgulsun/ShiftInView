"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { FieldPath } = require("firebase-admin/firestore");
const { db, FieldValue } = require("../shared/firebase");
const { discoveryKeys } = require("../lib/discovery");
const pipelinePolicy = require("../lib/pipeline-policy");

function requireAdmin(request) {
  if (!request.auth || request.auth.token?.admin !== true) {
    throw new HttpsError("permission-denied", "ShiftInView admin access is required.");
  }
}

function cleanStrings(value) {
  return Array.isArray(value)
    ? value.map((item) => String(item || "").trim()).filter(Boolean)
    : [];
}

function normalizeText(value) {
  return String(value || "")
    .toLowerCase()
    .normalize("NFKC")
    .replace(/[^\p{L}\p{N}]+/gu, " ")
    .trim();
}

function slugify(value) {
  return normalizeText(value).replace(/ /g, "-").replace(/^-+|-+$/g, "").slice(0, 80);
}

function serialize(value) {
  if (value == null) return value;
  if (Array.isArray(value)) return value.map(serialize);
  if (typeof value.toDate === "function") return value.toDate().toISOString();
  if (typeof value === "object") {
    return Object.fromEntries(Object.entries(value).map(([key, child]) => [key, serialize(child)]));
  }
  return value;
}

function clusterSearchKeys(topics, entities) {
  return Array.from(new Set([
    ...entities.slice(0, 10).map((item) => `e:${slugify(item)}`),
    ...topics.slice(0, 10).map((item) => `t:${slugify(item)}`),
  ])).filter((item) => item.length > 2).slice(0, 30);
}

async function deleteQuery(query, batchSize = 300) {
  while (true) {
    const snap = await query.limit(batchSize).get();
    if (snap.empty) return;
    const batch = db.batch();
    snap.docs.forEach((doc) => batch.delete(doc.ref));
    await batch.commit();
    if (snap.size < batchSize) return;
  }
}

async function mergeClusters(winner, loser) {
  const articleIds = Array.from(new Set([...cleanStrings(winner.articleIds), ...cleanStrings(loser.articleIds)]));
  const sourceNames = Array.from(new Set([...cleanStrings(winner.sourceNames), ...cleanStrings(loser.sourceNames)]));
  const sourceDomains = Array.from(new Set([...cleanStrings(winner.sourceDomains), ...cleanStrings(loser.sourceDomains)]));
  const topics = Array.from(new Set([...cleanStrings(winner.topics), ...cleanStrings(loser.topics)]));
  const entities = Array.from(new Set([...cleanStrings(winner.entities), ...cleanStrings(loser.entities)]));

  await winner.ref.set({
    articleIds,
    sourceNames,
    sourceDomains,
    sourceCount: Math.max(sourceNames.length, sourceDomains.length),
    topics,
    entities,
    searchKeys: clusterSearchKeys(topics.map(normalizeText), entities.map(normalizeText)),
    discoveryKeys: discoveryKeys({ title: winner.title || loser.title, topics, entities, sourceNames, eventType: winner.eventType || loser.eventType || "Development" }),
    primarySourceAvailable: winner.primarySourceAvailable === true || loser.primarySourceAvailable === true,
    updatedAt: FieldValue.serverTimestamp(),
  }, { merge: true });

  const writer = db.bulkWriter();
  articleIds.forEach((articleId) => writer.set(
    db.doc(`articles/${articleId}`),
    { clusterId: winner.id, _shiftInViewInternalWrite: FieldValue.serverTimestamp() },
    { merge: true },
  ));
  writer.set(
    db.doc(`clusterAliases/${loser.id}`),
    { targetClusterId: winner.id, mergedAt: FieldValue.serverTimestamp() },
  );
  writer.delete(loser.ref);
  await writer.close();
}

const shiftInViewListOpenReports = onCall(async (request) => {
  requireAdmin(request);
  const snapshot = await db.collection("reports")
    .where("status", "==", "open")
    .orderBy("createdAt", "asc")
    .limit(100)
    .get();
  return {
    reports: snapshot.docs.map((document) => ({
      id: document.id,
      ...document.data(),
      createdAt: serialize(document.get("createdAt")),
    })),
  };
});

const shiftInViewModerateReport = onCall(async (request) => {
  requireAdmin(request);
  const reportId = String(request.data?.reportId || "").trim();
  const action = String(request.data?.action || "").trim().toLowerCase();
  const note = String(request.data?.note || "").trim().slice(0, 1000);
  if (!reportId) throw new HttpsError("invalid-argument", "reportId is required.");
  if (!["resolved", "dismissed", "escalated"].includes(action)) {
    throw new HttpsError("invalid-argument", "action must be resolved, dismissed, or escalated.");
  }
  const ref = db.doc(`reports/${reportId}`);
  const snapshot = await ref.get();
  if (!snapshot.exists) throw new HttpsError("not-found", "Report not found.");
  await ref.set({
    status: action,
    moderationNote: note,
    moderatedAt: FieldValue.serverTimestamp(),
    moderatedBy: request.auth.uid,
  }, { merge: true });
  return { ok: true, status: action };
});

const shiftInViewListClusterReviews = onCall(async (request) => {
  requireAdmin(request);
  const snapshot = await db.collection("storyClusters")
    .where("needsReview", "==", true)
    .orderBy("updatedAt", "desc")
    .limit(100)
    .get();
  return { clusters: snapshot.docs.map((document) => ({ id: document.id, ...serialize(document.data()) })) };
});

const shiftInViewResolveClusterReview = onCall(async (request) => {
  requireAdmin(request);
  const clusterId = String(request.data?.clusterId || "").trim();
  const note = String(request.data?.note || "").trim().slice(0, 1000);
  if (!clusterId) throw new HttpsError("invalid-argument", "clusterId is required.");
  await db.doc(`storyClusters/${clusterId}`).set({
    needsReview: false,
    reviewedAt: FieldValue.serverTimestamp(),
    reviewedBy: request.auth.uid,
    reviewNote: note,
  }, { merge: true });
  return { ok: true };
});

const shiftInViewAdminMergeClusters = onCall(async (request) => {
  requireAdmin(request);
  const winnerId = String(request.data?.winnerId || "").trim();
  const loserId = String(request.data?.loserId || "").trim();
  if (!winnerId || !loserId || winnerId === loserId) {
    throw new HttpsError("invalid-argument", "Two different cluster IDs are required.");
  }
  const [winner, loser] = await db.getAll(
    db.doc(`storyClusters/${winnerId}`),
    db.doc(`storyClusters/${loserId}`),
  );
  if (!winner.exists || !loser.exists) throw new HttpsError("not-found", "Cluster not found.");
  await mergeClusters(
    { id: winner.id, ref: winner.ref, ...winner.data() },
    { id: loser.id, ref: loser.ref, ...loser.data() },
  );
  return { ok: true, targetClusterId: winnerId };
});

const shiftInViewListSourceProfiles = onCall(async (request) => {
  requireAdmin(request);
  const snapshot = await db.collection("sourceProfiles")
    .orderBy("articleCount", "desc")
    .limit(150)
    .get()
    .catch(() => db.collection("sourceProfiles").limit(150).get());
  return { sources: snapshot.docs.map((document) => ({ id: document.id, ...serialize(document.data()) })) };
});

const shiftInViewUpdateSourceEditorialMetadata = onCall(async (request) => {
  requireAdmin(request);
  const sourceId = String(request.data?.sourceId || "").trim();
  if (!sourceId) throw new HttpsError("invalid-argument", "sourceId is required.");
  await db.doc(`sourceProfiles/${sourceId}`).set({
    editorialCountry: String(request.data?.country || "").trim().slice(0, 80),
    editorialCategory: String(request.data?.category || "").trim().slice(0, 80),
    editorialNote: String(request.data?.note || "").trim().slice(0, 1200),
    editoriallyReviewedAt: FieldValue.serverTimestamp(),
    editoriallyReviewedBy: request.auth.uid,
  }, { merge: true });
  return { ok: true };
});

const shiftInViewSetCanonicalAlias = onCall(async (request) => {
  requireAdmin(request);
  const type = String(request.data?.type || "").trim().toLowerCase();
  const alias = String(request.data?.alias || "").trim();
  const canonical = String(request.data?.canonical || "").trim();
  if (!["entity", "topic"].includes(type) || !alias || !canonical) {
    throw new HttpsError("invalid-argument", "type, alias and canonical are required.");
  }
  const collection = type === "entity" ? "entityAliases" : "topicAliases";
  await db.doc(`${collection}/${slugify(alias)}`).set({
    alias,
    canonical,
    updatedAt: FieldValue.serverTimestamp(),
    updatedBy: request.auth.uid,
  }, { merge: true });
  return { ok: true };
});

const shiftInViewListSourceRegistry = onCall(async (request) => {
  requireAdmin(request);
  const snapshot = await db.collection("sourceRegistry").limit(150).get();
  return { sources: snapshot.docs.map((document) => ({ id: document.id, ...serialize(document.data()) })) };
});

const shiftInViewUpdateSourceRegistry = onCall(async (request) => {
  requireAdmin(request);
  const sourceId = String(request.data?.sourceId || "").trim();
  const feedUrl = String(request.data?.feedUrl || "").trim();
  const displayName = String(request.data?.displayName || "").trim().slice(0, 160);
  const qualityTier = String(request.data?.qualityTier || "standard").trim().toLowerCase();
  const sourceType = String(request.data?.sourceType || "secondary").trim().toLowerCase();
  const allowedTiers = new Set(["core", "standard", "experimental"]);
  const allowedTypes = new Set(["secondary", "primary", "government", "research", "company_announcement"]);
  if (!sourceId) throw new HttpsError("invalid-argument", "sourceId is required.");
  if (!allowedTiers.has(qualityTier)) throw new HttpsError("invalid-argument", "Unsupported source quality tier.");
  if (!allowedTypes.has(sourceType)) throw new HttpsError("invalid-argument", "Unsupported source type.");
  if (feedUrl && !/^https:\/\//i.test(feedUrl)) {
    throw new HttpsError("invalid-argument", "Only HTTPS feed URLs are allowed.");
  }
  await db.doc(`sourceRegistry/${sourceId}`).set({
    displayName,
    feedUrl,
    enabled: request.data?.enabled === true,
    ingestionAllowed: request.data?.ingestionAllowed === true,
    qualityTier,
    sourceType,
    editorialNote: String(request.data?.editorialNote || "").trim().slice(0, 500),
    editoriallyReviewedAt: FieldValue.serverTimestamp(),
    editoriallyReviewedBy: request.auth.uid,
  }, { merge: true });
  return { ok: true };
});

const shiftInViewListContentReviews = onCall(async (request) => {
  requireAdmin(request);
  const snapshot = await db.collection("articles")
    .orderBy("pipelineProcessedAt", "desc")
    .limit(150)
    .get()
    .catch(() => db.collection("articles").limit(150).get());
  const articles = snapshot.docs
    .map((document) => ({ id: document.id, ...serialize(document.data()) }))
    .filter((article) => cleanStrings(article.qualityFlags).length || article.needsEditorialReview === true)
    .slice(0, 100);
  return { articles };
});

const shiftInViewReviewArticle = onCall(async (request) => {
  requireAdmin(request);
  const articleId = String(request.data?.articleId || "").trim();
  const action = String(request.data?.action || "").trim().toLowerCase();
  const note = String(request.data?.note || "").trim().slice(0, 1600);
  if (!articleId || !["reviewed", "needs_correction", "dismissed"].includes(action)) {
    throw new HttpsError("invalid-argument", "articleId and a valid action are required.");
  }
  const ref = db.doc(`articles/${articleId}`);
  const snapshot = await ref.get();
  if (!snapshot.exists) throw new HttpsError("not-found", "Article not found.");
  await ref.collection("editorialReviews").add({
    action,
    note,
    reviewedBy: request.auth.uid,
    reviewedAt: FieldValue.serverTimestamp(),
  });
  await ref.set({
    needsEditorialReview: action === "needs_correction",
    editorialReviewStatus: action,
    editorialReviewNote: note,
    editoriallyReviewedAt: FieldValue.serverTimestamp(),
    editoriallyReviewedBy: request.auth.uid,
    _shiftInViewInternalWrite: FieldValue.serverTimestamp(),
  }, { merge: true });
  return { ok: true };
});

const shiftInViewListIntelligenceFeedback = onCall(async (request) => {
  requireAdmin(request);
  const snapshot = await db.collection("intelligenceFeedback")
    .where("status", "==", "open")
    .orderBy("createdAt", "asc")
    .limit(100)
    .get()
    .catch(() => db.collection("intelligenceFeedback").where("status", "==", "open").limit(100).get());
  return { feedback: snapshot.docs.map((document) => ({ id: document.id, ...serialize(document.data()) })) };
});

const shiftInViewResolveIntelligenceFeedback = onCall(async (request) => {
  requireAdmin(request);
  const feedbackId = String(request.data?.feedbackId || "").trim();
  const status = String(request.data?.status || "resolved").trim().toLowerCase();
  const note = String(request.data?.note || "").trim().slice(0, 1200);
  if (!feedbackId || !["resolved", "dismissed", "needs_review"].includes(status)) {
    throw new HttpsError("invalid-argument", "feedbackId and a valid status are required.");
  }
  await db.doc(`intelligenceFeedback/${feedbackId}`).set({
    status,
    moderationNote: note,
    moderatedAt: FieldValue.serverTimestamp(),
    moderatedBy: request.auth.uid,
  }, { merge: true });
  return { ok: true };
});


const shiftInViewListFailedPipelines = onCall(async (request) => {
  requireAdmin(request);
  const base = db.collection("articles").where("pipelineState", "==", "failed");
  const snapshot = await base
    .orderBy("pipelineFailedAt", "desc")
    .limit(100)
    .get()
    .catch(() => base.limit(100).get());
  return {
    articles: snapshot.docs.map((document) => {
      const row = document.data() || {};
      return {
        id: document.id,
        title: String(row.title || "Untitled article").slice(0, 220),
        sourceName: String(row.sourceName || row.source || row.publisher || "").slice(0, 160),
        pipelineErrorCode: String(row.pipelineErrorCode || "unknown").slice(0, 120),
        pipelineErrorMessage: String(row.pipelineErrorMessage || "No error message recorded.").slice(0, 1000),
        pipelineFailedAt: serialize(row.pipelineFailedAt),
        pipelineRetryRequestedAt: serialize(row.pipelineRetryRequestedAt),
        retryPending: pipelinePolicy.retryPending(row, Date.now()),
      };
    }),
  };
});

const shiftInViewRetryFailedPipeline = onCall(async (request) => {
  requireAdmin(request);
  const articleId = String(request.data?.articleId || "").trim();
  if (!articleId) throw new HttpsError("invalid-argument", "articleId is required.");
  const ref = db.doc(`articles/${articleId}`);
  const now = Date.now();
  const retryToken = `${now}-${request.auth.uid.slice(0, 16)}`;
  await db.runTransaction(async (tx) => {
    const snapshot = await tx.get(ref);
    if (!snapshot.exists) throw new HttpsError("not-found", "Article not found.");
    const row = snapshot.data() || {};
    if (row.pipelineState !== "failed") {
      throw new HttpsError("failed-precondition", "Only failed article pipelines can be retried from Operations.");
    }
    if (pipelinePolicy.retryPending(row, now)) {
      throw new HttpsError("already-exists", "A retry is already pending for this article.");
    }
    tx.set(ref, {
      pipelineRetryToken: retryToken,
      pipelineRetryRequestedAt: FieldValue.serverTimestamp(),
      pipelineRetryRequestedBy: request.auth.uid,
    }, { merge: true });
  });
  return { ok: true, articleId, retryToken };
});

const shiftInViewBackfillDiscoveryIndex = onCall(async (request) => {
  requireAdmin(request);
  const pageSize = Math.max(1, Math.min(400, Number(request.data?.limit || 250)));
  const afterId = String(request.data?.afterId || "").trim();
  let query = db.collection("storyClusters").orderBy(FieldPath.documentId()).limit(pageSize);
  if (afterId) query = query.startAfter(afterId);
  const snapshot = await query.get();
  const batch = db.batch();
  snapshot.docs.forEach((doc) => {
    const row = doc.data() || {};
    batch.set(doc.ref, {
      discoveryKeys: discoveryKeys({
        title: row.title,
        topics: cleanStrings(row.topics),
        entities: cleanStrings(row.entities),
        sourceNames: cleanStrings(row.sourceNames),
        eventType: row.eventType || "Development",
      }),
      discoveryIndexVersion: "discovery-prefix-2",
      discoveryIndexedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  });
  if (!snapshot.empty) await batch.commit();
  const nextAfterId = snapshot.docs.at(-1)?.id || "";
  return {
    ok: true,
    indexed: snapshot.size,
    nextAfterId,
    done: snapshot.size < pageSize,
  };
});

const shiftInViewAdminModerateSocialTarget = onCall(async (request) => {
  requireAdmin(request);
  const targetType = String(request.data?.targetType || "").trim().toLowerCase();
  const targetId = String(request.data?.targetId || "").trim();
  const action = String(request.data?.action || "").trim().toLowerCase();
  if (!targetId || !["comment", "user", "public_share", "post_comment", "reader_signal", "reader_signal_comment"].includes(targetType)) {
    throw new HttpsError("invalid-argument", "A supported targetType and targetId are required.");
  }

  if (targetType === "comment") {
    if (action !== "remove") throw new HttpsError("invalid-argument", "Comments support only remove.");
    const parts = targetId.split("/").filter(Boolean);
    if (parts.length !== 2) throw new HttpsError("invalid-argument", "Comment target must be clusterId/commentId.");
    await db.doc(`storyClusters/${parts[0]}/comments/${parts[1]}`).delete();
    return { ok: true, action };
  }

  if (targetType === "public_share") {
    if (action !== "remove") throw new HttpsError("invalid-argument", "Public shares support only remove.");
    await Promise.all([
      db.recursiveDelete(db.doc(`publicShares/${targetId}`)),
      deleteQuery(db.collection("postReactions").where("shareId", "==", targetId)),
      deleteQuery(db.collection("postCommentLikes").where("shareId", "==", targetId)),
      deleteQuery(db.collection("postAssessments").where("shareId", "==", targetId)),
    ]);
    return { ok: true, action };
  }

  if (targetType === "post_comment") {
    if (action !== "remove") throw new HttpsError("invalid-argument", "Post comments support only remove.");
    const parts = targetId.split("/").filter(Boolean);
    if (parts.length !== 2) throw new HttpsError("invalid-argument", "Post comment target must be shareId/commentId.");
    const ref = db.doc(`publicShares/${parts[0]}/comments/${parts[1]}`);
    const snap = await ref.get();
    if (snap.exists && snap.get("status") !== "deleted") {
      await ref.set({ authorUid: "", authorName: "Removed", authorHandle: "", authorAvatarUrl: "", text: "Comment removed by moderation", mentionUids: [], mentionHandles: [], status: "deleted", updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      await db.doc(`publicShares/${parts[0]}`).set({ "socialStats.commentCount": FieldValue.increment(-1), "socialStats.updatedAt": FieldValue.serverTimestamp() }, { merge: true });
    }
    await deleteQuery(db.collection("postCommentLikes").where("shareId", "==", parts[0]).where("commentId", "==", parts[1]));
    return { ok: true, action };
  }

  if (targetType === "reader_signal") {
    if (action !== "remove") throw new HttpsError("invalid-argument", "Reader signals support only remove.");
    await Promise.all([
      db.recursiveDelete(db.doc(`readerSignals/${targetId}`)),
      deleteQuery(db.collection("readerSignalReactions").where("signalId", "==", targetId)),
      deleteQuery(db.collection("readerSignalCommentLikes").where("signalId", "==", targetId)),
      deleteQuery(db.collection("readerSignalAssessments").where("signalId", "==", targetId)),
    ]);
    return { ok: true, action };
  }

  if (targetType === "reader_signal_comment") {
    if (action !== "remove") throw new HttpsError("invalid-argument", "Reader-signal comments support only remove.");
    const parts = targetId.split("/").filter(Boolean);
    if (parts.length !== 2) throw new HttpsError("invalid-argument", "Reader-signal comment target must be signalId/commentId.");
    const ref = db.doc(`readerSignals/${parts[0]}/comments/${parts[1]}`);
    const snap = await ref.get();
    if (snap.exists && snap.get("status") !== "deleted") {
      await ref.set({ authorUid: "", authorName: "Removed", authorHandle: "", authorAvatarUrl: "", text: "Comment removed by moderation", status: "deleted", updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      await db.doc(`readerSignals/${parts[0]}`).set({ "socialStats.commentCount": FieldValue.increment(-1), updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    }
    await deleteQuery(db.collection("readerSignalCommentLikes").where("signalId", "==", parts[0]).where("commentId", "==", parts[1]));
    return { ok: true, action };
  }

  if (!["suspend", "restore"].includes(action)) {
    throw new HttpsError("invalid-argument", "Profiles support suspend or restore.");
  }
  const profileRef = db.doc(`publicProfiles/${targetId}`);
  const profile = await profileRef.get();
  if (!profile.exists) throw new HttpsError("not-found", "Public profile not found.");
  const nextStatus = action === "suspend" ? "suspended" : "active";
  await profileRef.set({
    status: nextStatus,
    moderatedAt: FieldValue.serverTimestamp(),
    moderatedBy: request.auth.uid,
  }, { merge: true });

  if (action === "suspend") {
    const [comments, shares, readerSignals, followsFrom, followsTo] = await Promise.all([
      db.collectionGroup("comments").where("authorUid", "==", targetId).limit(300).get(),
      db.collection("publicShares").where("uid", "==", targetId).limit(300).get(),
      db.collection("readerSignals").where("ownerUid", "==", targetId).limit(300).get(),
      db.collection("userFollows").where("followerUid", "==", targetId).limit(500).get(),
      db.collection("userFollows").where("targetUid", "==", targetId).limit(500).get(),
    ]);
    const refs = [
      ...comments.docs.map((doc) => doc.ref),
      ...shares.docs.map((doc) => doc.ref),
      ...readerSignals.docs.map((doc) => doc.ref),
      ...followsFrom.docs.map((doc) => doc.ref),
      ...followsTo.docs.map((doc) => doc.ref),
    ];
    for (let offset = 0; offset < refs.length; offset += 400) {
      const batch = db.batch();
      refs.slice(offset, offset + 400).forEach((ref) => batch.delete(ref));
      await batch.commit();
    }
  }
  return { ok: true, action, status: nextStatus };
});

module.exports = {
  shiftInViewListOpenReports,
  shiftInViewModerateReport,
  shiftInViewListClusterReviews,
  shiftInViewResolveClusterReview,
  shiftInViewAdminMergeClusters,
  shiftInViewListSourceProfiles,
  shiftInViewUpdateSourceEditorialMetadata,
  shiftInViewSetCanonicalAlias,
  shiftInViewListSourceRegistry,
  shiftInViewUpdateSourceRegistry,
  shiftInViewListContentReviews,
  shiftInViewReviewArticle,
  shiftInViewListIntelligenceFeedback,
  shiftInViewResolveIntelligenceFeedback,
  shiftInViewListFailedPipelines,
  shiftInViewRetryFailedPipeline,
  shiftInViewBackfillDiscoveryIndex,
  shiftInViewAdminModerateSocialTarget,
};
