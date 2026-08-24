"use strict";

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentDeleted } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { db, storage, FieldValue, Timestamp } = require("../shared/firebase");
const {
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
  normalizePostFormat,
  normalizeHashtags,
  normalizeCoAuthorHandles,
  normalizePostReaction,
  normalizeCommentReaction,
  reactionDocumentId,
} = require("../lib/social-policy");
const { nextRateState } = require("../lib/rate-limit-policy");
const { hasPersistentIdentity } = require("../lib/account-access-policy");
const { commentEvaluationRatePolicy, commentCommunityQualityScore } = require("../lib/community-quality-policy");
const { ALLOWED_MILESTONE_IDS, unlockedMilestones, normalizePinnedMilestones } = require("../lib/milestone-policy");
const { FRAME_IDS, unlockedFrames, normalizeFrameId } = require("../lib/profile-frame-policy");

function requireAuth(request) {
  const uid = request.auth?.uid;
  if (!uid) throw new HttpsError("unauthenticated", "Sign in required.");
  if (!hasPersistentIdentity(request.auth)) throw new HttpsError("failed-precondition", "Create an account to use public identity features.");
  return uid;
}

const RECEIPT_TTL_MS = 7 * 24 * 60 * 60 * 1000;

async function enforceSocialRateLimit(uid, scope, minIntervalMs, dailyMax) {
  const ref = db.doc(`socialRateLimits/${uid}_${scope}`);
  const nowMs = Date.now();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const evaluated = nextRateState(snap.exists ? snap.data() : null, nowMs, minIntervalMs, dailyMax);
    if (!evaluated.allowed) {
      throw new HttpsError("resource-exhausted", evaluated.reason === "daily_limit" ? "Daily social action limit reached." : "Please wait before trying again.");
    }
    tx.set(ref, { ...evaluated.state, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    return true;
  });
}


async function deleteOwnedPostMedia(url, uid) {
  const objectPath = ownedStorageObjectPath(url, uid, "publicPostMedia");
  if (!objectPath) return;
  await storage.bucket().file(objectPath).delete({ ignoreNotFound: true }).catch(() => null);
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

async function applySocialEventOnce(kind, event, mutate) {
  const receiptRef = db.doc(`socialEventReceipts/${socialEventReceiptId(kind, event.id)}`);
  return db.runTransaction(async (tx) => {
    const receipt = await tx.get(receiptRef);
    if (receipt.exists) return false;
    await mutate(tx);
    tx.set(receiptRef, {
      kind,
      eventId: String(event.id || ""),
      processedAt: FieldValue.serverTimestamp(),
      expiresAt: Timestamp.fromMillis(Date.now() + RECEIPT_TTL_MS),
    });
    return true;
  });
}

async function mentionEligibility(authorUid, targetUid, knownHandle = "", suppliedProfile = null) {
  if (!authorUid || !targetUid || authorUid === targetUid) return null;
  const profile = suppliedProfile || await db.doc(`publicProfiles/${targetUid}`).get();
  if (!profile.exists || profile.get("status") === "suspended") return null;

  const [prefs, authorBlocked, targetBlocked] = await db.getAll(
    db.doc(`users/${targetUid}/preferences/social`),
    db.doc(`users/${authorUid}/blockedUsers/${targetUid}`),
    db.doc(`users/${targetUid}/blockedUsers/${authorUid}`),
  );
  const privacy = normalizeMentionPrivacy(prefs.exists ? prefs.get("mentionPrivacy") : undefined);
  if (privacy === "off" || authorBlocked.exists || targetBlocked.exists) return null;

  let authorFollowsTarget = false;
  let targetFollowsAuthor = false;
  if (privacy === "connections") {
    const [authorFollows, targetFollows] = await db.getAll(
      db.doc(`userFollows/${followId(authorUid, targetUid)}`),
      db.doc(`userFollows/${followId(targetUid, authorUid)}`),
    );
    authorFollowsTarget = authorFollows.exists;
    targetFollowsAuthor = targetFollows.exists;
  }
  if (!canReceiveMention({
    authorUid, targetUid, privacy, authorFollowsTarget, targetFollowsAuthor, blockedEitherDirection: false,
  })) return null;

  return {
    uid: targetUid,
    handle: normalizeHandle(profile.get("handle")) || normalizeHandle(knownHandle),
    displayName: cleanText(profile.get("displayName"), 80) || "Reader",
  };
}

async function resolveAllowedMentions(authorUid, text) {
  const handles = extractMentionHandles(text);
  if (!handles.length) return [];
  const handleRefs = handles.map((handle) => db.doc(`profileHandles/${handle}`));
  const handleSnaps = await db.getAll(...handleRefs);
  const resolved = handleSnaps
    .map((snap, index) => ({ uid: cleanText(snap.get("uid"), 128), handle: handles[index] }))
    .filter((item) => item.uid && item.uid !== authorUid);
  const unique = [...new Map(resolved.map((item) => [item.uid, item])).values()];
  const eligible = await Promise.all(unique.map((item) => mentionEligibility(authorUid, item.uid, item.handle)));
  return eligible.filter(Boolean);
}

function mentionNotificationData({ authorUid, authorName, authorHandle, clusterId, commentId = "", shareId = "", context }) {
  return {
    type: "social",
    systemKind: "mention",
    title: "You were mentioned",
    body: authorHandle ? `${authorName} (@${authorHandle}) mentioned you.` : `${authorName} mentioned you.`,
    clusterId,
    commentId,
    shareId,
    mentionContext: context,
    profileUid: authorUid,
    mentionAuthorName: authorName,
    mentionAuthorHandle: authorHandle,
    read: false,
    createdAt: FieldValue.serverTimestamp(),
  };
}

function queueMentionNotifications(batch, { mentions, authorUid, authorName, authorHandle, clusterId, commentId = "", shareId = "", context, idSeed }) {
  mentions.forEach((mention) => {
    const hash = socialEventReceiptId(`mention-${context}`, `${idSeed}:${mention.uid}`).slice(0, 36);
    const ref = db.doc(`users/${mention.uid}/notifications/mention_${hash}`);
    batch.set(ref, mentionNotificationData({
      authorUid,
      authorName,
      authorHandle,
      clusterId,
      commentId,
      shareId,
      context,
    }));
  });
}

const shiftInViewUpdatePublicProfile = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile", 2_000, 40);
  const displayName = cleanText(request.data?.displayName, 80);
  const bio = cleanText(request.data?.bio, 280);
  const role = cleanText(request.data?.role, 100);
  const location = cleanText(request.data?.location, 100);
  const interests = Array.isArray(request.data?.interests)
    ? request.data.interests.map((value) => cleanText(value, 40)).filter(Boolean).slice(0, 6)
    : [];
  const expertiseAreas = Array.isArray(request.data?.expertiseAreas)
    ? request.data.expertiseAreas.map((value) => cleanText(value, 60)).filter(Boolean).slice(0, 8)
    : [];
  const coverTheme = cleanText(request.data?.coverTheme, 40);
  const websiteUrl = cleanText(request.data?.websiteUrl, 240);
  const githubUrl = cleanText(request.data?.githubUrl, 240);
  const linkedinUrl = cleanText(request.data?.linkedinUrl, 240);
  for (const [label, url] of [["Website", websiteUrl], ["GitHub", githubUrl], ["LinkedIn", linkedinUrl]]) {
    if (url && !/^https?:\/\//i.test(url)) {
      throw new HttpsError("invalid-argument", `${label} URL must start with http:// or https://.`);
    }
  }
  const allowFollow = request.data?.allowFollow !== false;
  const discoverable = request.data?.discoverable !== false;
  const showFollowCounts = request.data?.showFollowCounts !== false;
  const showContributionStats = request.data?.showContributionStats !== false;
  const handle = normalizeHandle(request.data?.handle);
  if (displayName.length < 2) throw new HttpsError("invalid-argument", "Display name is required.");
  if (handle.length < 3) throw new HttpsError("invalid-argument", "Handle must contain at least 3 characters.");

  const profileRef = db.doc(`publicProfiles/${uid}`);
  const handleRef = db.doc(`profileHandles/${handle}`);
  await db.runTransaction(async (tx) => {
    const [profileSnap, handleSnap] = await Promise.all([tx.get(profileRef), tx.get(handleRef)]);
    const oldHandle = normalizeHandle(profileSnap.get("handle"));
    const existingStatus = cleanText(profileSnap.get("status"), 24) || "active";
    if (existingStatus === "suspended") {
      throw new HttpsError("permission-denied", "This public profile is suspended.");
    }
    if (handleSnap.exists && handleSnap.get("uid") !== uid) {
      throw new HttpsError("already-exists", "That handle is already in use.");
    }
    if (oldHandle && oldHandle !== handle) tx.delete(db.doc(`profileHandles/${oldHandle}`));
    tx.set(handleRef, { uid, handle, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    tx.set(profileRef, {
      uid,
      displayName,
      handle,
      bio,
      role,
      location,
      interests,
      expertiseAreas,
      coverTheme,
      websiteUrl,
      githubUrl,
      linkedinUrl,
      allowFollow,
      discoverable,
      showFollowCounts,
      showContributionStats,
      followerCount: profileSnap.get("followerCount") || 0,
      followingCount: profileSnap.get("followingCount") || 0,
      publicShareCount: profileSnap.get("publicShareCount") || 0,
      status: existingStatus,
      createdAt: profileSnap.get("createdAt") || FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  });
  return { ok: true, uid, handle };
});


async function computeProfileProgressMetrics(uid) {
  const [activity, dailyRouteDays, reading, saved, shares, signals, ownRooms, forecasts, claimMaps, profile] = await Promise.all([
    db.collection(`users/${uid}/activityDays`).orderBy("recordedAt", "desc").limit(120).get(),
    db.collection(`users/${uid}/dailyShiftDays`).orderBy("completedAt", "desc").limit(365).get(),
    db.collection(`users/${uid}/readingEvents`).orderBy("createdAt", "desc").limit(500).get(),
    db.collection(`users/${uid}/savedDevelopments`).limit(60).get(),
    db.collection("publicShares").where("uid", "==", uid).limit(50).get(),
    db.collection("readerSignals").where("ownerUid", "==", uid).limit(10).get(),
    db.collection(`users/${uid}/researchRooms`).limit(10).get(),
    db.collection(`users/${uid}/forecastLedger`).where("status", "==", "resolved").limit(10).get(),
    db.collection(`users/${uid}/claimMaps`).limit(10).get(),
    db.doc(`publicProfiles/${uid}`).get(),
  ]);
  const cutoff30 = Date.now() - 30 * 24 * 60 * 60 * 1000;
  const active30 = activity.docs.filter((doc) => {
    const value = doc.get("recordedAt");
    return value && typeof value.toMillis === "function" && value.toMillis() >= cutoff30;
  }).length;
  const sources = new Set(reading.docs.map((doc) => cleanText(doc.get("source"), 160).toLowerCase()).filter(Boolean));
  const shareRows = shares.docs.map((doc) => ({ id: doc.id, clusterId: cleanText(doc.get("clusterId"), 240), createdAt: doc.get("createdAt") })).filter((row) => row.clusterId);
  let earlySpotCount = 0;
  if (shareRows.length) {
    const clusterSnaps = await db.getAll(...shareRows.map((row) => db.doc(`storyClusters/${row.clusterId}`)));
    const clusters = new Map(clusterSnaps.filter((snap) => snap.exists).map((snap) => [snap.id, snap]));
    for (const share of shareRows) {
      const cluster = clusters.get(share.clusterId);
      const shareMs = share.createdAt && typeof share.createdAt.toMillis === "function" ? share.createdAt.toMillis() : 0;
      const updated = cluster?.get("updatedAt");
      const updateMs = updated && typeof updated.toMillis === "function" ? updated.toMillis() : 0;
      if (shareMs && updateMs && Math.abs(shareMs - updateMs) <= 3 * 60 * 60 * 1000) earlySpotCount += 1;
    }
  }
  return {
    active30,
    readingCount: reading.size,
    sourceCount: sources.size,
    savedCount: saved.size,
    publicPostCount: shares.size,
    readerSignalCount: signals.size,
    researchRoomCount: ownRooms.size,
    resolvedForecastCount: forecasts.size,
    claimMapCount: claimMaps.size,
    earlySpotCount,
    dailyRouteDayCount: dailyRouteDays.size,
    expertVerified: profile.get("expertVerified") === true,
  };
}

async function computeUnlockedMilestones(uid) {
  return unlockedMilestones(await computeProfileProgressMetrics(uid));
}

const shiftInViewUpdatePinnedMilestones = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile_milestones", 500, 80);
  const milestoneIds = normalizePinnedMilestones(request.data?.milestoneIds).map((value) => cleanText(value, 40));
  if (milestoneIds.some((id) => !ALLOWED_MILESTONE_IDS.has(id))) {
    throw new HttpsError("invalid-argument", "Unknown milestone.");
  }
  const profileRef = db.doc(`publicProfiles/${uid}`);
  const profile = await profileRef.get();
  if (!profile.exists || profile.get("status") === "suspended") {
    throw new HttpsError("failed-precondition", "Create an active public profile first.");
  }
  const unlocked = await computeUnlockedMilestones(uid);
  if (milestoneIds.some((id) => !unlocked.has(id))) {
    throw new HttpsError("failed-precondition", "Only unlocked milestones can be pinned.");
  }
  await profileRef.set({ pinnedMilestones: milestoneIds, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
  return { ok: true, milestoneIds };
});


const shiftInViewUpdateProfileIdentity = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile_identity", 700, 120);
  const currentFocus = cleanText(request.data?.currentFocus, 80);
  const askMeAbout = Array.isArray(request.data?.askMeAbout)
    ? [...new Set(request.data.askMeAbout.map((value) => cleanText(value, 40)).filter(Boolean))].slice(0, 3)
    : [];
  const selectedFrameId = normalizeFrameId(request.data?.selectedFrameId);
  const profileRef = db.doc(`publicProfiles/${uid}`);
  const profile = await profileRef.get();
  if (!profile.exists || profile.get("status") === "suspended") throw new HttpsError("failed-precondition", "Create an active public profile first.");
  if (request.data?.selectedFrameId && !FRAME_IDS.has(selectedFrameId)) throw new HttpsError("invalid-argument", "Unknown profile frame.");
  if (selectedFrameId) {
    const metrics = await computeProfileProgressMetrics(uid);
    const available = unlockedFrames(metrics, metrics.expertVerified);
    if (!available.has(selectedFrameId)) throw new HttpsError("failed-precondition", "This profile frame has not been unlocked yet.");
  }
  await profileRef.set({ currentFocus, askMeAbout, selectedFrameId, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
  return { ok: true, currentFocus, askMeAbout, selectedFrameId };
});

const shiftInViewUpdateDailyLens = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "daily_lens", 500, 80);
  const dailyThought = cleanText(request.data?.dailyThought, 180);
  const dailyThoughtTopic = dailyThought ? cleanText(request.data?.dailyThoughtTopic, 40) : "";
  const profileRef = db.doc(`publicProfiles/${uid}`);
  const profile = await profileRef.get();
  if (!profile.exists || profile.get("status") === "suspended") throw new HttpsError("failed-precondition", "Create an active public profile first.");
  if (!dailyThought) {
    await profileRef.set({ dailyThought: FieldValue.delete(), dailyThoughtTopic: FieldValue.delete(), dailyThoughtExpiresAt: FieldValue.delete(), updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    return { ok: true, cleared: true };
  }
  const dailyThoughtExpiresAt = Timestamp.fromMillis(Date.now() + 24 * 60 * 60 * 1000);
  await profileRef.set({ dailyThought, dailyThoughtTopic, dailyThoughtExpiresAt, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
  return { ok: true, dailyThoughtExpiresAt: dailyThoughtExpiresAt.toMillis() };
});

const shiftInViewUpdateProfileShowcase = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile_showcase", 700, 100);
  const requested = Array.isArray(request.data?.items) ? request.data.items.slice(0, 3) : [];
  const cleanItems = [];
  const seen = new Set();
  for (const raw of requested) {
    const type = cleanText(raw?.type, 30);
    const id = cleanText(raw?.id, 220);
    const key = `${type}:${id}`;
    if (!id || seen.has(key)) continue;
    seen.add(key);
    if (type === "public_share") {
      const snap = await db.doc(`publicShares/${id}`).get();
      if (!snap.exists || snap.get("uid") !== uid) throw new HttpsError("permission-denied", "Showcase post must belong to you.");
      cleanItems.push({ type, id, title: cleanText(snap.get("title"), 160) || "Community post", targetId: cleanText(snap.get("clusterId"), 240) || id });
    } else if (type === "reader_signal") {
      const snap = await db.doc(`readerSignals/${id}`).get();
      if (!snap.exists || snap.get("ownerUid") !== uid) throw new HttpsError("permission-denied", "Showcase signal must belong to you.");
      cleanItems.push({ type, id, title: cleanText(snap.get("title"), 160) || "Technology signal", targetId: id });
    } else if (type === "collection") {
      const snap = await db.doc(`users/${uid}/collections/${id}`).get();
      if (!snap.exists || snap.get("visibility") !== "public") throw new HttpsError("failed-precondition", "Only your public collections can be showcased.");
      cleanItems.push({ type, id, title: cleanText(snap.get("name"), 160) || "Collection", targetId: id });
    } else {
      throw new HttpsError("invalid-argument", "Unsupported showcase item.");
    }
  }
  await db.doc(`publicProfiles/${uid}`).set({ showcaseItems: cleanItems, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
  return { ok: true, items: cleanItems };
});

const shiftInViewExpiredDailyLensCleanup = onSchedule(
  { schedule: "every 60 minutes", timeZone: "UTC" },
  async () => {
    const now = Timestamp.now();
    while (true) {
      const snap = await db.collection("publicProfiles").where("dailyThoughtExpiresAt", "<=", now).limit(300).get();
      if (snap.empty) return;
      const batch = db.batch();
      snap.docs.forEach((doc) => batch.set(doc.ref, {
        dailyThought: FieldValue.delete(),
        dailyThoughtTopic: FieldValue.delete(),
        dailyThoughtExpiresAt: FieldValue.delete(),
        updatedAt: FieldValue.serverTimestamp(),
      }, { merge: true }));
      await batch.commit();
      if (snap.size < 300) return;
    }
  }
);

const shiftInViewUpdateProfileAvatar = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile_avatar", 2_000, 30);
  const avatarUrl = cleanText(request.data?.avatarUrl, 600);
  if (!isAllowedProfileAvatarUrl(avatarUrl, uid)) throw new HttpsError("invalid-argument", "Avatar must come from the signed-in reader's profile-photo storage path.");
  await db.doc(`publicProfiles/${uid}`).set({ avatarUrl, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
  return { ok: true, avatarUrl };
});

const shiftInViewUpdateProfileCover = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile_cover", 2_000, 30);
  const coverUrl = cleanText(request.data?.coverUrl, 600);
  if (!isAllowedProfileAvatarUrl(coverUrl, uid)) throw new HttpsError("invalid-argument", "Cover must come from the signed-in reader's profile-photo storage path.");
  await db.doc(`publicProfiles/${uid}`).set({ coverUrl, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
  return { ok: true, coverUrl };
});

const shiftInViewToggleUserFollow = onCall(async (request) => {
  const followerUid = requireAuth(request);
  await enforceSocialRateLimit(followerUid, "follow", 700, 300);
  const targetUid = cleanText(request.data?.targetUid, 128);
  if (!targetUid || targetUid === followerUid) throw new HttpsError("invalid-argument", "Invalid profile.");
  const [followerProfile, targetProfile] = await Promise.all([
    db.doc(`publicProfiles/${followerUid}`).get(),
    db.doc(`publicProfiles/${targetUid}`).get(),
  ]);
  if (!followerProfile.exists || followerProfile.get("status") === "suspended") {
    throw new HttpsError("failed-precondition", "Create an active public profile before following readers.");
  }
  if (!targetProfile.exists || targetProfile.get("status") === "suspended") {
    throw new HttpsError("not-found", "Public profile not available.");
  }
  if (targetProfile.get("allowFollow") === false) {
    throw new HttpsError("failed-precondition", "This reader is not accepting new followers.");
  }
  const ref = db.doc(`userFollows/${followId(followerUid, targetUid)}`);
  const existing = await ref.get();
  if (existing.exists) {
    await ref.delete();
    return { ok: true, following: false };
  }
  await ref.set({ followerUid, targetUid, createdAt: FieldValue.serverTimestamp() });
  return { ok: true, following: true };
});

const shiftInViewDisablePublicProfile = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "profile_disable", 5_000, 5);
  const profileRef = db.doc(`publicProfiles/${uid}`);
  const profile = await profileRef.get();
  if (!profile.exists) return { ok: true };
  const handle = normalizeHandle(profile.get("handle"));
  const [following, followers, shares, comments] = await Promise.all([
    db.collection("userFollows").where("followerUid", "==", uid).limit(500).get(),
    db.collection("userFollows").where("targetUid", "==", uid).limit(500).get(),
    db.collection("publicShares").where("uid", "==", uid).limit(500).get(),
    db.collectionGroup("comments").where("authorUid", "==", uid).limit(500).get(),
  ]);
  // Share edit-history lives in subcollections; remove those recursively before deleting the public profile.
  for (const share of shares.docs) await db.recursiveDelete(share.ref);
  const refs = [
    ...following.docs.map((doc) => doc.ref),
    ...followers.docs.map((doc) => doc.ref),
    ...comments.docs.map((doc) => doc.ref),
    ...(handle ? [db.doc(`profileHandles/${handle}`)] : []),
    profileRef,
  ];
  const unique = [...new Map(refs.map((ref) => [ref.path, ref])).values()];
  for (let offset = 0; offset < unique.length; offset += 400) {
    const batch = db.batch();
    unique.slice(offset, offset + 400).forEach((ref) => batch.delete(ref));
    await batch.commit();
  }
  return { ok: true, deletedSocialDocuments: unique.length };
});

const shiftInViewFollowCreated = onDocumentCreated("userFollows/{followId}", async (event) => {
  const data = event.data?.data() || {};
  if (!data.followerUid || !data.targetUid) return;
  await applySocialEventOnce("follow-created", event, async (tx) => {
    const followerProfile = db.doc(`publicProfiles/${data.followerUid}`);
    const targetProfile = db.doc(`publicProfiles/${data.targetUid}`);
    const [followerSnap, targetSnap] = await Promise.all([tx.get(followerProfile), tx.get(targetProfile)]);
    if (followerSnap.exists) tx.update(followerProfile, { followingCount: FieldValue.increment(1), updatedAt: FieldValue.serverTimestamp() });
    if (targetSnap.exists) {
      tx.update(targetProfile, { followerCount: FieldValue.increment(1), updatedAt: FieldValue.serverTimestamp() });
      const followerName = cleanText(followerSnap.get("displayName"), 80) || "A reader";
      const followerHandle = normalizeHandle(followerSnap.get("handle"));
      const notificationId = `social_follow_${socialEventReceiptId("follow-notification", event.id).slice(0, 32)}`;
      tx.set(db.doc(`users/${data.targetUid}/notifications/${notificationId}`), {
        type: "social",
        systemKind: "new_follower",
        title: "New follower",
        body: followerHandle ? `${followerName} (@${followerHandle}) followed you.` : `${followerName} followed you.`,
        profileUid: data.followerUid,
        followerName,
        followerHandle,
        read: false,
        createdAt: FieldValue.serverTimestamp(),
      });
    }
  });
});

const shiftInViewFollowDeleted = onDocumentDeleted("userFollows/{followId}", async (event) => {
  const data = event.data?.data() || {};
  if (!data.followerUid || !data.targetUid) return;
  await applySocialEventOnce("follow-deleted", event, async (tx) => {
    const followerProfile = db.doc(`publicProfiles/${data.followerUid}`);
    const targetProfile = db.doc(`publicProfiles/${data.targetUid}`);
    const [followerSnap, targetSnap] = await Promise.all([tx.get(followerProfile), tx.get(targetProfile)]);
    if (followerSnap.exists) tx.update(followerProfile, { followingCount: FieldValue.increment(-1), updatedAt: FieldValue.serverTimestamp() });
    if (targetSnap.exists) tx.update(targetProfile, { followerCount: FieldValue.increment(-1), updatedAt: FieldValue.serverTimestamp() });
  });
});

const shiftInViewSearchMentionCandidates = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "mention_search", 150, 1_500);
  const query = normalizeHandle(request.data?.query);
  if (query.length < 2) return { ok: true, profiles: [] };
  const snap = await db.collection("publicProfiles")
    .orderBy("handle")
    .startAt(query)
    .endAt(`${query}\uf8ff`)
    .limit(16)
    .get();
  const candidates = snap.docs
    .filter((doc) => doc.id !== uid && doc.get("status") !== "suspended")
    .slice(0, 10)
    .map((doc) => ({ uid: doc.id, handle: normalizeHandle(doc.get("handle")), profile: doc }));
  const eligible = await Promise.all(candidates.map((item) => mentionEligibility(uid, item.uid, item.handle, item.profile)));
  return {
    ok: true,
    profiles: eligible.filter(Boolean).slice(0, 8).map((item) => ({
      uid: item.uid,
      handle: item.handle,
      displayName: item.displayName,
    })),
  };
});

const shiftInViewCreateComment = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "comment", 900, 300);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const text = cleanText(request.data?.text, 2000);
  const parentCommentId = cleanText(request.data?.parentCommentId, 160);
  const replyToHandle = normalizeHandle(request.data?.replyToHandle);
  if (!clusterId || !text) throw new HttpsError("invalid-argument", "Development and comment are required.");
  const [cluster, profile] = await Promise.all([
    db.doc(`storyClusters/${clusterId}`).get(),
    db.doc(`publicProfiles/${uid}`).get(),
  ]);
  if (!cluster.exists) throw new HttpsError("not-found", "Development not found.");
  if (!profile.exists || profile.get("status") === "suspended") throw new HttpsError("failed-precondition", "Create an active public profile before commenting.");
  let parent = null;
  if (parentCommentId) {
    parent = await db.doc(`storyClusters/${clusterId}/comments/${parentCommentId}`).get();
    if (!parent.exists || parent.get("status") !== "active") throw new HttpsError("not-found", "Parent comment not available.");
  }
  const mentions = await resolveAllowedMentions(uid, text);
  const ref = db.collection(`storyClusters/${clusterId}/comments`).doc();
  const authorName = cleanText(profile.get("displayName"), 80) || "Reader";
  const authorHandle = normalizeHandle(profile.get("handle"));
  const authorAvatarUrl = cleanText(profile.get("avatarUrl"), 600);
  const authorFrameId = normalizeFrameId(profile.get("selectedFrameId"));
  const batch = db.batch();
  batch.set(ref, {
    authorUid: uid, authorName, authorHandle, authorAvatarUrl, authorFrameId, text, status: "active",
    parentCommentId: parentCommentId || "", replyToHandle: replyToHandle || "",
    likeCount: 0, reactionCounts: {}, replyCount: 0, communityQualityScore: 50, edited: false,
    mentionUids: mentions.map((item) => item.uid), mentionHandles: mentions.map((item) => item.handle),
    createdAt: FieldValue.serverTimestamp(), updatedAt: FieldValue.serverTimestamp(),
  });
  if (parentCommentId) batch.set(db.doc(`storyClusters/${clusterId}/comments/${parentCommentId}`), { replyCount: FieldValue.increment(1), communityQualityScore: commentCommunityQualityScore(parent.get("reactionCounts") || {}, Number(parent.get("replyCount") || 0) + 1) }, { merge: true });
  queueMentionNotifications(batch, { mentions, authorUid: uid, authorName, authorHandle, clusterId, commentId: ref.id, context: "comment", idSeed: ref.id });
  await batch.commit();
  return { ok: true, commentId: ref.id, mentionCount: mentions.length };
});

const shiftInViewDeleteComment = onCall(async (request) => {
  const uid = requireAuth(request);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const commentId = cleanText(request.data?.commentId, 240);
  const ref = db.doc(`storyClusters/${clusterId}/comments/${commentId}`);
  const snap = await ref.get();
  if (!snap.exists) return { ok: true };
  if (snap.get("authorUid") !== uid && request.auth?.token?.admin !== true) {
    throw new HttpsError("permission-denied", "You cannot remove this comment.");
  }
  const parentCommentId = cleanText(snap.get("parentCommentId"), 160);
  const parentRef = parentCommentId ? db.doc(`storyClusters/${clusterId}/comments/${parentCommentId}`) : null;
  const [likes, parent] = await Promise.all([
    db.collection("commentLikes").where("clusterId", "==", clusterId).where("commentId", "==", commentId).limit(500).get().catch(() => null),
    parentRef ? parentRef.get().catch(() => null) : Promise.resolve(null),
  ]);
  const batch = db.batch();
  batch.delete(ref);
  if (parentRef) batch.set(parentRef, {
    replyCount: FieldValue.increment(-1),
    communityQualityScore: commentCommunityQualityScore(parent?.get("reactionCounts") || {}, Math.max(0, Number(parent?.get("replyCount") || 0) - 1)),
  }, { merge: true });
  if (likes) likes.docs.forEach((doc) => batch.delete(doc.ref));
  await batch.commit();
  return { ok: true };
});

const shiftInViewCreatePublicShare = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "public_share", 1_500, 150);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const note = cleanText(request.data?.note, 1000);
  const format = normalizePostFormat(request.data?.format);
  const hashtags = normalizeHashtags(request.data?.hashtags);
  const coAuthorHandles = normalizeCoAuthorHandles(request.data?.coAuthorHandles);
  const updateNote = cleanText(request.data?.updateNote, 240);
  const aiAssisted = request.data?.aiAssisted === true;
  const rawMediaUrl = cleanText(request.data?.mediaUrl, 800);
  if (rawMediaUrl && !isAllowedPublicPostMediaUrl(rawMediaUrl, uid)) throw new HttpsError("invalid-argument", "Post image must come from the signed-in reader media path.");
  const mediaUrl = rawMediaUrl;
  if (!clusterId) throw new HttpsError("invalid-argument", "Development is required.");
  const [cluster, profile] = await Promise.all([db.doc(`storyClusters/${clusterId}`).get(), db.doc(`publicProfiles/${uid}`).get()]);
  if (!cluster.exists) throw new HttpsError("not-found", "Development not found.");
  if (!profile.exists) throw new HttpsError("failed-precondition", "Create a public profile before sharing publicly.");
  if (profile.get("status") === "suspended") throw new HttpsError("permission-denied", "Public profile suspended.");
  const ref = db.doc(`publicShares/${uid}_${clusterId}`);
  const previous = await ref.get();
  const oldMentionUids = new Set(previous.exists && Array.isArray(previous.get("mentionUids")) ? previous.get("mentionUids") : []);
  const mentions = await resolveAllowedMentions(uid, note);
  const newMentions = mentions.filter((item) => !oldMentionUids.has(item.uid));
  const authorName = cleanText(profile.get("displayName"), 80) || "Reader";
  const authorHandle = normalizeHandle(profile.get("handle"));
  const authorAvatarUrl = cleanText(profile.get("avatarUrl"), 600);
  const authorFrameId = normalizeFrameId(profile.get("selectedFrameId"));

  const pendingCoAuthors = [];
  for (const handle of coAuthorHandles) {
    const handleSnap = await db.doc(`profileHandles/${handle}`).get();
    const targetUid = cleanText(handleSnap.get("uid"), 128);
    if (!targetUid || targetUid === uid) continue;
    const targetProfile = await db.doc(`publicProfiles/${targetUid}`).get();
    if (!targetProfile.exists || targetProfile.get("status") === "suspended") continue;
    pendingCoAuthors.push({ uid: targetUid, handle });
  }
  const existingAccepted = previous.exists && Array.isArray(previous.get("coAuthorUids")) ? previous.get("coAuthorUids") : [];
  const acceptedHandles = previous.exists && Array.isArray(previous.get("coAuthorHandles")) ? previous.get("coAuthorHandles") : [];
  const previousMediaUrl = previous.exists ? cleanText(previous.get("mediaUrl"), 800) : "";

  const batch = db.batch();
  if (previous.exists) {
    const rev = ref.collection("revisions").doc();
    batch.set(rev, {
      note: cleanText(previous.get("note"), 1000), format: cleanText(previous.get("format"), 40) || "discussion",
      hashtags: Array.isArray(previous.get("hashtags")) ? previous.get("hashtags") : [],
      coAuthorHandles: Array.isArray(previous.get("coAuthorHandles")) ? previous.get("coAuthorHandles") : [],
      updateNote: cleanText(previous.get("updateNote"), 240), aiAssisted: previous.get("aiAssisted") === true, mediaUrl: cleanText(previous.get("mediaUrl"), 800),
      capturedAt: FieldValue.serverTimestamp(),
    });
  }
  batch.set(ref, {
    uid, clusterId, title: cleanText(cluster.get("title"), 300), note, format, hashtags,
    authorName, authorHandle, authorAvatarUrl, authorFrameId, mentionUids: mentions.map((item) => item.uid), mentionHandles: mentions.map((item) => item.handle),
    coAuthorUids: existingAccepted, coAuthorHandles: acceptedHandles,
    pendingCoAuthorUids: pendingCoAuthors.map((x) => x.uid).filter((x) => !existingAccepted.includes(x)),
    pendingCoAuthorHandles: pendingCoAuthors.filter((x) => !existingAccepted.includes(x.uid)).map((x) => x.handle),
    updateNote, aiAssisted, mediaUrl, editCount: previous.exists ? Number(previous.get("editCount") || 0) + 1 : 0,
    createdAt: previous.exists ? (previous.get("createdAt") || FieldValue.serverTimestamp()) : FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  }, { merge: true });
  queueMentionNotifications(batch, { mentions: newMentions, authorUid: uid, authorName, authorHandle, clusterId, shareId: ref.id, context: "share", idSeed: `${ref.id}:${socialEventReceiptId("share-note", note).slice(0, 16)}` });
  for (const co of pendingCoAuthors.filter((x) => !existingAccepted.includes(x.uid))) {
    const inviteRef = db.doc(`users/${co.uid}/notifications/coauthor_${socialEventReceiptId("coauthor", `${ref.id}:${co.uid}`).slice(0, 36)}`);
    batch.set(inviteRef, { type: "social", systemKind: "coauthor_invite", title: "Co-author invitation", body: `${authorName} invited you to co-author a ShiftInView post.`, clusterId, shareId: ref.id, profileUid: uid, read: false, createdAt: FieldValue.serverTimestamp() });
  }
  await batch.commit();
  if (previousMediaUrl && previousMediaUrl !== mediaUrl) await deleteOwnedPostMedia(previousMediaUrl, uid);
  return { ok: true, created: !previous.exists, mentionCount: mentions.length, pendingCoAuthorCount: pendingCoAuthors.length };
});

const shiftInViewRemovePublicShare = onCall(async (request) => {
  const uid = requireAuth(request);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const ref = db.doc(`publicShares/${uid}_${clusterId}`);
  const snap = await ref.get();
  if (!snap.exists) return { ok: true };
  const mediaUrl = cleanText(snap.get("mediaUrl"), 800);
  await Promise.all([
    db.recursiveDelete(ref),
    deleteQuery(db.collection("postReactions").where("shareId", "==", ref.id)),
    deleteQuery(db.collection("postCommentLikes").where("shareId", "==", ref.id)),
    deleteQuery(db.collection("postAssessments").where("shareId", "==", ref.id)),
  ]);
  if (mediaUrl) await deleteOwnedPostMedia(mediaUrl, uid);
  return { ok: true };
});


const shiftInViewToggleCommentLike = onCall(async (request) => {
  const uid = requireAuth(request);
  const commentRate = commentEvaluationRatePolicy();
  await enforceSocialRateLimit(uid, "comment_reaction", commentRate.minIntervalMs, commentRate.dailyMax);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const commentId = cleanText(request.data?.commentId, 160);
  const reaction = normalizeCommentReaction(request.data?.reaction);
  if (!clusterId || !commentId) throw new HttpsError("invalid-argument", "Comment is required.");
  const commentRef = db.doc(`storyClusters/${clusterId}/comments/${commentId}`);
  const parentKey = `${clusterId}_${commentId}`;
  const likeRef = db.doc(`commentLikes/${reactionDocumentId(uid, parentKey, reaction, true)}`);
  const opposite = reaction === "useful" ? "not_useful" : reaction === "not_useful" ? "useful" : "";
  const oppositeRef = opposite ? db.doc(`commentLikes/${reactionDocumentId(uid, parentKey, opposite, true)}`) : null;
  return db.runTransaction(async (tx) => {
    const reads = [tx.get(commentRef), tx.get(likeRef)];
    if (oppositeRef) reads.push(tx.get(oppositeRef));
    const [comment, selected, oppositeSelected] = await Promise.all(reads);
    if (!comment.exists || comment.get("status") !== "active") throw new HttpsError("not-found", "Comment not found.");
    const reactionCounts = { ...(comment.get("reactionCounts") || {}) };
    const legacyUseful = Math.max(0, Number(comment.get("likeCount") || 0));
    if (reactionCounts.useful === undefined) reactionCounts.useful = legacyUseful;
    const current = Math.max(0, Number(reactionCounts[reaction] || 0));
    const active = !selected.exists;
    const next = Math.max(0, current + (active ? 1 : -1));
    reactionCounts[reaction] = next;
    if (active) {
      tx.set(likeRef, { uid, clusterId, commentId, reaction, createdAt: FieldValue.serverTimestamp() });
      if (oppositeRef && oppositeSelected?.exists) {
        tx.delete(oppositeRef);
        reactionCounts[opposite] = Math.max(0, Number(reactionCounts[opposite] || 0) - 1);
      }
    } else tx.delete(likeRef);
    tx.set(commentRef, {
      reactionCounts,
      likeCount: Math.max(0, Number(reactionCounts.useful || 0)),
      communityQualityScore: commentCommunityQualityScore(reactionCounts, Number(comment.get("replyCount") || 0)),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    return { ok: true, liked: active, reacted: active, reaction, likeCount: Math.max(0, Number(reactionCounts.useful || 0)), count: next, counts: reactionCounts };
  });
});

const shiftInViewEditComment = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "comment_edit", 700, 300);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const commentId = cleanText(request.data?.commentId, 160);
  const text = cleanText(request.data?.text, 2000);
  if (!clusterId || !commentId || !text) throw new HttpsError("invalid-argument", "Comment and text are required.");
  const ref = db.doc(`storyClusters/${clusterId}/comments/${commentId}`);
  const snap = await ref.get();
  if (!snap.exists || snap.get("authorUid") !== uid) throw new HttpsError("permission-denied", "You cannot edit this comment.");
  const mentions = await resolveAllowedMentions(uid, text);
  await ref.set({ text, edited: true, updatedAt: FieldValue.serverTimestamp(), mentionUids: mentions.map((x) => x.uid), mentionHandles: mentions.map((x) => x.handle) }, { merge: true });
  return { ok: true };
});

const shiftInViewRespondCoAuthorInvite = onCall(async (request) => {
  const uid = requireAuth(request);
  const shareId = cleanText(request.data?.shareId, 300);
  const accept = request.data?.accept === true;
  const ref = db.doc(`publicShares/${shareId}`);
  const snap = await ref.get();
  if (!snap.exists) throw new HttpsError("not-found", "Post not found.");
  const pendingUids = Array.isArray(snap.get("pendingCoAuthorUids")) ? snap.get("pendingCoAuthorUids") : [];
  const pendingHandles = Array.isArray(snap.get("pendingCoAuthorHandles")) ? snap.get("pendingCoAuthorHandles") : [];
  const index = pendingUids.indexOf(uid);
  if (index < 0) throw new HttpsError("permission-denied", "No co-author invitation is pending.");
  const acceptedUids = Array.isArray(snap.get("coAuthorUids")) ? snap.get("coAuthorUids") : [];
  const acceptedHandles = Array.isArray(snap.get("coAuthorHandles")) ? snap.get("coAuthorHandles") : [];
  const handle = pendingHandles[index] || "";
  const nextPendingUids = pendingUids.filter((x) => x !== uid);
  const nextPendingHandles = pendingHandles.filter((_, i) => i !== index);
  await ref.set({
    pendingCoAuthorUids: nextPendingUids, pendingCoAuthorHandles: nextPendingHandles,
    coAuthorUids: accept ? [...new Set([...acceptedUids, uid])] : acceptedUids,
    coAuthorHandles: accept && handle ? [...new Set([...acceptedHandles, handle])] : acceptedHandles,
    updatedAt: FieldValue.serverTimestamp(),
  }, { merge: true });
  return { ok: true, accepted: accept };
});

const shiftInViewToggleDevelopmentReaction = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "reaction", 350, 1200);
  const clusterId = cleanText(request.data?.clusterId, 240);
  if (!clusterId) throw new HttpsError("invalid-argument", "Development is required.");
  const clusterRef = db.doc(`storyClusters/${clusterId}`);
  const reactionRef = db.doc(`developmentReactions/${uid}_${clusterId}`);
  return db.runTransaction(async (tx) => {
    const [cluster, reaction] = await Promise.all([tx.get(clusterRef), tx.get(reactionRef)]);
    if (!cluster.exists) throw new HttpsError("not-found", "Development not found.");
    const current = Math.max(0, Number(cluster.get("communityStats.reactionCount") || 0));
    if (reaction.exists) {
      tx.delete(reactionRef);
      tx.set(clusterRef, {
        "communityStats.reactionCount": Math.max(0, current - 1),
        "communityStats.updatedAt": FieldValue.serverTimestamp(),
      }, { merge: true });
      return { ok: true, reacted: false, reactionCount: Math.max(0, current - 1) };
    }
    tx.set(reactionRef, { uid, clusterId, reaction: "useful", createdAt: FieldValue.serverTimestamp() });
    tx.set(clusterRef, {
      "communityStats.reactionCount": current + 1,
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
    return { ok: true, reacted: true, reactionCount: current + 1 };
  });
});

const shiftInViewSubmitCommunityAssessment = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "community_assessment", 750, 500);
  const clusterId = cleanText(request.data?.clusterId, 240);
  const importance = Number(request.data?.importance);
  const credibility = Number(request.data?.credibility);
  if (!clusterId || !Number.isFinite(importance) || !Number.isFinite(credibility)
      || importance < 1 || importance > 5 || credibility < 1 || credibility > 5) {
    throw new HttpsError("invalid-argument", "Importance and credibility must be between 1 and 5.");
  }
  const clusterRef = db.doc(`storyClusters/${clusterId}`);
  const assessmentRef = db.doc(`communityAssessments/${uid}_${clusterId}`);
  return db.runTransaction(async (tx) => {
    const [cluster, previous] = await Promise.all([tx.get(clusterRef), tx.get(assessmentRef)]);
    if (!cluster.exists) throw new HttpsError("not-found", "Development not found.");
    const stats = cluster.get("communityStats") || {};
    let count = Math.max(0, Number(stats.assessmentCount || 0));
    let importanceSum = Number(stats.assessmentImportanceSum || 0);
    let credibilitySum = Number(stats.assessmentCredibilitySum || 0);
    if (previous.exists) {
      importanceSum -= Number(previous.get("importance") || 0);
      credibilitySum -= Number(previous.get("credibility") || 0);
    } else {
      count += 1;
    }
    importanceSum += importance;
    credibilitySum += credibility;
    const importanceAvg = count > 0 ? importanceSum / count : 0;
    const credibilityAvg = count > 0 ? credibilitySum / count : 0;
    tx.set(assessmentRef, { uid, clusterId, importance, credibility, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    tx.set(clusterRef, {
      "communityStats.assessmentCount": count,
      "communityStats.assessmentImportanceSum": importanceSum,
      "communityStats.assessmentCredibilitySum": credibilitySum,
      "communityStats.importanceAvg": importanceAvg,
      "communityStats.credibilityAvg": credibilityAvg,
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
    return { ok: true, assessmentCount: count, importanceAvg, credibilityAvg };
  });
});

const shiftInViewCommentCreated = onDocumentCreated("storyClusters/{clusterId}/comments/{commentId}", async (event) => {
  await applySocialEventOnce("comment-created", event, async (tx) => {
    tx.set(db.doc(`storyClusters/${event.params.clusterId}`), {
      "communityStats.commentCount": FieldValue.increment(1),
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
  });
});

const shiftInViewCommentDeleted = onDocumentDeleted("storyClusters/{clusterId}/comments/{commentId}", async (event) => {
  await applySocialEventOnce("comment-deleted", event, async (tx) => {
    tx.set(db.doc(`storyClusters/${event.params.clusterId}`), {
      "communityStats.commentCount": FieldValue.increment(-1),
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
  });
});

const shiftInViewPublicShareCreated = onDocumentCreated("publicShares/{shareId}", async (event) => {
  const data = event.data?.data() || {};
  if (!data.clusterId || !data.uid) return;
  await applySocialEventOnce("public-share-created", event, async (tx) => {
    const profileRef = db.doc(`publicProfiles/${data.uid}`);
    const profile = await tx.get(profileRef);
    tx.set(db.doc(`storyClusters/${data.clusterId}`), {
      "communityStats.publicShareCount": FieldValue.increment(1),
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
    if (profile.exists) tx.update(profileRef, { publicShareCount: FieldValue.increment(1) });
  });
});

const shiftInViewPublicShareDeleted = onDocumentDeleted("publicShares/{shareId}", async (event) => {
  const data = event.data?.data() || {};
  if (!data.clusterId || !data.uid) return;
  await applySocialEventOnce("public-share-deleted", event, async (tx) => {
    const profileRef = db.doc(`publicProfiles/${data.uid}`);
    const profile = await tx.get(profileRef);
    tx.set(db.doc(`storyClusters/${data.clusterId}`), {
      "communityStats.publicShareCount": FieldValue.increment(-1),
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
    if (profile.exists) tx.update(profileRef, { publicShareCount: FieldValue.increment(-1) });
  });
});

const shiftInViewSavedCreated = onDocumentCreated("users/{uid}/savedDevelopments/{clusterId}", async (event) => {
  await applySocialEventOnce("saved-created", event, async (tx) => {
    tx.set(db.doc(`storyClusters/${event.params.clusterId}`), {
      "communityStats.saveCount": FieldValue.increment(1),
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
  });
});

const shiftInViewSavedDeleted = onDocumentDeleted("users/{uid}/savedDevelopments/{clusterId}", async (event) => {
  await applySocialEventOnce("saved-deleted", event, async (tx) => {
    tx.set(db.doc(`storyClusters/${event.params.clusterId}`), {
      "communityStats.saveCount": FieldValue.increment(-1),
      "communityStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
  });
});


const shiftInViewCreatePostComment = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "post_comment", 800, 220);
  const shareId = cleanText(request.data?.shareId, 180);
  const text = cleanText(request.data?.text, 1200);
  const parentCommentId = cleanText(request.data?.parentCommentId, 180);
  const replyToHandle = normalizeHandle(request.data?.replyToHandle);
  if (!shareId || !text) throw new HttpsError("invalid-argument", "Post and comment are required.");
  const [share, profile] = await Promise.all([
    db.doc(`publicShares/${shareId}`).get(),
    db.doc(`publicProfiles/${uid}`).get(),
  ]);
  if (!share.exists) throw new HttpsError("not-found", "Community post not found.");
  if (!profile.exists || profile.get("status") === "suspended") throw new HttpsError("failed-precondition", "Create an active public profile first.");
  let parent = null;
  if (parentCommentId) {
    parent = await db.doc(`publicShares/${shareId}/comments/${parentCommentId}`).get();
    if (!parent.exists || parent.get("status") === "deleted") throw new HttpsError("not-found", "Parent comment not found.");
  }
  const mentions = await resolveAllowedMentions(uid, text);
  const ref = db.collection(`publicShares/${shareId}/comments`).doc();
  const authorName = cleanText(profile.get("displayName"), 80) || "Reader";
  const authorHandle = normalizeHandle(profile.get("handle"));
  const batch = db.batch();
  batch.set(ref, {
    authorUid: uid,
    authorName,
    authorHandle,
    authorAvatarUrl: cleanText(profile.get("avatarUrl"), 600),
    authorFrameId: normalizeFrameId(profile.get("selectedFrameId")),
    text,
    parentCommentId: parentCommentId || "",
    replyToHandle: replyToHandle || "",
    status: "active",
    mentionUids: mentions.map((item) => item.uid),
    mentionHandles: mentions.map((item) => item.handle),
    likeCount: 0,
    reactionCounts: {},
    replyCount: 0,
    communityQualityScore: 50,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  batch.set(share.ref, {
    "socialStats.commentCount": FieldValue.increment(1),
    "socialStats.updatedAt": FieldValue.serverTimestamp(),
  }, { merge: true });
  if (parentCommentId) batch.set(parent.ref, { replyCount: FieldValue.increment(1), communityQualityScore: commentCommunityQualityScore(parent.get("reactionCounts") || {}, Number(parent.get("replyCount") || 0) + 1) }, { merge: true });
  queueMentionNotifications(batch, {
    mentions,
    authorUid: uid,
    authorName,
    authorHandle,
    clusterId: cleanText(share.get("clusterId"), 240),
    commentId: ref.id,
    shareId,
    context: "post_comment",
    idSeed: `${shareId}:${ref.id}`,
  });
  await batch.commit();
  return { ok: true, commentId: ref.id };
});

const shiftInViewDeletePostComment = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "post_comment_delete", 500, 200);
  const shareId = cleanText(request.data?.shareId, 180);
  const commentId = cleanText(request.data?.commentId, 180);
  if (!shareId || !commentId) throw new HttpsError("invalid-argument", "Post and comment are required.");
  const ref = db.doc(`publicShares/${shareId}/comments/${commentId}`);
  const [comment, share] = await Promise.all([ref.get(), db.doc(`publicShares/${shareId}`).get()]);
  if (!comment.exists) return { ok: true };
  if (comment.get("authorUid") !== uid) throw new HttpsError("permission-denied", "You can delete only your own comment.");
  const parentCommentId = cleanText(comment.get("parentCommentId"), 180);
  const replyCount = Number(comment.get("replyCount") || 0);
  const batch = db.batch();
  if (replyCount > 0) {
    batch.set(ref, {
      authorUid: "",
      authorName: "Deleted",
      authorHandle: "",
      authorAvatarUrl: "",
      text: "Comment deleted",
      mentionUids: [],
      mentionHandles: [],
      status: "deleted",
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  } else {
    batch.delete(ref);
  }
  if (share.exists) batch.set(share.ref, {
    "socialStats.commentCount": FieldValue.increment(-1),
    "socialStats.updatedAt": FieldValue.serverTimestamp(),
  }, { merge: true });
  if (parentCommentId) {
    const parentRef = db.doc(`publicShares/${shareId}/comments/${parentCommentId}`);
    const parent = await parentRef.get().catch(() => null);
    batch.set(parentRef, {
      replyCount: FieldValue.increment(-1),
      communityQualityScore: commentCommunityQualityScore(parent?.get("reactionCounts") || {}, Math.max(0, Number(parent?.get("replyCount") || 0) - 1)),
    }, { merge: true });
  }
  await batch.commit();
  await deleteQuery(db.collection("postCommentLikes").where("shareId", "==", shareId).where("commentId", "==", commentId));
  return { ok: true };
});

const shiftInViewTogglePostReaction = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "post_reaction", 250, 1400);
  const shareId = cleanText(request.data?.shareId, 180);
  const reaction = normalizePostReaction(request.data?.reaction);
  if (!shareId) throw new HttpsError("invalid-argument", "Community post is required.");
  const shareRef = db.doc(`publicShares/${shareId}`);
  const reactionRef = db.doc(`postReactions/${reactionDocumentId(uid, shareId, reaction, true)}`);
  const result = await db.runTransaction(async (tx) => {
    const [share, selected] = await Promise.all([tx.get(shareRef), tx.get(reactionRef)]);
    if (!share.exists) throw new HttpsError("not-found", "Community post not found.");
    const stats = { ...(share.get("socialStats") || {}) };
    const reactionCounts = { ...(stats.reactionCounts || {}) };
    const legacyUseful = Math.max(0, Number(stats.reactionCount || 0));
    const current = Math.max(0, Number(reactionCounts[reaction] ?? (reaction === "useful" ? legacyUseful : 0)));
    const active = !selected.exists;
    const next = Math.max(0, current + (active ? 1 : -1));
    reactionCounts[reaction] = next;
    stats.reactionCounts = reactionCounts;
    if (reaction === "useful") stats.reactionCount = next;
    stats.reactionTotal = Object.values(reactionCounts).reduce((sum, value) => sum + Math.max(0, Number(value || 0)), 0);
    stats.updatedAt = FieldValue.serverTimestamp();
    if (active) tx.set(reactionRef, { uid, shareId, reaction, createdAt: FieldValue.serverTimestamp() });
    else tx.delete(reactionRef);
    tx.set(shareRef, { socialStats: stats }, { merge: true });
    return { reacted: active, reaction, count: next, counts: reactionCounts };
  });
  return { ok: true, ...result };
});


const shiftInViewEditPostComment = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "post_comment_edit", 700, 300);
  const shareId = cleanText(request.data?.shareId, 180);
  const commentId = cleanText(request.data?.commentId, 180);
  const text = cleanText(request.data?.text, 1200);
  if (!shareId || !commentId || !text) throw new HttpsError("invalid-argument", "Post, comment and text are required.");
  const ref = db.doc(`publicShares/${shareId}/comments/${commentId}`);
  const snap = await ref.get();
  if (!snap.exists || snap.get("status") === "deleted") throw new HttpsError("not-found", "Comment not found.");
  if (snap.get("authorUid") !== uid) throw new HttpsError("permission-denied", "You can edit only your own comment.");
  const mentions = await resolveAllowedMentions(uid, text);
  const oldMentionUids = Array.isArray(snap.get("mentionUids")) ? snap.get("mentionUids") : [];
  const newMentions = mentions.filter((item) => !oldMentionUids.includes(item.uid));
  const profile = await db.doc(`publicProfiles/${uid}`).get();
  const authorName = cleanText(profile.get("displayName"), 80) || "Reader";
  const authorHandle = normalizeHandle(profile.get("handle"));
  const share = await db.doc(`publicShares/${shareId}`).get();
  const batch = db.batch();
  batch.set(ref, {
    text,
    edited: true,
    mentionUids: mentions.map((item) => item.uid),
    mentionHandles: mentions.map((item) => item.handle),
    updatedAt: FieldValue.serverTimestamp(),
  }, { merge: true });
  queueMentionNotifications(batch, {
    mentions: newMentions,
    authorUid: uid,
    authorName,
    authorHandle,
    clusterId: cleanText(share.get("clusterId"), 240),
    commentId,
    shareId,
    context: "post_comment",
    idSeed: `${shareId}:${commentId}:edit`,
  });
  await batch.commit();
  return { ok: true };
});

const shiftInViewTogglePostCommentLike = onCall(async (request) => {
  const uid = requireAuth(request);
  const commentRate = commentEvaluationRatePolicy();
  await enforceSocialRateLimit(uid, "post_comment_reaction", commentRate.minIntervalMs, commentRate.dailyMax);
  const shareId = cleanText(request.data?.shareId, 180);
  const commentId = cleanText(request.data?.commentId, 180);
  const reaction = normalizeCommentReaction(request.data?.reaction);
  if (!shareId || !commentId) throw new HttpsError("invalid-argument", "Post and comment are required.");
  const commentRef = db.doc(`publicShares/${shareId}/comments/${commentId}`);
  const parentKey = `${shareId}_${commentId}`;
  const likeRef = db.doc(`postCommentLikes/${reactionDocumentId(uid, parentKey, reaction, true)}`);
  const opposite = reaction === "useful" ? "not_useful" : reaction === "not_useful" ? "useful" : "";
  const oppositeRef = opposite ? db.doc(`postCommentLikes/${reactionDocumentId(uid, parentKey, opposite, true)}`) : null;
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
    const next = Math.max(0, current + (active ? 1 : -1));
    reactionCounts[reaction] = next;
    if (active) {
      tx.set(likeRef, { uid, shareId, commentId, reaction, createdAt: FieldValue.serverTimestamp() });
      if (oppositeRef && oppositeSelected?.exists) {
        tx.delete(oppositeRef);
        reactionCounts[opposite] = Math.max(0, Number(reactionCounts[opposite] || 0) - 1);
      }
    } else tx.delete(likeRef);
    tx.set(commentRef, {
      reactionCounts,
      likeCount: Math.max(0, Number(reactionCounts.useful || 0)),
      communityQualityScore: commentCommunityQualityScore(reactionCounts, Number(comment.get("replyCount") || 0)),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    return { ok: true, liked: active, reacted: active, reaction, count: next, counts: reactionCounts };
  });
});

const shiftInViewSetPostRating = onCall(async (request) => {
  const uid = requireAuth(request);
  await enforceSocialRateLimit(uid, "post_rating", 500, 500);
  const shareId = cleanText(request.data?.shareId, 180);
  const rating = Number(request.data?.rating || 0);
  if (!shareId || !Number.isInteger(rating) || rating < 1 || rating > 5) throw new HttpsError("invalid-argument", "Post rating must be 1–5.");
  const shareRef = db.doc(`publicShares/${shareId}`);
  const ratingRef = db.doc(`postAssessments/${uid}_${shareId}`);
  return db.runTransaction(async (tx) => {
    const [share, previous] = await Promise.all([tx.get(shareRef), tx.get(ratingRef)]);
    if (!share.exists) throw new HttpsError("not-found", "Community post not found.");
    const stats = share.get("socialStats") || {};
    const oldCount = Math.max(0, Number(stats.ratingCount || 0));
    const oldSum = Number(stats.ratingSum || 0);
    const oldRating = previous.exists ? Number(previous.get("rating") || 0) : 0;
    const count = previous.exists ? oldCount : oldCount + 1;
    const sum = Math.max(0, oldSum - oldRating + rating);
    const avg = count ? sum / count : 0;
    tx.set(ratingRef, { uid, shareId, rating, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
    tx.set(shareRef, {
      "socialStats.ratingCount": count,
      "socialStats.ratingSum": sum,
      "socialStats.ratingAvg": avg,
      "socialStats.updatedAt": FieldValue.serverTimestamp(),
    }, { merge: true });
    return { ok: true, count, average: avg };
  });
});

module.exports = {
  shiftInViewUpdatePublicProfile,
  shiftInViewUpdatePinnedMilestones,
  shiftInViewUpdateProfileIdentity,
  shiftInViewUpdateDailyLens,
  shiftInViewUpdateProfileShowcase,
  shiftInViewExpiredDailyLensCleanup,
  shiftInViewUpdateProfileAvatar,
  shiftInViewUpdateProfileCover,
  shiftInViewToggleUserFollow,
  shiftInViewDisablePublicProfile,
  shiftInViewFollowCreated,
  shiftInViewFollowDeleted,
  shiftInViewSearchMentionCandidates,
  shiftInViewCreateComment,
  shiftInViewDeleteComment,
  shiftInViewToggleCommentLike,
  shiftInViewEditComment,
  shiftInViewCreatePublicShare,
  shiftInViewCreatePostComment,
  shiftInViewEditPostComment,
  shiftInViewDeletePostComment,
  shiftInViewTogglePostCommentLike,
  shiftInViewTogglePostReaction,
  shiftInViewSetPostRating,
  shiftInViewRespondCoAuthorInvite,
  shiftInViewRemovePublicShare,
  shiftInViewToggleDevelopmentReaction,
  shiftInViewSubmitCommunityAssessment,
  shiftInViewCommentCreated,
  shiftInViewCommentDeleted,
  shiftInViewPublicShareCreated,
  shiftInViewPublicShareDeleted,
  shiftInViewSavedCreated,
  shiftInViewSavedDeleted,
};
