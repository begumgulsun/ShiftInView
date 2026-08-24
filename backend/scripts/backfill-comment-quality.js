"use strict";

/**
 * One-time migration for server-ranked comment quality.
 * Usage:
 *   FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 node scripts/backfill-comment-quality.js
 *   node scripts/backfill-comment-quality.js --allow-production   # explicit operator confirmation
 *
 * The score is community helpfulness/discussion context only. It is never truth, evidence, or Signal Score.
 */
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { commentCommunityQualityScore } = require("../lib/community-quality-policy");

const emulator = Boolean(process.env.FIRESTORE_EMULATOR_HOST);
const allowProduction = process.argv.includes("--allow-production");
if (!emulator && !allowProduction) {
  console.error("Refusing to run against production without --allow-production.");
  process.exit(2);
}
if (getApps().length === 0) initializeApp();
const db = getFirestore();

(async () => {
  const snap = await db.collectionGroup("comments").get();
  const writer = db.bulkWriter();
  let touched = 0;
  for (const doc of snap.docs) {
    const data = doc.data() || {};
    const reactions = data.reactionCounts || { useful: Number(data.likeCount || 0) };
    const score = commentCommunityQualityScore(reactions, Number(data.replyCount || 0));
    if (Number(data.communityQualityScore) === score) continue;
    writer.set(doc.ref, { communityQualityScore: score }, { merge: true });
    touched += 1;
  }
  await writer.close();
  console.log(`Backfilled communityQualityScore on ${touched}/${snap.size} comment documents.`);
})().catch((error) => { console.error(error); process.exit(1); });
