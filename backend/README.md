# ShiftInView Functions 1.0

The deployment entry point is domain-oriented: `index.js` composes stable trigger groups while domain modules own notifications, privacy, intelligence, alerts/digests, ingestion and operations boundaries.

Core pipeline helpers live in `runtime.js` and `lib/`. Public function names remain stable across internal refactors. Evidence-derived fields are server-owned and should not be written directly by consumer clients.

Run `npm run check` for JavaScript syntax validation and `npm test` for the deterministic intelligence/ingestion test suite.
