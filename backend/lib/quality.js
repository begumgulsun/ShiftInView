"use strict";

const MODEL_VERSION = "signal-v2.1";
const CLUSTER_MODEL_VERSION = "cluster-v2.0";

const SIGNAL_WEIGHTS = Object.freeze({
  importance: 1.0,
  coverageBreadthPerSource: 0.12,
  coverageBreadthCap: 4,
  independentReportingPerChain: 0.55,
  independentReportingCap: 4,
  primarySource: 2.0,
  broadAgreement: 1.0,
  mixedAgreement: 0.4,
  structuredEvidencePerSource: 0.25,
  structuredEvidenceCap: 4,
});

const CLUSTER_WEIGHTS = Object.freeze({
  titleNoEmbedding: 0.52,
  titleWithEmbedding: 0.34,
  summary: 0.12,
  topic: 0.08,
  entity: 0.16,
  time: 0.08,
  sameDomain: 0.04,
  semantic: 0.24,
});

function clamp(value, min, max) {
  return Math.max(min, Math.min(max, value));
}

function round(value, digits = 3) {
  const factor = 10 ** digits;
  return Math.round(value * factor) / factor;
}

function clusterScore(input) {
  const semantic = Number.isFinite(input.semantic) ? clamp(input.semantic, 0, 1) : null;
  const titleWeight = semantic == null
    ? CLUSTER_WEIGHTS.titleNoEmbedding
    : CLUSTER_WEIGHTS.titleWithEmbedding;

  const score =
    Number(input.titleScore || 0) * titleWeight +
    Number(input.summaryScore || 0) * CLUSTER_WEIGHTS.summary +
    Number(input.topicScore || 0) * CLUSTER_WEIGHTS.topic +
    Number(input.entityScore || 0) * CLUSTER_WEIGHTS.entity +
    Number(input.timeScore || 0) * CLUSTER_WEIGHTS.time +
    Number(input.sameDomain || 0) * CLUSTER_WEIGHTS.sameDomain +
    (semantic || 0) * (semantic == null ? 0 : CLUSTER_WEIGHTS.semantic);

  return round(clamp(score, 0, 1), 4);
}

function signalScore({
  importance = 0,
  coverageCount = 0,
  independentChains = 0,
  primary = false,
  agreementStatus = "",
  structuredEvidence = 0,
}) {
  const independent = Math.max(0, Number(independentChains || 0));
  const agreementEligible = independent >= 2;

  const components = {
    importance: Number(importance || 0) * SIGNAL_WEIGHTS.importance,
    coverageBreadth:
      Math.min(Number(coverageCount || 0), SIGNAL_WEIGHTS.coverageBreadthCap) *
      SIGNAL_WEIGHTS.coverageBreadthPerSource,
    independentReporting:
      Math.min(independent, SIGNAL_WEIGHTS.independentReportingCap) *
      SIGNAL_WEIGHTS.independentReportingPerChain,
    primarySource: primary ? SIGNAL_WEIGHTS.primarySource : 0,
    agreement: agreementEligible
      ? agreementStatus === "broad agreement"
        ? SIGNAL_WEIGHTS.broadAgreement
        : agreementStatus === "mixed"
          ? SIGNAL_WEIGHTS.mixedAgreement
          : 0
      : 0,
    structuredEvidence:
      Math.min(Number(structuredEvidence || 0), SIGNAL_WEIGHTS.structuredEvidenceCap) *
      SIGNAL_WEIGHTS.structuredEvidencePerSource,
  };

  const total = Object.values(components).reduce((sum, value) => sum + value, 0);
  return {
    score: round(total, 1),
    components: Object.fromEntries(
      Object.entries(components).map(([key, value]) => [key, round(value, 2)])
    ),
    modelVersion: MODEL_VERSION,
  };
}

function normalizeClaim(value) {
  return String(value || "")
    .toLowerCase()
    .replace(/[^\p{L}\p{N}%.$€£]+/gu, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function tokenSet(value) {
  return new Set(normalizeClaim(value).split(" ").filter((token) => token.length > 2));
}

function similarity(left, right) {
  const leftTokens = tokenSet(left);
  const rightTokens = tokenSet(right);
  if (!leftTokens.size || !rightTokens.size) return 0;

  const intersection = [...leftTokens].filter((token) => rightTokens.has(token)).length;
  return intersection / new Set([...leftTokens, ...rightTokens]).size;
}

function informationDelta(newClaims, priorClaims) {
  const incoming = (newClaims || []).map(String).filter(Boolean);
  const prior = (priorClaims || []).map(String).filter(Boolean);

  const rows = incoming.map((claim) => {
    let best = 0;
    for (const priorClaim of prior) {
      best = Math.max(best, similarity(claim, priorClaim));
    }
    return {
      claim,
      bestSimilarity: round(best, 3),
      isNovel: best < 0.62,
    };
  });

  const novel = rows.filter((row) => row.isNovel).map((row) => row.claim);
  const repeated = rows.filter((row) => !row.isNovel).map((row) => row.claim);
  const noveltyScore = incoming.length ? novel.length / incoming.length : 0;

  return {
    novelClaims: novel,
    repeatedClaims: repeated,
    noveltyScore: round(noveltyScore, 3),
    claimCount: incoming.length,
  };
}

function structuredEvidenceWeight(articles) {
  const reviewed = new Set();
  const automatic = new Set();
  for (const article of articles || []) {
    const claims = [...(article?.claims || []), ...(article?.factualClaims || [])]
      .map(normalizeClaim)
      .filter(Boolean);
    const auto = Number(article?.semanticEnrichment?.generatedClaimCount || 0) > 0;
    for (const claim of claims) (auto ? automatic : reviewed).add(claim);
  }
  // Extractive claims are useful for navigation and change detection, but are
  // deliberately down-weighted until independently reviewed/validated.
  const weighted = reviewed.size + automatic.size * 0.35;
  return {
    reviewedUniqueClaims: reviewed.size,
    automaticUniqueClaims: automatic.size,
    weighted: round(weighted, 3),
  };
}

function agreementStatusForScoring(status, confidence) {
  return String(confidence || "").toLowerCase() === "low" ? "insufficient data" : String(status || "");
}

const CONSENSUS_ORDER = {
  "insufficient data": 0,
  mixed: 1,
  "partial agreement": 2,
  "broad agreement": 3,
};

function consensusDrift(previousStatus, currentStatus) {
  const previous = CONSENSUS_ORDER[previousStatus] ?? 0;
  const current = CONSENSUS_ORDER[currentStatus] ?? 0;

  if (previousStatus === currentStatus) return "stable";
  if (
    (previousStatus === "mixed" && currentStatus === "partial agreement") ||
    (previousStatus === "partial agreement" && currentStatus === "broad agreement") ||
    current > previous
  ) {
    return "strengthened";
  }
  if (current < previous) return "weakened";
  return "shifted";
}

function brierScore(probability, outcome) {
  const p = clamp(Number(probability), 0, 1);
  const y = outcome === true || Number(outcome) === 1 ? 1 : 0;
  return round((p - y) ** 2, 6);
}

function calibrationSummary(rows, bins = 10) {
  const resolved = (rows || [])
    .map((row) => ({
      p: clamp(Number(row.probability), 0, 1),
      y: row.outcome === true || Number(row.outcome) === 1 ? 1 : 0,
    }))
    .filter((row) => Number.isFinite(row.p));

  if (!resolved.length) {
    return {
      count: 0,
      brier: null,
      meanConfidence: null,
      baseRate: null,
      bins: [],
    };
  }

  const buckets = Array.from({ length: bins }, (_, index) => ({
    index,
    min: index / bins,
    max: (index + 1) / bins,
    count: 0,
    sumP: 0,
    sumY: 0,
  }));

  for (const row of resolved) {
    const index = Math.min(bins - 1, Math.floor(row.p * bins));
    const bucket = buckets[index];
    bucket.count += 1;
    bucket.sumP += row.p;
    bucket.sumY += row.y;
  }

  const brier = resolved.reduce((sum, row) => sum + (row.p - row.y) ** 2, 0) / resolved.length;
  return {
    count: resolved.length,
    brier: round(brier, 6),
    meanConfidence: round(
      resolved.reduce((sum, row) => sum + row.p, 0) / resolved.length,
      4
    ),
    baseRate: round(
      resolved.reduce((sum, row) => sum + row.y, 0) / resolved.length,
      4
    ),
    bins: buckets
      .filter((bucket) => bucket.count)
      .map((bucket) => ({
        min: bucket.min,
        max: bucket.max,
        count: bucket.count,
        meanPrediction: round(bucket.sumP / bucket.count, 4),
        observedRate: round(bucket.sumY / bucket.count, 4),
      })),
  };
}

function binaryMetrics(rows, threshold = 0.62) {
  let tp = 0;
  let fp = 0;
  let tn = 0;
  let fn = 0;

  for (const row of rows || []) {
    const predicted = Number(row.score) >= threshold;
    const truth = Boolean(row.label);
    if (predicted && truth) tp += 1;
    else if (predicted && !truth) fp += 1;
    else if (!predicted && truth) fn += 1;
    else tn += 1;
  }

  const precision = tp / (tp + fp || 1);
  const recall = tp / (tp + fn || 1);
  const f1 = (2 * precision * recall) / (precision + recall || 1);

  return {
    tp,
    fp,
    tn,
    fn,
    precision: round(precision, 4),
    recall: round(recall, 4),
    f1: round(f1, 4),
    threshold,
  };
}

module.exports = {
  MODEL_VERSION,
  CLUSTER_MODEL_VERSION,
  SIGNAL_WEIGHTS,
  CLUSTER_WEIGHTS,
  clusterScore,
  signalScore,
  informationDelta,
  structuredEvidenceWeight,
  agreementStatusForScoring,
  consensusDrift,
  brierScore,
  calibrationSummary,
  binaryMetrics,
};
