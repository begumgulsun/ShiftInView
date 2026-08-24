"use strict";

// ShiftInView grounded semantic enrichment.
// The extractor is deliberately conservative: it may omit information, but it
// must not invent a factual statement that is absent from the article text.
const VERSION = "grounded-extractive-v1.0";

const TOPIC_RULES = Object.freeze([
  ["AI Infrastructure", /\b(gpu|accelerator|ai chip|inference chip|training cluster|compute cluster|data center|datacenter|hbm|tensor)\b/i],
  ["Artificial Intelligence", /\b(artificial intelligence|\bai\b|machine learning|foundation model|large language model|\bllm\b|generative ai|multimodal)\b/i],
  ["Semiconductors", /\b(semiconductor|chipmaker|chip fabrication|foundry|wafer|lithography|transistor|chip design)\b/i],
  ["Robotics", /\b(robot|robotics|humanoid|autonomous robot|robotic)\b/i],
  ["Cloud", /\b(cloud computing|cloud platform|cloud service|hyperscaler|serverless|kubernetes)\b/i],
  ["Cybersecurity", /\b(cybersecurity|cyber attack|cyberattack|breach|vulnerability|ransomware|malware|exploit|zero-day|zero day|zero-trust|zero trust)\b/i],
  ["Quantum Computing", /\b(quantum computer|quantum computing|qubit|quantum processor|quantum error|error-corrected processor|error corrected processor)\b/i],
  ["Developer Tools", /\b(developer tool|developer platform|sdk|api|compiler|ide|code assistant|code review|programming)\b/i],
  ["Data & Analytics", /\b(database|data platform|analytics|data warehouse|vector database|data lake|business intelligence)\b/i],
  ["Research", /\b(research|paper|study|arxiv|peer[- ]review|researchers?|scientists?|benchmark)\b/i],
  ["Regulation & Policy", /\b(regulation|regulator|law|legislation|antitrust|compliance|policy|government rule|ban)\b/i],
  ["Funding & M&A", /\b(funding|fundraise|funding round|series [a-z]|valuation|acquisition|acquire|merger|buyout|venture capital)\b/i],
  ["Climate Tech", /\b(climate tech|heat battery|industrial heat|grid storage|energy storage|carbon capture|clean energy|renewable energy)\b/i],
  ["Biotechnology", /\b(biotechnology|biotech|protein design|drug discovery|genomics|gene editing|crispr|therapeutic)\b/i],
  ["Space Technology", /\b(space technology|spacecraft|satellite|orbital|launch vehicle|transfer vehicle|rocket|reusable vehicle)\b/i],
  ["Consumer Technology", /\b(smartphone|laptop|wearable|headset|consumer device|tablet|smartwatch)\b/i],
]);

const EVENT_RULES = Object.freeze([
  ["Security Incident", /\b(breach|cyberattack|cyber attack|vulnerability|exploit|ransomware|data leak|security incident)\b/i],
  ["Acquisition", /\b(acquire[sd]?|acquisition|merger|merges with|buyout)\b/i],
  ["Funding", /\b(funding|fundraise|raised|series [a-z]|valuation|venture round)\b/i],
  ["Regulation", /\b(regulation|regulator|law|legislation|antitrust|compliance|ban|policy rule)\b/i],
  ["Research", /\b(research|paper|study|arxiv|peer[- ]reviewed|researchers?|scientists?)\b/i],
  ["Partnership", /\b(partnership|partners? with|collaboration|collaborates? with|alliance)\b/i],
  ["Leadership Change", /\b(ceo|cto|chief .{0,24} officer|resigns?|appointed|leadership|executive)\b/i],
  ["Product Launch", /\b(launch(?:es|ed)?|release[sd]?|unveil(?:s|ed)?|introduc(?:es|ed)|ships?|available now|preview(?:s|ed)?)\b/i],
  ["Benchmark", /\b(benchmark|evaluation|leaderboard|test result|performance result)\b/i],
]);

const KNOWN_ENTITIES = Object.freeze([
  "OpenAI", "Microsoft", "Google", "Google DeepMind", "Alphabet", "Meta", "Meta AI", "NVIDIA", "AMD", "Intel", "Apple",
  "Amazon", "AWS", "Anthropic", "xAI", "Tesla", "SpaceX", "Samsung", "TSMC", "ASML", "Arm", "Qualcomm", "Oracle",
  "IBM", "Mistral AI", "Hugging Face", "GitHub", "Cloudflare", "Databricks", "Snowflake", "Salesforce", "Adobe", "ByteDance",
]);

const ENTITY_STOP = new Set([
  "The", "This", "That", "These", "Those", "New", "Today", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
  "January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December",
  "AI", "API", "GPU", "LLM", "CEO", "CTO", "USD", "EUR", "ShiftInView", "Synthetic", "Development", "Research", "Product", "Company",
]);

const DISCLOSURE_RE = /\b(synthetic test article|this content is fictional|exists only for shiftinview validation|fictional and exists only)\b/i;
const CLAIM_SIGNAL_RE = /\b(says?|said|reports?|reported|announc(?:es|ed)|launch(?:es|ed)?|release[sd]?|introduc(?:es|ed)|plans?|planned|expects?|expected|targets?|targeted|aims?|aimed|will|would|can|could|may|might|includes?|included|supports?|supported|reaches?|reached|increases?|increased|decreases?|decreased|improves?|improved|expands?|expanded|cuts?|reduced?|raises?|raised|acquires?|acquired|partners?|signed|available|ships?|shipped)\b/i;
const MEASURABLE_RE = /(?:\b\d+(?:[.,]\d+)?\s*(?:%|x|times?|million|billion|trillion|ms|seconds?|minutes?|hours?|days?|weeks?|months?|years?|gb|tb|mw|gw|w|tokens?|users?|customers?|sites?|countries?|regions?)?\b|[$€£]\s*\d|\b(?:q[1-4]|20\d{2})\b)/i;
const COMMITMENT_RE = /\b(will|plans? to|expects? to|aims? to|targets? to|intends? to|scheduled to|set to|by q[1-4]|by 20\d{2}|next (?:week|month|quarter|year))\b/i;

function clean(value, max = 8000) {
  return String(value || "")
    .replace(/<script[\s\S]*?<\/script>/gi, " ")
    .replace(/<style[\s\S]*?<\/style>/gi, " ")
    .replace(/<[^>]+>/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, max);
}

function unique(values, max = 16) {
  const seen = new Set();
  const out = [];
  for (const value of values || []) {
    const text = clean(value, 500);
    const key = text.toLocaleLowerCase("en-US");
    if (!text || seen.has(key)) continue;
    seen.add(key);
    out.push(text);
    if (out.length >= max) break;
  }
  return out;
}

function sentenceRows(article) {
  const fields = [
    ["title", clean(article?.title, 1200)],
    ["summary", clean(article?.summary || article?.description, 6000)],
  ];
  const rows = [];
  for (const [field, value] of fields) {
    if (!value) continue;
    const parts = value.match(/[^.!?]+(?:[.!?]+|$)/g) || [value];
    for (const part of parts) {
      const excerpt = clean(part, 900);
      if (excerpt.length >= 12) rows.push({ field, excerpt });
    }
  }
  return rows;
}

function extractClaims(article) {
  const rows = sentenceRows(article);
  const selected = rows.filter(({ excerpt }) => {
    if (DISCLOSURE_RE.test(excerpt)) return false;
    return CLAIM_SIGNAL_RE.test(excerpt) || MEASURABLE_RE.test(excerpt);
  });
  return selected.slice(0, 10);
}

function extractCommitments(article) {
  return sentenceRows(article)
    .filter(({ excerpt }) => !DISCLOSURE_RE.test(excerpt) && COMMITMENT_RE.test(excerpt))
    .slice(0, 6)
    .map(({ field, excerpt }) => ({
      statement: excerpt,
      subject: firstEntity(article) || "",
      category: "Extracted commitment",
      status: "open",
      sourceField: field,
      extractionMethod: VERSION,
      grounded: true,
    }));
}

function knownEntityHits(text) {
  const hits = [];
  for (const entity of KNOWN_ENTITIES) {
    const re = new RegExp(`(^|[^\\p{L}\\p{N}])${escapeRegex(entity)}(?=$|[^\\p{L}\\p{N}])`, "iu");
    if (re.test(text)) hits.push(entity);
  }
  return hits;
}

function extractProperNouns(text) {
  const hits = [];
  // Multi-word capitalized names or brand-like CamelCase tokens. The result is
  // still only an exact substring from the supplied text.
  const multi = text.match(/\b(?:[A-Z][\p{L}\p{N}&.+-]{1,30})(?:\s+[A-Z][\p{L}\p{N}&.+-]{1,30}){1,3}\b/gu) || [];
  const camel = text.match(/\b[A-Z][a-z\p{L}]+[A-Z][A-Za-z\p{L}\p{N}]*\b/gu) || [];
  const allCapsBrand = text.match(/\b[A-Z][A-Z0-9]{2,8}\b/g) || [];
  for (const candidate of [...multi, ...camel, ...allCapsBrand]) {
    const value = clean(candidate, 120);
    if (!value || ENTITY_STOP.has(value)) continue;
    if (/^(The|This|That|New)\s/.test(value)) continue;
    hits.push(value);
  }
  return hits;
}

function extractEntities(article) {
  const existing = unique(article?.entities || [], 12);
  if (existing.length) return { values: existing, inferred: false, evidence: [] };
  const title = clean(article?.title, 1200);
  const summary = clean(article?.summary || article?.description, 6000);
  const text = `${title} ${summary}`.trim();
  const values = unique([...knownEntityHits(text), ...extractProperNouns(title), ...extractProperNouns(summary)], 10);
  return {
    values,
    inferred: values.length > 0,
    evidence: values.map((value) => ({ value, sourceField: title.includes(value) ? "title" : "summary", exactExcerpt: value })),
  };
}

function extractTopics(article) {
  const existing = unique(article?.topics || [], 12);
  if (existing.length) return { values: existing, inferred: false, evidence: [] };
  const text = `${clean(article?.title, 1200)} ${clean(article?.summary || article?.description, 6000)}`;
  const matched = [];
  for (const [topic, re] of TOPIC_RULES) {
    const hit = text.match(re);
    if (hit) matched.push({ topic, matchedText: hit[0] });
  }
  return {
    values: unique(matched.map((row) => row.topic), 8),
    inferred: matched.length > 0,
    evidence: matched.slice(0, 8).map((row) => ({ value: row.topic, matchedText: row.matchedText, sourceField: "title_or_summary" })),
  };
}

function inferEventType(article) {
  const existing = clean(article?.eventType, 80);
  if (existing) return { value: existing, inferred: false, matchedText: "" };
  const text = `${clean(article?.title, 1200)} ${clean(article?.summary || article?.description, 6000)}`;
  for (const [label, re] of EVENT_RULES) {
    const hit = text.match(re);
    if (hit) return { value: label, inferred: true, matchedText: hit[0] };
  }
  return { value: "Development", inferred: true, matchedText: "" };
}

function firstEntity(article) {
  const values = unique(article?.entities || [], 1);
  if (values.length) return values[0];
  return extractEntities(article).values[0] || "";
}

function groundingReport(article, enrichment) {
  const title = clean(article?.title, 1200);
  const summary = clean(article?.summary || article?.description, 6000);
  const haystack = `${title}\n${summary}`;
  const claimRows = enrichment?.provenance?.claims || [];
  const commitmentRows = enrichment?.commitments || [];
  const entityRows = enrichment?.provenance?.entities || [];
  const failures = [];
  for (const row of claimRows) if (!haystack.includes(row.exactExcerpt)) failures.push({ type: "claim", value: row.exactExcerpt });
  for (const row of commitmentRows) if (!haystack.includes(row.statement)) failures.push({ type: "commitment", value: row.statement });
  for (const row of entityRows) if (!haystack.includes(row.exactExcerpt)) failures.push({ type: "entity", value: row.exactExcerpt });
  return { grounded: failures.length === 0, failures };
}

function enrichArticle(article) {
  const base = article && typeof article === "object" ? article : {};
  const entityResult = extractEntities(base);
  const topicResult = extractTopics(base);
  const eventResult = inferEventType(base);
  const claimRows = Array.isArray(base.claims) && base.claims.length
    ? unique(base.claims, 10).map((excerpt) => ({ field: "provided", excerpt }))
    : extractClaims(base);
  const factualRows = Array.isArray(base.factualClaims) && base.factualClaims.length
    ? unique(base.factualClaims, 10).map((excerpt) => ({ field: "provided", excerpt }))
    : claimRows;
  const commitments = Array.isArray(base.commitments) && base.commitments.length
    ? base.commitments
    : extractCommitments({ ...base, entities: entityResult.values });

  const result = {
    ...base,
    entities: entityResult.values,
    topics: topicResult.values,
    eventType: eventResult.value,
    claims: claimRows.map((row) => row.excerpt),
    factualClaims: factualRows.map((row) => row.excerpt),
    commitments,
    semanticEnrichment: {
      version: VERSION,
      mode: "deterministic_extractive",
      groundedOnly: true,
      entityInferred: entityResult.inferred,
      topicInferred: topicResult.inferred,
      eventTypeInferred: eventResult.inferred,
      generatedClaimCount: Array.isArray(base.claims) && base.claims.length ? 0 : claimRows.length,
      generatedCommitmentCount: Array.isArray(base.commitments) && base.commitments.length ? 0 : commitments.length,
      note: "Extractive/keyword-derived pre-release enrichment. Missing fields are preferred over invented facts.",
    },
    semanticProvenance: {
      claims: claimRows.filter((row) => row.field !== "provided").map((row) => ({ sourceField: row.field, exactExcerpt: row.excerpt, method: VERSION })),
      entities: entityResult.evidence,
      topics: topicResult.evidence,
      eventType: eventResult.inferred ? { matchedText: eventResult.matchedText, method: VERSION } : null,
    },
  };
  result.semanticEnrichment.grounding = groundingReport(base, result);
  return result;
}

function escapeRegex(value) {
  return String(value).replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

module.exports = {
  VERSION,
  TOPIC_RULES,
  EVENT_RULES,
  clean,
  sentenceRows,
  extractClaims,
  extractCommitments,
  extractEntities,
  extractTopics,
  inferEventType,
  groundingReport,
  enrichArticle,
};
