"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { db, FieldValue } = require("../shared/firebase");
const { cleanText, normalizeCommentReaction, reactionDocumentId } = require("../lib/social-policy");
const { nextRateState } = require("../lib/rate-limit-policy");
const { hasPersistentIdentity } = require("../lib/account-access-policy");
const { commentEvaluationRatePolicy, commentCommunityQualityScore } = require("../lib/community-quality-policy");

function requireAuth(request) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");
  if (!hasPersistentIdentity(request.auth)) throw new HttpsError("failed-precondition", "Create an account to use public identity features.");
  return uid;
}

async function enforceReaderSignalRateLimit(uid, scope, minIntervalMs, dailyMax) {
  const ref = db.doc(`socialRateLimits/${uid}_${scope}`);
  const nowMs = Date.now();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const evaluated = nextRateState(snap.exists ? snap.data() : null, nowMs, minIntervalMs, dailyMax);
    if (!evaluated.allowed) throw new HttpsError("resource-exhausted", evaluated.reason === "daily_limit" ? "Daily social action limit reached." : "Please wait before trying again.");
    tx.set(ref, { ...evaluated.state, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    return true;
  });
}

function validSourceUrl(value) {
  const text = cleanText(value, 600);
  if (!text) return true;
  try {
    const url = new URL(text);
    return url.protocol === "https:" || url.protocol === "http:";
  } catch {
    return false;
  }
}

async function profileFor(uid) {
  const snap = await db.doc(`publicProfiles/${uid}`).get();
  return {
    name: cleanText(snap.get("displayName"), 80) || "Reader",
    handle: cleanText(snap.get("handle"), 40),
    avatarUrl: cleanText(snap.get("avatarUrl"), 600),
  };
}

function signalFields(data, uid, profile, existing = null) {
  const title = cleanText(data?.title, 140);
  const summary = cleanText(data?.summary, 1600);
  const sourceUrl = cleanText(data?.sourceUrl, 600);
  const category = cleanText(data?.category, 60);
  const timeHorizon = cleanText(data?.timeHorizon, 80);
  const expectedImpact = cleanText(data?.expectedImpact, 1200);
  const opportunityRisk = cleanText(data?.opportunityRisk, 1200);
  if (!title || !summary) throw new HttpsError("invalid-argument", "Title and summary are required.");
  if (!validSourceUrl(sourceUrl)) throw new HttpsError("invalid-argument", "Source URL must use http or https.");
  return {
    ownerUid: uid,
    title,
    summary,
    sourceUrl,
    category,
    timeHorizon,
    expectedImpact,
    opportunityRisk,
    status: "active",
    authorName: profile.name,
    authorHandle: profile.handle,
    authorAvatarUrl: profile.avatarUrl,
    socialStats: existing?.socialStats || {
      commentCount: 0,
      reactionCount: 0,
      assessmentCount: 0,
      importanceSum: 0,
      credibilitySum: 0,
      importanceAvg: 0,
      credibilityAvg: 0,
    },
    createdAt: existing?.createdAt || FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  };
}

const shiftInViewSaveReaderSignal = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128) || db.collection("readerSignals").doc().id;
  const ref = db.doc(`readerSignals/${signalId}`);
  const [snap, profile] = await Promise.all([ref.get(), profileFor(uid)]);
  if (snap.exists && snap.get("ownerUid") !== uid) throw new HttpsError("permission-denied", "Only the author can edit this signal.");
  await ref.set(signalFields(request.data, uid, profile, snap.exists ? snap.data() : null), { merge: true });
  return { ok: true, signalId };
});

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

const shiftInViewDeleteReaderSignal = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128);
  if (!signalId) throw new HttpsError("invalid-argument", "Signal required.");
  const ref = db.doc(`readerSignals/${signalId}`);
  const snap = await ref.get();
  if (!snap.exists) return { ok: true };
  if (snap.get("ownerUid") !== uid) throw new HttpsError("permission-denied", "Only the author can delete this signal.");
  await Promise.all([
    deleteQuery(db.collection(`readerSignals/${signalId}/comments`)),
    deleteQuery(db.collection("readerSignalReactions").where("signalId", "==", signalId)),
    deleteQuery(db.collection("readerSignalAssessments").where("signalId", "==", signalId)),
    deleteQuery(db.collection("readerSignalCommentLikes").where("signalId", "==", signalId)),
  ]);
  await ref.delete();
  return { ok: true };
});

const shiftInViewCreateReaderSignalComment = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128);
  const text = cleanText(request.data?.text, 1200);
  const parentCommentId = cleanText(request.data?.parentCommentId, 128);
  const replyToHandle = cleanText(request.data?.replyToHandle, 40);
  if (!signalId || !text) throw new HttpsError("invalid-argument", "Signal and comment are required.");
  const signalRef = db.doc(`readerSignals/${signalId}`);
  const signal = await signalRef.get();
  if (!signal.exists || signal.get("status") !== "active") throw new HttpsError("not-found", "Signal not found.");
  const profile = await profileFor(uid);
  const commentRef = db.collection(`readerSignals/${signalId}/comments`).doc();
  const parentRef = parentCommentId ? db.doc(`readerSignals/${signalId}/comments/${parentCommentId}`) : null;
  await db.runTransaction(async (tx) => {
    if (parentRef) {
      const parent = await tx.get(parentRef);
      if (!parent.exists) throw new HttpsError("not-found", "Parent comment not found.");
      tx.update(parentRef, {
        replyCount: FieldValue.increment(1),
        communityQualityScore: commentCommunityQualityScore(parent.get("reactionCounts") || {}, Number(parent.get("replyCount") || 0) + 1),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
    tx.set(commentRef, {
      authorUid: uid,
      authorName: profile.name,
      authorHandle: profile.handle,
      authorAvatarUrl: profile.avatarUrl,
      text,
      parentCommentId,
      replyToHandle,
      likeCount: 0,
      reactionCounts: {},
      replyCount: 0,
      communityQualityScore: 50,
      status: "active",
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    tx.update(signalRef, { "socialStats.commentCount": FieldValue.increment(1), updatedAt: FieldValue.serverTimestamp() });
  });
  return { ok: true, commentId: commentRef.id };
});

const shiftInViewEditReaderSignalComment = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128);
  const commentId = cleanText(request.data?.commentId, 128);
  const text = cleanText(request.data?.text, 1200);
  if (!signalId || !commentId || !text) throw new HttpsError("invalid-argument", "Comment and text are required.");
  const ref = db.doc(`readerSignals/${signalId}/comments/${commentId}`);
  const snap = await ref.get();
  if (!snap.exists) throw new HttpsError("not-found", "Comment not found.");
  if (snap.get("authorUid") !== uid) throw new HttpsError("permission-denied", "Only the author can edit this comment.");
  await ref.update({ text, edited: true, updatedAt: FieldValue.serverTimestamp() });
  return { ok: true };
});

const shiftInViewDeleteReaderSignalComment = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128);
  const commentId = cleanText(request.data?.commentId, 128);
  const commentRef = db.doc(`readerSignals/${signalId}/comments/${commentId}`);
  const signalRef = db.doc(`readerSignals/${signalId}`);
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(commentRef);
    if (!snap.exists) return;
    if (snap.get("authorUid") !== uid) throw new HttpsError("permission-denied", "Only the author can delete this comment.");
    const parentId = cleanText(snap.get("parentCommentId"), 128);
    const replies = Number(snap.get("replyCount") || 0);
    if (replies > 0) {
      tx.update(commentRef, { text: "Comment deleted", status: "deleted", authorName: "Deleted reader", authorHandle: "", authorAvatarUrl: "", updatedAt: FieldValue.serverTimestamp() });
    } else {
      tx.delete(commentRef);
    }
    if (parentId) {
      const parentRef = db.doc(`readerSignals/${signalId}/comments/${parentId}`);
      const parent = await tx.get(parentRef);
      if (parent.exists) tx.update(parentRef, {
        replyCount: FieldValue.increment(-1),
        communityQualityScore: commentCommunityQualityScore(parent.get("reactionCounts") || {}, Math.max(0, Number(parent.get("replyCount") || 0) - 1)),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
    tx.update(signalRef, { "socialStats.commentCount": FieldValue.increment(-1), updatedAt: FieldValue.serverTimestamp() });
  });
  await deleteQuery(db.collection("readerSignalCommentLikes").where("signalId", "==", signalId).where("commentId", "==", commentId));
  return { ok: true };
});

const shiftInViewToggleReaderSignalCommentLike = onCall(async (request) => {
  const uid = requireAuth(request);
  const commentRate = commentEvaluationRatePolicy();
  await enforceReaderSignalRateLimit(uid, "reader_signal_comment_reaction", commentRate.minIntervalMs, commentRate.dailyMax);
  const signalId = cleanText(request.data?.signalId, 128);
  const commentId = cleanText(request.data?.commentId, 128);
  const reaction = normalizeCommentReaction(request.data?.reaction);
  if (!signalId || !commentId) throw new HttpsError("invalid-argument", "Signal and comment are required.");
  const parentKey = `${signalId}_${commentId}`;
  const likeRef = db.doc(`readerSignalCommentLikes/${reactionDocumentId(uid, parentKey, reaction, true)}`);
  const opposite = reaction === "useful" ? "not_useful" : reaction === "not_useful" ? "useful" : "";
  const oppositeRef = opposite ? db.doc(`readerSignalCommentLikes/${reactionDocumentId(uid, parentKey, opposite, true)}`) : null;
  const commentRef = db.doc(`readerSignals/${signalId}/comments/${commentId}`);
  return db.runTransaction(async (tx) => {
    const reads = [tx.get(commentRef), tx.get(likeRef)];
    if (oppositeRef) reads.push(tx.get(oppositeRef));
    const [comment, selected, oppositeSelected] = await Promise.all(reads);
    if (!comment.exists || comment.get("status") === "deleted") throw new HttpsError("not-found", "Comment not found.");
    const reactionCounts = { ...(comment.get("reactionCounts") || {}) };
    const legacyUseful = Math.max(0, Number(comment.get("likeCount") || 0));
    if (reactionCounts.useful === undefined) reactionCounts.useful = legacyUseful;
    const current = Math.max(0, Number(reactionCounts[reaction] || 0));
    const active = !selected.exists;
    const count = Math.max(0, current + (active ? 1 : -1));
    reactionCounts[reaction] = count;
    if (active) {
      tx.set(likeRef, { uid, signalId, commentId, reaction, createdAt: FieldValue.serverTimestamp() });
      if (oppositeRef && oppositeSelected?.exists) {
        tx.delete(oppositeRef);
        reactionCounts[opposite] = Math.max(0, Number(reactionCounts[opposite] || 0) - 1);
      }
    } else tx.delete(likeRef);
    tx.update(commentRef, {
      reactionCounts,
      likeCount: Math.max(0, Number(reactionCounts.useful || 0)),
      communityQualityScore: commentCommunityQualityScore(reactionCounts, Number(comment.get("replyCount") || 0)),
      updatedAt: FieldValue.serverTimestamp(),
    });
    return { ok: true, liked: active, reacted: active, reaction, count, counts: reactionCounts };
  });
});

const shiftInViewToggleReaderSignalReaction = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128);
  const signalRef = db.doc(`readerSignals/${signalId}`);
  const reactionRef = db.doc(`readerSignalReactions/${uid}_${signalId}`);
  let reacted = false;
  let count = 0;
  await db.runTransaction(async (tx) => {
    const [signal, reaction] = await Promise.all([tx.get(signalRef), tx.get(reactionRef)]);
    if (!signal.exists) throw new HttpsError("not-found", "Signal not found.");
    const stats = signal.get("socialStats") || {};
    const current = Number(stats.reactionCount || 0);
    if (reaction.exists) {
      tx.delete(reactionRef);
      reacted = false;
      count = Math.max(0, current - 1);
    } else {
      tx.set(reactionRef, { uid, signalId, reaction: "useful", createdAt: FieldValue.serverTimestamp() });
      reacted = true;
      count = current + 1;
    }
    tx.update(signalRef, { "socialStats.reactionCount": count, updatedAt: FieldValue.serverTimestamp() });
  });
  return { ok: true, reacted, count };
});

const shiftInViewSetReaderSignalAssessment = onCall(async (request) => {
  const uid = requireAuth(request);
  const signalId = cleanText(request.data?.signalId, 128);
  const importance = Number(request.data?.importance || 0);
  const credibility = Number(request.data?.credibility || 0);
  if (!Number.isFinite(importance) || !Number.isFinite(credibility) || importance < 1 || importance > 5 || credibility < 1 || credibility > 5) {
    throw new HttpsError("invalid-argument", "Ratings must be between 1 and 5.");
  }
  const signalRef = db.doc(`readerSignals/${signalId}`);
  const assessmentRef = db.doc(`readerSignalAssessments/${uid}_${signalId}`);
  let response = {};
  await db.runTransaction(async (tx) => {
    const [signal, old] = await Promise.all([tx.get(signalRef), tx.get(assessmentRef)]);
    if (!signal.exists) throw new HttpsError("not-found", "Signal not found.");
    const stats = signal.get("socialStats") || {};
    const oldImportance = old.exists ? Number(old.get("importance") || 0) : 0;
    const oldCredibility = old.exists ? Number(old.get("credibility") || 0) : 0;
    const oldCount = Number(stats.assessmentCount || 0);
    const count = old.exists ? oldCount : oldCount + 1;
    const importanceSum = Number(stats.importanceSum || 0) - oldImportance + importance;
    const credibilitySum = Number(stats.credibilitySum || 0) - oldCredibility + credibility;
    const importanceAvg = count ? importanceSum / count : 0;
    const credibilityAvg = count ? credibilitySum / count : 0;
    tx.set(assessmentRef, { uid, signalId, importance, credibility, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    tx.update(signalRef, {
      "socialStats.assessmentCount": count,
      "socialStats.importanceSum": importanceSum,
      "socialStats.credibilitySum": credibilitySum,
      "socialStats.importanceAvg": importanceAvg,
      "socialStats.credibilityAvg": credibilityAvg,
      updatedAt: FieldValue.serverTimestamp(),
    });
    response = { count, importanceAvg, credibilityAvg };
  });
  return { ok: true, ...response };
});

module.exports = {
  shiftInViewSaveReaderSignal,
  shiftInViewDeleteReaderSignal,
  shiftInViewCreateReaderSignalComment,
  shiftInViewEditReaderSignalComment,
  shiftInViewDeleteReaderSignalComment,
  shiftInViewToggleReaderSignalCommentLike,
  shiftInViewToggleReaderSignalReaction,
  shiftInViewSetReaderSignalAssessment,
};
