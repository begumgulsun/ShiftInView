"use strict";

const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { db, FieldValue } = require("../shared/firebase");

const shiftInViewResearchEvidenceNotification = onDocumentCreated(
  "users/{ownerUid}/researchRooms/{roomId}/evidence/{evidenceId}",
  async (event) => {
    if (!event.data) return;
    const { ownerUid, roomId, evidenceId } = event.params;
    const evidence = event.data.data() || {};
    const roomSnap = await db.doc(`users/${ownerUid}/researchRooms/${roomId}`).get();
    if (!roomSnap.exists) return;
    const room = roomSnap.data() || {};
    const actorUid = String(evidence.addedBy || "");
    const recipients = Array.from(new Set([ownerUid, ...(Array.isArray(room.collaboratorUids) ? room.collaboratorUids : [])]))
      .filter((uid) => uid && uid !== actorUid);
    if (!recipients.length) return;
    const actor = actorUid ? await db.doc(`publicProfiles/${actorUid}`).get() : null;
    const actorName = actor?.exists ? String(actor.get("displayName") || "A collaborator") : "A collaborator";
    const batch = db.batch();
    recipients.forEach((uid) => {
      batch.set(db.doc(`users/${uid}/notifications/research_${roomId}_${evidenceId}`), {
        type: "research",
        systemKind: "research_room_update",
        title: "Research room updated",
        body: `${actorName} added ${String(evidence.role || "context")} evidence to ${String(room.name || "a research room")}.`,
        researchRoomOwnerUid: ownerUid,
        researchRoomId: roomId,
        researchRoomName: String(room.name || "Research Room"),
        researchRoomQuestion: String(room.question || ""),
        researchRoomDescription: String(room.description || ""),
        collaboratorUids: Array.isArray(room.collaboratorUids) ? room.collaboratorUids.join(",") : "",
        read: false,
        createdAt: FieldValue.serverTimestamp(),
      });
    });
    await batch.commit();
  }
);

module.exports = { shiftInViewResearchEvidenceNotification };
