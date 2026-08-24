# Known Limitations

ShiftInView is a portfolio / academic prototype. The following limitations are intentional disclosures, not production claims.

## Deployment

- The repository is not a Play Store release.
- A production Firebase project, credentials and deployment configuration are not included.
- No uptime, latency or production-scale performance claims are made.

## Data

- Bundled preview stories, profiles, organizations and metrics are fictional/synthetic.
- Synthetic test fixtures demonstrate software behavior; they are not evidence of real-world news accuracy.

## Localization

- English and Turkish interface support is implemented across the main product shell.
- Resource parity alone does not guarantee that every runtime-generated, preview or source-originated string is perfectly translated.
- Source content may intentionally remain in its original language until the user requests translation.

## Android UI architecture

- The prototype contains a relatively large number of Android screens and substantial programmatic UI construction.
- This made rapid iteration possible but increases long-term maintenance and consistency cost.
- A production rewrite would consolidate repeated UI patterns into reusable components and simplify navigation/state ownership.

## Product scope

- Some advanced research/community ideas are implemented as prototype surfaces rather than production-hardened services.
- The purpose of the repository is to demonstrate product reasoning, Android/backend engineering and system design rather than to claim a fully launched commercial network.
