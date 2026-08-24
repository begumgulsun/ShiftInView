"use strict";

function escapeHtml(value) {
  return String(value || "").replace(/[&<>"']/g, (ch) => ({
    "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;",
  }[ch]));
}

function safeHttps(value) {
  const raw = String(value || "").trim();
  if (!/^https:\/\//i.test(raw)) return "";
  try {
    const url = new URL(raw);
    return url.protocol === "https:" ? url.toString() : "";
  } catch (_) {
    return "";
  }
}

function previewText(value, fallback, max) {
  const clean = String(value || fallback || "").replace(/\s+/g, " ").trim();
  return clean.slice(0, max);
}

module.exports = { escapeHtml, safeHttps, previewText };
