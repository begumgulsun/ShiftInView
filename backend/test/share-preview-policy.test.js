"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const { escapeHtml, safeHttps, previewText } = require("../lib/share-preview-policy");

test("share preview escapes untrusted public metadata", () => {
  assert.equal(escapeHtml('<script>alert("x")</script>'), '&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt;');
});

test("share preview accepts only valid HTTPS URLs", () => {
  assert.equal(safeHttps("javascript:alert(1)"), "");
  assert.equal(safeHttps("http://example.com/a"), "");
  assert.equal(safeHttps("not a url"), "");
  assert.equal(safeHttps("https://example.com/a").startsWith("https://example.com/a"), true);
});

test("share preview copy is whitespace-normalized and bounded", () => {
  assert.equal(previewText("  A   useful\nsummary  ", "fallback", 100), "A useful summary");
  assert.equal(previewText("abcdef", "fallback", 3), "abc");
  assert.equal(previewText("", "fallback", 20), "fallback");
});
