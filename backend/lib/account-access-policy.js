"use strict";

function signInProvider(auth) {
  return auth?.token?.firebase?.sign_in_provider || "";
}

function hasPersistentIdentity(auth) {
  return Boolean(auth?.uid) && signInProvider(auth) !== "anonymous";
}

module.exports = { signInProvider, hasPersistentIdentity };
