"use strict";

/**
 * Pure preference policy shared by immediate and deferred notification delivery.
 * Defaults are intentionally conservative: high-signal/material-change and direct interactions
 * are on; ambient social/research/digest traffic is opt-in.
 */
function isNotificationDisabled(prefs = {}, data = {}) {
  const type = String(data.type || "general");
  const kind = String(data.systemKind || "");
  if (prefs.pushEnabled === false) return true;

  // Direct/specific events use their own preference before broad category switches.
  if (kind === "mention") return (prefs.mentionUpdates ?? true) === false;
  if (kind === "new_follower") return (prefs.followerUpdates ?? false) === false;
  if (kind === "saved_search_match") return (prefs.savedSearchUpdates ?? false) === false;
  if (kind === "material_change") return (prefs.materialChangeUpdates ?? true) === false;
  if (kind === "coauthor_invite") return (prefs.coauthorUpdates ?? true) === false;

  if (type === "breaking") return (prefs.breakingNews ?? true) === false;
  if (type === "room") return (prefs.roomUpdates ?? false) === false;
  if (type === "forecast") return (prefs.forecastUpdates ?? false) === false;
  if (type === "social") return (prefs.socialUpdates ?? false) === false;
  if (type === "digest") return (prefs.digestUpdates ?? false) === false;
  return false;
}

module.exports = { isNotificationDisabled };
