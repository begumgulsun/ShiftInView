"use strict";

/*
 * Emulator-only UI fixture seeder. Refuses to run against production.
 * Usage from firebase-functions-previous release:
 *   FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 node scripts/seed-synthetic-emulator.js --viewer-uid=<signed-in-test-uid>
 */
const fs = require("node:fs");
const path = require("node:path");
const { initializeApp, getApps } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

if (!process.env.FIRESTORE_EMULATOR_HOST) {
  console.error("Refusing to seed: FIRESTORE_EMULATOR_HOST is not set. This script is emulator-only.");
  process.exit(2);
}
if (getApps().length === 0) initializeApp({ projectId: "shiftinview-synthetic" });
const db = getFirestore();
const fixturePath = path.resolve(__dirname, "../fixtures/synthetic_fixture.json");
const fixture = JSON.parse(fs.readFileSync(fixturePath, "utf8"));
const viewerArg = process.argv.find((arg) => arg.startsWith("--viewer-uid="));
const viewerUid = viewerArg ? viewerArg.split("=").slice(1).join("=").trim() : "";

function convert(value) {
  if (Array.isArray(value)) return value.map(convert);
  if (value && typeof value === "object") return Object.fromEntries(Object.entries(value).map(([k,v]) => [k, convert(v)]));
  if (typeof value === "string" && /^\d{4}-\d{2}-\d{2}T/.test(value)) {
    const date = new Date(value);
    if (!Number.isNaN(date.getTime())) return Timestamp.fromDate(date);
  }
  return value;
}

async function put(ref, data) { await ref.set(convert(data), { merge: true }); }

(async () => {
  const writer = db.bulkWriter();
  const set = (ref, data) => writer.set(ref, convert(data), { merge: true });
  fixture.clusters.forEach(({id,...data}) => set(db.doc(`storyClusters/${id}`), data));
  fixture.articles.forEach(({id,...data}) => set(db.doc(`articles/${id}`), data));
  fixture.articleInsights.forEach(({id,...data}) => set(db.doc(`articleInsights/${id}`), data));
  fixture.publicProfiles.forEach(({uid,...data}) => {
    set(db.doc(`publicProfiles/${uid}`), data);
    set(db.doc(`profileHandles/${data.handle}`), { uid, synthetic: true });
  });
  fixture.comments.forEach(({id,clusterId,...data}) => set(db.doc(`storyClusters/${clusterId}/comments/${id}`), data));
  fixture.publicShares.forEach(({id,...data}) => set(db.doc(`publicShares/${id}`), data));
  await writer.close();

  if (viewerUid) {
    await put(db.doc(`users/${viewerUid}/preferences/interests`), { topics: ["Artificial Intelligence", "Robotics", "Quantum Computing"], synthetic: true });
    const follows = [
      ["topic", "Robotics"], ["entity", "NebulaCore"], ["entity", "QubitRiver"],
    ];
    for (const [type,label] of follows) {
      const id = `${type}_${label.toLowerCase().replace(/[^a-z0-9]+/g,"-")}`;
      await put(db.doc(`users/${viewerUid}/following/${id}`), { type, label, createdAt: Timestamp.now(), synthetic: true });
    }
    for (let i = 0; i < Math.min(4, fixture.publicProfiles.length); i += 1) {
      const target = fixture.publicProfiles[i].uid;
      await put(db.doc(`userFollows/${viewerUid}_${target}`), { followerUid: viewerUid, targetUid: target, createdAt: Timestamp.now(), synthetic: true });
    }
  }
  console.log(`Seeded ${fixture.clusters.length} clusters, ${fixture.articles.length} articles and ${fixture.publicProfiles.length} synthetic reader profiles.`);
  if (!viewerUid) console.log("Tip: pass --viewer-uid=<Firebase test user uid> to seed Following and reader-follow state for that account.");
})().catch((error) => { console.error(error); process.exit(1); });
