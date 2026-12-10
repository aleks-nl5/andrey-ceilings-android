# P11B — functional stabilization and bounded verification

## CURRENT — G: R8 roadmap placement approved (10.12.2026)

10.12.2026 — Owner approved adding R8 to the roadmap and delegated sequencing. Schedule separate G — Android R8 & release hardening after all APK-changing functional stages (P11B, branding, Firebase/distribution integration, final historical DB cleanup, reset/demo, App Lock and in-app Help), before bounded #193 performance control, #191 final security/quality audit and the sequential final signed APK API30–latest/16 KiB matrix. External showcase assets may be finalized against RC. Do not mix G with P11B or implement it now; begin with a dependency/reflection/JNI and build/signing audit when reached. See R8_RELEASE_HARDENING_PLAN.md for scope and acceptance. Earlier statements that G is unapproved are superseded for roadmap inclusion; implementation remains a separate stage with owner-controlled final checks/merge. No runtime, Gradle, CI, schema, version or release changes in this planning checkpoint.

10.12.2026 — Initial static inventory, not implementation or test evidence.

- Existing tracker [#138](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138); [P11 decisions 18–25](P11_STABILIZATION_SPEC.md) and later [roadmap](PROJECT_ROADMAP.md) govern.
- Main baseline `6845a5a12c47426c54ae7680b3171a00114fdc78`: Adaptive UI #217 merged, #216 closed; 0.6.9, Android-first KMP/CMP, Navigation 3, schema35/floor27.
- Previous exact runtime ef387fda accepted by owner and passed QUICK #670, Android FULL #1446, CMP FULL #1184. Post-merge #1447/#1185/Contract #14 were in progress; owner permits continuing without waiting. Do not infer their outcome.
- One branch/one implementation Draft PR, coherent changes, existing QUICK, owner-authorized final FULL and focused physical acceptance. No extra CI runs for initial documentation-only inventory.

## Initial source inventory and test boundaries

| Area | Existing implementation / evidence | P11B audit focus |
| --- | --- | --- |
| Reminders | CalendarReminderRuntime.kt: exact AlarmManager RTC_WAKEUP via setExactAndAllowWhileIdle, WorkManager immediate and periodic reconciliation, boot/unlock/time/zone/package/permission broadcasts, generation, privacy, dedup and relevant-work guards; CalendarReminderDeliveryTest, CalendarProviderIntegrationTest | Verify physical delivery and recovery, permission loss/regrant, actual delivery time, no duplicate, stale notification or wrong work. Existing tests prove logic and provider integration, not Android/OEM delivery under every condition. |
| Notification presentation | CalendarReminderRuntime.kt currently creates channel at IMPORTANCE_DEFAULT (vibration enabled). | Heads-up remains an open product decision; assess actual user/system channel state without replacing or resetting channel. No default change in this checkpoint. |
| Automatic backup | AutomaticBackupScheduler.kt: independent periodic and background requests, battery-not-low, no network requirement; AutomaticBackupWorker.kt: current session/admission, generation/publication lock, temporary file then rename, five-file retention; no-op paths can legitimately return WorkManager success. | Check actual published file, not just worker success; verify existing status/error UX, revoked SAF access, invalid password and interrupted work. Review generation/enable-mode semantics; no confirmed bug asserted yet. |
| Restore/recovery | SqlCipherRestoreManagerTest, SqlCipherRestoreWriteQuiescenceTest, SqlCipherConcurrentBackupTest, EstimateRevisionPortableRestoreTest, SqlCipherProcessDeathRecoveryTest, StorageSpaceGuardTest; existing FULL and signed release recovery. | Preserve all native/security evidence. Physical round-trip current schema, check retained settings/records/revisions and fail-closed refusal; avoid re-running historical migration matrix. |
| Diagnostics | AndroidDatabaseDiagnostics.kt, DatabaseStartupDiagnosticsTest, DeferredStartupSqlCipherTest, startup admission/route tests. | Check truthful status and actionable existing errors in UK/EN; distinguish unavailable/not run/deferred/restricted/success. No expanded #30–34 event system or Firebase work. |
| Navigation/financial correctness | Current Nav3/Adaptive UI tests, QuotePresentationTest, frozen document and pricing proofs. | Audit changed contracts and stale tests; retain actual Back/dirty guard, recovery, immutable snapshot and amount correctness. Do not introduce screenshots or timing-based UI gates. |

## Proposed execution — one integrated P11B scope

A. Reliability and diagnostics audit: inspect concrete source/test relationships and CI selection, reproduce suspected defects before changing behavior. Start with reminder permissions, clock/zone/reboot reconciliation and automatic-backup execution/publication status. Keep AlarmManager/WorkManager and DB adapters unless a defect requires correction. Verify post-merge receipts when available; distinguish infrastructure errors from product errors.

B. Correct confirmed defects and proven stale/duplicated tests together; keep existing security/domain/integration coverage and add only targeted regression assertions. No feature or architecture expansion. Existing QUICK on coherent candidate; no new native workflow/runner. If no defect is found, retain implementation.

C. One signed APK for bounded physical evidence on available Android phones/tablet, plus end-to-end business flow. Suggested grouped checklist:
1. Reminder: create a synthetic upcoming timed job, verify one delivered notification and correct open/snooze/dismiss; background and process eviction (not force-stop), reboot and unlock, normal battery saver, timezone/clock adjustment, notification and exact-alarm permission revoke/regrant. Record actual device/API, target/delivery timestamps and settings. Force-stop, OEM restriction, extended idle are separate conditions: report observed limitations honestly, no promise of delivery while stopped; do not treat short idle as proof of prolonged non-use.
2. Backup: synthetic dataset, valid password and test SAF folder, background/periodic modes as feasible; verify an actual completed file and its contents by safe restore. Denied/revoked access and wrong password must preserve working data; restore with test backup only, never intentionally destroy user data. Verify scheduling/status versus publication, offline behavior. Long periodic intervals are not proven by a brief test; record unavailable conditions.
3. Business E2E: fresh test init → client/project → ceiling/drawing/elements → individual/consolidated quote/revision → PDF/share/print → calendar/reminder → calculator → CSV → current-schema backup/restore. Verify amounts/revisions, guards, state and recreation, offline and low-storage behavior using safe test environment; no repeated exhaustive Adaptive UI matrix.
4. Only focused additional retest of confirmed corrections; one final owner-authorized Android/CMP FULL, same exact candidate. Keep old evidence and limitations separate.

## Not in this stage

Historical installed/portable floor cleanup remains after functional work and separately approved; retain schema35/floor27. No new public-data migration semantics, no branding or package rename, Firebase or distribution, R8, reset/demo, App Lock, #193 bounded final control, #191 final audit, #212 showcase, or final full sequential API30–latest/16 KiB matrix. The latter must use the final signed APK after all APK-changing stages and remains separate. No Windows/iOS physical acceptance before Android stable; existing compile/integration evidence retained.

## Approval / next checkpoint

Owner requested continuation after actual merge. Initial inventory only; no code or CI changes, no physical result claimed. Next detailed reliability audit and targeted defect decisions before implementation; heads-up option explicitly unresolved, do not implement without decision. Open one implementation Draft PR when coherent first runtime batch is ready (avoid a documentation-only run). No autonomous FULL, Ready, merge, issue closure. 
