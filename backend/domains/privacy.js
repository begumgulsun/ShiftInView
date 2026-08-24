"use strict";

const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { db, auth, storage, FieldValue } = require("../shared/firebase");

const MIN_COHORT = 3;

function serialize(value) {
  if (value == null) return value;
  if (Array.isArray(value)) return value.map(serialize);
  if (typeof value.toDate === "function") return value.toDate().toISOString();
  if (typeof value === "object") {
    return Object.fromEntries(Object.entries(value).map(([key, child]) => [key, serialize(child)]));
  }
  return value;
}

function chunkString(value, size) {
  const chunks = [];
  for (let offset = 0; offset < value.length; offset += size) {
    chunks.push(value.slice(offset, offset + size));
  }
  return chunks;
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

async function incrementPair(articleId, relatedId) {
  const ref = db.doc(`articleRelations/${articleId}/related/${relatedId}`);
  await db.runTransaction(async (transaction) => {
    const snapshot = await transaction.get(ref);
    const next = (snapshot.exists ? Number(snapshot.data().rawCount || 0) : 0) + 1;
    transaction.set(ref, {
      rawCount: next,
      visibleCount: next >= MIN_COHORT ? next : 0,
      eligible: next >= MIN_COHORT,
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  });
}

const shiftInViewAggregateCoReading = onDocumentCreated(
  "users/{uid}/readingEvents/{articleId}",
  async (event) => {
    if (!event.data) return;
    const { uid, articleId } = event.params;
    const recent = await db.collection(`users/${uid}/readingEvents`)
      .orderBy("createdAt", "desc")
      .limit(8)
      .get();
    const relatedIds = recent.docs
      .map((document) => document.id)
      .filter((id) => id !== articleId)
      .slice(0, 7);
    for (const relatedId of relatedIds) {
      await incrementPair(articleId, relatedId);
      await incrementPair(relatedId, articleId);
    }
  },
);

const shiftInViewPrepareDataExport = onDocumentCreated(
  "privacyRequests/{requestId}",
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;
    const request = snapshot.data() || {};
    if (request.type !== "export" || !request.uid) return;
    const uid = String(request.uid);
    await snapshot.ref.set({ status: "processing", processingAt: FieldValue.serverTimestamp() }, { merge: true });
    try {
      const collections = [
        "following", "preferences", "feedFeedback", "hiddenSources", "mutedTargets", "readingEvents", "activityDays", "dailyShiftDays",
        "viewHistory", "savedDevelopments", "collections", "savedSearches", "postDrafts",
        "notifications", "digests", "blockedUsers", "entityVisits", "watchlists", "alerts",
        "savedReaderSignals", "forecastLedger", "claimMaps", "researchRooms",
      ];
      const payload = { uid, generatedAt: new Date().toISOString(), collections: {} };
      for (const name of collections) {
        const rows = await db.collection(`users/${uid}/${name}`).get();
        payload.collections[name] = rows.docs.map((document) => ({ id: document.id, ...serialize(document.data()) }));
      }
      const collectionDocs = await db.collection(`users/${uid}/collections`).get();
      payload.collectionItems = {};
      payload.collectionActivity = {};
      for (const collection of collectionDocs.docs) {
        const [items, activity] = await Promise.all([
          collection.ref.collection("items").get(),
          collection.ref.collection("activity").get(),
        ]);
        payload.collectionItems[collection.id] = items.docs.map((document) => ({
          id: document.id, ...serialize(document.data()),
        }));
        payload.collectionActivity[collection.id] = activity.docs.map((document) => ({
          id: document.id, ...serialize(document.data()),
        }));
      }

      payload.researchRoomEvidence = {};
      payload.researchRoomActivity = {};
      const researchRooms = await db.collection(`users/${uid}/researchRooms`).get();
      for (const room of researchRooms.docs) {
        const [evidence, activity] = await Promise.all([
          room.ref.collection("evidence").get(),
          room.ref.collection("activity").get(),
        ]);
        payload.researchRoomEvidence[room.id] = evidence.docs.map((document) => ({ id: document.id, ...serialize(document.data()) }));
        payload.researchRoomActivity[room.id] = activity.docs.map((document) => ({ id: document.id, ...serialize(document.data()) }));
      }
      payload.claimMapEvidence = {};
      const claimMaps = await db.collection(`users/${uid}/claimMaps`).get();
      for (const map of claimMaps.docs) {
        const evidence = await map.ref.collection("evidence").get();
        payload.claimMapEvidence[map.id] = evidence.docs.map((document) => ({ id: document.id, ...serialize(document.data()) }));
      }

      const devices = await db.collection(`users/${uid}/devices`).get();
      payload.collections.devices = devices.docs.map((document) => ({
        id: document.id,
        platform: document.data().platform || "unknown",
        updatedAt: serialize(document.data().updatedAt),
      }));
      const digestPrefs = await db.doc(`digestSubscribers/${uid}`).get();
      payload.digestPreferences = digestPrefs.exists ? serialize(digestPrefs.data()) : null;
      const materialAlerts = await db.collection("materialAlertSubscriptions").where("uid", "==", uid).get();
      payload.materialChangeAlerts = materialAlerts.docs.map((document) => ({ id: document.id, ...serialize(document.data()) }));
      const [publicProfile, followsFrom, followsTo, publicShares, readerSignals, intelligenceFeedback, comments, commentLikes, reactions, assessments, postReactions, postCommentLikes, postAssessments, readerSignalReactions, readerSignalCommentLikes, readerSignalAssessments] = await Promise.all([
        db.doc(`publicProfiles/${uid}`).get(),
        db.collection("userFollows").where("followerUid", "==", uid).get(),
        db.collection("userFollows").where("targetUid", "==", uid).get(),
        db.collection("publicShares").where("uid", "==", uid).get(),
        db.collection("readerSignals").where("ownerUid", "==", uid).get(),
        db.collection("intelligenceFeedback").where("reporterId", "==", uid).get(),
        db.collectionGroup("comments").where("authorUid", "==", uid).get(),
        db.collection("commentLikes").where("uid", "==", uid).get(),
        db.collection("developmentReactions").where("uid", "==", uid).get(),
        db.collection("communityAssessments").where("uid", "==", uid).get(),
        db.collection("postReactions").where("uid", "==", uid).get(),
        db.collection("postCommentLikes").where("uid", "==", uid).get(),
        db.collection("postAssessments").where("uid", "==", uid).get(),
        db.collection("readerSignalReactions").where("uid", "==", uid).get(),
        db.collection("readerSignalCommentLikes").where("uid", "==", uid).get(),
        db.collection("readerSignalAssessments").where("uid", "==", uid).get(),
      ]);
      payload.publicProfile = publicProfile.exists ? serialize(publicProfile.data()) : null;
      payload.social = {
        followingUsers: followsFrom.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        followers: followsTo.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        publicShares: publicShares.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        readerSignals: readerSignals.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        comments: comments.docs.map((d) => ({ id: d.id, path: d.ref.path, ...serialize(d.data()) })),
        commentLikes: commentLikes.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        developmentReactions: reactions.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        communityAssessments: assessments.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        postReactions: postReactions.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        postCommentLikes: postCommentLikes.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        postAssessments: postAssessments.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        readerSignalReactions: readerSignalReactions.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        readerSignalCommentLikes: readerSignalCommentLikes.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        readerSignalAssessments: readerSignalAssessments.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
        intelligenceFeedback: intelligenceFeedback.docs.map((d) => ({ id: d.id, ...serialize(d.data()) })),
      };

      const json = JSON.stringify(payload);
      const chunks = chunkString(json, 350000);
      const metaRef = db.doc(`users/${uid}/exports/${snapshot.id}`);
      const batch = db.batch();
      batch.set(metaRef, {
        status: "ready",
        chunkCount: chunks.length,
        bytes: Buffer.byteLength(json),
        createdAt: FieldValue.serverTimestamp(),
      });
      chunks.forEach((chunk, index) => {
        batch.set(metaRef.collection("chunks").doc(String(index).padStart(4, "0")), { index, data: chunk });
      });
      batch.set(db.collection(`users/${uid}/notifications`).doc(), {
        type: "privacy",
        systemKind: "export_ready",
        title: "Your ShiftInView data export is ready",
        body: "Your private export has been prepared.",
        exportId: snapshot.id,
        read: false,
        createdAt: FieldValue.serverTimestamp(),
      });
      await batch.commit();
      await snapshot.ref.set({
        status: "ready",
        exportId: snapshot.id,
        completedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
    } catch (error) {
      console.error("data export failed", uid, error);
      await snapshot.ref.set({
        status: "failed",
        errorCode: String(error.code || "unknown"),
        failedAt: FieldValue.serverTimestamp(),
      }, { merge: true });
      throw error;
    }
  },
);

const shiftInViewDeleteAccount = onDocumentCreated(
  "accountDeletionRequests/{uid}",
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;
    const { uid } = event.params;
    await snapshot.ref.set({ status: "processing", processingAt: FieldValue.serverTimestamp() }, { merge: true });
    try {
      await db.recursiveDelete(db.doc(`users/${uid}`));
      const [privacyRequests, reports, blockedRefs, alertSubscriptions, materialAlertSubscriptions, savedSearchIndexes, followsFrom, followsTo, publicShares, readerSignals, intelligenceFeedback, comments, commentLikes, reactions, assessments, postReactions, postCommentLikes, postAssessments, readerSignalReactions, readerSignalCommentLikes, readerSignalAssessments] = await Promise.all([
        db.collection("privacyRequests").where("uid", "==", uid).get(),
        db.collection("reports").where("reporterId", "==", uid).get(),
        db.collectionGroup("blockedUsers").where("blockedUid", "==", uid).get(),
        db.collection("alertSubscriptions").where("uid", "==", uid).get(),
        db.collection("materialAlertSubscriptions").where("uid", "==", uid).get(),
        db.collection("savedSearchAlertIndex").where("uid", "==", uid).get(),
        db.collection("userFollows").where("followerUid", "==", uid).get(),
        db.collection("userFollows").where("targetUid", "==", uid).get(),
        db.collection("publicShares").where("uid", "==", uid).get(),
        db.collection("readerSignals").where("ownerUid", "==", uid).get(),
        db.collection("intelligenceFeedback").where("reporterId", "==", uid).get(),
        db.collectionGroup("comments").where("authorUid", "==", uid).get(),
        db.collection("commentLikes").where("uid", "==", uid).get(),
        db.collection("developmentReactions").where("uid", "==", uid).get(),
        db.collection("communityAssessments").where("uid", "==", uid).get(),
        db.collection("postReactions").where("uid", "==", uid).get(),
        db.collection("postCommentLikes").where("uid", "==", uid).get(),
        db.collection("postAssessments").where("uid", "==", uid).get(),
        db.collection("readerSignalReactions").where("uid", "==", uid).get(),
        db.collection("readerSignalCommentLikes").where("uid", "==", uid).get(),
        db.collection("readerSignalAssessments").where("uid", "==", uid).get(),
      ]);
      const writer = db.bulkWriter();
      privacyRequests.docs.forEach((document) => writer.delete(document.ref));
      reports.docs.forEach((document) => writer.delete(document.ref));
      blockedRefs.docs.forEach((document) => writer.delete(document.ref));
      alertSubscriptions.docs.forEach((document) => writer.delete(document.ref));
      materialAlertSubscriptions.docs.forEach((document) => writer.delete(document.ref));
      savedSearchIndexes.docs.forEach((document) => writer.delete(document.ref));
      followsFrom.docs.forEach((document) => writer.delete(document.ref));
      followsTo.docs.forEach((document) => writer.delete(document.ref));
      // Public objects own nested discussion data plus root-level per-reader social state.
      // Remove both so deleting an account cannot leave orphan reactions/ratings behind.
      for (const document of publicShares.docs) {
        await Promise.all([
          db.recursiveDelete(document.ref),
          deleteQuery(db.collection("postReactions").where("shareId", "==", document.id)),
          deleteQuery(db.collection("postCommentLikes").where("shareId", "==", document.id)),
          deleteQuery(db.collection("postAssessments").where("shareId", "==", document.id)),
        ]);
      }
      for (const document of readerSignals.docs) {
        await Promise.all([
          db.recursiveDelete(document.ref),
          deleteQuery(db.collection("readerSignalReactions").where("signalId", "==", document.id)),
          deleteQuery(db.collection("readerSignalCommentLikes").where("signalId", "==", document.id)),
          deleteQuery(db.collection("readerSignalAssessments").where("signalId", "==", document.id)),
        ]);
      }
      intelligenceFeedback.docs.forEach((document) => writer.delete(document.ref));
      comments.docs.forEach((document) => writer.delete(document.ref));
      commentLikes.docs.forEach((document) => writer.delete(document.ref));
      reactions.docs.forEach((document) => writer.delete(document.ref));
      assessments.docs.forEach((document) => writer.delete(document.ref));
      postReactions.docs.forEach((document) => writer.delete(document.ref));
      postCommentLikes.docs.forEach((document) => writer.delete(document.ref));
      postAssessments.docs.forEach((document) => writer.delete(document.ref));
      readerSignalReactions.docs.forEach((document) => writer.delete(document.ref));
      readerSignalCommentLikes.docs.forEach((document) => writer.delete(document.ref));
      readerSignalAssessments.docs.forEach((document) => writer.delete(document.ref));
      const profile = await db.doc(`publicProfiles/${uid}`).get();
      const handle = String(profile.get("handle") || "").trim().toLowerCase();
      if (handle) writer.delete(db.doc(`profileHandles/${handle}`));
      writer.delete(db.doc(`publicProfiles/${uid}`));
      ["profile", "profile_disable", "profile_avatar", "profile_cover", "profile_milestones", "profile_identity", "daily_lens", "profile_showcase", "follow", "comment", "public_share", "post_comment", "post_comment_edit", "post_comment_like", "post_reaction", "post_rating"].forEach((scope) => {
        writer.delete(db.doc(`socialRateLimits/${uid}_${scope}`));
      });
      writer.delete(db.doc(`digestSubscribers/${uid}`));
      await writer.close();
      // Remove user-owned media as part of the same account lifecycle. A missing/default bucket
      // must not block account deletion, so storage cleanup is best-effort and audited separately.
      await Promise.all([
        storage.bucket().deleteFiles({ prefix: `profilePhotos/${uid}/` }).catch(() => undefined),
        storage.bucket().deleteFiles({ prefix: `publicPostMedia/${uid}/` }).catch(() => undefined),
      ]);
      await auth.deleteUser(uid);
      await snapshot.ref.delete();
    } catch (error) {
      console.error("ShiftInView account deletion failed", uid, error);
      await snapshot.ref.set({
        status: "failed",
        failedAt: FieldValue.serverTimestamp(),
        errorCode: String(error.code || "unknown"),
      }, { merge: true });
      throw error;
    }
  },
);

module.exports = {
  shiftInViewAggregateCoReading,
  shiftInViewPrepareDataExport,
  shiftInViewDeleteAccount,
};
