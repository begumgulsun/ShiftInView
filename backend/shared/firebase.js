"use strict";

const { getApps, initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { FieldValue, Timestamp, getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { getStorage } = require("firebase-admin/storage");

if (getApps().length === 0) initializeApp();

module.exports = {
  db: getFirestore(),
  auth: getAuth(),
  messaging: getMessaging(),
  storage: getStorage(),
  FieldValue,
  Timestamp,
};
