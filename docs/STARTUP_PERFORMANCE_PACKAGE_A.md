# Startup & Performance package A

[Draft PR #215](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215) · [Combined task](STARTUP_PERFORMANCE_PACKAGE_A_CODEX_TASK.md)

## Audit coverage

Schema v34 adds two encrypted service tables. `33.sqm` preserves the v32 and v33 migrations and the v27 install and portable restore floor. The version-aware fingerprints cover the new tables and index. The synchronous audit remains active for startup and the existing migration, backup and restore paths.

| Phase | Check and work unit |
| --- | --- |
| Issuer and number data | Keysets over assets, snapshots and reservations. Each unit checks one asset, one snapshot with its referenced assets, or one reservation and its number provenance. |
| Global relations | One existing invariant query or settings check per unit. Includes issuer bindings, document and numbering settings, reservation ownership, number and operation namespaces, revision parent topology, workflow, choice, tombstones, both frozen tables and receipt relations. Legacy lines remain subject to the existing FK check. |
| Project documents | Keysets through the initial and follow-up frozen stores and the consolidated revision store. Uses the same individual checks as the synchronous audit, including historical receipts and identity, and exact historical consolidated validation including dependencies. Includes retired projects. |
| Completion | Under the SQLite writer claim, require every current project's proof and check the current global generation. Run the whole database foreign-key check in the same transaction, including calendar and non-estimate relationships and missing owners. Calendar content and storage integrity retain their existing independent verification paths. |

Checkpoints bind progress to database identity, restore epoch, validator policy and the applicable audit or finance/project generations. A change restarts dependent global phases. Unchanged projects can reuse their proof during the same run. The next scheduled audit or a manual recheck of a completed audit starts a new pass. A damaged checkpoint is retried conservatively and a persisted restriction stays in effect until a complete recheck succeeds.

## Work, presentation and recovery

- A session lease coordinates audit, dashboard refresh and backup preparation. Project validation and audit release the lease and transaction between units. The audit cooperatively yields around an 80 ms slice, reduced to 50 ms under interactive pressure. Native SQL and a single document with its dependencies may overrun the slice.
- The dashboard uses one warmed session refresh job, including when the screen is hidden. Visible demand takes priority over hidden work when the session reports interactive work. Subscribers share exact calculation and aggregate publication. An initial replay still needs generation admission and existing collectors retain the last eligible complete display during ordinary refresh.
- Android schedules one unique battery-not-low WorkManager chain based on the last completed audit or pending progress. The interval is seven days. The worker continues only an admitted live session, so process loss or lock leaves the checkpoint for the next admitted session. Manual checks use the same engine. The worker defers during recent interaction, busy UI writes and severe thermal pressure. Automatic backup holds the background lease, and final publication and rotation check eligibility again under the existing publication and restore gates. There is no new background open path.
- Confirmed persisted-value violations and unsupported or unresolved document formats are distinguished from cancellation and technical failures. The conservative restriction is database-wide because this package does not prove unaffected document scopes in the presence of a global or unlocalized fault. The transaction records the restriction and invalidates durable finance and audit results. Android withdraws the business database from the UI while keeping Settings and recovery available. Exact frozen reads and writes also check the durable restriction. The Database settings show status, last successful completion, cadence and a manual check.
- Confirmed damage can use the existing explicitly confirmed unavailable-database restore path after retirement under the exclusive gate. That path verifies the incoming backup and preserves the original encrypted raw rollback bundle. Unresolved or transient failures do not automatically use that fallback.

## Review limits

The cold dashboard unit remains one project's existing approved projection, which can include a large consolidated document. No device-latency claim is made. The budget is a scheduling target and the record-level audit tests demonstrate a work boundary, not a timing bound. The Android worker does not reopen an encrypted session after process loss. Calendar alarm and sync effects retain their own admission gates; this package does not certify calendar content by an audit checkpoint. This package does not authorize removal of the startup audit.

## Local verification

```bash
gradle --offline --no-daemon --max-workers=2 --continue \
  :shared:verifySqlDelightMigration :shared:jvmTest \
  --tests '*DeferredAuditTest' --tests '*DashboardFinanceCacheTest' \
  --tests '*AuditGenerationTest' --tests '*ConsolidatedEstimateRepositoryTest' \
  --tests '*DocumentSettingsTest' --tests '*CalendarMigrationTest' \
  :shared:compileCommonMainKotlinMetadata :desktopApp:compileKotlin \
  :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin \
  :app:testDebugUnitTest --tests '*AutomaticBackupPublicationGateTest' \
  --tests '*DatabaseStartupDiagnosticsTest' --tests '*DeferredAuditSchedulingTest'

gradle --offline --no-daemon --max-workers=2 :shared:jvmTest \
  --tests '*DeferredAuditTest' --tests '*DashboardFinanceCacheTest' \
  --tests '*AuditGenerationTest' --tests '*ConsolidatedEstimateRepositoryTest' \
  --tests '*DocumentSettingsTest' --tests '*CalendarMigrationTest' \
  --tests '*FrozenRevisionValidationTest' --tests '*FrozenIndividualEstimateTest'

python3 -B -m unittest discover -s ci/tests
```

The integrated build passed SQLDelight verification and compiled shared metadata, desktop JVM, Android debug and Android instrumentation. The selected Android JVM suites passed all six cases, including cadence and eligibility checks. The Android instrumentation sources were compiled only. Native Windows SQLCipher, iOS simulator and physical-device measurements were outside this Linux verification. All 57 CI policy tests passed.

The final shared JVM run passed 50 of 57 selected tests. Seven existing historical or native-platform cases were skipped. In the synthetic project with twelve approved estimates, the cold dashboard performed twelve exact reads. A warm access performed no further exact reads. The audit visited one revision key per document unit and retained the completed project's coverage when another project changed.

## Independent review correction candidate

Independent Package A correction candidate (08.12.2026): v35 adds one encrypted evidence marker, with exact v34 fingerprint retained, migration 34.sqm and floor27. Typed exact-read evidence is reconfirmed after source transaction completion/rollback; pending evidence advances both generations, clears durable finance, blocks aggregate finance and automatic backup until revalidation, while independently verified exact documents remain usable. Confirmed global audit failure also advances both generations. Audit incident clearance includes exact individual invariants in addition to synchronous coverage. Automatic backup final publication/rotation now uses exclusive production admission to serialize durable evidence and replacement. MainActivity withholds business DB until successful restriction-status read; failed status read is fail-closed. Cold WorkManager can use existing canonical encrypted file and existing key on an OS-unlocked device through normal verified open; no missing DB creation, no pending-restore bypass, no reopen of retired same-process session. Future application biometric lock must connect to this cold admission before enabling that feature. Keyset project selection replaces all-project enumeration per document, final writer-claimed coverage/FK admission remains; removed early explicit writer claim for ordinary units, actual SQLite driver may still hold a write transaction and a large document/global SQL check may exceed target. Conservative global restriction on confirmed audit failures remains where independence has not been proven. Cold background opening still performs full startup audit in A. Not all native races or device latency proven; no independent Gradle execution by reviewer. Added focused v34 migration/rollback, direct evidence/rollback, admission failure and scheduling regressions; existing QUICK to verify. No startup audit bypass, FULL, Ready, merge or physical distribution.

## CI follow-up

CI correction 08.12.2026: QUICK #595 (48040619141) failed one of 239 shared JVM cases, missingConsolidatedMemberBlocksFinanceExportAndLinkedWrites (stale UAH 20949); #596 (48043917884) Android debug/release compile failed unresolved app.cash.sqldelight.coroutines import. Keep SQLDelight flow adapter in shared module, expose Flow<Boolean> from DeferredAudit, no new dependency. Re-admit dashboard replay in one transaction. Consolidated regression now uses file-backed JDBC + RawCommitNotifications, explicit committed member deletion and generation assertion, retains exact fail-closed expectations, bounded first() and cleanup. In-memory concurrent transaction interference is a plausible cause, not proven until rerun. Remove additional global databaseOpening extension from P1.1; business handle remains withheld until restriction read, existing startup-wide navigation block remains unchanged until B. B must allow safe shell/navigation independently of DB readiness; no global restriction/loading due solely to status check. No local runtime verification; await QUICK.

## Current acceptance gate and package boundary

Owner clarification 08.12.2026: removing startup-wide navigation blocking is exclusively Package B (S1B.6–S1B.7), not an additional Package A correction. P1.1 is database/business-data admission only. Do not extend databaseOpening to await audit status or redesign navigation during A. Existing startup navigation behavior remains until B; B must expose safe shell/navigation independently of DB readiness, preserve write/restore/unsaved-editor protections and avoid mounting editors without a valid session. Never wait for a full background audit to enable ordinary business use: only the mandatory open/structural and durable restriction admission checks. Package A candidate runtime 1cde5d9249ab2f461d185882eb44cb15c30f6c8c, schema v35/floor27, full startup audit ON. QUICK #597 (48046085495) is in progress at this checkpoint; #595 shared JVM regression and #596 Android compilation failure corrected in source but not yet accepted. Review exact-head QUICK jobs and any new failures before B. Do not treat green compile alone as audit/finance proof: recheck corrected consolidated-member regression, v34→v35 and transaction-outcome evidence tests. Existing conservative global restriction when scope cannot be proved, large-project/writer-hold measurements, cold worker admission and native restore/backup races remain limitations to verify; future biometric lock must gate cold worker access. No native physical acceptance yet. No FULL/Ready/merge until authorized. Docs-only update; no new runtime modifications.

## QUICK acceptance and B safety handoff

Package A review/QUICK gate accepted 08.12.2026: owner reports green; independently verified [QUICK #598](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48046359632) completed/success, all five jobs including Android release/JVM, Windows and iOS compilation and receipt. Exact head 71d263e0644400d35ffcc4dd0aa1f7360e82373f changes docs only from runtime 1cde5d9249ab2f461d185882eb44cb15c30f6c8c. #597 cancelled, superseded; no code regression inferred from cancellation. Android log confirms selected shared JVM run includes ConsolidatedEstimateRepositoryTest and succeeds; no per-method XML receipt inspected. DeferredAuditTest, AuditGenerationTest, DashboardFinanceCacheTest and targeted new migration/evidence cases are not explicitly selected by that shared QUICK command; exact execution is not established. Before routine audit bypass, run the focused A suites on unchanged runtime as the first step of B, report actual tests/skips and resolve confirmed safety failures. No separate CI/physical stop gate; one combined B task. Native SQLCipher/restore races, cold worker and large-unit writer contention still unproven. Schema35/floor27, full startup audit ON at this checkpoint; no native physical/FULL acceptance. [Package B task](STARTUP_PERFORMANCE_PACKAGE_B_CODEX_TASK.md). No Ready/merge/FULL.


## 09.12.2026 — accepted closure

Package A accepted within the recorded physical and automated scope. All A–F physical checks accepted, including explicit owner confirmation of remaining live-pricing checks. [Final closure](STARTUP_PERFORMANCE_CLOSURE.md) supersedes pending acceptance/FULL statements in historical checkpoints: Android FULL #1443 at bf6272bc, CMP FULL #1181 and QUICK #649 at 5a9bbadb succeeded. Windows-only delta between the runtime SHAs; no claim that Android FULL ran on the latter SHA. No repeat APK suite; owner requests merge preparation and proceeding without waiting for post-merge FULL. No new runtime changes here. Review and fixture corrections retain integrity admission, evidence and all migration/restore guards.
