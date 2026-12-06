# Libellaro — explicit local reset and demonstration data

06.12.2026. **10/10 decisions approved.** Supersedes earlier tentative reset/demo requests. Plan only; no destructive actions or runtime work authorized.

1. Settings → Data & backup → Manage data: separate screen for loading demo and clearing all data; destructive control uses red accent.
2. Clear all business records and price catalog; preserve personalization/theme/language/region, profile, calculation/document preferences, backup and integration settings. Do not delete external backups or exported documents.
3. Explain exact scope, offer optional backup, 5-second countdown, cancel, then explicit red final confirmation. Countdown alone never deletes. Require fresh system authentication when App Lock enabled (see [policy](APP_LOCK_DECISIONS.md)).
4. Leave empty business DB; optional standalone standard price list or full demo, no automatic reseeding.
5. Demo loading only without existing business records; existing price catalog allowed.
6. Empty catalog: load standard price list. Existing catalog: choose retain or replace, separate consent for replacement. When retaining, generate compatible demo estimates from available entries, no silent overwrite.
7. Curated small realistic fictional dataset: clients, projects in different stages, ceiling geometry/elements, individual/consolidated estimates, calendar work/statuses and document statuses. Separate load-test datasets. No real data, automatic external events or reminders. Existing demo content is only the price list per owner; create the actual dataset on separate request before release.
8. Optional external calendar deletion switch OFF by default; only reliably Libellaro-owned events, never unrelated events. Cancel local reminders for deleted works; disclose external deletion failures separately.
9. Atomic business-data operation in existing encrypted DB; prevent competing writes, show progress, rollback DB changes on failure, invalidate stale cache/navigation/counters/lists; external provider operations separate with explicit result. Preserve crypto, settings and recovery guarantees. No automatic reset on unsupported DB or failure.
10. Both actions available in production.

Schedule alongside final DB readiness before #191 and final APK matrix; coordinate with App Lock, whose exact relative ordering remains to be agreed. Focused integrity/negative tests and practical acceptance at implementation, no broad routine UI matrix.
