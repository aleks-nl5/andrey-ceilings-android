# Libellaro — explicit local reset and demonstration data

06.12.2026. Owner requests two Settings actions: complete clearing with confirmation and a countdown, and populate with test/demo data. Owner clarifies that the only existing demo content is the price list. Before release, the owner will separately request creation of a curated fictional dataset with several clients, objects/projects, ceilings and associated records. Approved feature requests; no runtime implementation authorized in this checkpoint.

## Complete clearing
- Explicit user action in Settings with a warning, countdown, cancellation and separate final confirmation enabled only after countdown. Countdown expiry must never itself delete data. No automatic clearing on startup, migration or restore failure. Suggested countdown 5 seconds; duration not yet approved.
- Reuse the existing safe session replacement/admission/recovery mechanisms where suitable; preserve encryption, current schema, transaction integrity and crash recovery. Prevent stale routes, writes, reminders and cached session data after reset. Disclose exactly what is removed before confirmation. Do not silently delete external backups or documents. Exact scope (price list/default catalog, preferences, local backups, integrations, linked calendar events and credentials) and location within Settings remain for owner agreement. Proposed: use existing data management/backup UI and offer voluntary backup first.
- Safe handling of interruption/error and no partial or misleading successful reset. No destructive changes to existing test or user data during planning.

## Populate with demonstration data
- Separate explicit Settings action. The existing price list is the only present demo content per owner; reuse it where appropriate rather than inventing a second catalog.
- Prepare the actual curated fictional dataset only when the owner requests it before release. Include realistic clients, objects, ceilings/geometry, and related records as approved. No real personal/client data. Preserve domain, geometry, financial, ID, referential integrity and current-schema rules.
- Proposed safe default: offer loading on an empty business database (existing reference/default price list may be present); do not silently overwrite or remove real records. Prevent duplicates and partial loads. Exact behavior with existing business records, price list reset/preservation and availability of the two actions in production remain to be confirmed. No new automatic demo seeding.

## Scheduling
Plan alongside historical DB cleanup / pre-release readiness, before final audit #191 and final APK compatibility evidence, subject to owner approval of exact implementation scope. Keep N2 #207 / Draft PR #208 independent; no code, schema, CI, main or N2 branch changes here. Add focused safety/integrity tests and practical acceptance at implementation; no additional broad UI matrix.
