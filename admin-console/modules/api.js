import { call } from "./firebase.js";

export const api = {
  reports: call("shiftInViewListOpenReports"),
  moderate: call("shiftInViewModerateReport"),
  moderateSocial: call("shiftInViewAdminModerateSocialTarget"),
  clusters: call("shiftInViewListClusterReviews"),
  resolveCluster: call("shiftInViewResolveClusterReview"),
  merge: call("shiftInViewAdminMergeClusters"),
  sources: call("shiftInViewListSourceProfiles"),
  sourceMeta: call("shiftInViewUpdateSourceEditorialMetadata"),
  registry: call("shiftInViewListSourceRegistry"),
  registryUpdate: call("shiftInViewUpdateSourceRegistry"),
  content: call("shiftInViewListContentReviews"),
  reviewArticle: call("shiftInViewReviewArticle"),
  alias: call("shiftInViewSetCanonicalAlias"),
  intelligenceFeedback: call("shiftInViewListIntelligenceFeedback"),
  resolveIntelligenceFeedback: call("shiftInViewResolveIntelligenceFeedback"),
  backfillDiscovery: call("shiftInViewBackfillDiscoveryIndex"),
  failedPipelines: call("shiftInViewListFailedPipelines"),
  retryFailedPipeline: call("shiftInViewRetryFailedPipeline"),
};
