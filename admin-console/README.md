# ShiftInView Operations

The operations console is split into small ES modules for Firebase/authentication, API bindings, shared UI helpers and each operational tab.

Administrative callable operations require the Firebase `admin === true` custom claim. The console manages reports, cluster review, approved ingestion sources, source metadata, content/correction review, canonical aliases and maintenance operations; it does not expose manual editing of derived Signal or intelligence scores.

## Maintenance
The Maintenance tab can:

- backfill `discoveryKeys` for clusters created before the global discovery-search index;
- list article intelligence pipelines whose latest run failed;
- request a controlled retry through the normal server pipeline without editing article content.

Pipeline event receipts are server-owned and the backend includes scheduled cleanup for expired operational receipts.
