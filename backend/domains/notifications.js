"use strict";

const { onDocumentCreated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { db, FieldValue, messaging } = require("../shared/firebase");
const { isNotificationDisabled } = require("../lib/notification-policy");

function normalizeText(value) {
  return String(value || "")
    .toLowerCase()
    .normalize("NFKC")
    .replace(/[^\p{L}\p{N}]+/gu, " ")
    .trim();
}

async function notificationPrefs(uid) {
  const snapshot = await db.doc(`users/${uid}/preferences/notifications`).get();
  return snapshot.exists ? snapshot.data() : {};
}

async function appLocale(uid) {
  const snapshot = await db.doc(`users/${uid}/preferences/app`).get().catch(() => null);
  const raw = snapshot?.exists
    ? String(snapshot.get("effectiveLocale") || snapshot.get("locale") || "")
    : "";
  return raw.toLowerCase().startsWith("tr") ? "tr" : "en";
}

function eventTypeForLocale(raw, locale) {
  if (locale !== "tr") return String(raw || "Development");
  const translations = {
    "product launch": "Ürün lansmanı",
    research: "Araştırma",
    funding: "Finansman",
    acquisition: "Satın alma",
    regulation: "Düzenleme",
    "security incident": "Güvenlik olayı",
    partnership: "Ortaklık",
    benchmark: "Kıyaslama",
    "leadership change": "Yönetim değişikliği",
    development: "Gelişme",
  };
  return translations[normalizeText(raw)] || String(raw || "Gelişme");
}

async function localizedSystemNotification(uid, data) {
  const locale = await appLocale(uid);
  const kind = String(data.systemKind || "");
  if (locale !== "tr") {
    return { title: data.title || "ShiftInView", body: data.body || "You have a new update." };
  }
  if (kind === "export_ready") {
    return {
      title: "ShiftInView veri dışa aktarımınız hazır",
      body: "Özel veri dışa aktarımınız hazırlandı.",
    };
  }
  if (kind === "digest_ready") {
    return {
      title: data.digestKind === "weekly" ? "Haftalık Shift" : "Günlük Shift",
      body: `Bilmeniz gereken ${Number(data.itemCount || 0)} benzersiz gelişme hazır.`,
    };
  }
  if (kind === "new_follower") {
    const name = String(data.followerName || "Bir okuyucu").trim() || "Bir okuyucu";
    const handle = String(data.followerHandle || "").trim();
    return {
      title: "Yeni takipçi",
      body: handle ? `${name} (@${handle}) seni takip etmeye başladı.` : `${name} seni takip etmeye başladı.`,
    };
  }
  if (kind === "mention") {
    const name = String(data.mentionAuthorName || "Bir okuyucu").trim() || "Bir okuyucu";
    const handle = String(data.mentionAuthorHandle || "").trim();
    const context = String(data.mentionContext || "");
    return {
      title: "Etiketlendin",
      body: handle
        ? `${name} (@${handle}) seni ${context === "share" ? "bir paylaşımda" : "bir yorumda"} etiketledi.`
        : `${name} seni ${context === "share" ? "bir paylaşımda" : "bir yorumda"} etiketledi.`,
    };
  }
  if (kind === "material_change") {
    const kinds = Array.isArray(data.materialKinds) ? data.materialKinds : [];
    const body = kinds.includes("correction") ? "Bir düzeltme gelişmeyi anlamlı biçimde değiştirdi." :
      kinds.includes("claim_change") ? "Takip edilen bir iddia anlamlı biçimde değişti." :
      kinds.includes("expectation_or_resolution") ? "Bir beklenti veya açık soru durum değiştirdi." :
      kinds.includes("new_information") ? "Anlamlı yeni bilgi eklendi." :
      "Takip ettiğiniz gelişmede anlamlı bir değişiklik oldu.";
    return { title: "Anlamlı değişiklik", body };
  }
  if (kind === "alert_match") {
    const label = String(data.alertLabel || "").trim();
    return {
      title: `${label}: ${eventTypeForLocale(data.eventType, "tr")}`,
      body: data.body || "İzlediğiniz bir sinyal değişti.",
    };
  }
  return { title: data.title || "ShiftInView", body: data.body || "Yeni bir güncellemeniz var." };
}

function isQuietNow(start, end, timeZone) {
  const parts = new Intl.DateTimeFormat("en-GB", {
    timeZone,
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(new Date());
  const map = Object.fromEntries(parts.map((part) => [part.type, part.value]));
  const now = Number(map.hour) * 60 + Number(map.minute);
  const toMinutes = (value) => {
    const match = /^(\d{2}):(\d{2})$/.exec(String(value));
    return match ? Number(match[1]) * 60 + Number(match[2]) : 0;
  };
  const first = toMinutes(start);
  const second = toMinutes(end);
  if (first === second) return true;
  return first < second ? now >= first && now < second : now >= first || now < second;
}

async function sendNotification(uid, notificationId, data, ref) {
  const devices = await db.collection(`users/${uid}/devices`).get();
  const tokens = devices.docs.map((document) => document.data().token).filter(Boolean);
  if (!tokens.length) {
    await ref.set({ pushState: "no_device" }, { merge: true });
    return;
  }

  const type = String(data.type || "general");
  const stringData = { notificationId, type };
  [
    "articleId", "clusterId", "digestId", "forecastId", "roomId", "exportId", "alertId", "profileUid",
    "commentId", "shareId", "mentionContext", "mentionAuthorName", "mentionAuthorHandle",
  ].forEach((key) => {
    if (data[key]) stringData[key] = String(data[key]);
  });

  const localized = await localizedSystemNotification(uid, data);
  const response = await messaging.sendEachForMulticast({
    tokens,
    notification: localized,
    data: stringData,
  });

  const invalidCodes = new Set([
    "messaging/registration-token-not-registered",
    "messaging/invalid-registration-token",
  ]);
  const deletes = [];
  response.responses.forEach((result, index) => {
    if (!result.success && invalidCodes.has(result.error?.code)) {
      const document = devices.docs.find((item) => item.data().token === tokens[index]);
      if (document) deletes.push(document.ref.delete());
    }
  });
  await Promise.all(deletes);
  await ref.set({
    pushState: "sent",
    pushedAt: FieldValue.serverTimestamp(),
    successCount: response.successCount,
    failureCount: response.failureCount,
  }, { merge: true });
}

const shiftInViewPushNotification = onDocumentCreated(
  "users/{uid}/notifications/{notificationId}",
  async (event) => {
    const snapshot = event.data;
    if (!snapshot) return;
    const { uid } = event.params;
    const data = snapshot.data() || {};
    const prefs = await notificationPrefs(uid);
    if (isNotificationDisabled(prefs, data)) {
      await snapshot.ref.set({ pushState: "suppressed" }, { merge: true });
      return;
    }
    if (
      prefs.quietHoursEnabled === true &&
      isQuietNow(
        prefs.quietStart || "22:00",
        prefs.quietEnd || "08:00",
        prefs.timeZone || "Europe/Istanbul",
      )
    ) {
      await snapshot.ref.set({ pushState: "deferred", deferredAt: FieldValue.serverTimestamp() }, { merge: true });
      return;
    }
    await sendNotification(uid, snapshot.id, data, snapshot.ref);
  },
);

const shiftInViewDeferredPush = onSchedule(
  { schedule: "every 5 minutes", timeZone: "UTC" },
  async () => {
    const pending = await db.collectionGroup("notifications")
      .where("pushState", "==", "deferred")
      .limit(200)
      .get();
    for (const document of pending.docs) {
      const uid = document.ref.path.split("/")[1];
      const prefs = await notificationPrefs(uid);
      const deferredData = document.data() || {};
      if (isNotificationDisabled(prefs, deferredData)) {
        await document.ref.set({ pushState: "suppressed" }, { merge: true });
        continue;
      }
      if (
        prefs.quietHoursEnabled === true &&
        isQuietNow(
          prefs.quietStart || "22:00",
          prefs.quietEnd || "08:00",
          prefs.timeZone || "Europe/Istanbul",
        )
      ) {
        continue;
      }
      await sendNotification(uid, document.id, document.data() || {}, document.ref);
    }
  },
);

module.exports = { shiftInViewPushNotification, shiftInViewDeferredPush };
