# Architecture

## Product model

ShiftInView is organized around **developments** rather than isolated articles. A development can combine multiple pieces of coverage with structured context such as what happened, why it matters, what materially changed, source roles, evidence state, discussion and related developments.

The system deliberately separates two classes of information:

1. **Intelligence / evidence state** — source relationships, evidence context, independent coverage and versioned signal components.
2. **Reader / social state** — follows, reactions, comments, public posts, collections and personalization signals.

Social activity may influence a reader's own discovery experience, but it is not treated as evidence that a development is more credible.

## Android structure

The Android app uses a main navigation shell with primary surfaces for Today, Explore, Create, Community and Profile. Additional activities/fragments handle development details, comments, search, collections, notifications, watch/research flows and settings.

Data access is divided across repository/data-source boundaries. Firebase SDK access is centralized rather than being created independently throughout every screen.

```text
Presentation layer
  ├── main navigation
  ├── development/feed UI
  ├── community/profile UI
  └── research/settings UI
        │
Repository / policy layer
        │
Firebase access boundary
  ├── Auth
  ├── Firestore
  ├── Functions
  ├── Messaging
  └── Storage
```

## Backend structure

The backend is split into domain and shared policy modules. It covers normalization, discovery, social policy, notifications and intelligence-related calculations. Firestore and Storage rules live separately under `rules/`.

Backend policy tests are intentionally deterministic where possible so that behavior such as URL normalization, source independence, saved-search matching and social throttling can be tested without a live production deployment.

## Preview mode

The repository is designed to remain inspectable without publishing private Firebase credentials. In preview configuration, bundled fictional data provides a product walkthrough while private production infrastructure remains outside the repository.

## Localization boundary

The interface supports English and Turkish product copy. Publisher/source text is conceptually separate from interface language and is not silently rewritten when the user changes the UI language. Translation of source content is treated as an explicit reading action.

## What would change in a production rewrite

The prototype accumulated a broad surface area during iterative development. Before production scaling, the highest-priority architectural improvement would be to reduce duplicated programmatic UI construction and consolidate screen patterns into reusable components with a simpler navigation/state architecture. This would reduce regression risk and make visual consistency easier to maintain.
