"use strict";

module.exports = {
  ...require("./domains/briefing"),
  ...require("./domains/notifications"),
  ...require("./domains/privacy"),
  ...require("./domains/intelligence"),
  ...require("./domains/alerts-digests"),
  ...require("./domains/ingestion"),
  ...require("./domains/operations"),
  ...require("./domains/social"),
  ...require("./domains/reader-signals"),
  ...require("./domains/research-rooms"),
  ...require("./domains/library"),
  ...require("./domains/saved-searches"),
  ...require("./domains/share-preview"),
};
