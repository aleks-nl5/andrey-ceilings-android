# P8B — owner acceptance follow-up (30.11.2026)

PR #195, issue #177. Owner approved one accumulated follow-up package, version 0.6.4, schema v27, existing Draft PR. APK #416 / 7be746b0: 58/65 passed, 7 failed, 0 skipped. The earlier acceptance fixes e58fb469 passed QUICK #367, but are not physically accepted yet.

## Functional requirements

- Default dashboard shows all eight cards; keep explicit saved visibility preferences. Two-column adjacent cards match height when multi-currency totals grow; align contents. Preserve other screen scroll behavior.
- All settings, including backup/restore, profile, numbering, PDF and calendar: reuse existing BringIntoView field focus mechanism; keyboard insets alone are insufficient. Preserve settings page scroll reset and other screens' scroll policies.
- Diagnostics reports actual PRAGMA user_version and actual DB/WAL/SHM filenames. P8A renamed external portable backups only (Libellaro_*.lbrb); #171 explicitly kept internal DB paths. The current internal basename is andrey_ceilings_sqldelight_v2.db. Do not mask names in diagnostics or change a filename constant in isolation. If internal renaming is implemented, first establish a crash-safe, non-destructive v27 transition covering open, recovery, restore, WAL, SHM, keys, automatic backup and tests; no implicit wipe, no fake success.
- Profile: phone/email IME, capitalized text, grouped IBAN display without changing stored canonical value, field-level format warnings, crop zoom, dirty-exit discard/continue dialog.
- Numbering: clear layout, explain missing initials and conflicts, optional suffix, show minimum allowed annual counter and explain rejected decreases; reuse allocator and reservation ledger. Verify no reservation from examples.
- Quick creation from bottom plus/project selection starts a new measurement, never reopens an existing one.
- Retest all seven failed cases and additional owner feedback on exact signed APK; do not infer acceptance from CI.

## Approved PDF design — G (hybrid commercial/technical)

One shared presentation engine and consistent preview/export/print. White A4, readable print, adaptive asymmetric header (issuer logo/requisites left as applicable, document title/number/date right; retain approved logo placement choices and omit missing blocks). Use exact immutable revision issuer, currency, quantities, calculations and geometry; no repricing or live profile substitution. Language, region, currency and appearance independent; shared localization and no hardcoded new UI strings.

1. Individual: header, client/object details, drawing (if enabled), area and perimeter only, grouped cost table, financial total, optional bank details/signature. Area/perimeter remain if drawing disabled.
2. Consolidated: first financial summary by ceiling, then optional individual breakdown for each ceiling, then bank/signature before technical appendix, then optional drawings. Keep consolidated discounts and currency arithmetic exact, no mixed-currency totals. Summary remains when breakdown disabled.
3. One table grouped by price-list categories, with category subtotals. Modern horizontal separators, no vertical grid; accent headings, right-aligned numeric columns. Use frozen category metadata when available; do not re-read mutable catalog to relabel history.
4. Prominent payable amount in thin accent frame, no solid fill; subtotal and discount visible. No invented amounts or status. Bank details/signature only when enabled and present; graphical signature, no KEP.
5. First page full header; subsequent pages compact document number and object, repeated column headings, keep rows and financial totals together where they fit; robust wrapping for long labels; page X/Y. Keep page/line bounds and no clipped text.
6. Drawing white background, high-contrast dark outlines and dimensions, color object marks, distinguishable shapes/line types in monochrome; fit available area preserving proportions and legibility. Consolidated appendix grouped by ceiling.
7. App branding independent of issuer logo: off, minimal text, or approved actual Libellaro horizontal mark with localized slogan (firm default). Footer on each page; page numbering remains even when branding off. Use existing brand assets, not an improvised logo.
8. Accent source modes: selected application palette (default; stable across light/dark mode), custom RGB, monochrome. Resolve palette's light/print-appropriate accent from active palette, including dynamic palette fallback; no persistent RGB copy masquerading as automatic mode. PDF always white. Existing v27 settings remain decodable; avoid schema change for appearance defaults.
9. Export screen: visible independent drawing and consolidated-only breakdown switches, both ON at each fresh export; change updates exact preview, only applies to current export. Additional options collapsed by default (language, color, issuer logo, bank, signature, branding, etc.), initialized from saved defaults; temporary changes do not write settings. No stale preview export. All direct save/share/print paths use shared resolved defaults; no second renderer.
10. Demo preview uses synthetic data, both document types, no DB writes. Reuse shared rendering engine and existing approved UI components. Preserve bounded off-main preparation and cancellation.

## Delivery gates

Functional corrections, PDF redesign and verification in same PR #195. No main modifications, autonomous version bump, Ready, merge, issue closure or manual FULL. Add focused common/JVM tests for pagination, exact totals/currency, visibility switches, branding, accent-mode resolution, preferences decode and relevant failure cases. Keep UI tests minimal, preserve SQLCipher/security, backup/restore and immutable history. Independent review, exact-head QUICK, signed APK, owner acceptance, then owner-authorized FULL. Update PR evidence/roadmap before merge. Physical keyboard behavior, complete PDF redesign and internal DB renaming are not claimed delivered by this document.


## Second physical acceptance (30.11.2026) — owner refinements

QUICK #370 passed. Owner requests: profile IME Next/Done, centered image actions Delete then Change and centered Clear/Save, crop zoom grouped with crop controls and Save/Cancel; stable-height demo thumbnail; issuer logo between identity and document heading (new default, preserve other placements).
PDF: same title size as issuer name, date without "Дата версії", no repeated standard document/room titles or duplicate project/address labels, address right on room heading row, no address repeated in consolidated room details, no "Повний кошторис" (retain partial warning), geometry right beside date above table, category labels same font size as rows but bold, no category subtotal, hide prediscount subtotal and discount when zero, nonzero discount right aligned, compact right-aligned payable frame, signature/name/role left and legal/bank details right; line for physical signature if signature enabled and graphic absent; drawing heading "Креслення" plus room and number in consolidated, centered legend, footer slogan aligned to logo baseline. Preserve frozen numbers, currency and amounts. These supersede prior category-subtotal and PDF layout choices.
Numbering and all new settings: reuse shared contextual help and error popup, mark exact invalid fields, no duplicate prefix captions, help behind ?, right of field if border overlay not robust. Use existing Compose components. Internal database basename migration to libellaro.db remains in this same acceptance package; preserve all v27 data and current security; do not rename a live WAL database or bypass restore recovery.

### Implementation evidence and scope

Internal Android basename transition implemented: libellaro.db; native SQLCipher manages libellaro.db-wal and -shm. Old pending restore recovery runs first against the active basename; durable filename selection pins new restore targets even while the live file is absent. Existing v27 source is opened with the existing key, integrity/schema checked, TRUNCATE checkpoint verified, closed, and only the single complete encrypted main image renamed atomically with directory sync. Sidecars are removed only after checkpoint and closure; conflicts, orphaned sidecars, wrong keys and non-v27 sources fail closed. Explicit unavailable restore to old basename remains recoverable under that basename, with transition on next successful startup. No backup format or key change. Isolated native WAL test added; physical and FULL verification still required. No Android device execution claimed.

The new Between issuer-logo placement is the default for new/reset preferences; explicitly saved placement remains unchanged. Help appears to the right of fields rather than overlapping the outline label. No independent new help implementation. New PDF defaults require no SQL schema change.

## Third physical acceptance — 30.11.2026

- Retain unsaved PDF, profile, numbering, calendar settings and reminder drafts in unlocked session memory across Activity recreation; discard on actual navigation. No profile image bytes or contact data in saved instance Bundle. Move calendar settings Save to the right.
- Timed calendar events may end on the next local date when end time is earlier than start. Equal start/end remains invalid; all-day remains explicit. Preserve duration on start changes and recurrence merges, use real instant interval for reminders, conflicts and provider export. Show next-day label and support midnight. This requires a narrow **v27 → v28 migration**, preserving existing calendar rows, constraints except end-time ordering, keys and backup restore floor v27. Application version 0.6.4 unchanged. Filename transition accepts supported v27 and migrates before renaming where needed.
- Compact row spacing, 14pt total label "Всього", footer slogan left without period, brand centered, bottom-align signature and requisites, discount label "Знижка", drawing adaptive height up to 25% reduction only when header, drawing and legend fit; retain readable label font. Tests for cross-midnight persistence/conflict, exact midnight, reminders, export and migration rollback. Physical test and FULL pending.

## Fourth acceptance — 01.12.2026
- Calendar editor route and form draft retained in session memory, cleared when route changes; short next-day indicator beside end time rather than wrapped label.
- Actual measured financial block replaces fixed 75/100pt reservation, compact footer can share empty left lane of immediately preceding total without overlapping other content; grouped IBAN, top-aligned inline logo, use generic discount resource.
- Consolidated duplicate check only includes active workflow rows. New immutable row proof is content hash plus revision UUID; legacy unsuffixed proof remains accepted and verified, active duplicates remain rejected under transaction. Preserve original series numbering, history and idempotent receipts. No new schema migration.

## Final acceptance correction — 01.12.2026

QUICK #376 passed on b27152e0. Owner reports nearly all previous corrections accepted, requests absolute horizontal centre for the inline issuer logo (A4 x=297.5pt, integer tolerance 0.5pt), with separate wrapped text lanes and top alignment. Other logo placement modes preserved. Owner authorizes Android version 0.6.5, schema remains v28, CI versionCode unchanged. New exact-head QUICK and signed APK required; final owner checklist, independent review and authorized FULL pending.

## Shared PDF terms — 01.12.2026
Owner approved common default Notes, Payment terms, Work execution deadlines, Warranty terms in PDF settings, empty initially, optional independent visibility. Use saved defaults in both document types, demo and direct export; export-local text/order/visibility changes never update global defaults. Print nonblank enabled terms once after financial breakdown before issuer footer/technical appendix. This is presentation data, not a calendar field or frozen financial/issuer revision change. Existing preferences decode without migration; each default text is bounded to 4000 characters. Physical acceptance: save/reopen/rotate, both PDF types, hide/reorder/clear per export, next export restores defaults, blank terms omitted, backup/restore. Version 0.6.5, v28 unchanged. QUICK and physical acceptance pending.

Owner refinement: compact PDF terms only, medium-weight headings retaining the existing accent and font size, reduced vertical gaps, measured heading + first body line pagination. Other PDF sections and settings UI unchanged.

Owner final adjustment to PDF terms: reduce headings from 14 to 12 pt, restore SemiBold, retain accent color explicitly and compact spacing. Body text remains 11 pt; other sections unchanged.
