"use strict";

const { onRequest } = require("firebase-functions/v2/https");
const { db } = require("../shared/firebase");

const { escapeHtml: esc, safeHttps: safeHttp, previewText } = require("../lib/share-preview-policy");

/** Public metadata landing page for rich previews. It exposes only already-public development metadata. */
const shiftInViewSharePreview = onRequest(async (req, res) => {
  const clusterId = String(req.query.clusterId || "").trim().slice(0, 240);
  if (!clusterId) return res.status(400).send("Missing clusterId");
  const cluster = await db.doc(`storyClusters/${clusterId}`).get();
  if (!cluster.exists) return res.status(404).send("Development not found");
  const data = cluster.data() || {};
  const articleId = String(data.canonicalArticleId || "").trim();
  const article = articleId ? await db.doc(`articles/${articleId}`).get().catch(() => null) : null;
  const articleData = article?.exists ? article.data() || {} : {};
  const title = previewText(data.title || articleData.title, "ShiftInView development", 180);
  const summary = previewText(data.whyItMatters || data.summary || articleData.summary || articleData.description, "A ShiftInView technology development.", 420);
  const image = safeHttp(articleData.imageUrl || data.imageUrl);
  const sourceUrl = safeHttp(articleData.canonicalUrl || articleData.sourceUrl || articleData.url);
  const deepLink = `shiftinview://development/${encodeURIComponent(clusterId)}`;
  const canonical = `${req.protocol}://${req.get("host")}${req.path}?clusterId=${encodeURIComponent(clusterId)}`;
  const imageMeta = image ? `<meta property="og:image" content="${esc(image)}"><meta name="twitter:card" content="summary_large_image">` : `<meta name="twitter:card" content="summary">`;
  const sourceButton = sourceUrl ? `<a class="secondary" href="${esc(sourceUrl)}">Open original source</a>` : "";
  res.set("Cache-Control", "public, max-age=300, s-maxage=900");
  res.status(200).type("html").send(`<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>${esc(title)} · ShiftInView</title><meta name="description" content="${esc(summary)}"><meta property="og:type" content="article"><meta property="og:site_name" content="ShiftInView"><meta property="og:title" content="${esc(title)}"><meta property="og:description" content="${esc(summary)}"><meta property="og:url" content="${esc(canonical)}">${imageMeta}<meta name="twitter:title" content="${esc(title)}"><meta name="twitter:description" content="${esc(summary)}"><style>body{font-family:system-ui,-apple-system,sans-serif;margin:0;background:#f8f9fb;color:#181d26}.wrap{max-width:720px;margin:64px auto;padding:28px}.brand{font-weight:800;color:#16233a}.card{background:white;border:1px solid #d7dce4;border-radius:18px;padding:28px;margin-top:18px;box-shadow:0 10px 32px rgba(0,0,0,.05)}h1{line-height:1.12}p{line-height:1.6;color:#404854}.actions{display:flex;gap:12px;flex-wrap:wrap;margin-top:22px}a{padding:12px 16px;border-radius:10px;background:#16233a;color:white;text-decoration:none;font-weight:700}.secondary{background:#eef1f5;color:#16233a}</style></head><body><main class="wrap"><div class="brand">ShiftInView</div><article class="card"><h1>${esc(title)}</h1><p>${esc(summary)}</p><div class="actions"><a href="${esc(deepLink)}">Open in ShiftInView</a>${sourceButton}</div></article></main></body></html>`);
});

module.exports = { shiftInViewSharePreview };
