# S1B.2 verified dashboard finance cache

[Draft PR #215](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215) · [Task](STARTUP_PERFORMANCE_S1B2_CODEX_TASK.md) · [Owner decisions](STARTUP_PERFORMANCE_DEFERRED_AUDIT.md)

## Compatibility

Migration `32.sqm` adds the dashboard cache to schema v33. The v31 → v32 migration is unchanged. Before running upgrade DDL, the shared verifier requires the corrected v32 fingerprint from `8ed6a3ea`. The intermediate fingerprint from `4494e0a6` is rejected through the existing schema verification path. Installed and portable restore support still starts at v27. Full startup, migration, backup and restore audits stay enabled.

## Admission and invalidation

- The dashboard uses the existing approved-only exact project projection. This preserves missing-workflow detection, approved consolidated coverage, currency totals and overflow handling. Project details, registry, document reads, exports and writes retain their exact validation paths.
- The encrypted database stores one complete currency map per project. A canonical empty map represents a verified empty project. An unavailable project publishes no success row. The record binds the canonical data and its checksum to database identity, restore epoch, project UUID/ID, global finance and project generations, and the policy version. A matching row with an invalid type, encoding or checksum is rebuilt from the sources. Up to 128 verified project maps are also retained in session RAM.
- SQLDelight listeners include the shared issuer asset and snapshot tables. Android's restore-gated driver and the desktop business driver also signal direct SQL commits. The callback runs after commit of a SQLDelight transaction, with autocommit statements signaled on success. These signals prompt a scope reread. They do not establish freshness. An external SQLite process produces no in-process notifications. The next subscription or supported wakeup rereads the durable stamps, assuming the database's triggers were in force during those edits.
- Refresh is driven by visible dashboard subscriptions. A session mutex prevents overlapping computations. Refresh yields and releases its read lease between projects. Each refreshed project reads exact sources in one coherent transaction and claims the writer lock to compare stamps before saving. A final short transaction compares the active-project set and stamps against the complete prepared result before aggregating with checked addition. Retries caused by concurrent changes are bounded.
- Current collectors keep the last complete display while work is pending. Validation or refresh failure clears it. A new collector must pass admission before receiving a value. Closing the session clears RAM and prevents late publication. A restored database rotates its epoch under the existing recovery gate, so imported cache rows are eligible for recomputation on first access.
- The v33 room activity trigger uses the existing measurement index for a conservative global fallback if an estimate references a room in another project. `EXPLAIN QUERY PLAN` showed that the two branches of `approvedFinance` scanned the consolidated tables for a single project on v32. The v33 project indexes give both branches indexed access without changing their predicates.

The longest cold unit is one project's current approved projection. These checks establish the work avoided on cache hits and the transaction boundaries. Device latency and large-project cold refresh remain measurement questions.

## Verification

```bash
gradle --offline --no-daemon --max-workers=2 --continue \
  :shared:verifySqlDelightMigration :shared:jvmTest \
  --tests '*DashboardFinanceCacheTest' --tests '*AuditGenerationTest' \
  --tests '*ObjectsClientsStoreTest' --tests '*DashboardStoreTest' \
  --tests '*ConsolidatedEstimateRepositoryTest' --tests '*ProjectQuoteMetadataTest' \
  --tests '*CalendarMigrationTest' --tests '*QuickCalculatorStoreTest' \
  :shared:compileCommonMainKotlinMetadata :desktopApp:compileKotlin \
  :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin
python3 -B -m unittest discover -s ci/tests
```

SQLDelight migration verification passed. Of 52 selected JVM tests, 50 passed and two existing historical or Windows-specific calendar cases were skipped. All seven cache tests passed, including exact-read counts on warm RAM and durable reopen, post-commit and rollback handling, quiet display, stale publication and final active-set admission. The migration tests covered populated corrected v32, upgrade rollback and rejection of the obsolete v32. All 57 CI policy tests passed.

Common Kotlin metadata, desktop JVM, the Android debug app and Android instrumentation sources compiled successfully on Linux with Gradle 9.7.0 and JDK 21. Android instrumentation, native Windows SQLCipher and iOS simulator tests were outside this local execution.

## Acceptance and integration follow-ups (08.12.2026)

Owner confirmed tests; independently verified QUICK #592, run 48028638036 attempt 2, completed/success at exact runtime 0f9ede2e96efb3b40ac45f1a4348562df8d08833, all five jobs successful. S1B.2 accepted at independent review/QUICK scope only, no native physical/FULL acceptance. Runtime schema v33/floor27, full startup audit ON. Review follow-ups carried into S1B.3: one shared coordinator with opportunistic hidden-dashboard refresh and visible priority, bounded work for large projects, explicit invalidation upon confirmed integrity failure without generation change, actual cached consolidated contribution regression. No separate correction/physical cycle. See [review comment](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215#issuecomment-7512842118) and [S1B.3 task](STARTUP_PERFORMANCE_S1B3_CODEX_TASK.md).
