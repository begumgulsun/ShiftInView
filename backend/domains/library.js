"use strict";

const { onDocumentWritten } = require("firebase-functions/v2/firestore");
const { db, FieldValue } = require("../shared/firebase");

/**
 * Collection item counts are derived on the server instead of being trusted to
 * collaborators. Recounting the real item collection makes retries idempotent
 * and prevents a client from inflating a public/shared collection's count.
 */
const shiftInViewSyncCollectionItemCount = onDocumentWritten(
  "users/{ownerUid}/collections/{collectionId}/items/{clusterId}",
  async (event) => {
    const { ownerUid, collectionId } = event.params;
    const parent = db.doc(`users/${ownerUid}/collections/${collectionId}`);
    const parentSnap = await parent.get();
    if (!parentSnap.exists) return;

    const aggregate = await parent.collection("items").count().get();
    const itemCount = Math.max(0, Number(aggregate.data().count || 0));
    await parent.set(
      {
        itemCount,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true },
    );
  },
);

module.exports = { shiftInViewSyncCollectionItemCount };
