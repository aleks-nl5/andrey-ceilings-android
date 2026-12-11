## CURRENT — Branding C candidate (10.12.2026)

[Draft PR #221](https://github.com/aleks-nl5/andrey-ceilings-android/pull/221) coordinates the identity change to `com.libellaro.app` before Firebase. The branch requires independent review and signed cross-ID restore acceptance on phone and tablet. Repository rename follows owner integration. See the [technical review and transfer plan](BRANDING_C_TECHNICAL_RENAME.md).

## CURRENT — P11B accepted; owner merge preparation (10.12.2026)

Owner physically accepted all 23 targeted checks (21/23 on 55916c83, both remaining checks subsequently passed on 67ff06a1); final APK on runtime `ccb72c8dd914446be7055faa899c848b0cb139a8` works and rejected OEM shortcut is absent. Earlier E2E 19/21 failures resolved: individual quote discount/layout/calculation and duplicate PDF area/quantity presentation; no separate PDF preview/share/print defect was reported. Aggregate Xiaomi 12X / Redmi Pad 2 Pro receipt; exact final APK number and per-device matrix not supplied. All three exact-runtime CI runs independently verified SUCCESS: [QUICK #683](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48617754817) 5/5, [Android FULL #1449](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48623519082) 3/3 (instrumentation gate and signed release recovery succeeded, retry skipped), [CMP FULL #1187](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48623566282) 4/4 (Windows/JVM/SQLCipher and iOS Simulator SQLCipher; native jobs succeeded). Risk-oriented ChatGPT self-review of complete 51-file PR diff found no additional blocking defect; not independent second-agent review. Libellaro 0.6.9, Android-first KMP/CMP, Nav3, SQLDelight/SQLCipher/WAL schema35/floor27.

Accepted scope: reminder channel provisioning without resetting importance/settings; explicit sequential notification/exact/channel permissions, refusal stops and retry/settings recovery; text-only Xiaomi/Redmi/POCO background-autostart guidance, no OEM shortcut or automatic system changes; isolated periodic/background automatic backup admission, cancellation and publication; contextual folder/password prerequisites; truthful storage/schema/header diagnostics; currency day/month/time layout; unavailable-calendar vs real conflict; individual discount layout, quantity/area PDF/calculator deduplication; adaptive time picker and settings alignment/reset; smooth price Back retirement; bounded QUICK coverage additions. Preserve AlarmManager/WorkManager, channel importance, encryption, finance math, frozen history, schema, version and Nav3 motion. Tablet reminder succeeded after enabling OEM autostart with default battery policy, not proof of long idle or force-stop delivery.

[PR #218](https://github.com/aleks-nl5/andrey-ceilings-android/pull/218), branch feat/p11b-stabilization, remains Draft pending owner Ready/merge. Tracker #138 remains open pending owner integration review. Current main `78ce7fbe37879adbc30fb5f45ed722cf31b94d80` includes merged technical signing PR #219 (fix stale Windows job name and regression test), no runtime overlap with #218. This successor changes documentation only; do not misattribute exact runtime FULL/QUICK to new documentation SHA; retain normal automatic QUICK/post-merge FULL, no manual repeat FULL solely for docs. Owner alone merges; verify actual main and tracker after merge. Next planned stage branding #171, then Firebase #174/distribution and remaining approved release stages; implementation requires separate authorization. Optional first-run setup #212, final historical DB cleanup/reset/demo/App Lock, R8 G, #193 final performance control, #191 security/dependencies/licenses/SBOM, final Android API30–latest/16 KiB matrix remain separate. Earlier pending/failed statements are historical where superseded.

## CURRENT — P11B physical follow-up and first-run scope split (10.12.2026)

Draft PR #218 / #138 continues: exact tested runtime 5b83096b, QUICK #677 green, signed APK #854, owner E2E 19/21; eight correction groups pending (see [P11B plan](P11B_STABILIZATION_PLAN.md)). Reminder delivery worked on HyperOS 3 tablet after enabling background autostart with default battery policy; no scheduler rewrite. Owner approves P11B guided reminder permissions and OEM troubleshooting, but optional first-run setup (notification consent, SAF folder selection, contextual manufacturer guidance and Skip/Later) belongs to pre-release in-app Help #212, before R8 G, not current P11B. See [Help plan](PRODUCT_SHOWCASE_HELP_PLAN.md). No broad filesystem permissions, forced battery exemption, automatic startup prompt cascade or compulsory onboarding. Remaining release sequencing, separate R8, #193 control, #191 security/dependencies/licenses/SBOM, final Android API30–latest/16 KiB matrix unchanged. Documentation-only; no new runtime/verification claim or authorization for later stages.

## CURRENT — Startup & Performance accepted; next Adaptive UI (09.12.2026)

## CURRENT — G: R8 roadmap placement approved (10.12.2026)

10.12.2026 — Owner approved adding R8 to the roadmap and delegated sequencing. Schedule separate G — Android R8 & release hardening after all APK-changing functional stages (P11B, branding, Firebase/distribution integration, final historical DB cleanup, reset/demo, App Lock and in-app Help), before bounded #193 performance control, #191 final security/quality audit and the sequential final signed APK API30–latest/16 KiB matrix. External showcase assets may be finalized against RC. Do not mix G with P11B or implement it now; begin with a dependency/reflection/JNI and build/signing audit when reached. See R8_RELEASE_HARDENING_PLAN.md for scope and acceptance. Earlier statements that G is unapproved are superseded for roadmap inclusion; implementation remains a separate stage with owner-controlled final checks/merge. No runtime, Gradle, CI, schema, version or release changes in this planning checkpoint.

## CURRENT — Adaptive UI merged; P11B initial stabilization audit (10.12.2026)

10.12.2026 — Owner merged Adaptive UI PR #217; GitHub confirms #216 closed, main `6845a5a12c47426c54ae7680b3171a00114fdc78`, Libellaro 0.6.9/schema35/floor27. Accepted runtime ef387fda, QUICK #670 / Android FULL #1446 / CMP FULL #1184 green before merge; owner confirmed Predictive Back. Post-merge [Android FULL #1447](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48500273497), [CMP FULL #1185](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48500273567) and [Objects Contract #14](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48500273534) in progress at inspection. Owner explicitly requests continuation without waiting; retain normal CI, inspect results before attributing or accepting any regression. Next P11B under #138 (decisions 18–25, later roadmap supersedes old sequencing/schema numbers); initial static inventory and scope in [P11B stabilization plan](P11B_STABILIZATION_PLAN.md). One branch feat/p11b-stabilization, one future implementation Draft PR; no extra docs-only PR or manually dispatched CI. Initial planning only, no runtime modifications or new test results claimed. No speculative scheduler rewrite or expanded historical migrations; preserve 300ms Nav3, adaptive UX, financial/PDF correctness, startup and database protection. Existing diagnostics/error UX audit only; #30–34/Firebase, branding, reset/demo, App Lock, R8/G, #193 final control, #191, final release/API matrix and #212 remain separate. Heads-up notification channel decision remains open; no channel reset or default change without owner approval. Do not mark Ready, merge, close #138 or dispatch FULL autonomously. Earlier CURRENT entries historical where inconsistent.

A–F implemented and physically accepted in #214 / PR #215. Runtime Libellaro 0.6.8/schema35/floor27; final Android FULL #1443 at bf6272bc, CMP FULL #1181 and QUICK #649 at 5a9bbadb all successful. The latter delta is Windows-only cursor/test; [closure evidence](STARTUP_PERFORMANCE_CLOSURE.md). Owner requests prepare merge, proceed after actual merge without waiting for post-merge FULL. No claim of merged state before owner action. Next Adaptive UI: all 19 decisions already agreed, one Draft PR, Android-first, separate implementation authorization; include two requested estimate-display fixes and Amount due label wrapping (see [Adaptive UI](ADAPTIVE_UI_DECISIONS.md)). Then P11B, branding #171, Firebase #174/distribution and remaining approved functional/release stages; #212 pre-release help/showcase, historical test-schema cleanup, bounded #193 final performance control, #191, sequential Android API30–latest stable and 16 KiB matrix, stable release. Preserve previously agreed sequencing constraints; no new exact ordering for #212, reset/demo, app lock or R8. G (R8 & release hardening) proposed separate stage, not yet authorized; do not silently insert it into implementation. Public-data upgrade protections mandatory before first applicable public migration as recorded in DB policy. No runtime or CI changes in closure; older CURRENT entries below are historical.

## HISTORICAL — S1B.1 test-schema migration scope (08.12.2026)

Owner clarification (08.12.2026): all currently deployed databases are disposable pre-release test data. Decisions 05/06/09 on additional protected pre-upgrade snapshot, post-commit rollback/recovery and dedicated storage admission are mandatory before distributing the first schema-changing update to a public/user-data baseline (or any earlier deployment containing real non-disposable user data), not a prerequisite to current test-only schema changes or initial fresh-install public baseline. Preserve existing transactional migration, schema/content verification, encryption/WAL, backup/restore and fail-closed behavior; no destructive reset, no removal of supported paths during S1B, no production protection bypass. Record and implement the deferred protection with the first applicable migration before distribution. Existing historical test-schema cleanup/final audit and fresh-init/current backup-restore proof remain unchanged. Resume #214 / Draft PR #215 via [S1B.1 revised task](STARTUP_PERFORMANCE_S1B1_CODEX_TASK.md), v32 generation foundations. [Deferred public-upgrade protection](STARTUP_PERFORMANCE_MIGRATION_GATE_CODEX_TASK.md) is no longer an active prerequisite. See [canonical policy](DB_MIGRATION_RELEASE_POLICY.md) and [handover](PROJECT_HANDOVER.md). Runtime v31/floor27, no new runtime changes or FULL/Ready/merge.

## HISTORICAL — Startup & Performance physical baseline preparation (07.12.2026)

Libellaro 0.6.7, Android-first KMP/CMP, SQLDelight/SQLCipher/WAL schema31/floor27. Main `65281dce143258f2e11afcf93a80cf84081e8f7b`; N3 #211 and planning PR #213 merged, #210 closed, #212 open for later implementation. N3 postmerge Android #1438 and Objects Contract #12 passed. CMP #1175 Windows passed; Apple cancelled without runner/steps, receipt failed; owner reports debug rerun after runner unavailability, API latest startup_failure with no second-attempt jobs. Later main Android #1439 and CMP #1176 4/4 succeeded on documentation-only successor; no #1175 rerun needed. No regression inferred from runner failure.

Active [#214 / Draft PR #215](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215), `feat/startup-performance`. Read 15 decisions, docs/STARTUP_PERFORMANCE_CODEX_HANDOFF.md, docs/STARTUP_PERFORMANCE_BASELINE.md and docs/STARTUP_PERFORMANCE_HUD.md. Codex baseline-only `b20b8df3113d120932e1adececc621a64a448cf5`: static inventory, Python ADB collector and synthetic workload; 57 CI policy tests and mock collector checks reported, QUICK #564 success. No optimization or physical results. Cloud device/KVM unavailable; owner currently wants no-PC measurement.

Owner explicitly requested assistant implementation without Codex. PERF v1 implemented in 39296284, isolation corrected 8edafe0d, workflow-only trigger correction `2b84b7dd66853a74fb11acd74a70a9181a8cff34`. Isolated opt-in non-debuggable release package com.andreyceilings.app.perf, label Libellaro PERF, ephemeral test signature, no production secrets or shared app DB. Activity-relative startup marks, scoped DB phase durations, root attempts/acceptance/frame proxy, explicit Start/Stop window FrameMetrics bins, process CPU time, PSS samples ~5s and refresh endpoints, local copyable report. No real TTID/TTFD, compositor FPS or precise peak/leak claims. New detailed instrumentation disabled in normal build; verify compilation/isolation before acceptance. No performance optimization yet.

GitHub Actions launch problems: signer #702 queued without jobs, #703 startup_failure; unrelated to isolated PERF. New workflow absent from main, manual dispatch unavailable there. Branch-only push retrigger registered [PERF APK #1](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47906467076) on `2b84b7dd66853a74fb11acd74a70a9181a8cff34`; exact-source checkout/setup succeeded, assembleRelease in progress at checkpoint; signature/identity and artifact pending. [QUICK #565](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47906482559) queued at observation; a docs-only follow-up may supersede QUICK, not this independent diagnostic run. No verified APK link yet. Do not use ordinary signer for PERF.

NEXT: inspect PERF #1 build, identity com.andreyceilings.app.perf, non-debuggable release, v3 signature, SHA receipt and actual artifact. Fix only confirmed build issues if needed. Provide owner link and brief physical smoke/initial baseline on Xiaomi 12X, Redmi Pad 2 Pro, Redmi Note 9 Pro as available: synthetic fixture only, no personal data, three cold starts (force stop not clear), PERF copy startup report; Start → repeat comparable workflow → Dashboard idle ~30s → STOP/copy. Record device, actual APK source, fixture/conditions, unavailable metrics; manual runs approximate. Preserve synthetic backup if test signature changes. No ADB requirement for initial manual baseline; standard tooling later for TTID/TTFD/profiles. Do not begin evidence-dependent tuning before baseline. No autonomous FULL, Ready, merge, issue closure or later stages. Remove temporary branch push trigger before final integration. This checkpoint is docs-only, not a new APK source. Earlier CURRENT sections historical.

## HISTORICAL — Startup & Performance authorized; handoff #214 (07.12.2026)

N3 #211 merged at 633ab43c, #210 closed; #213 Product Showcase & Help planning merged at `65281dce143258f2e11afcf93a80cf84081e8f7b`, #212 remains open. Next stage [#214](https://github.com/aleks-nl5/andrey-ceilings-android/issues/214), branch `feat/startup-performance`, one Draft PR. Owner requested continuation. Read docs/STARTUP_PERFORMANCE_DECISIONS.md (15 binding decisions) and docs/STARTUP_PERFORMANCE_CODEX_HANDOFF.md. Principal #193 optimization here, #193 remains later bounded control; no Adaptive UI, P11B, branding/Firebase, DB floor cleanup or #212 implementation now. Android-first, 0.6.7, SQLCipher/WAL schema31/floor27; preserve security and accepted Nav3 motion. Establish before evidence before tuning; safe root navigation independent of DB readiness, bounded measured optimization, Baseline/Startup Profiles and separate manual Performance CI. No fabricated metrics or arbitrary performance gates. Physical baseline/after on Xiaomi 12X, Redmi Pad 2 Pro and Redmi Note 9 Pro (owner; verify device/API). At handoff N3 postmerge Contract #12 success, Android #1438 running and CMP #1175 queued; inspect results before runtime changes. No local execution or runtime changes in this docs handoff; no autonomous FULL/Ready/merge. Earlier CURRENT sections historical.

## HISTORICAL — N3 merged; Product Showcase & Help planning reconciled (07.12.2026)

N3 PR #211 merged by owner at `633ab43c4a7298f3000233099cb809908f123b25`; issue #210 verified closed. Navigation 3 migration N0–N3 complete. Accepted runtime `fc245b85d2a89de0e31cc07d84501a08dc5d53ad`, QUICK #559, trusted signer #695 (v3), owner physical 10/10 on Xiaomi 12X and Redmi Pad 2 Pro, Android FULL #1437 3/3 and CMP FULL #1174 4/4 exact SHA/deep receipts. See historical final acceptance below and docs/NAV3_N3_CLEANUP.md. Post-merge Android #1438 running, CMP #1175 and Objects Contract #12 queued at this checkpoint; separate evidence, not yet accepted. External calendar availability remains separately unconfirmed and #1433 cause unexplained. Libellaro 0.6.7; Android-first KMP/CMP; SQLDelight/SQLCipher/WAL schema v31/floor v27.

Owner requested reconciliation of [Product Showcase & Help #212](https://github.com/aleks-nl5/andrey-ceilings-android/issues/212) after N3. Canonical [plan](PRODUCT_SHOWCASE_HELP_PLAN.md): optional offline localized in-app quick start/task help and safe synthetic demo workflow; responsive pre-install website, clickable screenshot simulation, real phone/tablet screenshots, generated sample PDFs, optional captioned short clips and 2–4 page quick reference, verified download/update links and privacy policy. No forced onboarding/account/backend/mandatory analytics. Static hosting preferred; GitHub Pages candidate only, verify private-repo constraints. Separate pre-release stage after Adaptive UI/branding, coordinate demo-data, App Lock and distribution readiness; final media on RC. Exact sequencing/hosting/optional media implementation deferred. #212 remains open for implementation, not closed by this planning PR.

Next runtime stage Startup & Performance (15 owner decisions), then Adaptive UI (19), P11B, branding, Firebase and remaining approved release stages; #212 before stable release. Reconciliation only; no runtime/CI changes, no automatic FULL/Ready/merge or issue closure. Separate authorization before implementation. Prior CURRENT entries are historical where inconsistent.

## HISTORICAL — N3 accepted; owner integration pending (07.12.2026)

Libellaro 0.6.7; Android-first KMP/CMP; SQLDelight/SQLCipher/WAL schema v31/floor v27. N3 [#210 / PR #211](https://github.com/aleks-nl5/andrey-ceilings-android/pull/211), branch `feat/nav3-n3-cleanup`, base `a3abb368d1d5b579f8ef008dc8eb9b29a587b703`. Accepted runtime `fc245b85d2a89de0e31cc07d84501a08dc5d53ad`: independent review found only P3.1, corrected by restoring lightweight preview-context identity in BackRequest (no captured layers). QUICK #559 passed; trusted signer #695 exact source, v3 verified, artifact 16033147585. Owner physical checklist 10/10 after focused confirmation on Xiaomi 12X and Redmi Pad 2 Pro; new unsaved measurement ordinary Back is intended, clean saved editor predictive when eligible. Android FULL #1437 (47877496306) 3/3 and CMP FULL #1174 (47877601433) 4/4 passed; scoped receipt logs verified exact SHA and deep success. N2 post-merge #1435/#1172/Contract #10 passed before cleanup. N3 Contract #11 2/2 (four Android API35 tests) applies to earlier c5cdcd90, not final SHA. See docs/NAV3_N3_CLEANUP.md. Earlier #1433 cause and external calendar availability remain unconfirmed; not new N3 failures. No schema/version/dependency changes.

Owner requested merge preparation; documentation-only checkpoint after accepted runtime, not a new tested runtime SHA. Owner Ready/merge only; #210 closes on merge. Do not repeat FULL or physical suite solely for these docs edits; distinguish post-merge CI. After merge, reconcile separately approved Product Showcase & Help [#212](https://github.com/aleks-nl5/andrey-ceilings-android/issues/212), docs branch `docs/product-showcase-help` at ae31cda9, retaining current evidence. Next runtime stage Startup & Performance (15 decisions), then Adaptive UI (19), P11B, branding and remaining approved release roadmap. Separate implementation authorization. All older CURRENT sections are historical where inconsistent.

## HISTORICAL — N3 handoff; N2 and roadmap merged (06.12.2026)

N2 #208 and roadmap #209 merged; main at handoff `a3abb368d1d5b579f8ef008dc8eb9b29a587b703`. N2 issue #207 closed; exact final candidate b5fba565 QUICK #553, signer #685, Android FULL #1434, CMP FULL #1171 passed; owner initial 19/20 (external calendar unconfirmed), focused final 7/7. Post-merge #1435/#1172/Contract #10 in progress at preparation; verify before rollback deletion. N3 [#210](https://github.com/aleks-nl5/andrey-ceilings-android/issues/210), branch `feat/nav3-n3-cleanup`. Read the binding docs/NAV3_N3_CODEX_HANDOFF.md and six owner decisions. Only N3 scope: remove confirmed obsolete Android rollback, captured-layer motion and experiments; keep authoritative route state, ordinary Back, existing guards and 300ms motion, shared target compatibility. No other stage, schema/version/dependency changes, automatic FULL/Ready/merge or issue closure. Assistant prepares, Codex implements, independent assistant review and owner device acceptance follow. This is docs-only handoff, not implementation or new test evidence. Earlier CURRENT sections are historical where inconsistent.

## HISTORICAL — N2 merged; roadmap decisions reconciled (06.12.2026)

Libellaro 0.6.7; Android-first KMP/CMP; SQLDelight/SQLCipher/WAL schema v31/floor v27. N2 [PR #208](https://github.com/aleks-nl5/andrey-ceilings-android/pull/208) merged by owner at `8279aae0a5ed5b1203c64f813f049be1f08a0a22`; issue #207 closed. Exact runtime candidate `b5fba565ee76ae4871ee8fe7b7787b170a093421`: QUICK #553 5/5, signer #685, [Android FULL #1434](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47707423249) 3/3 and [CMP FULL #1171](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47707450864) 4/4 SUCCESS. Both final receipts verified FULL/deep and expected/actual SHA match. Owner initial physical 19/20 at 769092a1 (external calendar availability unconfirmed, not failed); final focused P3.1 7/7 on Xiaomi 12X and Redmi Pad 2 Pro; final focused independent review no new blocking findings. Main #1433 earlier failure remains unexplained; do not claim flake proven. Post-merge CI separate from exact feature evidence.

**90 approved roadmap decisions (44 earlier + 46 additional); 30 earlier Firebase decisions separate, total Firebase 34 including four counted in the 90.** Canonical contracts: N3 (6), Startup & Performance (15), Adaptive UI (19), DB migration release policy (10), reset/demo (10), App Lock (11), branding (9), Firebase additions (4), audit (5), post-release (1). See docs/NAV3_N3_DECISIONS.md, docs/STARTUP_PERFORMANCE_DECISIONS.md, docs/ADAPTIVE_UI_DECISIONS.md, docs/DB_MIGRATION_RELEASE_POLICY.md, docs/RESET_AND_DEMO_DATA_PLAN.md, docs/APP_LOCK_DECISIONS.md, docs/BRANDING_RELEASE_DECISIONS.md, docs/FIREBASE_DISTRIBUTION_PLAN.md and docs/SECURITY_QUALITY_AUDIT.md.

Current sequence: N2 (merged) → N3 → Startup & Performance → Adaptive UI → P11B → branding #171 → Firebase #174 F0–F6 → final DB cleanup, reset/demo and App Lock (relative sequencing of these new stages to be resolved, all before final audit) → bounded #193 performance control → #191 final audit → final sequential Android API30–latest stable and 16KiB release matrix → owner-authorized stable release. Closed testing and feedback before stable release; coordinate beta/RC timing with completion of data/lock scope. Main #193 optimization moved to Startup & Performance. P11B remains previously approved: confirmed bugs, reminder/backup/restore physical verification, E2E and test audit. Preserve Android-first, shared Windows/iOS checks, no native acceptance until Android stable. No speculative refactoring, endless tests or mandatory external analytics. Separate approval before each implementation stage. Branding: existing PDF logo AND text unchanged, default ON, optional off; final package com.libellaro.app before Firebase; repo rename after branding integration. Public release channel not yet selected; Obtainium and other alternatives to evaluate, shared compatible signing and monotonic version codes.

Planning decisions reconciled with merged N2 in this documentation-only branch. Next: owner merges the docs PR; then prepare one N3 Draft PR for Codex from reconciled main. N3 implementation requires separate owner authorization. No automatic FULL dispatch or main write. Earlier CURRENT and tentative statements below are historical where inconsistent.

## Additional owner request — full clearing and demonstration data (06.12.2026)

## CURRENT — N2 physical feedback; peer Crossfade retest pending (06.12.2026)

- Libellaro 0.6.7; Android-first KMP/CMP; SQLDelight/SQLCipher/WAL schema v31/floor v27. Main 41ee315f; N2 #207 / [Draft PR #208](https://github.com/aleks-nl5/andrey-ceilings-android/pull/208), branch feat/nav3-n2-route-parity. Latest runtime candidate **b5fba565ee76ae4871ee8fe7b7787b170a093421**; [QUICK #553](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47705343539) IN_PROGRESS at checkpoint, no signed APK or physical acceptance verified for this source yet. Check actual head and exact-source CI/signature before testing.
- Codex N2 implementation 65a6fcca: 129 local JVM tests reported; QUICK #550 5/5, Objects Navigation Contract #9 4/4 (earlier source only), signer #681. Typed projected routes from authoritative AppNavigationState, live Settings parents, linked returns, quick create, registry/exact quote revisions and existing native modal/dirty/session/IME/restore guards. Independent review recorded in [N2 review](https://github.com/aleks-nl5/andrey-ceilings-android/blob/b5fba565ee76ae4871ee8fe7b7787b170a093421/docs/NAV3_N2_REVIEW.md).
- P2.1: 769092a1 fixes external calendar availability in project-scoped/search views; eligible inactive global preview cache-only. Focused policy regression added. QUICK #551 and signer #682 succeeded. [Owner receipt](https://github.com/aleks-nl5/andrey-ceilings-android/pull/208#issuecomment-7465318799): APK #682 / 769092a1, Xiaomi 12X and Redmi Pad 2 Pro, **19/20 checklist** (Settings 4/4, measurements/quick creation 5/5, search/quotes 5/5, calendar 2/3, animation/general checklist 3/3); external availability unconfirmed, not failed. Separate reported defect: leaving Calculator flashes/appears to lack animation; not unconditional acceptance.
- P3.1 first attempt 9055bd78 (common graphics-layer capture), QUICK #552 / signer #683 successful; owner retested and reported no change, run 47701320516. Superseded, not accepted. Latest b5fba565 replaces default Android peer captured-layer motion with stock NavDisplay fade-in/fade-out 300ms, retaining Calculator root rendering with foreground/session/generation checks on draft mutations, modal/Back, focus and export completion. Reuses existing session, no extra observer. Legacy capture remains rollback-only. Nested Shared Axis X 24dp RTL / 300ms and predictive physical-edge 25% shift, scale .965, final 100ms fade retained. This is a proposed fix pending CI and real device verification, not proof of visual correctness.
- NEXT: inspect QUICK #553 and trusted signed source; owner targeted physical retest on both devices: Calculator to/from Dashboard, Objects, Calendar, Settings; rapid switches, stable chrome/FAB, both themes, quick measurement return and nested Settings/Prices smoke; check calculator values/scroll, no stale dialogs/export/focus. Do not repeat all 20 checks unless relevant new regression. If still faulty, inspect actual animation/entry lifecycle and obtain targeted evidence rather than speculative changes. External availability remains unconfirmed. Final review and exact-head Android/CMP FULL with explicit owner authorization after physical acceptance; no autonomous FULL, Ready, merge, issue closure or N3.
- Price catalog already adapts at available width >=760dp (table, explicit edit/delete, no swipe) before N2; not a regression. Keep for later Adaptive UI. Planning decisions: 19 Adaptive UI in main; 15 Startup & Performance, 10 optimization/DB release decisions, reset/demo requests on isolated docs branch. Reconcile this branch after N2 without losing newer evidence. No new runtime or CI changes in this docs-only checkpoint; N2 HEAD unchanged. Earlier CURRENT headings below are historical where inconsistent.


- [Reset and demo data plan](RESET_AND_DEMO_DATA_PLAN.md): explicit Settings actions for full clearing with countdown and confirmation, and loading test/demo data. Existing demo content is only the price list (owner clarification). Curated fictional clients, objects, ceilings and related records to be prepared upon separate owner request before release. No automatic clearing or overwrite. Exact deletion/preservation scope, countdown duration, placement and behavior with occupied DB remain to be agreed. Schedule before final audit #191 and final APK evidence; no implementation now, no changes to main/N2 or CI. Reconcile this documentation branch after N2 without overwriting newer evidence.

## Additional owner decisions — optimization alignment and release DB policy (06.12.2026)

- **10/10 additional decisions approved**: [canonical policy](DB_MIGRATION_RELEASE_POLICY.md). Principal #193 optimization scope moves into Startup & Performance; later #193 is a bounded pre-release control/regression pass. Historical test DB cleanup after functional stages, before #191. Preserve final schema number as first public stable floor; support all published stable schemas and forward backup migrations, reject unsupported newer schemas without changing current DB, no downgrade. Parameterized migration tests on schema changes, no redundant routine historical matrix; retain correctness/security tests. Temporary protected pre-migration backup, safe recovery/controlled retry, real progress phases for long migrations, dynamic storage preflight and ENOSPC handling. Never automatically delete/reset unsupported test or user DBs.
- Planning only; exact baseline schema, backup/recovery integration, test selection and implementation remain to be verified/authorized at the relevant stage. This docs-only branch does not alter main or N2 #208; reconcile after N2, retaining newer evidence. Earlier separate full #193 scope and tentative DB cleanup details are superseded where inconsistent.

## CURRENT — Startup & Performance decisions approved; N2 active (06.12.2026)

- **15/15 Startup & Performance decisions approved**, canonical [owner decisions](STARTUP_PERFORMANCE_DECISIONS.md). Comprehensive evidence-led optimization after N3 and before Adaptive UI (19/19 decisions already in main). Safe navigation during DB open; prioritized lazy loading/selective prefetch; session RAM-only cache; bounded coroutines; Baseline + Startup Profiles; adaptive memory; measured DB/UI/background optimization without security or correctness concessions; standard tooling plus test-only diagnostics; before/after comparisons; separate manual Performance CI; one implementation Draft PR; physical acceptance Xiaomi 12X, Redmi Pad 2 Pro, Redmi Note 9 Pro. Android-first, existing Windows/iOS compatibility; full release matrix later.
- Current N2 #207 / Draft PR #208, branch `feat/nav3-n2-route-parity`, based on main `41ee315f`; observed N2 HEAD `65a6fcca` (not acceptance evidence). Owner requested parallel documentation only without interfering with Codex. This isolated branch is based on main; no N2 or main ref changes, code changes or manual CI dispatch. Reconcile this checkpoint into main after N2 integration, retaining newer N2/N3 evidence; do not start Startup & Performance runtime until N3 is complete and owner authorizes implementation.
- Earlier statement that Startup & Performance scope is awaiting agreement is superseded; implementation authorization remains separate. Current order N2 → N3 → Startup & Performance → Adaptive UI → P11B → branding/Firebase → remaining optimization/DB cleanup/security audit/release matrix. Historical records retained.

## HISTORICAL — N1 merged; N2 authorized; Adaptive UI decisions integrated (06.12.2026)

- Libellaro 0.6.7; KMP/CMP Android-first; SQLDelight/SQLCipher/WAL schema v31/floor v27. N1 #206 merged by owner at `e2a9171e439db609464f398e04b7e3c4f743117b`. Exact feature `82f1e22d8666b8fec0412ff233f52e96ee4651dc`: [Android FULL #1431](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47687154766) 3/3 SUCCESS; [CMP FULL #1168](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47687184031) 4/4 SUCCESS. Owner physical acceptance 20/20 at 08d083fe and focused predictive refinement at 21b132e8; QUICK #545/signing #671 on earlier source; QUICK #547 cancelled. Owner explicitly proceeds without waiting for post-merge Android #1432/CMP #1169/Objects Contract #8; results pending at observation. Do not equate older physical/QUICK results with exact-head evidence.
- Final motion: root Crossfade 300ms with stable global chrome; nested Shared Axis X 24dp RTL-aware/300ms; safe predictive physical-edge 25% viewport shift, scale 1→0.965, late fade, live parent and stock seek/settle. Corner rounding deferred. Replace legacy Settings predictive mechanism in N2.
- **19/19 Adaptive UI decisions approved and integrated** from isolated checkpoint `6a014c6b`. Canonical [owner decisions](ADAPTIVE_UI_DECISIONS.md); Android-first phone/tablet, existing Windows/iOS compatibility without physical acceptance for this phase, one later implementation stage/one Draft PR, separate authorization. Practical risk-based tests; wide calculator result LEFT/input RIGHT. No Adaptive UI runtime now.
- Next: N2 [#207](https://github.com/aleks-nl5/andrey-ceilings-android/issues/207), one Draft PR for Codex from reconciled main. Inventory and migrate remaining full-screen Android route families including Settings, linked returns, quick measurement, registry search, quote revision and calendar. Preserve one authoritative route state, exactly-once commands, session/generation/write/dirty/modal/IME/restore guards, existing compact UX and rollback. No independent new FULL dispatch, Ready, merge, issue closure or N3. N3 verification/cleanup; proposed Startup & Performance separately approved, Adaptive UI, P11B, branding #171, Firebase #174 F0–F6, #193 optimization, DB cleanup, #191 audit and release matrix/release. Historical sections below superseded where inconsistent.

## HISTORICAL — N1 owner acceptance; final integration gates pending (06.12.2026)

- Libellaro 0.6.7, KMP/CMP Android-first, SQLDelight/SQLCipher/WAL schema v31/floor v27. Main `1932adb6cbf14a3da064b4d3da0d374e9399c826` contains merged N0 #201 and swipe fix #204. Post-merge Android #1429 and CMP #1166 SUCCESS (run-level). N1 [#205](https://github.com/aleks-nl5/andrey-ceilings-android/issues/205) in [Draft PR #206](https://github.com/aleks-nl5/andrey-ceilings-android/pull/206), branch `feat/nav3-n1-foundation`.
- Codex implementation independently reviewed at c8f49c8c (QUICK #543 5/5, Contract #7 4/4, 9 real Android tests across Nav3/rollback/baseline verified, signer #665). Assistant fixes P2.1 registry callback incarnation and P3.2 guarded modal admission at 08d083fe; QUICK #544 SUCCESS. Owner physical checklist **20/20 PASS** at 08d083fe on Xiaomi 12X and Redmi Pad 2 Pro, including qualitative stability/scroll, chrome/FAB, guards, state restoration. P3.1 no observed degradation, no quantitative memory proof.
- Final runtime candidate `21b132e82c2bb868f2cedb9fddb4cc19ee82cd2a` refines only eligible Nav3 Predictive Back. Owner reports "Все ок рухаємось далі" after focused retest request; accept qualitative effect, no additional detailed device/SHA checklist inferred. [QUICK #545](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47680916411) 5/5 SUCCESS; actual filtered JVM task ran, includes Nav3 test classes; [trusted signer #671](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47682163129) verified v3 signature and exact source/FAST receipt in logs. Contract #7 evidence is earlier source, not final candidate. FULL not yet run on final N1 source.
- **Latest motion policy supersedes earlier 24dp predictive policy:** root/peer Crossfade 300ms, no translation/scale, stable global chrome; ordinary nested Shared Axis X fade + 24dp RTL slide, 300ms, no scale; eligible Nav3 predictive physical-edge 25% viewport-width shift, scale 1→0.965, late fade during final 100ms of 300ms transform, live parent, stock seek/cancel/settle, same spec on commit. Up-to-20dp corner rounding deferred pending verified public integration. No independent clock, bitmap parent or weakening guards. Legacy Settings bitmap predictive differs and excludes project-linked returns: N2 migration scope, not N1 defect. See [N1 evidence](https://github.com/aleks-nl5/andrey-ceilings-android/blob/21b132e82c2bb868f2cedb9fddb4cc19ee82cd2a/docs/NAV3_N1_FOUNDATION.md).
- Next: final exact-head integration checks (Android/CMP FULL with explicit owner authorization; targeted functional contract as appropriate), owner Ready/merge. Do not mark accepted runtime as merged, conflate docs-only HEAD with tested source, or automatically dispatch FULL/Ready/merge/close issue. No repeat 20-item APK suite for docs-only edits. After N1 merge, prepare N2 one Draft PR for Codex with logical commits: remaining route families including Settings, linked returns, quick measurement, registry search, quote revision, calendar, guards/state; preserve one authoritative route state and write owner. N3 verification/cleanup; proposed Startup & Performance separately approved, Adaptive UI, P11B, branding #171/Firebase #174 F0–F6, #193 optimization, historical DB cleanup, #191 audit, release matrix/release. No schema/version/dependency/CI policy changes. Earlier CURRENT sections historical when inconsistent.

## HISTORICAL — swipe fix accepted; N1/N2 decisions recorded (06.12.2026)

- Libellaro 0.6.7, Android-first KMP/CMP, SQLDelight/SQLCipher/WAL v31/floor v27. N0 #201 merged at main `79255131d5d98404b1b43cffd397b5d75556a36b`; canonical Objects → Project → Ceiling Nav3 default on Android, build rollback retained; HUD and rejected Single Dispatcher not integrated. Prior feature FULL #1427/#1164 successful; post-merge [Android #1428](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47658501943), [CMP #1165](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47658501902) and [Objects Contract #5](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47658501875) completed SUCCESS on main merge SHA (run-level verification).
- Separate swipe fix [#203](https://github.com/aleks-nl5/andrey-ceilings-android/issues/203), [Draft PR #204](https://github.com/aleks-nl5/andrey-ceilings-android/pull/204), branch `fix/card-swipe-direction-lock`: runtime `fd688760`, tested candidate `20297a3785a1a54d7d7a6c4f085ba00087a00761`. [QUICK #537](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47660952023) 5/5 SUCCESS; actual Gradle command includes CardSwipeDirectionLockTest and CardSwipeStateTest, shared JVM task ran successfully. [Trusted signer #656](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47661963930) SUCCESS, logs identify source #537 / candidate SHA. Owner reported APK works, ceiling forward/back preserved and six swipe checks PASS; installed APK SHA and device identities not explicitly supplied. Retain 1.7 direction ratio, platform touch slop, 56% reveal; no repeated physical smoke for docs-only edits. See [swipe contract](CARD_SWIPE_DIRECTION_LOCK.md). No claim of complete cross-platform pointer/runtime or all-API acceptance. Keep Draft pending explicit Ready authorization; owner merges. No autonomous FULL, Ready, merge or issue closure.
- **Owner-approved N1/N2 policy** ([decision](https://github.com/aleks-nl5/andrey-ceilings-android/pull/204#issuecomment-7459241317), [modals](https://github.com/aleks-nl5/andrey-ceilings-android/pull/204#issuecomment-7459277356)): peer/root sections Crossfade 300ms with no translation/scaling, stable global header and bottom navigation; nested Shared Axis X fade + 24dp RTL-aware slide, no scaling, 300ms forward/ordinary pop/predictive settle, system-controlled finger progress unchanged. Predictive Back for all eligible safe nested routes; blocked exits remain blocked or confirmed. Preserve dirty/save-in-flight/IME/modal/restore/session guards, correct preview identity, exactly-once navigation, one authoritative AppNavigationState and single active editor/write owner.
- N1 shared foundation; N2 route parity **one Draft PR/package**, logically separated commits, comprehensive acceptance after implementation. Prepare for future multi-pane Scenes without speculative abstractions or actual tablet redesign. Preserve modal presentation/animations in N1/N2; verify focus/state/dismissal/Back priority and guards. Do not blanket-convert local dialogs/menus/sheets to Nav3 routes; genuine full-screen destinations follow route policy. Adaptive UI separately unifies modal motion/sizing/positioning, reduced-motion and shared Motion System; proposed 200ms/scale not approved. N3 verification and cleanup before adaptive implementation.
- **New owner-reported cold-start UX issue / technical proposal (not yet implementation authorization):** while DB opens, navigation appears frozen. MainActivity already opens SQLCipher on Dispatchers.IO; AppRoot updateNavigation/navigateTo/openNested/canGoBack explicitly gate on databaseOpening. Distinguish safe UI navigation readiness from DB readiness, never mount null-session editors or admit writes, preserve restore/dirty/operation gates. Audit in N1/N2; proposed separate Startup & Performance stage after N3 before Adaptive UI: measure TTID/TTFD, first safe input, DB open/recovery/key/schema/query phases, main-thread work, cold/warm start and memory on representative devices/data; Macrobenchmark/Perfetto, Baseline/Startup Profiles and prioritized/lazy loading as evidence warrants. Investigate moving noncritical PDF/CSV cache pruning and startup work off critical path; no weakening SQLCipher/WAL/Keystore/schema/recovery. Start without persistent UI data cache; consider only if measured benefit, encrypted, read-only, session/revision/restore invalidation and no authority for writes/pricing. Closed UI is not proof background data cannot change. Targets discussed (not verified/guaranteed): TTID ~1s, TTFD ~2s, warm ~500ms, no DB-wait blocking safe navigation. Obtain explicit scope approval before implementation; no schema/dependency/version changes by default.
- NEXT: finalize #204 without repeating FULL; owner Ready approval and merge, then N1 planning/implementation on merged main. Pending 300ms/Crossfade not implemented; do not claim new docs HEAD has passed CI. Older CURRENT blocks below historical where inconsistent.

## HISTORICAL — N0 final integration checks; owner requests 300 ms transitions (06.12.2026)

- N0 accepted by owner (final APK #2 source 42143240, 5/5 PASS); final review P3.1/P3.2 remediated at **`6bf3c50ea1b67db1c7f099bb719f6d840cfc28d1`** on Draft PR #201, branch `spike/nav3-n0`, main `d39f267f1ce54168b15343dbc55d8f68fb3034d8`. Libellaro 0.6.7; KMP/CMP Android-first; SQLDelight/SQLCipher/WAL v31, floor v27. Final changes are CI/comment-only: focused contract available after main merge and via manual dispatch, isolated release APK manually dispatchable, stale experiment comments corrected; no runtime/dependency/animation changes. Diff-wide added-source reference scan completed; not an exhaustive repository-wide search.
- Exact tested feature SHA 6bf3c50e: [QUICK #533](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47650221864) 5/5 SUCCESS; [Objects Navigation Contract #4](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47650215793) 4/4 SUCCESS after retrying only Baseline (first failure Maven Central HTTP 429 on KSP 2.3.12 before instrumentation, no code change); [isolated APK #3](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47650215781) SUCCESS. Physical acceptance remains on APK #2 (code-equivalent apart from CI/comments/docs); no repeat HUD/APK smoke required for these nonruntime changes.
- Owner manually dispatched [Android FULL #1427](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47653358907) and [CMP FULL #1164](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47653381215) on exact feature SHA 6bf3c50e; both IN_PROGRESS at this checkpoint, classification jobs green. Verify actual jobs, receipts, source SHA and results before readiness. This commit is documentation-only, distinct from tested feature SHA; do not claim new HEAD has passed FULL. Do not interrupt existing runs or autonomously dispatch replacements, mark Ready or merge. Owner will merge after final gates and exact-source reconciliation.
- **New explicit owner motion request:** increase Nav3 transition duration from current **225 ms to 300 ms**. Record for the next implementation package after N0 integration, before broader migration acceptance (proposed N1 foundation). Do not alter currently running FULL candidate or claim 300 ms implemented/tested. Keep the approved Shared Axis X fade + 24dp RTL-aware slide, no scaling; use one duration for matching forward and ordinary pop / predictive settling transforms, while finger-driven predictive progress remains system-controlled. Verify perceived ordinary/predictive continuity on owner device and focused CI after the actual change. This is a duration adjustment, not authorization for unrelated motion redesign. Future centralized Libellaro Motion System (duration, distance, easing, RTL, reduced motion) remains planned for Adaptive UI.
- Next: verify current FULL → prepare PR #201 for owner merge → separate card swipe false activation fix (system touch slop, horizontal/vertical ratio 1.7, vertical priority, keep 56% action threshold) → N1 shared foundation including the pending 300 ms motion adjustment → N2 route parity → N3 verification and cleanup → Adaptive UI. Preserve authoritative AppNavigationState, typed keys, stock NavDisplay, public isolated visual dispatcher, guard/lifecycle/write ownership, build-time rollback `-PobjectsNavigationRollback=true`; default Nav3 only canonical Objects flow on PR until integration, other route families not yet migrated. No scope expansion or changes to schema/version/security. Earlier CURRENT sections below are historical where inconsistent.

## HISTORICAL — N0 accepted; bounded Nav3 integration and N1 next (06.12.2026)

- Libellaro 0.6.7; Android-first KMP/CMP; SQLDelight/SQLCipher/WAL schema v31/floor v27. P9/P10/P11A delivered. Main `d39f267f1ce54168b15343dbc55d8f68fb3034d8`; [draft PR #201](https://github.com/aleks-nl5/andrey-ceilings-android/pull/201), `spike/nav3-n0`. Owner explicitly accepted final isolated release APK #2 (runtime/build `42143240dea80a5793ece5a4aaf37e883a16da2b`): **5/5 PASS**, Objects → Project → Ceiling, ordinary and predictive Back, cancellation/repeat, dirty exit guard, scroll retention. N0 feasibility and bounded promotion smoke accepted; not a signed-production or all-API release acceptance. No FULL, Ready, merge, or release in this checkpoint.
- Exact required evidence at `ba2ba9306ce034fc0ca3313cc4d0a80b9b0531d0`: [QUICK #531](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47647554336) 5/5 SUCCESS; [Objects Navigation Contract #3](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47647549525) 4/4 SUCCESS. Independently checked job logs: two real API35 instrumentation tests per ordinary default, ordinary rollback, isolated legacy (six total), no failures; ordinary debug/release package com.andreyceilings.app, selected true/false flags, non-debuggable release and manifest Back callback verified; Desktop/iOS dependency resolution passed. [Isolated APK #2](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47646601794) 1/1 green, [artifact](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47646601794/artifacts/15986532766); tested libellaro-nav3-release-test.apk. Comparing APK source to verified head gives workflow-only change; this docs checkpoint changes no runtime. Historical Contract #2 stopped before instrumentation at brittle BuildConfig verification, corrected without weakening flags/identity checks.
- Selected implementation: one authoritative AppNavigationState, stable typed Nav3ObjectsKey, stock NavDisplay, public-API isolated visual dispatcher, guarded AppRoot. Shared Axis X fade+slide 225ms/24dp logical RTL, no scale; predictive only clean existing contour with cached parent, ordinary Back fallback and existing dirty/IME/overlay/session guards. Ordinary Android debug/release now enable OBJECTS_NAV3_ENABLED by default on PR only for supported canonical Objects flow; other routes and Desktop/iOS remain on existing host. Main unchanged. Build-time rollback `-PobjectsNavigationRollback=true` preserves ordinary identity/signing, requires a new build, not a user toggle. Isolated `objectsNav3Test`, `objectsLegacyTest`, `objectsNav3ReleaseTest`, `objectsLegacyReleaseTest` modes remain mutually exclusive with rollback. Android Navigation3 runtime/UI 1.2.2, NavigationEvent 1.2.0; Desktop/iOS runtime 1.2.2, CMP UI 1.2.0, event core/Compose 1.1.1, JetBrains bridge 1.1.0; no further forced upgrades.
- Cleanup commits `6eb7def0` (host/scene/gate and test names, removed LibellaroN0 logs), `9e65c241` (build flags/workflows/diagnostic paths, retired unmounted compile adapter, retained seven snapshot-chain tests in commonTest), `42143240` (default/rollback), `ba2ba930` (CI identity verification). Historical isolated package suffixes .nav3n0* deliberately retained for sandbox continuity. HUD branch and rejected Single Dispatcher branch not integrated. See cleanup register for disposition. Required functional tests retain real Back/cancel/repeat/commit, dirty guard, lifetimes, project operation admission, unchanged DB. Full original frame diagnostics retained opt-in only: `-PobjectsNav3Test=true -PnavigationVisualDiagnostics=true` and class Nav3AppRootVisualDiagnosticTest, source app/src/navigationVisualDiagnostic/kotlin. Prior pixel/observer failures remain historical, cause not established; no claim that diagnostic tests pass.
- Physical evidence: HUD #5 (70513821) 16/16, tablet peak PSS Nav3/legacy 211357/215406 KiB; old repeated ~51% peak excess not reproduced. Residual frame-duration tail difference from unequal manual workloads, no quantitative parity or leak-proof claim. HUD APK #6 (6b8ffe84, runtime ce5b82a2) accepted new Shared Axis X; same-edge repeated slow gestures visually identical on Redmi Pad 2 Pro, short ~1cm travel not exact progress. Final APK #2 smoke 5/5 supersedes earlier HOLD. No additional blind HUD repeat requested.
- Next: final independent integration diff/reference audit and merge readiness under existing project gates; FULL Android + CMP on same final feature SHA, Ready and merge require separate owner authorization. Owner agreed N1–N3 migration sequence, not a blanket authorization to bypass gates. N1: bounded shared navigation foundation, route inventory and ownership/lifecycle audit; N2: migrate remaining route families incrementally; N3: verify route parity/restore/Back, API30+ and supported gestures, cross-target behavior and remove obsolete shell/rollback only when safe. Do not mix with business redesign. Previously agreed card-swipe false activation fix (system touch slop, horizontal/vertical ratio 1.7, vertical priority, retain 56% action threshold) is separate after N0, coordinate ordering before N1 code. Future Libellaro Motion System centralized duration/distance/easing/RTL/reduced-motion planned for Adaptive UI, no additional tuning in N0. No new route implementation, Adaptive UI or P11B in this docs checkpoint. Older CURRENT/HOLD sections below are historical where inconsistent.

## HISTORICAL — N0 independent review, HUD evidence and Single Dispatcher phase 2 (05.12.2026)

- Libellaro 0.6.7; Android-first KMP/CMP; SQLDelight/SQLCipher/WAL schema v31/floor v27. P9/P10/P11A delivered; main baseline `d39f267f`. N0 only, [Draft PR #201](https://github.com/aleks-nl5/andrey-ceilings-android/pull/201), branch `spike/nav3-n0`, last runtime SHA `d49b2b66bf9e02507f51e64d54b228c4cdf500a0`, [QUICK #506](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47547226515) SUCCESS 5/5. This documentation checkpoint does not change runtime. P11A post-merge FULL #1425/#1162 green; no N0 FULL, Ready, merge, N1–N3, Adaptive UI or P11B authorization.
- Codex standard-lifecycle follow-up removed outgoing bitmap/capture token, retained live read-only clean contour, stable typed keys and provider, 24dp RTL-aware shift + fade 225ms for nested ordinary transitions, stock predictive transform. Android host retains authoritative route/guard and isolated visual NavigationEventDispatcher (public API, not hidden API). Non-contour outgoing continuity remains open. Static independent review: no confirmed P1 data-loss defect; P2.1 non-contour outgoing blank, P2.2 incomplete project async operation admission (consolidated delete busy not checked), P2.3 integration test lacks intermediate visual and actual AppRoot Back proof; P3.1 registry/project stale callback ABA, P3.2 baseline/shared regression proof, P3.3 exact per-target dependency resolution. No final acceptance.
- Separate HUD branch `spike/n0-performance-hud`, SHA `55465edff565edcfea6c5069937e6a92f41a815b`, [HUD release pair #2](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47546765831) SUCCESS, owner confirmed it works. Quiet mode and local share. Phone/tablet reports on old N0 architecture, not Codex follow-up. Preliminary mixed manual performance evidence only; no claim exact parity, causal regression or leak. API36 deadline-miss=0 and recorded rate >120Hz in one baseline run require HUD v2 investigation. See [detailed measurement and review evidence](N0_HUD_REVIEW_CHECKPOINT.md).
- Separate Single Dispatcher branch `spike/n0-single-dispatcher`, SHA `972bc96bb3288852648a7a24a3b9ca69b7760161`, [Contract #1](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47551671990) SUCCESS, logs confirm 3 tests executed on API35 and actual Android NavigationEvent core/compose 1.2.0 plus Nav3 UI 1.2.2. Prior resolved NavigationEvent 1.1.1 was older; owner requires proactive freshness disclosure, requested/selected/latest stable per target and reason for any older selection. JetBrains CMP UI 1.2.0 remains separate; exact Desktop/iOS resolution and fresh publication check still open. No unapproved further upgrades/force. Test-only persistent Navigation Lease with synchronous invalidation passes same-turn ABA/dirty-clean and terminal cases; not live AppRoot safety proof. Real system handler and guarded editor integration still open. Keep original PR runtime as rollback/control.
- Owner authorized phase 2 and received copyable Codex assignment: [specification comment](https://github.com/aleks-nl5/andrey-ceilings-android/pull/201#issuecomment-7443204925). Codex to work only on single-dispatcher branch, not PR #201 or HUD. Task published; actual start/completion not confirmed here. Prove one stable system handler, synchronous origin/eligibility invalidation and terminal ownership on real app, no unsafe callback transfer, no stale write or pop. No weakening guards, hidden APIs or broad rewrite. If safe simple solution infeasible, report concrete blocker and retain isolated visual dispatcher. P2.2/P2.3/P3.1 overlap with phase 2, P3.3 included; P2.1/P3.2 and residuals after architecture selection. All six re-review before acceptance.
- Next: independently implement HUD v2 on its own branch while Codex works; investigate actual deadline/timestamp diagnostics, quiet overhead, no external tools, no production diagnostic inclusion. Then review exact Codex candidate, resolve remaining review items, select architecture, reconcile HUD to selected code (not old navigation), exact QUICK and matched non-debuggable release APK pair #4, physical Xiaomi 12X API33 + Redmi Pad 2 Pro API36 with guard/transition/state restoration and repeatable approximate performance scenarios. Manual actions cannot be reproduced identically; owner accepts qualitative + instrumented evidence, no false precision. Aim for 2–3 bounded iterations, not a time promise. Final owner N0 go/no-go, no autonomous expansion.
- Resume by reading this CURRENT, docs/NAV3_N0_PROBE.md, docs/NAV3_ADAPTIVE_UI_PLAN.md, docs/N0_HUD_REVIEW_CHECKPOINT.md, [Single Dispatcher contract notes](https://github.com/aleks-nl5/andrey-ceilings-android/blob/spike/n0-single-dispatcher/docs/N0_SINGLE_DISPATCHER.md), check exact branch HEADs and CI. Older CURRENT/STOP sections historical where inconsistent. Do not write to active Codex branch or launch FULL without owner approval.

## HISTORICAL — N0 release A/B evidence; standard Nav3 follow-up agreed (05.12.2026)

- Libellaro 0.6.7, Android-first KMP/CMP, SQLDelight/SQLCipher/WAL schema v31/floor v27. P9/P10/P11A delivered; main baseline `d39f267f` (docs after accepted merge `60653eda`). P11A post-merge Android FULL #1425 and CMP FULL #1162 both SUCCESS, independently rechecked. Active **Draft PR #201**, branch `spike/nav3-n0`, last runtime/build source `427d6cad53b7aaf1e7c61b24dcee69877796a6e7`. N0 only; no N1–N3/Adaptive UI/P11B authorization or production merge. This is a documentation-only checkpoint; older CURRENT headings are historical where inconsistent.
- Exact-code [QUICK #502](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47537707899) SUCCESS 5/5; [isolated release APK #3](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47537703524) SUCCESS, [artifact](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47537703524/artifacts/15940157277). Two actual non-debuggable release APKs, same source/dependencies/minify=false/test signing, independent packages .nav3n0release and .nav3n0releasebaseline. Ordinary production identity/signing unchanged. No N0 FULL. A later documentation push may trigger QUICK; do not treat it as new runtime acceptance.
- Owner restored the same original-app database backup into test copies. Debug #2 smartphone logs: Baseline mean scroll frame 17.652ms, 22.28% >=16.67ms; N0 19.089ms, 28.78%, +6.50 percentage points. Tablet original release felt much smoother than both debug builds. **Release #3:** owner tested Xiaomi 12X (Android 13/API33) and Redmi Pad 2 Pro (Android 16/API36), reports comparably good list scrolling. Qualitative positive evidence only; not proof of no regression, causation, equivalent cold-start/RAM/frame timing or acceptance of all guards. Release has no DEBUG-only diagnostics UI. Tablet Predictive Back still abruptly loses outgoing screen on finger release; N0 gesture gate remains OPEN.
- Owner agreed to a maximally standard Nav3 prototype after #3 instead of another custom animation patch. Proposed/accepted UX direction: Shared Axis X-style modest horizontal translation plus fade for nested forward and reversed ordinary pop (initial 200–250ms tuning), stock interactive predictive transition where supported, top-level tab change short fade or none (final choice pending), keep existing dialogs. Normal Back, toolbar/FAB and OS without predictive progress must have a comfortable noninteractive transition on supported nested routes; platform progress API34+, API30–33 ordinary Back. No full-width tablet slide; respect animation settings and established UI. Actual durations and exact motion tuning remain subject to APK review.
- Preserve AppNavigationState as authoritative route policy, single system Back owner, guarded exits/save/result delivery, one writable editor, entry-scoped saveable state/lifecycle and read-only/inert transitioning content. Prefer stock NavDisplay, public APIs and scene/entry decorators; reduce/remove redundant private dispatcher bridge, manual graphics capture, outgoing bitmap and custom transition coordination only where safe. Do not equate stock animation with safe guard handling. If official APIs cannot satisfy safeguards, document the blocker before fallback. No fake live previous scene, stale revision, extra pop, duplicate subscriptions or focus/IME/dialog/write effects. Current abrupt completion is observed, root cause not proved.
- Owner prefers assistant to analyze architecture, write precise implementation requirements and independently review code; Codex to implement bounded reviewed requirements, not lead broad analysis. No Codex task created or dispatched yet. On resume read [N0 probe](NAV3_N0_PROBE.md) and [Nav3/adaptive plan](NAV3_ADAPTIVE_UI_PLAN.md), inspect exact branch/CI and API/source examples, agree technical design and acceptance tests, then assign implementation to Codex within existing draft N0 scope. Verify AndroidX Runtime/UI 1.2.2 selected on Android, CMP UI wrapper 1.2.0 separately versioned; Desktop/iOS exact resolution pending, recheck JetBrains stable release before go/no-go. No unauthorized dependency/DB/schema/security/version/production CI changes. No autonomous FULL, Ready, merge, issue closure or release.
- Remaining: real registry -> project -> existing ceiling, both gesture edges/cancel/commit and no abrupt outgoing disappearance, dirty/uncertain/save/drag/fullscreen/quote/IME/overlay/session guards, scroll/search/draft restoration, unsupported paths ordinary fallback, both themes/orientations, matched release frame/RAM checks and cross-platform compile/resolution. N0 go/no-go before separately authorized N1–N3; then Adaptive UI, P11B, #171/#174, #193, historical DB cleanup, #191, sequential API30–latest and actual 16 KiB matrix. Stop after documentation; resume implementation only on owner instruction.

## HISTORICAL — P11A merged; Navigation 3 N0 authorized (05.12.2026)

- Owner merged [PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200) into main `60653eda5bf4d63ef28e6a39f21bb0cf6bb39064`. Accepted pre-merge exact code/test SHA `034ab4a5835352274a70665a4e2da3e58a89bf8c`. Libellaro **0.6.7**, Android-first KMP/CMP, SQLDelight/SQLCipher/WAL, schema v31/floor v27. P9/P10/P11A delivered; P11B and live-screen #56 remain open.
- Final pre-merge [QUICK #490](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47502772717) SUCCESS 5/5, [Android FULL #1424](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47503099818) SUCCESS 3/3, [CMP FULL #1161](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47503118550) SUCCESS 4/4, all on the same SHA. Both receipts verified FULL and exact source/expected SHA; Android instrumentation and signed production open/recovery passed; Windows/macOS/iOS successful. No local Gradle execution claimed.
- Automatic post-merge [Android FULL #1425](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47506535562) and [CMP FULL #1162](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47506535617) IN_PROGRESS when verified on `60653eda5bf4d63ef28e6a39f21bb0cf6bb39064`. Owner explicitly says proceed without waiting; do not cancel or duplicate these runs. Reconcile results at next checkpoint; pending is not success.
- Physical owner evidence: initial 19/23 confirmed (A1 3/3, A2 0/3 confirmed, A3 3/3, A4 4/5, A5 4/4, A6 5/5). Follow-up 8/8 on 0.6.6 checklist `3d9380b1` and 6/6 on 0.6.7 checklist `42ecde8f`. Exact installed artifact identity not independently established. Later changes removed optional animation debug label and corrected tests only. See [final acceptance](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7436009553). Owner accepts remaining limitations: interim Back may fall back to ordinary guarded Back, no further UX repair before Nav3; positive native readback not guaranteed/proven. Specialized physical TalkBack tests deferred until user demand, retain accessibility labels, font scaling and contrast. Do not mark deferred cases as passed.
- Final UI follow-ups: compact region selector and examples, English PDF slogan and duplicate consolidated title, price action icons, work type fields, single English About slogan; quick measurement project picker shared cards, Back/Search FAB docking, local filter preserving scroll/anchor, CREATE FAB without opening flicker, isolated source header, direct measurement creation including new project. Version history UK/EN updated. Test fixes: `b73b995c` seeded catalog stable-ID validation and full unchanged snapshots; `034ab4a5` wrapped PDF title fragment counts and conditional safe Back frame contract; no runtime/CI/schema changes in these test commits.
- Next **N0 only**, authorized by owner on 05.12.2026: separate branch/draft PR for feasibility, begin current dependency/host audit and evidence plan; no production migration until go/no-go and separate N1–N3 approval. Preserve authoritative AppNavigationState, dirty/save guards, SQLCipher/security, versions, CI, existing routes and UI. See docs/NAV3_ADAPTIVE_UI_PLAN.md. Adaptive UI design/implementation separately approved after Nav3 decision (include systematic visual UI review on phone/tablet both themes). P11B follows, including reminder reliability and consideration of heads-up notification channel/user preferences (not implemented or approved). Then #171/#174, #193, historical DB cleanup, #191, sequential API30–latest stable + actual 16 KiB release matrix. No autonomous FULL, Ready, merge, issue closure or release. All older CURRENT/STOP checkpoints below are historical where inconsistent.

## HISTORICAL — P11A static audit complete; QUICK #480 green; review pending (04.12.2026)

- Main `198c24a5183ae521a375a1ef1feff5e83b316159`; open [Draft PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200), branch `feat/p11a-kmp-ux-localization`, mergeable at verification. Latest **code** HEAD `2baa8554a83c736f2c9919e29833897855519e52`. This is a Markdown-only handover; earlier CURRENT/STOP sections are historical. Owner requested documentation and new-chat snapshot; stop implementation until explicit resume.
- P9/P10 completed; P11A A1–A6 original scope implemented. Combined A1/A4 targeted controller/test migration and static localization audit completed, **not final acceptance**. Preserve Libellaro 0.6.6, KMP/CMP Android-first, SQLDelight/SQLCipher/WAL, schema v31/floor v27. No new language, schema/version/security/CI/guard change, manual FULL, Ready/merge/closure.
- Exact-code [QUICK #480](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47402257007) **SUCCESS 5/5**: risk/localization guard, Android release candidate and JVM unit checks, iOS framework/Simulator test compilation, Windows/Desktop/JVM test compilation, quick receipt. This does not prove execution of all migrated shared/native/JDBC proofs, instrumentation or physical signed APK acceptance. #479/#478/#475/#474/#467 cancelled (not successful); previous #462 and #459 remain historical green evidence. A docs-only push may trigger a new QUICK; verify actual current HEAD and separate code evidence. No local Gradle execution or FULL performed in this checkpoint.
- On explicit resume: first verify PR HEAD and CI, then conduct cumulative independent code/test review of **all A1–A6** (including earlier review fixes and the controller migrations). Inspect migrated tests' runtime assumptions, save/restore/receipt, CAS/conflict/undo and session drain; verify typed localized validation and quote retry state, data invariants, localization/resource parity, language/region, accessibility, navigation/back-frame invalidation and PDF/calendar/export. Correct confirmed issues in existing Draft PR, not in new feature scope. Final exact HEAD QUICK, owner physical UK/EN + independent region + PDF/calendar/notification/accessibility/Back/IME APK acceptance, then Android FULL and CMP FULL only with separate explicit owner approval, prepare owner merge/closure. Do not repeat product planning. QUICK #480 is green for the current code, not for future review corrections.
- Interim Predictive Back remains limited to trustworthy actual captured Settings/Appearance parent frames; ordinary guarded Back otherwise. After P11A acceptance/merge: isolated Nav3 N0 PoC, conditional approved N1–N3, separate Adaptive UI planning/implementation approval, P11B, branding/Firebase, optimization, historical DB cleanup, final security/quality audit, sequential Android API30–latest stable + 16 KiB matrix, release. No Nav3/adaptive/P11B changes now.

## HISTORICAL — P11A combined A1/A4, creation controller retired; handover (04.12.2026)

- Main `198c24a5183ae521a375a1ef1feff5e83b316159`; [Draft PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200), branch `feat/p11a-kmp-ux-localization`, mergeable at verification. Exact latest **code** HEAD `f7aa6bbdc7ab3738c6c1a4eeeb180ba2385ce8ca`. This handover commit changes Markdown only; earlier CURRENT/STOP sections are historical. Owner requested documentation and new-chat snapshot; stop implementation until explicit resume.
- P9/P10 completed. P11A A1–A6 original scope implemented; final A1/A4 cleanup and test alignment are NOT accepted/complete. Preserve 0.6.6, KMP/CMP Android-first, SQLDelight/SQLCipher/WAL, schema v31/floor v27. No new language, schema/version/security/CI change, manual FULL, Ready/merge/closure.
- Last verified green code run: [QUICK #462](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47385010505) SUCCESS on `bde960e0d1801aa0d15e31e38fa6416eca1e7dc4`; earlier #459 green on `7d15ea03`. #461/#463/#464/#466 cancelled, not successful. Exact latest-code [QUICK #467](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47389854018) IN_PROGRESS at verification. A docs-only push may supersede this run; reconcile exact current HEAD and latest code evidence, do not infer success from older commits. QUICK compiles platform tests and executes selected JVM tests, not the migrated FULL-only controller proofs. No local Gradle, native FULL or physical APK acceptance in this checkpoint.
- On resume: check actual PR HEAD/CI first, review recent test migrations and correct any compile/runtime expectation issues; then audit/migrate `MeasurementElementsModel` callers and its five model tests to the active editor, keeping repository and quote contracts, and remove only proven obsolete controller infrastructure. Classify `measurementTemplateFieldLabel`/validation diagnostic strings and other indirect display sinks; preserve geometry rules, typed issue identities and user/DB/CSV data. Finish cumulative independent A1–A6 code/test review, fix verified issues, reconcile final QUICK, owner physical UK/EN/region/PDF/calendar/accessibility/Back/IME APK acceptance; then Android/CMP FULL only with separate explicit owner approval, prepare owner merge.
- Interim Predictive Back remains limited to trustworthy captured Settings/Appearance parent frames, ordinary guarded Back otherwise. After P11A acceptance/merge: isolated Nav3 N0 PoC, conditional approved N1–N3, separate Adaptive UI planning/implementation approval, P11B, branding/Firebase, optimization, historical DB cleanup, final security/quality audit, sequential Android API30–latest stable + 16 KiB matrix, release. No Nav3/adaptive/P11B changes now.

## HISTORICAL — handover checkpoint, implementation paused (04.12.2026)

- Main `198c24a5183ae521a375a1ef1feff5e83b316159`; open Draft PR #200, branch `feat/p11a-kmp-ux-localization`. Last code commit `b79b021d2678ee8c1885d6cf458bba73c2f6a750`; prior documentation checkpoint `a3289ace003c25b29767fd6ba062f2eefae904d9`. This handover update changes Markdown only. P9/P10 closed; P11A not accepted or merged.
- Both follow-up review findings (calendar integration warning invalidation and immediate-transition frame regression test) addressed in code; exact-code [QUICK #452](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47353200358) SUCCESS 5/5. #451 CANCELLED. Documentation-head [QUICK #453](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47358494845): QUEUED at handover verification; do not treat pending/cancelled as success. No manual FULL. Actual instrumented execution and owner APK acceptance outstanding.
- Owner requested pause, then handover/documentation only. Independent hardcoded-message audit: 108/292 production Kotlin files screened heuristically, 184 remain; candidate call paths not classified fully; no localization changes during this audit. [Resume inventory](P11A_LOCALIZATION_AUDIT_PROGRESS.md). Previous Codex UK/EN resource parity (1547 CMP/104 Android) and guard results do not prove all display sinks localized. On explicit resume, finish inventory and caller audit independently, fix confirmed omissions and add focused tests; then exact-head review/QUICK, physical APK, separately authorized FULL and owner merge. Do not restart completed product planning.
- Interim Predictive Back limited to valid actual Settings root/Appearance parent frames; normal guarded Back otherwise. #56 live destination remains separate. [Nav3 and adaptive plan](NAV3_ADAPTIVE_UI_PLAN.md): isolated N0 after P11A, conditional approved N1–N3, separate tablet design and implementation approval, then P11B. No migration or Adaptive UI implementation yet.
- Preserve Libellaro 0.6.6, schema v31/floor v27, SQLCipher/WAL, existing tests/CI, frozen values and CSV, Ukrainian seed catalog and user data. No autonomous implementation, version/schema/security/CI change, FULL, Ready/merge/closure. Resume only on owner instruction. Older status sections are historical when inconsistent.

## HISTORICAL — independent follow-up fixes; work paused by owner (04.12.2026)

- Draft PR #200, branch `feat/p11a-kmp-ux-localization`; [second independent review](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7414103746) on `16a580b7a46df634d0aef68a4cd13c92aeed30f7` found 1 remaining P2 + 1 P3. Owner authorized both fixes and an independent hardcoded-message audit.
- Both follow-up fixes published in `b79b021d2678ee8c1885d6cf458bba73c2f6a750`: AppRoot.kt keys the preview session on existing LocalCalendarIntegrationWarnings, invalidating stale calendar-health pixels without adding a database observer. P11aBackFrameAndroidTest.kt uses warning-state invalidation and adds immediate depart+route update regression (valid parent pixels or safe ordinary Back; not a promise of frame availability). No production navigation delay or cache redesign; full live #56 remains planned Nav3 work. Actual instrumentation/physical gesture not yet verified.
- Exact code-head [QUICK #452](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47353200358) SUCCESS (5/5 jobs successful at verification); prior [#451](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47351150036) CANCELLED, not green. New documentation-only commit may automatically trigger QUICK. No manual FULL. Do not equate QUICK with physical instrumentation acceptance.
- Independent localization audit paused at owner's explicit request. Enumerated 292 production Kotlin files across Android/shared/desktop/iOS; scanned 108 selected files (six batches of 18) for quoted Cyrillic/multiword English candidates, and in later batches exception-message access. This is a partial heuristic audit, not a complete Kotlin parser, call-graph or accessibility audit. No localization code changes yet. Historic ci/localization-baseline.json retains old literal entries; parity/guard does not prove complete coverage. Remaining candidates and resume instructions in [P11A_LOCALIZATION_AUDIT_PROGRESS.md](P11A_LOCALIZATION_AUDIT_PROGRESS.md).
- **STOP:** no further implementation/review/CI dispatch/merge/Ready/closure until owner resumes. Next: finish independent literal/caller audit, fix proven user-facing omissions, verify exact HEAD QUICK and owner APK acceptance before authorized FULL. Nav3 PoC and separately approved Adaptive UI then P11B remain as documented. Version 0.6.6, schema v31/floor v27, security and CI untouched.

## HISTORICAL — P11A review corrections and pre-release navigation plan (04.12.2026)

- Draft PR #200, branch `feat/p11a-kmp-ux-localization`; reviewed code at `99d6e978ef9344dcd4f95f30883202152a67b388`. [QUICK #449](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47307387574) SUCCESS 5/5 jobs on that exact head; not FULL/physical acceptance. [Independent review](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7408808180): P2.1–P2.4 and P3.1–P3.2. Owner authorized all corrections in existing PR. See [review correction handoff](P11A_REVIEW_FIXES.md). The review fixes and their local evidence are recorded in [P11A_IMPLEMENTATION.md](P11A_IMPLEMENTATION.md). Independent re-review and exact signed APK acceptance remain pending.
- Owner accepts bounded interim Predictive Back policy for P11A: real previously rendered frame only when identity/freshness are trustworthy; ordinary guarded Back when no safe frame exists (including recreation/direct entry/eviction). No mock, no stale sensitive data, no second active writer/subscriber. Full live previous-screen navigation remains #56 follow-up, not completed by accepting fallback. Rendered frames are limited to Settings and Appearance, with cancellation and exact route checks. For other screens the existing guarded Back applies.
- Updated sequence: P11A corrections/review/APK/authorized FULL/owner merge → isolated Navigation 3 feasibility PoC (N0) → N1–N3 migration only if successful and separately approved → Adaptive UI product planning and separately approved implementation → P11B stabilization → separately approved branding #171/Firebase #174 → #193 optimization → historical DB cleanup before #191 → RC audit and final API/16 KiB matrix/release. [Navigation 3 and adaptive UI plan](NAV3_ADAPTIVE_UI_PLAN.md). No Nav3 dependencies, migration, tablet redesign or P11B implementation in PR #200. Owner reported poor tablet presentation; specific UX designs not yet approved.
- Keep 0.6.6 / schema v31 / floor v27 / SQLCipher+WAL, existing CI gates and native bridges. No autonomous version/schema/security/CI changes, manual FULL, Ready/merge/closure. Historical sections below are superseded only where sequencing or interim #56 policy conflicts.

## HISTORICAL — P11A у Draft PR #200

- KMP/CMP cleanup, Predictive Back, IME, UK/EN, регіональні формати та
  PDF language реалізуються в одній гілці `feat/p11a-kmp-ux-localization`.
- Стан пакетів, межі перевірок і сценарії приймання зведено у
  [P11A_IMPLEMENTATION.md](P11A_IMPLEMENTATION.md). Потрібні незалежне
  рев’ю та підтвердження на підписаному APK. P11B очікує окремої авторизації.

## HISTORICAL — P11A implementation authorized (04.12.2026)

- Main baseline `198c24a5183ae521a375a1ef1feff5e83b316159`, Libellaro 0.6.6 / schema v31 / floor v27 / SQLCipher+WAL. P9 #139 and P10 #40 formally closed after owner acceptance. P10 #198 merged `37e6fdb0`; exact pre-merge QUICK #443 / Android FULL #1419 / CMP FULL #1156 successful on `3fc61297`; automatic post-merge [Android #1420](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47293796640) / [CMP #1157](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47293796322) both SUCCESS on `37e6fdb0`. Owner confirmed FAB and repeated CSV conflicting-category rejection after updated APK; exact installed APK SHA not independently verified; read failure/retry automated, not physically injected. Planning PR #199 merged at current main; post-merge #1421/#1158 CANCELLED, not green; no runtime difference from P10 merge.
- Owner authorized P11A after the targeted [post-P10 technical audit](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138#issuecomment-7406308105). Branch `feat/p11a-kmp-ux-localization`; one Draft implementation PR, six bounded packages A1–A6; [Codex handoff](https://github.com/aleks-nl5/andrey-ceilings-android/blob/feat/p11a-kmp-ux-localization/docs/P11A_CODEX_HANDOFF.md). Canonical decisions 1–17 in docs/P11_STABILIZATION_SPEC.md, issues #138/#56/#133/#154. P11B decisions 18–25 not authorized in this PR. No repeated product questionnaire.
- Preserve established CMP UX, localized shared resources, exact revisions/frozen business values, route/scroll/drafts, CSV format, current schema/security, existing CI gates. No autonomous version/schema/security/CI change, manual FULL, Ready/merge/issue closure. Independent review and exact signed APK acceptance before owner-authorized FULL. P11B, separate historical DB cleanup, branding/Firebase, optimization and RC compatibility/audit remain later work. Earlier CURRENT sections historical when inconsistent.

## HISTORICAL — P10 merged; P11 product planning complete (04.12.2026)

- Main baseline `37e6fdb022a855d127363ba1145f303c2bf4b7f5`: owner merged PR #198, Libellaro 0.6.6, schema v31 / floor v27, SQLCipher/WAL. P10 CSV v2 delivered; pre-merge exact tested `3fc61297601d1ce86ecdb9fb024c85b4db4d065e`: [QUICK #443](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224507646), [Android FULL #1419](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224673066), [CMP FULL #1156](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224707011) SUCCESS (12/12 jobs). Final P2/P3 fixes included. Follow-up `dbeced79` only four Markdown files; [QUICK #444](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47293595111) cancelled, [#445](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47293660474) in progress at verification, not proven green. Owner-confirmed share/dashboard fixes; final physical APK SHA/FAB/read-retry/conflicting-category retest not separately confirmed. #40 formal closure owner-only. See P10_IMPLEMENTATION.md.
- Automatic P10 post-merge [Android FULL #1420](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47293796640) and [CMP FULL #1157](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47293796322) in progress at reconciliation on `37e6fdb022a855d127363ba1145f303c2bf4b7f5`; verify final conclusions before next production merge. Do not cancel or dispatch manual FULL. P9 post-merge #1416/#1153 SUCCESS on 235af50c; retain evidence.
- P11 [#138](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138): [25 owner-approved decisions](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138#issuecomment-7386005071), canonical docs/P11_STABILIZATION_SPEC.md, planning PR #199 only. Two sequential implementation PRs: A practical shared cleanup, actual Predictive Back, forms/IME, complete UK/EN localization, System/UA/EN selector at top, independent device-local region in Appearance (System + short list), independent portable PDF language; B all confirmed defects, reliability, diagnostic audit, physical reminders, current-schema backup/restore and end-to-end. Demo names always Ukrainian; standard units localized display only; user data, CSV, currency and frozen financial content unchanged; decimal comma/dot input. Full English product support not yet claimed.
- Compatibility: separate sequential API 30–latest stable matrix, actual 16 KiB runtime + native alignment, one API at a time, same signed APK after fixes before final testing; new APK requires final full matrix evidence. Devices Xiaomi 12X HyperOS 1, Redmi Pad 2 Pro HyperOS 3, Redmi 9 Pro MIUI. Technical matrix implementation still requires approval. Historical v30→31 Windows/iOS extra proofs cancelled; retain current floor v27 and tests until separate cleanup after functional stages, before #191. Preserve current-schema security, fail-closed refusal, rollback/recovery; no destructive fallback.
- Next: owner merges planning PR #199; re-audit actual post-P10 main, then P11A only with separate authorization, P11B sequentially. Do not repeat product questionnaire. Then separately authorized #171/#174, #193, historical DB cleanup before #191, #191 audit and Android release. No unauthorized runtime/schema/version/security/CI changes, manual FULL, merge or issue closure. Earlier CURRENT and pending sections below are historical where inconsistent.

## HISTORICAL — P10 CSV у Draft PR #198 (03.12.2026)

## HISTORICAL — P10: фінальна CI-перевірка та підготовка до злиття (04.12.2026)

- PR #198 / issue #40, branch `feat/p10-price-csv`, main `734d5f14` (0.6.5); P10 0.6.6, schema v31 / floor v27, SQLCipher/WAL. Owner authorized merge preparation; owner performs merge and decides issue closure. 
- Exact tested SHA `3fc61297601d1ce86ecdb9fb024c85b4db4d065e`: [QUICK #443](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224507646) SUCCESS (5/5 jobs); [Android FULL #1419](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224673066) SUCCESS (3/3); [CMP FULL #1156](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224707011) SUCCESS (4/4). All job conclusions and relevant verification steps checked. Android shared/JVM, encrypted emulator and signed production open/recovery; Windows JVM/SQLCipher, macOS JVM/desktop and iOS Simulator SQLCipher passed. These runs supersede #441/#1418/#1155. No Re-run or new manual FULL.
- Final review: all 2 P2 + 2 P3 fixed in `e80a0612`; follow-up `43f271fc` only adds explicit generic type to the cancellation test assertion (no weakening); tested SHA differs from that code SHA only in four Markdown files. No further code changes in this merge-preparation documentation commit; record CI evidence against the exact tested SHA, not the new docs HEAD. Normal automatic CI remains unchanged.
- CSV v2, all 20 approved follow-up decisions, nine localized columns, UK/EN, two import modes, atomic partial apply, unchanged frozen estimates/currency/identities, fresh demo seed, shared FAB 6/142 dp, version/history 0.6.6. Owner confirmed no chooser jump and no dashboard loading bars. Final physical APK SHA, final FAB height and targeted read/retry/conflicting-category physical retest not separately confirmed; do not mark unverified manual checklist as passed. CI is not physical-device acceptance.
- After owner merge record actual main SHA and automatic post-merge CI; reconcile P11 planning PR #199 with main without losing approved decisions; P11A/P11B only with separate authorization, no repeated questionnaire. Later branding/Firebase, optimization, removal of historical DB support before audit #191, Android API30–latest sequential matrix including 16 KiB, then release. No change to schema, security, CI policy or version. Earlier current/status sections below are historical where inconsistent.

## Актуальний стан P10 — 04.12.2026 (переважає історичні записи нижче)

- [Draft PR #198](https://github.com/aleks-nl5/andrey-ceilings-android/pull/198), issue #40, branch `feat/p10-price-csv`. Кодова база зрізу `43f271fc4af252bdb2c398c23147af160f68903e`; цей коміт документації не змінює production/test code. Main `734d5f14`, 0.6.5; P10 0.6.6; schema v31, SQLCipher/WAL, floor v27 без змін.
- CSV v2: усі 20 рішень погоджені й реалізовані; 9 локалізованих колонок, UK/EN import, semicolon/comma, defaults, alias matching, price-only/full, preview/partial apply, help, точні помилки. CSV v1 не підтримується. Валюта, збережені кошториси та ідентичність наявних записів незмінні. Демо 5 категорій/22 позиції, лише fresh seed.
- Власник підтвердив: системне поширення більше не спричиняє стрибка екрана; головний екран без смужок. В інших реєстрах компактний тематичний loading bar. FAB прайсу тепер має спільний якір 6 dp справа / 142 dp знизу; фізичне підтвердження остаточної висоти та нових read/retry fixes ще потрібне. Версія та історія 0.6.6 оновлені.
- Фінальне статичне рев’ю: 0 P0/P1, 2 P2, 2 P3; усі чотири виправлення опубліковані в `e80a0612` (залежності rejected GROUP, стани читання прайсу, точність діагностики, документація); регресії додано до існуючих QUICK класів.
- [QUICK #440](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47216609032) SUCCESS 5/5 на `8e6b02c6`; фактичний лог підтверджує PriceCsvCodecTest, PriceCsvPolicyTest, PriceCsvPersistenceTest. [QUICK #441](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47221244336) і [Android FULL #1418](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47221821149) FAILURE, Windows job [CMP FULL #1155](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47221860531) FAILURE на `e80a0612`: однаковий TYPE_INFERENCE_ONLY_INPUT_TYPES_ERROR, PriceCsvPersistenceTest.kt:48, до виконання тестів. CMP #1155 на момент зрізу: in_progress, iOS job in_progress; не зараховувати старий FULL. Обидва FULL були workflow_dispatch; твердження «FULL not dispatched» нижче стосуються попередніх моментів.
- `43f271fc` виправляє тільки тип очікуваного списку в assertEquals; покриття не послаблено. [QUICK #442](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47223980597) на цьому SHA: queued на момент зрізу. Документаційний коміт створить новий HEAD: перевірити фактичні exact-head runs, не переносити статус старого SHA.
- Далі: перевірити останній QUICK, за потреби виправити реальні помилки; коротке повторне рев’ю та APK (FAB, read/retry, конфліктні категорії); після зеленого QUICK — обидва FULL на актуальному HEAD за погодженням власника. Не Re-run старих #1418/#1155. Не Ready/merge/close issue самостійно; не змінювати CI, schema, security або version без дозволу.
- P11 продуктове планування завершено, окремий Draft PR #199 `docs/p11-planning-handover`, `8b77bce7`. Після P10 узгодити спільні docs з main/#199, P11A/P11B реалізувати лише за окремим дозволом, не повторювати погоджені питання. Далі #171/#174 окремо, #193, видалення історичної сумісності БД перед #191, реліз. Повна Android API30–latest матриця (включно з 16 KiB) послідовно, один APK після виправлень.

**P10 final review corrections (03.12.2026):** owner approved all four findings on `8e6b02c6` (QUICK #440 SUCCESS, all five jobs; actual log includes all three CSV test classes). P2.1 rejected GROUP references now block both old and requested names and implicit existing membership in ALL_PARAMETERS; prices-only unaffected. P2.2 explicit price read Loading/Ready/Failed, localized retry, write guards until ready, cancellation propagated. P3.1 actual invalid/duplicate UUID/code/title/group column diagnostics. P3.2 current v2 docs and status reconciled. Added policy and read-state regression tests to already selected QUICK classes. New exact-head CI and targeted APK verification pending; FULL not dispatched. No schema, security, version or CI configuration change. #199 separate.

**P10 owner follow-up (03.12.2026):** owner confirms chooser no longer jumps and dashboard loading bars are gone; exact physical APK SHA not supplied. QUICK #438 SUCCESS on `a9c8f287`. Owner approved Android versionName 0.6.6 (unchanged CI versionCode/suffix policy), UK/EN release 0.6.6 notes in About, VERSION_HISTORY.md update and price CREATE FAB aligned to shared `CeilingsCreateFabEndInset` (6 dp instead of 22 dp; vertical position unchanged). P9 calculator recorded under 0.6.5, P10 under 0.6.6. Main remains 0.6.5/v31; P10 0.6.6/v31. No schema/security/CI change, no FULL/Ready/merge/closure. New exact-head checks and final review pending.

**P10 CSV v2 (03.12.2026):** owner approved all 20 follow-up decisions and implementation in #198. Nine localized columns, flexible headers/delimiters, defaults, alias matching, help and row diagnostics; v1 wire compatibility removed. Existing catalog/schema/security unchanged. See P10_PRICE_CSV_SPEC.md; exact-head QUICK and physical/native acceptance pending. #199 separate; no FULL, merge, or issue closure.

**P10 review follow-up, 03.12.2026:** owner approved P2.1/P2.2/P3.1/P3.2. Added targeted CSV QUICK classes and policy guard, cancellable non-commit operations with stale-result suppression and best-effort SAF interruption, bounded detail pages with rejected-only filter, monochrome menu icons. Historical QUICK #430 passed on f0825bf3, not evidence for the new head. P9 post-merge Android #1416 / CMP #1153 SUCCESS. Exact-head QUICK, owner APK, re-review and authorized FULL pending. Version/schema/security and FULL gates unchanged; no manual FULL, Ready, merge or issue closure. P11 planning in #199 remains separate and must be preserved during reconciliation.

Етап [#40](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40) ведеться в одному [Draft PR #198](https://github.com/aleks-nl5/andrey-ceilings-android/pull/198). Пакети A–F охоплюють версійований CSV, зіставлення ідентичностей, транзакційне застосування, CMP UI, Android SAF і тести. Стан перевірок та APK-чекліст у [P10 implementation](P10_IMPLEMENTATION.md). Приймання, незалежне рев’ю та погоджений FULL залишаються окремими кроками. Далі #138, окремо погоджені #171/#174, #193 та #191.

## HISTORICAL — P9 merged; P10 planning complete (03.12.2026)

Owner merged [PR #197](https://github.com/aleks-nl5/andrey-ceilings-android/pull/197) at `235af50ce338c9cccec5c0789c8db3971ec75f5b`. Main: Libellaro 0.6.5 / schema v31, installed and portable floor v27, SQLCipher/WAL. P9 delivery complete; #139 still open at verification (formal closure subject to owner approval). Pre-merge exact tested SHA `99d39478d83c85507efb6b5c7f30bcd6a4335b6d`: [QUICK #426](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47111926697), [Android FULL #1415](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47112161625), [CMP FULL #1152](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47116762809) SUCCESS, all jobs and receipts verified, first AVD, production signed release open/recovery, Windows/macOS/iOS. Pre-merge `78928a70` was six Markdown documents only; QUICK #427 cancelled, #428 queued at verification, not evidence of green checks. Automatic post-merge [Android FULL #1416](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47136280505) in progress and [CMP FULL #1153](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47136280453) queued on merge SHA at check. Recheck actual conclusions, resolve regressions before next production merge; no manual FULL/cancel or weakening gates. Documentation-only update requested by owner; do not attribute exact tested SHA evidence to later docs commits. Physical APK #468/cad9579c 22/22 and subsequent owner follow-up OK, final physical APK SHA not specified. Extra Windows/iOS physical v30→31 migrations deferred #138; dedicated active calculator restore subscription integration proof not authorized.

Next: P10 [#40](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40) — approved product scope, initial static audit done, spec available in [P10_PRICE_CSV_SPEC.md](P10_PRICE_CSV_SPEC.md). Re-audit exact current main; prepare one separate Draft PR and Codex task when owner authorizes implementation. No repeated product questionnaire. CSV UTF-8 own format, whole/selected groups, no currency, price-only/full merge without deletion, existing identity preserved, new blank UUID/code generated by app, duplicate item name with blank identifiers rejected, category matching UUID/name, collapsed preview, save/share, immutable documents. Matching strategy isolated for future changes. Then #138; #171/#174 separately approved scope/order, recommended before RC if included; #193 then #191. No version/schema/security changes or autonomous merge/closure/manual FULL. Previous CURRENT entries are historical.

## HISTORICAL — P9 pre-merge acceptance; P10 planned (03.12.2026)

P9 #139 in open Draft PR #197, branch `feat/p9-quick-calculator`. Exact tested code SHA `99d39478d83c85507efb6b5c7f30bcd6a4335b6d`: [QUICK #426](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47111926697), [Android FULL #1415](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47112161625), [CMP FULL #1152](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47116762809) all SUCCESS; all jobs/receipts verified. Android shared/JVM, encrypted emulator instrumentation (first AVD; retry skipped), signed release production open/recovery; Windows JVM/SQLCipher and macOS JVM/desktop + iOS Simulator SQLCipher succeeded. Prior #1413 failed PDF percentage formatting; owner approved shared trim of insignificant trailing percent zeros across UI/copy/share/all three PDFs, no change to money, basis points or frozen records. #1414 failed QuickCalculatorStoreTest timeout; `99d39478` uses temporary file-backed SQLite/WAL fixture, exact predicates/diagnostics, same timeout; concurrency cause not proven. Latest FULL success supersedes failures. Owner physical APK #468 / cad9579c 22/22; subsequent extra materials refinement and general APK success reported, exact final physical APK not identified. Do not claim final-SHA device testing. Extra Windows/iOS v30→31 physical migration proofs deferred to #138; targeted calculator-active-subscription restore integration test not authorized, existing tests retained. Main f4defb225 = 0.6.5/v30; P9 = 0.6.5/v31, installed/portable floor v27. Owner explicitly requested documentation update before merge without waiting for merge. Documentation-only follow-up: all CI evidence belongs to tested SHA above, not new docs SHA. No manual FULL, Ready/merge/closure without authorization; normal automatic CI remains unchanged.

Next: P10 [#40](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40) — approved CSV catalog import/export, one separate Draft PR after P9 owner merge/explicit implementation authorization, before #138. See [P10 spec](P10_PRICE_CSV_SPEC.md). 16 main decisions + owner UUID clarification: no currency, own UTF-8 CSV, full/selected groups, price-only/full merge, never delete, existing identities preserved, new blank UUID/code generated by app, blank-ID duplicate item title rejected, categories matched by UUID/name, compact collapsed preview, save/share, unchanged frozen estimates. No P10 implementation in P9. Re-audit current main before code; matching policy isolated for future UX changes. Then #138; #171/#174 remain separately approved scope, recommended before RC if included; #193 before #191 release audit. Earlier CURRENT sections are historical where inconsistent.

## HISTORICAL — P9 final review follow-up (03.12.2026)

P9 #139 implemented in open Draft PR #197, branch `feat/p9-quick-calculator`. Runtime/review-fix commit `e9f569da86fc6b463c7158eb972c1a6ebcb68f72`; latest confirmed pre-fix [QUICK #419](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47082094748) SUCCESS on `2f76e994`, all five jobs. Its two new calculator test classes were compiled but not executed by the filtered JVM command. Owner targeted physical acceptance: APK #468 / `cad9579c`, 22/22; on 03.12.2026 owner separately confirmed the additional canvas/profile manual-only refinement (retest APK/SHA not specified). Final static review found 0 P0, 0 P1, 1 P2, 2 P3; owner authorized all fixes. P2: add `QuickCalculationTest` and `QuickCalculatorStoreTest` to QUICK and guard their inclusion. P3: narrow catalog observer to price items/groups/document preferences with regression; update documentation. SQLDelight invalidates by table, so noncurrency document preference edits may still trigger a refresh. Exact-head post-fix QUICK and owner-authorized P9 FULL remain pending. P8B FULL #1411/#1148 SUCCESS on `78bee494` are historical evidence only. Main `f4defb225`: 0.6.5/v30; P9: 0.6.5/v31, floor v27.

Latest owner contract: explicit primary materials; extra canvas/profile manual-only, no autofill/reset; retained session, pinned live total, shared FAB anchor, compact fields, preliminary PDF drawing 180pt and shared BETWEEN logo +8pt. See [handover](PROJECT_HANDOVER.md), [contract](P9_CALCULATOR_SPEC.md), [implementation](P9_IMPLEMENTATION.md). Next: verify exact-head QUICK and actual P9 test execution, targeted catalog-refresh smoke if needed, owner-authorized Android/CMP FULL, then prepare PR for owner merge. Do not autonomously mark Ready, dispatch FULL, merge, close issues, change schema/version or weaken gates. #138/#193/#191/#174/#171 remain separate. Earlier entries are historical.

FULL audit follow-up: owner deferred extra Windows/iOS v30→v31 physical migration proofs (P2.1; #138); separate calculator restore-subscription integration proof (P2.2) not authorized, existing restore and retire guards/tests retained. P2.3/P3.1/P3.2 test changes prepared in `9f2e0923` + `15d25c8f` (actual PDF discount text API35, BETWEEN image bounds across all three layouts, real geometry/element/point writes and observed group/currency changes). No production behavior/schema/version or FULL gate changes. New exact-head QUICK and owner-authorized FULL pending. See P9_IMPLEMENTATION.md.

## HISTORICAL — P9 product contract complete; Codex handoff prepared (01.12.2026)

P8B PR #195 merged at `78bee4944c895eb599ebdbdfe599a0c4dc4208c8`; #177/#114/#137 closed. Main baseline `f4defb225476c17c1f09da273cb17ba5b6ffe31c`, version 0.6.5 / schema v30, supported v27–v30. Android FULL #1411 success; CMP FULL #1148 queued at check; #1412/#1149 cancelled and signing #451 failed on docs head. Verify before next production merge. P9 #139 has 23 owner-approved decisions including expanding share FAB (no footer buttons), one standalone ceiling, current typed pricing, in-memory draft, portable settings and simplified preliminary PDF. Read [P9 product contract](P9_CALCULATOR_SPEC.md) and [Codex handoff](P9_CODEX_HANDOFF.md). One bounded Draft PR on `feat/p9-quick-calculator`; preparation only, no production implementation until owner delegates. Reuse shared UI/localization and strict pricing/restore contracts; no autonomous version/schema changes, FULL, Ready, merge or closure. #138/#193/#191/#174/#171 remain separate. Earlier CURRENT sections are historical where inconsistent.

## HISTORICAL — P8B accepted, ready for owner merge (01.12.2026)

Libellaro 0.6.5 / schema v30, supported installed and portable v27–v30. PR #195 implementation and independent review complete. [QUICK #393](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46713337073) (attempt 2), [Android FULL #1410](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46714218873) (attempt 1), [CMP FULL #1147](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46714258798) (attempt 1) — SUCCESS, all jobs and receipts verified on exact tested SHA `cc5683d772338f07a008235c5273c3ba118172fc`. Android signed production open/recovery passed; CMP Windows, macOS and iOS passed. QUICK first attempt had abandoned/cancelled iOS job, not a test assertion failure. New QUICK also compiles release instrumentation unsigned and runs targeted P8B JVM tests.

Owner acceptance: 68/70 at reported eee3b5e5 (APK unspecified), 35/39 on APK #442 / 3b5df4a6; zero failures in those final checklists, H4/H7 and F1–F4 skipped, not physically verified. Owner separately confirmed rollback-preparation animation freezes gone after b23d5104 (retest APK unspecified). Subsequent commits were tests/CI only; do not claim device testing of final SHA.

Final scope: encrypted issuer profile/assets and immutable issuer/currency revisions; numbering, 132 two-decimal currencies without FX, universal individual/consolidated PDF (graphical signature, four shared terms with export-local overrides), 15 calendar icons, overnight work, portable integration intent and rule suspension, consistent warning dot, safe detach, SQLCipher filename transition and off-Main listener lifecycle. No destructive fallback; earlier pre-v27 compatibility not promised. Owner explicitly authorized final documentation/task/PR preparation and proceeding without waiting for new FULL runs. Documentation-only follow-up on the tested tree; retain exact tested SHA evidence, do not claim the new documentation SHA has passed FULL. Ready transition may trigger QUICK; do not manually dispatch FULL or alter gates. Owner merges PR #195. Automatic main FULL remains enabled; record actual merge SHA and results after merge, investigate failures, no need to wait before next separately authorized planning. Issues #177/#114/#137 close on owner merge; #143A/#145 already closed. No unrelated scope closure.

Next after owner merge: #139 independent quick calculator, then remaining Android-first #138 scope and separately authorized #193 performance and #191 release audit; #174 Firebase and #171 remaining branding stay separate. See [final acceptance evidence](P8B_FINAL_ACCEPTANCE.md). Earlier CURRENT/planning sections below are historical where inconsistent.

## HISTORICAL — P8B final review fixes (01.12.2026)

PR #195 / issue #177 Draft, 0.6.5, schema v30 (supported installed/portable floor v27). Portable rule suppression, explicit safe calendar detach, generation-scoped reconciliation failure, fixed warm-yellow warning dot in light/dark, real SQLCipher v27–v29 filename/restore proofs. New exact-head QUICK, owner targeted APK acceptance, final review and owner-authorized FULL pending. Earlier sections historical.

## HISTORICAL — P8B portable integration intent (01.12.2026)

PR #195 / issue #177 remains Draft; 0.6.5, schema v29, portable restore v27–v29. Owner approved actionable integration warnings and portable reminder/free-busy intent; device permissions/selections remain local, restore explicit confirmation. Prior 68/70 physical checks reported at eee3b5e5; H4/H7 skipped. Targeted new APK acceptance, independent review and authorized FULL outstanding. [Follow-up](P8B_ACCEPTANCE_FOLLOWUP.md).

## HISTORICAL — P8B final acceptance (01.12.2026)

Draft PR #195 / #177: owner authorized 0.6.5; schema v28, v27/v28 portable restore and non-destructive filename transition. QUICK #376 passed on b27152e0; owner requested final absolute horizontal logo centering. Exact-head QUICK, signed APK, final physical acceptance, independent review and owner-authorized FULL pending. See [P8B acceptance follow-up](P8B_ACCEPTANCE_FOLLOWUP.md). Earlier planning entries remain historical; main unchanged.

## HISTORICAL — P8A merged; P8B planning complete (30.11.2026)

Owner merged [PR #190](https://github.com/aleks-nl5/andrey-ceilings-android/pull/190) at `e84900684492a37eb91c8abb6e575d36546eb4ae`. Libellaro 0.6.4, schema v26. Exact pre-merge head `3c353a725ad809025d6776b5a7e659290f01ac51`: [QUICK #358](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46317904855), [Android FULL #1404](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46317992843), [CMP FULL #1141](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46320178269) SUCCESS, all jobs and receipts verified, both FULL attempt 1; Android instrumentation first AVD, production signed release open/recovery passed. Previous #1403/#1140 failed only the two over-strict ThemePaletteTest assertions; final test-only fix preserves production palettes and catches regression in QUICK. Owner accepted E6 18/18 and installed follow-up APK fd8c897, all OK. Do not infer a 7/8 checklist from the reported counter defect; actual worker-disable overlap with provider write remains physically unverified. No final performance/peak-RAM claim. Post-merge [Android FULL #1405](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46323288365) and [CMP FULL #1142](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46323288442) on merge SHA were IN PROGRESS at verification; do not cancel, re-run or report them as passed. Verify actual results before next production merge and fix any regression. #145 implementation complete; formal closure subject to owner approval and post-merge gate; #137 P8A scope delivered, remaining PDF/settings linked to P8B #177. No production changes in documentation follow-up.

**Next: P8B #177/#114/#143B.** The canonical [#177](https://github.com/aleks-nl5/andrey-ceilings-android/issues/177) has 25 initial P8 decisions + 31 additional recorded P8B decisions, including the deferred 11 icons and two approved PDF/KEP clarifications. Read the full issue before the technical audit. Proposed package A–F sequence: schema/profile/assets foundation; CMP profile; numbering editor reusing allocator; immutable deduplicated issuer snapshots and currency-aware revision/finance model; PDF defaults/localization/demo rendering; integration, backup, review, targeted tests. Plan v27: normal live installed v26→v27 migration must be non-destructive; portable restore admits v27 only, refuses older/future without replacing live DB. Separate these admission policies; do not just bump a global minimum. Extend calendar_types.icon SQL CHECK and stable icon mapping for 11 additional choices; exact list still to confirm. Currency code frozen per revision, default UAH for pre-P8B documents, same-currency consolidated sources, separate currency totals, no FX, confirm price relabel, preserve receipts/frozen history. Existing two-decimal money arithmetic needs explicit supported-currency contract before code. One universal PDF with extensible architecture; language/region/layout/currency independent, no fake options, no country tax or KEP integration now. Use shared localization/approved CMP styles, bounded image/preview processing, no plaintext persistence, preserve backup/restore and minimal UI tests. No production P8B implementation, version bump, schema migration, DB reset, autonomous Ready/merge/closure or manual FULL without owner approval. Separate technical audit and authorized Draft PR required.

#139 autonomous CMP calculator, #174 Firebase, #171 remaining branding, #193 performance and #191 security/quality release audit remain separate. Windows/iOS runtime products deferred, shared CI retained. Earlier CURRENT entries are historical where inconsistent.

## HISTORICAL — P7 complete; P8A owner APK / UI acceptance next (29.11.2026)

P7 is complete: owner merged #187 at `dcf25ca6caea0c24fab840e95a86730482de3629`, schema v26, #49 closed. Owner accepted APK #350 (6/8, two physical overlap cases skipped) and separately backup/restore/reactivation; Google Calendar email suppression excluded. No new physical or performance evidence claimed. CMP FULL #1135 passed but Android #1398 crashed at retired CalendarStore integration observer registration after DB replacement. Repair #189 retains strict retired-session driver guards and terminates retired observers safely; Android #1399 exposed missing mandatory v26 settings seed in fresh bare-schema Android DBs, fixed in `58671cd572d445bac36c61120532a77d6d7daee1`. Exact repair head [QUICK #326](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46204280692), [Android FULL #1400](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46204402619), [CMP FULL #1137](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46204423847) SUCCESS. Owner merged #189 at `a0698275a95cc342bdc50c646bbaade8123e4f86`. Post-merge [Android FULL #1401](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46240824644) and [CMP FULL #1138](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46240824589) SUCCESS on that exact SHA, jobs and receipts verified, Android instrumentation passed without retry. P7 acceptance gate fulfilled.

P8A is active in [Draft PR #190](https://github.com/aleks-nl5/andrey-ceilings-android/pull/190) (`feat/p8a-cmp-settings`), owner-authorized implementation. Codex delivered `03138de427dee6cbe41efb21205ca847348f6a92` (QUICK #328 passed); independent static review corrections P2.1 restore navigation lock, P2.2 activity-retained dashboard save owner, P3.1 localized automatic-backup errors, P3.2 destructive dialog order/color and P7 integration in `436452de17df95b6262c5a22a4e14f824f0f2340` passed [QUICK #330](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46241622206). Next: new exact-head QUICK after synchronization, signed APK, owner physical UI/UX and backup/restore acceptance, targeted fixes, independent review, owner-authorized Android/CMP FULL, owner Ready/merge. Do not claim APK acceptance or FULL for P8A yet. Read docs/P8A_CODEX_HANDOFF.md and docs/P8A_TECHNICAL_AUDIT.md, #145/#137/#177. P8B 25 approved product decisions remain planning-only until explicit authorization. Preserve shared resources/localization, existing CMP styles, schema v26, backup/security/CI contracts and minimal UI tests. No autonomous Ready/merge/closure, manual FULL or version bump.

Owner merged documentation-only #192 at `5f497816688ea16335c02ab120d0a502acb68e94`; #191 [security/quality release audit](https://github.com/aleks-nl5/andrey-ceilings-android/issues/191) is planned under #138, not authorized for execution. Preserve docs/SECURITY_QUALITY_AUDIT.md. No paid services, scanner integration, new workflow or external data transfer. #174 Firebase, #171 branding and #139 standalone calculator remain separate; native Windows/iOS release deferred. Automatic Android #1402 and CMP #1139 on #192 documentation merge were in progress at verification, not proven FULL; signing #366 rejected its input as not a trusted same-repository FAST workflow, not an Android build failure. Do not use #366 as signed APK proof.

Earlier CURRENT entries below are historical where inconsistent.

## PLANNED — Performance & CPU Optimization (29.11.2026)

Owner approved planning [#193](https://github.com/aleks-nl5/andrey-ceilings-android/issues/193), a separate Android-first pre-release performance stage after the approved product scope (#138) and before final RC audit #191. PERF0 baseline on real devices/synthetic data (CPU/thread traces, latency, frame jank, RAM/GC, energy/thermal); PERF1 bounded independent contour/thumbnail preparation; PERF2 calculator, geometry, quotes/PDF, registry/dashboard/calendar hot paths; PERF3 actual crypto providers and hardware acceleration, reusing P8A E phase evidence; PERF4 device-adaptive bounded concurrency and cancellation; PERF5 reproducible before/after, correctness and owner APK acceptance. Static findings: existing Default/IO dispatchers, contourPreparation Mutex in ObjectsClientsStore, calculator remember computation in AppRoot, sequential backup/restore. No measured core utilization or speedup yet. Preserve KMP/CMP, data/financial invariants, SQLCipher/WAL, restore locks, KDF/authentication/validation, existing CI gates. No speculative maximization of core load, custom crypto, paid services or broad UI tests. Separate Draft PR only after owner authorizes implementation. P8A E remains limited to backup/restore. Coordinate evidence with #191 SQ4/SQ6; do not replace release audit.


## PLANNED — Android-first release security & quality audit (29.11.2026)

Owner approved planning [#191](https://github.com/aleks-nl5/andrey-ceilings-android/issues/191), [Security, Quality & Release Readiness Audit](SECURITY_QUALITY_AUDIT.md), coordinated with Android-first release gate #138. Complete required product scope (#177 P8A/P8B, #139 and remaining #138 obligations as approved), fix known blockers promptly, freeze exact RC, inventory current checks, run bounded OSS security/quality/dependency/APK scans, domain/security review, synthetic negative/concurrency/performance/compatibility checks, owner device acceptance, fix and re-audit, publish evidence-based release recommendation. Optional external AI only after consent. Separate manual audit workflow only after authorization; no routine QUICK/FULL expansion, no paid services or external private-code transfer, no broad UI suite. Windows/iOS native product release remains deferred; shared CI retained. Owner decides release. This is planning, not implementation authorization; P8A #190 continues separately.

## HISTORICAL — P7A integrated; P7B implemented, final acceptance gate (28.11.2026)

[PR #187](https://github.com/aleks-nl5/andrey-ceilings-android/pull/187) · [Issue #49](https://github.com/aleks-nl5/andrey-ceilings-android/issues/49). P7A #185 is merged; P7B delivers schema v26, exact Android reminders and start-time defaults, per-type/per-occurrence rules, multi-day summaries, independent external free/busy, one-way ownership-checked system calendar sync, restore pause/reconfirmation, and reactive dashboard overlap priority. Shared CMP UI reused; Android-first native integration. P7B is not yet merged. [Implementation and acceptance](P7B_IMPLEMENTATION.md).

Owner accepted APK #350 / `857a3091` (6/8 final checks passed, 2 skipped, no failures or comments) and separately confirmed backup/restore and integration reactivation. UI/UX accepted; physical overlap start/end cases remain unverified, covered in part by focused automatic tests. Google Calendar email suppression did not pass; owner excluded further email work. Retry-warning clearing and several other optional physical scenarios were skipped; do not claim exhaustive physical acceptance. Static review found no P1; P2.1 destination-move history and P3.1 coalescing sync admission addressed in `d7aedf44`; P2.2 snooze change declined by owner. [QUICK #321](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46196810937) passed on that exact head; [signed APK #352](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46197827641/artifacts/15283624252) verified source/signature. No additional device test or performance benchmark on #352 claimed.

Main `8ebe4c3537c8d683c3a182dbdb20f7cc1bdc0aaf` includes merged test-only PR #188 (FrozenEstimatePdfShapeTest). Its exact pre-merge head `a47203f33b3574fdb2e3ed1488152731c0a9caec` passed [Android FULL #1396](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46070763325) and [CMP FULL #1133](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46070793579), addressing P7A post-merge Android #1394's Looper failure; CMP #1131 passed. Owner requested stopping redundant #188 post-merge FULL runs: CMP #1134 cancelled; Android #1397 was still running when checked. Neither is P7B evidence. No change to CI triggers or mandatory P7B gates.

Remaining: exact updated-head QUICK, owner-triggered Android/CMP FULL, owner Ready/merge and closing #49 after acceptance. No broad repeat APK/UI suite; physical skipped cases and provider limitations are documented. P7 completion is conditional on merge. Next planned product phase: P8/#177 (settings/profile and full estimate numbering constructor, coordinated with #137/#145/#114); separate planning and explicit implementation authorization required. Firebase #174, branding #171, native iOS/Windows integration after #138/#42 remain independent. Do not start them in P7B. Earlier CURRENT/NEXT entries below are historical where inconsistent.

## HISTORICAL — P7A integrated; P7B technical planning approved (27.11.2026)

Owner merged [PR #185](https://github.com/aleks-nl5/andrey-ceilings-android/pull/185) into main on 27.11.2026 at `cb3632b3639793012d473ba28ece9d0f705549d9`. Exact tested pre-merge head `5045acf8c1cb3aab903f5dd456e33f2ac6f94e91`: [QUICK #298](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46061553788), [Android FULL #1393](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46061677242), [CMP FULL #1130](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46061700266) all SUCCESS (both FULL attempt 1, all jobs and receipts verified). Android 0.6.3, schema v25. Owner UI acceptance on preceding APK; physical backup/restore and performance deferred to P8.

Owner explicitly directs completing P7A and preparing/merging documentation #186 without waiting for automatic post-merge FULL. [Android FULL #1394](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46067956751) and [CMP FULL #1131](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46067956960) on merge SHA were IN PROGRESS at verification, not passed. Do not cancel them; verify actual outcomes before the next production merge and investigate/fix or revert any real regression. This is a sequencing decision, not a change to CI/merge policy.

[Final P7A acceptance record](P7A_PREMERGE_ACCEPTANCE.md). #49 remains OPEN through P7B. [P7B technical contract and Codex handoff](P7B_CODEX_HANDOFF.md): all 36 decisions approved; one production Draft PR, Android-first local alarms and system calendar integration, additive v25→26, mandatory reuse of established shared CMP UI components and patterns. P7B implementation awaits documentation merge and separate owner authorization. Do not begin P8, Firebase, branding or team sync. Owner-only Ready/merge. Earlier P7A planning and implementation instructions below are historical.

## HISTORICAL — P7A technical plan approved (27.11.2026)

46 product + 26 technical owner decisions: [P7 specification](P7_CALENDAR_SPEC.md), [P7A technical contract and Codex handoff](P7A_CODEX_HANDOFF.md). One Draft implementation PR after #184 merge and separate owner authorization. P7A: additive v24->25, bounded recurrence, shared calendar, dashboard/object/search/settings, focused tests; P7B separate. #49 open. No production or CI changes in planning.

# HISTORICAL — P7 product planning complete (27.11.2026)

[46 approved decisions and initial audit](P7_CALENDAR_SPEC.md) for #49. P7A core and CMP calendar; P7B notifications/system integration. Technical planning next, separate implementation approval required. P6 postmerge FULL #1390/#1127 SUCCESS, all four P6 issues closed.

# HISTORICAL — P6 integrated; P7 calendar planning next (27.11.2026)

Owner merged [PR #183](https://github.com/aleks-nl5/andrey-ceilings-android/pull/183) on 27.11.2026 at `93baa187a924bf4b163973ddc195e13e311f559d`. Exact premerge head `fb5ad4aeb221db8df6771eb35f6a96f0fd24a293`: [QUICK #260](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45918427259), [Android FULL #1389](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45919835568), [CMP FULL #1126](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45919853861) all SUCCESS (attempt 1, all jobs and receipts verified). P6B postmerge FULL #1386/#1123 verified SUCCESS. P6C postmerge [Android #1390](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45922541589) and [CMP #1127](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45922541626) SUCCESS on merge SHA (all jobs and receipts verified 27.11.2026). QUICK #261 (Ready transition, identical SHA) cancelled after merge; #260 remains the exact-SHA proof. P6 postmerge gate fulfilled. No schema change (v24).

P6 implementation delivered: P6A compact Object, P6B persisted consolidated estimates, P6C shared registries, central creation, exact revision routing, dashboard preferences and session-scoped reactive caches. #136/#140/#77 implementation complete; #141 physical APK scroll/return acceptance confirmed by owner on 27.11.2026 and closed. Owner merge confirmed. A separate quantified 100/1,000-ceiling performance measurement was not recorded; do not claim it as performed. Remaining release checks belong to #138. No automatic reparenting of ceilings; a future move function requires separate approval.

Next: P7 [#49](https://github.com/aleks-nl5/andrey-ceilings-android/issues/49), real planned work events and calendar. Begin product/technical audit on merged main only: separate internal event CRUD/reactive dashboard and calendar from external free/busy, notifications and system integration increments. Existing empty calendar must remain honest until real records exist. Verify schema/backup/restore, stable UUIDs, timezone/DST, ownership, localization, and #141 list-return policy. Production scope and implementation require separate owner approval; P8/#177, Firebase #174, branding #171 remain separate. Owner-only Ready/merge. No CI policy change in this documentation PR.

See [P6C implementation and completion](P6C_IMPLEMENTATION.md). Earlier CURRENT/NEXT entries are historical where inconsistent.

## P6C implementation and APK acceptance (26.11.2026)

[P6C implementation and APK acceptance](P6C_IMPLEMENTATION.md) records the shared registries, dashboard, central action and return context. Owner APK acceptance and the integration gates are pending.

## P6C technical planning complete (26.11.2026)

All 35 product + 15 technical decisions approved. [P6C technical plan and Codex handoff](P6C_CODEX_HANDOFF.md): one production Draft PR after separate owner authorization, #141 across all five registries, #140/#77, bounded reactive metadata, reuse P6B finances, local dashboard personalization. Static audit complete for planning; query plans and runtime performance still require verification. P6B completion docs #181 merged; verify post-merge FULL before next production merge.

# HISTORICAL — P6B complete; P6C next (26.11.2026)

Owner merged [PR #180](https://github.com/aleks-nl5/andrey-ceilings-android/pull/180) on 26.11.2026 at `f96e8e4875e57032bafe8071a0d7f78c532b0b17`. P6B is accepted and integrated, schema v24. Owner physical APK acceptance 10/10; static review found no blocking production defect. [QUICK #245](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45877641887), [Android FULL #1385](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45881830423) and [CMP FULL #1122](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45881859607) all SUCCESS on exact pre-merge SHA `6788d89b95026fff6b901d22b511fa1c8ada0be4` (FULL attempt 1). Android instrumentation and signed-release open/recovery, Windows SQLCipher/JVM, macOS Desktop/JVM and iOS Simulator SQLCipher jobs succeeded. #143A baseline Android #1383 and CMP #1120 (attempt 2) succeeded; #143 is closed.

Owner explicitly directs closing P6B and proceeding without waiting for automatic main FULL. [Android FULL #1386](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45887037327) and [CMP FULL #1123](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45887037334) were IN PROGRESS on merge SHA at this checkpoint, not reported as passed. Verify their actual results before the next production merge; investigate/fix or revert any real regression. This is a one-time sequencing decision, not a change to CI/merge policy. #136 stays OPEN through P6C.

Next: P6C [#140](https://github.com/aleks-nl5/andrey-ceilings-android/issues/140), 35 approved product decisions: global Ceilings/Quotes registries, dashboard and personalization, central + and navigation (#141/#77 coordination). Technical audit on merged main and a bounded owner-approved implementation handoff are still required; no production implementation authorization in this record. P7 calendar #49, P8/#177, Firebase #174 and branding remain separate. Keep current CI scope: no routine pre-v21 historical-only tests, retain real migrations/restore, current DB/SQLCipher and transactional/domain/PDF proofs; no broad UI suite. Owner-only Ready/merge.

Canonical [P6B acceptance record](P6B_IMPLEMENTATION.md) and [P6 contract](P6_OBJECT_CONSOLIDATED_SPEC.md). Older planning and CURRENT sections are historical where inconsistent.

---

## OWNER DECISION — #143A / #177 split (26.11.2026)

Owner approved the technical plan revision: [#143A](https://github.com/aleks-nl5/andrey-ceilings-android/issues/143) core before P6B, full CMP numbering constructor and profile in P8 [#177](https://github.com/aleks-nl5/andrey-ceilings-android/issues/177) with #137/#145/#114. [Codex handoff](ISSUE_143A_CODEX_HANDOFF.md). This supersedes earlier conflicting requirements to retain pre-v22 test estimates, continue pre-v22 counters, and implement the full editor/profile now. One-time transactional v21→v22 purge of pre-v22 estimate documents/receipts/history/counters only (including on supported older backup restore); preserve all other business data, backup files, encryption, independent project status. Start new numbering at 1. All post-v22 immutable history/number uniqueness remain mandatory. No production code before P6A post-merge Android FULL #1377 and CMP FULL #1114 succeed. P6A PR #173 merged at `f1a5c394`; pre-merge checks and physical APK accepted; post-merge [Android FULL #1377](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45779292313) and [CMP FULL #1114](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45779292252) both SUCCESS on that merge SHA (verified 26.11.2026). P6A complete. #136 stays open. Codex may implement #143A after the gate, no autonomous merge. P6B → P6C → P7 → P8/#177. No broad UI suite or P6B implementation here.

# HISTORICAL — P5 delivered and accepted; P6 planning / integration gate (25.11.2026)

P5B #156/#157 and P5C #161/#162 merged. [P5D #164](https://github.com/aleks-nl5/andrey-ceilings-android/issues/164) / [Merged PR #166](https://github.com/aleks-nl5/andrey-ceilings-android/pull/166) implements the [UX contract](P5D_UX_SPEC.md); [implementation and acceptance record](P5D_IMPLEMENTATION.md) supersedes the historical pre-implementation [audit](P5D_TECHNICAL_AUDIT.md).

**Current gate:** owner APK accepted ([record](https://github.com/aleks-nl5/andrey-ceilings-android/pull/166#issuecomment-7166726396)); independent [review](https://github.com/aleks-nl5/andrey-ceilings-android/pull/166#pullrequestreview-6059682526) P1/P2 addressed in `675bd66`, regression compilation in `46f9015`, common Kotlin numbering compatibility in `c8a9b9c`, pre-v21 migration proof reads in `ee66b54`. [QUICK #189](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45658089533), [Android FULL #1367](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45658264031) and [CMP FULL #1104](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45658307795) all SUCCESS on exact tested SHA `ee66b542ca2442c5f3835a9ac505964cbb5b9be0`. Android instrumentation and signed-release recovery, Windows JVM/SQLCipher, macOS JVM/Desktop compilation and iOS Simulator/SQLCipher succeeded. The subsequent Markdown-only acceptance record is not a FULL run on a different SHA. Owner merged #166 into main at `523a37da3be3ead8895f70737aedd6b9adff08e0`. Owner explicitly closed #164, #95, #76 and #71 after acceptance/audit. [Android FULL #1368](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45668216284) and [CMP FULL #1105](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/45668216320) both SUCCESS on merge SHA `523a37da3be3ead8895f70737aedd6b9adff08e0` (verified 25.11.2026). P5D post-merge gate fulfilled; current main `e4ceda0` differs only in Markdown; its own FULL #1370/#1107 were still running at handoff. Verify latest main CI before subsequent merge; fix/revert on failure. #154 remains OPEN and is tracked separately.

**Canonical P5D decisions:** one live pre-Save KMP pricing engine and one individual quote series per ceiling; explicit Save, exact immutable versions/receipts, percent or fixed discount, one APPROVED across the whole ceiling, no separate selected-quote UI, PDF only, protected logical deletion and continuation after all versions are deleted without reusing numbers. Explicit optional selection persists across approval changes; relevant unresolved omissions participate in approved-document drift warnings. Master-first, CMP resources, existing security/storage guarantees and current CI policy remain binding.

**After P5D:** PDF layout/compact pagination and printed display numbering are separate follow-up work, not a financial rewrite. Deferred placement indicators/filter were moved from #76 to [#168](https://github.com/aleks-nl5/andrey-ceilings-android/issues/168), separate low-priority backlog; do not expand P6 or implement without owner approval. Subsequent roadmap work requires owner approval. Older CURRENT sections below are historical where inconsistent.

---

# DEFERRED — Libellaro: Firebase App Distribution та Crashlytics (26.11.2026)

**30 рішень погоджено (№22–30 уточнюють попередній контракт); підготовчий аудит F0 дозволено паралельно з #143.** [Канонічний контракт](FIREBASE_DISTRIBUTION_PLAN.md), [Issue #174](https://github.com/aleks-nl5/andrey-ceilings-android/issues/174). Не змінює порядок P6, календаря, налаштувань, калькулятора, локалізації. Ізольований runtime-прототип, інфраструктура та production F1–F6 потребують окремого погодження.

| Етап | Результат |
|---|---|
| F0 | Підготовчий аудит + ізольований прототип стандартного SDK: auth, прогрес/інсталятор, process death, бар'єр записів/backup, expiry, Android verification/privacy. |
| F1 | Spark, закрита група, персональні запрошення/посилання, перший ручний signed APK, окремий приватний архів. |
| F2 | Manual-only GitHub Actions; exact main SHA Android + CMP FULL success; ручний versionName, монотонний versionCode, changelog, приватний `libellaro-releases`; нагадування за 15 днів до expiry, ручна повторна доставка ідентичного APK. |
| F3 | Окремий екран, добровільна авторизація, 24h/manual check, компактний індикатор, ручне оновлення через SDK, попередження про мобільну мережу, прогрес без unsupported cancel, ручний retry. |
| F4 | Бар'єр записів і захищений backup до download, warning/override, cleanup лише після доведеного здорового завершення або скасування без install, recovery і stable migrations. |
| F5 | Crashlytics opt-in, відкликання згоди, privacy/redaction; без Analytics/Performance Monitoring. |
| F6 | Scoped CI, незалежний review, фізичний Android APK, recovery/upgrade acceptance. |

Firebase — лише Android delivery/updates та діагностика; не cloud database/sync, не обов'язковий account, не Windows/iOS release. Стандартний SDK без Cloudflare/custom backend. Offline-first, чинний package/signing key, звичайний backup та PR CI зберігаються. F0 не завершено; документ не є runtime evidence. За обмежень повернутися до власника.

---

# NEXT — P6 «Об'єкт» і зведені кошториси (25.11.2026)

**#144 завершено (25.11.2026).** [PR #170](https://github.com/aleks-nl5/andrey-ceilings-android/pull/170) злито, [#144](https://github.com/aleks-nl5/andrey-ceilings-android/issues/144) закрито. Android більше не планує автоматичний backup після змін БД. Розклад, фоновий і ручний режими, наявні копії, retention та відновлення збережено.

**Продуктове планування погоджено власником (27 рішень). Окремий дозвіл на реалізацію охоплює P6A.** Канонічний [P6 spec + первинний технічний аудит](P6_OBJECT_CONSOLIDATED_SPEC.md), [#136](https://github.com/aleks-nl5/andrey-ceilings-android/issues/136), документаційний [PR #167](https://github.com/aleks-nl5/andrey-ceilings-android/pull/167). P5D merged; #164/#95/#76/#71 закриті власником. Перед кодом підтвердити post-merge FULL, перевірити залежності на актуальному main та погодити bounded handoff. Не вважати початковий аудит завершеним технічним проєктуванням або результатом runtime benchmark.

**P6A технічний напрям погоджено 25.11.2026:** [детальний аудит та acceptance §A.1](P6_OBJECT_CONSOLIDATED_SPEC.md#a1-p6a--погоджений-технічний-напрям-25112026-follow-up). Повторно використовуємо CMP екран/Store; легка пакетна frozen SQL metadata-вибірка в межах об'єкта, без N+1 і live pricing; погоджена сума з individual до P6B. Спільна CMP-мініатюра лише збереженого зовнішнього контуру для видимих карток. Обмежений кеш у пам’яті за сесією БД, UUID стелі та вмістом контуру. Рішення від 25.11.2026 замінює вимоги щодо відображення розміщень і залежного від них кешу. Baseline і порівняння фізичного Android 1/10/30 стель, nonblocking first content, scroll, локальна інвалідація. P6A не реалізує P6B; зберігає перехідний transient consolidated шлях до P6B. Після P6A окремо виконуються #143 і P6B.

**P6A final review (26.11.2026):** власник прийняв APK 11/11 до фінальних виправлень. Сумісність із несумісними історичними замірами більше не потрібна; безпечний стан недоступності, без міграцій, видалення записів чи реконструкції геометрії. Історія immutable кошторисів зберігається. Остаточне прибирання старих UI/маршрутів — P6C #140 після аудиту. P6A: транзакційна перевірка активної стелі/об'єкта при погодженні, окремі стани читання фінансів. Фінальні QUICK/FULL і порівняння продуктивності 1/10/30 стель ще не підтверджені.

**Додаткові погодження P6B / #143 (25.11.2026):** пряме скасування включеного individual approval → після підтвердження атомарно consolidated SENT; deleted carry source → явна заміна/виключення, Save blocked. #143: незалежні щорічні лічильники default, max-based перемикання, завжди різні префікси, без reset при зміні префікса/шаблону; legacy current-year continuity без нового suffix. Єдиний редагований конструктор з готовими шаблонами, змінними в позицію курсора, довільними дозволеними символами, preview, validation; спільний шаблон default, окремі опціональні. [Повний контракт](P6_OBJECT_CONSOLIDATED_SPEC.md), #143 до P6B. Технічний аудит та окрема авторизація реалізації залишаються необхідними.

## Запропонована послідовність після P5D

| Етап | Scope | Залежність / критерій |
|---|---|---|
| Завершення P5D | #166 merged; #164/#71/#76/#95 closed; main FULL — див. статус вище | #168 окремий low-priority backlog; #154 localization окремо, OPEN |
| Безпека даних | [#144](https://github.com/aleks-nl5/andrey-ceilings-android/issues/144) — закрито, PR #170 злито | Видалено backup після змін БД, збережено наявні копії, розклад, фоновий і ручний режими |
| P6A — завершено | [#136](https://github.com/aleks-nl5/andrey-ceilings-android/issues/136) — компактний Об'єкт, стелі, клієнт, summary | Nonblocking open; фізичний Android 1, 10 і 30 стель, до/після; без fake consolidated state |
| Нумерація — #143A завершено | [#143](https://github.com/aleks-nl5/andrey-ceilings-android/issues/143) — без суфікса, shared/independent counters, prefixes | До P6B; незалежно від P6A за потреби; атомарна унікальність, незмінність старих номерів |
| P6B — завершено | #136 — збережені зведені кошториси, версійність, транзакційні статуси, PDF | Verified frozen sources, migration/backup/restore, інтегроване APK-приймання P6A/B |
| P6C — інтегровано | [#140](https://github.com/aleks-nl5/andrey-ceilings-android/issues/140) — глобальні Стелі/Кошториси, центральний +, пошук | PR #183 merged; QUICK/FULL verified; physical scroll acceptance #141 closed; main FULL verified SUCCESS |
| P7 — фінальне приймання | [#49](https://github.com/aleks-nl5/andrey-ceilings-android/issues/49) — робочий календар | P7A merged; P7B #187 реалізовано, фінальні QUICK/FULL і злиття ще попереду |

Порядок P6A та #143 — пропозиція delivery, нумерація обов'язково перед P6B. Подальша Android-first [#138](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138) дорожня карта: CMP Settings (#137/#145, #114), незалежний калькулятор #139, інкрементальна локалізація і стабілізація → перший Android-реліз за окремими рішеннями власника. Windows/iOS продуктові hosts #42 та sync #123–127 відкладені, shared KMP/CMP перевірки зберігаються.

## Ключові продуктові зміни P6

- Об'єкт: єдиний вертикальний список, адреса/площа/периметр/погоджена сума → статуси роботи й оплати → клієнт → примітки → Стелі → Зведені кошториси; existing chrome/градієнти/FAB. Компактні мініатюри збереженого зовнішнього контуру, збережені суми зі статусом справа, без N+1 або live repricing. Погоджений підсумок P6A складається з погоджених індивідуальних сум по одній на стелю. P6B додає правило manifest погодженого зведеного.
- Зведений: одна серія на об'єкт, максимум одна approved vN, відкритий список, повноекранний CMP, точний immutable manifest; preselect approved individual, manual rejected allowed, deleted excluded; нова версія або exact carry без дубля. Додаткова fixed/percent знижка; **явний Save до PDF/друку/поширення**; детальний PDF з frozen даних, без архіву PDF bytes.
- Статуси та logical deletion: атомарне погодження зведеного й включених individual, підтвердження при зміні включеного погодження, default-off checkbox для скасування пов'язаних погоджень, share handoff DRAFT→SENT для включених чернеток. Захищене видалення, історичний доступ до tombstones, approved-only загальні/локальні drift warnings. Робота й оплата незалежні.
- Ці рішення замінюють стару концепцію transient export, окремого selected UI, згорнутих груп, відсутності загальної знижки. Повний контракт — у P6 spec; не використовувати історичні фрагменти roadmap для суперечливих рішень. No new broad UI suite; resource-backed localization, domain/finance/PDF/DB/restore proofs, owner APK + review + owner-only merge.

---

# P5C — спільний редактор контуру (24.11.2026)

[P5C #161](https://github.com/aleks-nl5/andrey-ceilings-android/issues/161) розробляється стеком над [P5B #157](https://github.com/aleks-nl5/andrey-ceilings-android/pull/157) у `feat/p5c-contour-workspace`. Створення та редагування використовують спільний редактор. Поточні розміри проходять доменну валідацію перед розрахунком або записом. Canvas показує умовний контур для неповної чернетки, а рендер PDF використовує заморожену геометрію. [Контракт і приймання P5C](P5C_CONTOUR_WORKSPACE.md).

Приймання включає окремі ручні Android і CMP FULL на SHA P5C, перевірку APK власником і незалежне рев’ю. Після злиття P5B інтегрований SHA потребує нових перевірок.

---

# HISTORICAL — P5B unified POINT / LINE / AREA UX (owner authorized 22.11.2026)

**Accepted prerequisites:** P5A [#132](https://github.com/aleks-nl5/andrey-ceilings-android/pull/132), CI optimization including owner-merge-only automatic FULL [#152](https://github.com/aleks-nl5/andrey-ceilings-android/pull/152), and L0/L1 localization [#155](https://github.com/aleks-nl5/andrey-ceilings-android/pull/155) merged. [#155](https://github.com/aleks-nl5/andrey-ceilings-android/pull/155) is on `main` at `492ca12d833fe3d7c8008667c2b0bdabcbd0bf9e`. Post-merge Android and Windows/iOS FULL checks were **in progress at P5B kickoff**; verify outcomes before reporting them. Older milestones below are historical where superseded.

**Now authorized:** [#156](https://github.com/aleks-nl5/andrey-ceilings-android/issues/156) is the **single** POINT/LINE/AREA UX implementation issue, covering shared add→preview→precise editing→draft→atomic Save/reopen on the persistent CMP Canvas, normal/fullscreen selection/drag/pan/pinch, LINE rubber-band and default smart snap, AREA/POINT editing and six deferred P5A manual acceptance scenarios. Use **one Draft PR** `feat/p5b-unified-elements-ux`, [P5B Codex handoff](P5B_CODEX_HANDOFF.md) and [owner-approved P5B UX spec](P5B_UX_SPEC.md). Preserve domain geometry and existing finances/immutable records; all new user strings use L1 shared resources, while user price names never get translated. PR FAST/TARGETED; automatic FULL after owner merge only; independent review and owner APK acceptance before merge. Do not claim implementation complete from this documentation-only kickoff.

**Owner override 23.11.2026:** Quick selection/replacement of CANVAS/PRIMARY_PROFILE sets approval to `APPROVED` in draft automatically, including explicitly reselecting same previously `DISCUSSING` row; single overall Save and no auto-changes to untouched legacy/material rows or additional work. No extra confirmation UI. [P5B UX spec §1.1](P5B_UX_SPEC.md); frozen estimates and approval-sensitive pricing remain protected.

**P5B live geometry indicators — owner 23.11.2026:** implement **always-visible area/perimeter only** in a thin icons+values row under the existing top transparent gradient in normal/fullscreen, updating from valid `MeasurementEditState.draft` **before Save**; if invalid, don't show saved fallback or 0. **Live price third indicator is postponed to P5D**; no dummy column in P5B, no new pricing engine work. [P5B UX spec §1.2](P5B_UX_SPEC.md).

**Separate slices:** **P5C** is tracked in #161; **P5D** in-memory pre-Save draft pricing, fourth saved «Кошториси» tab and version selection. **Quick «Полотно» / «Основний профіль» selection is in P5B**, per [owner-approved UX spec](P5B_UX_SPEC.md) and discovery §6.4. #71/#76/#95 remain umbrella OPEN until corresponding product acceptance; #154 localization foundation is independently trackable. No bleed into unrelated workstreams.

**Owner P5B extension (22.11.2026):** UI must not show X/Y/coordinate labels; direct LINE endpoint drag adjusts length and angle, AREA polygon vertex/rectangle corner drag adjusts shape; actual wall-direction parallel snapping must work away from walls and during LINE endpoint editing. Test real gestures, geometric constraints, Undo/Redo and Save/reopen; [single UX contract](P5B_UX_SPEC.md) §4.1. Internal world-mm retained. These are P5B blockers; P5C/P5D scope unchanged.

---

# HISTORICAL — P5A implementation, owner authorized 19.11.2026

Following docs-only [PR #130](https://github.com/aleks-nl5/andrey-ceilings-android/pull/130) merged to main, active P5 slice is **[issue #131](https://github.com/aleks-nl5/andrey-ceilings-android/issues/131) / [Draft PR #132](https://github.com/aleks-nl5/andrey-ceilings-android/pull/132)** in `feat/p5a-ceiling-workspace`. Codex [handoff](P5A_CODEX_HANDOFF.md) is authoritative for the next implementation: single persistent CMP Canvas + model, contextual Contour/Elements/Cost panel and full existing functionality in normal/fullscreen. Create/edit existing measurements must keep functioning; new measurement creation workflow retains current screen until P5C. Initial Draft PR contains documentation only.

**Next P5 delivery slices AFTER separate owner approval:** **P5B** = one **unified** POINT + LINE + AREA interaction/redesign task (not three issues), LINE default parallel-to-wall smart snapping; **P5C** = invalid contour diagnostics, exterior vertex letters, AB orientation/fit; **P5D** = quick CANVAS/PRIMARY_PROFILE catalog selectors and true KMP in-memory unsaved draft price preview. Future multi-turn polyline is separate. Preserve SQLCipher/WAL/backup, exact geometry, immutable frozen quotes/PDF. Follow final-SHA all-platform CI, independent code review, owner APK and owner-only merge.

## Нова постійна вимога — локалізація StelaPro (22.11.2026)

**Власник підтвердив: багатомовність була початковою вимогою, яку не перенесли в реалізацію.** Визнати її обов'язковою архітектурною вимогою для Android/iOS/Windows; чинний стан — hardcoded українська в CMP/Android, статусах, датах, starter-прайсі та PDF. **Реалізації, перекладів і CI-gate ще немає.**

**Пріоритет:** в найближчому окремо узгодженому архітектурному етапі виконати інвентаризацію (L0) і спільний фундамент (L1) **до подальшого значного нарощування UI**; далі інкрементально мігрувати екрани (L2), окремо **інтерфейс** прайсу та frozen документи (L3), перевірити наступну локаль на Android/Windows/iOS (L4). Не змішувати з поточним P5A/P5B та не починати реалізацію без окремого погодженого issue/PR.

**Непорушні правила:** українська — source/fallback; нові UI тексти — через resources/тимчасово централізовані до L1; мови UI/PDF, валюта, формат чисел — окремі налаштування; **не перекладати назви позицій/груп прайсу (включно з seed) у UI або PDF**, не переписувати frozen vN, точні суми, SQLCipher/backup, ID чи geometry. Після L1 — baseline-aware CI check на новий hardcode, тести локалізації/збереження даних і звичайні final-SHA gates.

**Канонічний контракт:** [docs/architecture/LOCALIZATION_STRATEGY.md](architecture/LOCALIZATION_STRATEGY.md); [AGENTS.md](../AGENTS.md) — обов'язкові правила для Codex/PR. Конкретні локалі та розбивку на issues визначає власник.


---

# HISTORICAL — P4 completed; P5 UX discovery (#95), 19.11.2026

**P4 closed:** owner merged [PR #129](https://github.com/aleks-nl5/andrey-ceilings-android/pull/129) on 19.11.2026 (merge SHA `8e2aac33775ff5843febabbcaf9d31be32362945`). [#128](https://github.com/aleks-nl5/andrey-ceilings-android/issues/128) completed; umbrella [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44) closed/completed after [final audit](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44#issuecomment-7019985840). Frozen individual and selected-room PDF remain working baseline; SQLDelight/SQLCipher schema **v20**.

**NEXT — PRODUCT/UX PLANNING, NOT IMPLEMENTATION:** [#95](https://github.com/aleks-nl5/andrey-ceilings-android/issues/95) and [P5 UX discovery brief](P5_UX_DISCOVERY.md). Work with owner to review current real master flows: one ceiling → contour/measurement → optional placement/work items → live price → explicit saved immutable estimates. Resolve documented LINE complexity, contextual controls, preview feedback, reliable hit testing and real touch E2E. Compare practical phone and desktop UX before choosing a design. Only after owner approves an explicit narrow interaction slice should Codex start implementation.

**Unchanged scope boundaries:** no reinterpretation of immutable financial revisions, public numbers, historical drawings/PDF or SQLCipher backups through UX work; no unapproved new DB/data model. [#70](https://github.com/aleks-nl5/andrey-ceilings-android/issues/70) arbitrary-angle solver, [#71](https://github.com/aleks-nl5/andrey-ceilings-android/issues/71)/[#76](https://github.com/aleks-nl5/andrey-ceilings-android/issues/76) broader ceiling concepts, [#78](https://github.com/aleks-nl5/andrey-ceilings-android/issues/78) catalog, [#114](https://github.com/aleks-nl5/andrey-ceilings-android/issues/114) Settings issuer, [#42](https://github.com/aleks-nl5/andrey-ceilings-android/issues/42) runnable hosts, [#123](https://github.com/aleks-nl5/andrey-ceilings-android/issues/123) colleague sync remain independently planned.

**Process:** docs-only discovery PR; later bounded developer-ready issues and Draft PRs; co-evolve tests, same-final-SHA Android + Windows/iOS CI, independent code review, owner APK acceptance; owner alone merges.

---

# HISTORICAL — P4C4 selected-room consolidated frozen PDF (#128), 19.11.2026

**Accepted main:** [PR #122](https://github.com/aleks-nl5/andrey-ceilings-android/pull/122) **MERGED by owner** 19.11.2026, merge SHA `ecfc028c00d374ae90796b58a0a26d3bb0110e83`. #121 completed/closed; previous bug repaired with SQLCipher schema **v20**. P4C3 individual frozen-vN PDF [PR #120](https://github.com/aleks-nl5/andrey-ceilings-android/pull/120) accepted; never regress individual PDF.

**Now authorized:** [Issue #128 P4C4](https://github.com/aleks-nl5/andrey-ceilings-android/issues/128): select explicitly one persisted saved immutable revision per chosen room in project Details, compose frozen-only per-room sections with existing P4C3 A4 document model and a final aggregated payable total; support preview/presentation on shared CMP + Android PDF Save/Share/Print. Use [independent Codex handoff](P4C4_CONSOLIDATED_PDF_HANDOFF.md), branch `feat/p4c4-consolidated-frozen-pdf`, **one Draft PR**. The first commits contain planning docs only; implementation/CI/owner APK approval must still be obtained in this new PR.

**Invariants:** project total = checked SUM of each selected revision's saved **finalCents after its individual discount** (do not confuse existing `ConsolidatedEstimateEngine.FrozenIndividualDocument.subtotalCents` with `QuoteAmounts.finalCents`). No current repricing, number allocation, consolidated estimate DB writer, hidden latest/selected revision, new SQL schema, selected pointer/status changes or fallback to unverified DTO receipts. Wrong/missing/duplicate/cross-project/overflow/failed proof sources block export. Use existing frozen format 1/2/3 exact Long money and P4C3 draw/layout; no issuer/photo storage (#114).

**Gates:** common + Android SQLCipher/WAL/backup + Windows Desktop + iOS native tests on same final commit; independent code review; owner APK acceptance; owner alone Ready/Merge. Umbrella #44 remains OPEN through P4C4 development; after accepted merge review whether P4 is complete and close #44 if all contract items satisfied.

**After P4C4:** #95 comprehensive drawing/placement UX (future owner planning); independent backlog #114 Settings issuer, #78 price catalog, #42 hosts, #70 angle solver and low-priority #123–127 offline colleague synchronization. No scope bleed into P4C4.

---

# HISTORICAL — repair live pricing after placement (#121), 18.11.2026

**Accepted main:** [PR #120](https://github.com/aleks-nl5/andrey-ceilings-android/pull/120) was MERGED by the owner on 18.11.2026, merge SHA `17650881737f290e0da9e07c4015faa4da8616bc`. P4C3's individual frozen-vN A4 PDF + CMP preview + Android Save/Share/Print and polygon vertex letters are completed; Android/Windows/iOS same-SHA CI, code review and owner APK acceptance passed. Schema remains v19.

**Now authorized:** [issue #121](https://github.com/aleks-nl5/andrey-ceilings-android/issues/121), an **independent bug-fix** for `INVALID_SOURCE` after drawing placement. [Standalone Codex handoff](ISSUE_121_PLACEMENT_PRICING_CODEX_HANDOFF.md); one Draft PR on `fix/issue-121-placement-live-pricing` from current merged main. Chandelier is the actual POINT example the owner tested; other point objects and line/area/obstacle must be independently checked, not assumed broken. Work only on diagnosed KMP live pricing/measurement/SQLDelight integration, preserving actual invalid-data rejection, frozen finance and PDF. Do not merge until same final-SHA Android/Windows/iOS CI, independent review and physical owner APK acceptance.

**Following (independent):** P4C4 selected-room frozen consolidated PDF, then further umbrella #44 work. Separate roadmap/backlog: #95 drawing redesign, #114 Settings issuer, #42 hosts. [#118](https://github.com/aleks-nl5/andrey-ceilings-android/issues/118) permanent Test & CI co-evolution policy now lives in `AGENTS.md` as merged P4C3. The preceding P4C2→P4C3 roadmap section below is historical, not the active handoff.

---

# ARCHIVED — after merged P4C2, P4C3 PDF plan (18.11.2026)

**Accepted main:** [PR #117](https://github.com/aleks-nl5/andrey-ceilings-android/pull/117) merged 18.11.2026, main `132f437a6f8e5aa3f4e620e56bf1d71c038cf376`, SQLDelight/SQLCipher schema v19; completed [#116](https://github.com/aleks-nl5/andrey-ceilings-android/issues/116). Independent editable client proposals v1/v2/v3 preserve per-revision workflow status and separately explicit chosen pointer; format-3 area quantity policy rounds `13.7608 → 13.761 m²` HALF_UP before line cents. Final PR evidence: Android #1215, Windows/iOS #965 succeeded on final feature SHA, independent static review PASS and owner APK positive smoke. Prior “keep PR #117 Draft” statements below are historical and superseded.

**Next approved independent slice:** [P4C3 issue #119](https://github.com/aleks-nl5/andrey-ceilings-android/issues/119) / [Codex handoff](P4C3_PDF_HANDOFF.md), implementation in existing `feat/p4c3-frozen-pdf-document` Draft PR. Individual selected frozen revision PDF, shared KMP document model + CMP preview and limited presentation editor, save/share via safe thin adapters; no financial edits/current repricing/latest inference. Future current issuer/company/logo from Settings (#114) and object photos get optional hook only; **no extra historical issuer profile/photo storage**. Existing legacy Android PDF path must remain functional, format-3 exact money not through legacy Double. No auto-delete, no P4C4 in this slice.

**Following:** P4C4 selected-room frozen-only consolidated PDF with one explicit revision per selected room, same document-section model. Umbrella #44 remains open until P4C4 acceptance. #118 permanent test/CI co-evolution policy included in this planning branch's `AGENTS.md`; close #118 only after merge. #95 redraw, #42 hosts, #70 arbitrary-angle geometry, #114 full Settings profile stay separate.

**Gate:** Codex implementation, shared/native SQLCipher + PDF checks, final same-SHA Android/Windows/iOS CI, independent code review, physical owner APK acceptance. Owner alone merges. No implementation/CI success claimed by docs-only handoff.

---

## Owner-approved area rounding — 17.11.2026 (current)

The owner reproduced INVALID_SOURCE with two rectangle sides entered to hundredths (4.12 × 3.34 → 13.7608 m²). The coherent geometry reader succeeds; the actual blocker was CANVAS QUANTITY_PRECISION. The owner explicitly chose: round captured area HALF_UP to 0.001 m² first, then calculate row cents. For example, at 100 UAH/m²: 13.7608 → 13.761 → 1376.10 UAH. This rule applies in both creation contexts and to current-source revisions. Original dimensions/drawing/area remain unchanged; manual quantities and perimeter retain their existing precision contract.

Affected new frozen documents use format 3 with an explicit versioned area quantity policy; existing format 1/2 payload bytes and content proofs remain unchanged. Schema v19 adds only a capability marker migration (18.sqm, no row changes), so older distributed clients reject unsupported documents rather than opening them as v18. Preserve per-revision status, explicit chosen pointer, operation receipts, exact Long money, backup and SQLCipher. UI shows measured area separately from rounded billable source quantity. Native v18→v19 lifecycle and encrypted snapshot proofs include legacy and format-3 documents.

Deletion and workflow-policy issue #118 remain deferred. Keep PR #117 Draft for independent review and owner APK re-test. Verification results are recorded in the PR; do not infer native success from compilation.

---

## Owner APK corrections — 17.11.2026 (supersedes older P4C2 workflow/list rules)

Continue only Draft PR #117 / issue #116. Owner found two blocking defects: global Measurements creation must yield coherent live pricing, and v1/v2/v3 must remain independent client proposals. Persist workflow status and optimistic CAS per revision UUID; append creates only the new revision DRAFT and preserves older statuses. All versions must be visible/actionable in global/project/measurement lists. Persist an explicit CAS-protected selected revision separately; newest is not automatically chosen. Migrate v16/v17 losslessly to v18: only the latest revision receives the known old series status; earlier unknown metadata is shown as not recorded, never fabricated or offered as a fifth status. Preserve immutable exact financial/geometry payloads, receipts, numbering, SQLCipher/WAL/backup. Update affected common and physical platform tests with the contract.

**Deletion is explicitly deferred:** no estimate delete CTA, command, migration or tests in this PR. Owner APK re-test and independent review are required after corrections. Keep Draft; owner alone chooses Ready/Merge/issue closure. Canonical updated requirements: https://github.com/aleks-nl5/andrey-ceilings-android/issues/116 and https://github.com/aleks-nl5/andrey-ceilings-android/pull/117#issuecomment-6957446280.

---

# HISTORICAL roadmap — P4C2: immutable v2/v3 sourced from current measurement (09.11.2026)

**Accepted baseline:** Owner merged [PR #115](https://github.com/aleks-nl5/andrey-ceilings-android/pull/115) / closed [#113](https://github.com/aleks-nl5/andrey-ceilings-android/issues/113); main merge d97d096944e946335ed3f603a06c644bb4e9aac8. P4C1 created exact frozen individual v1, settings-derived permanent public number, current status CAS and shared list/detail; SQLDelight/SQLCipher schema v16. Functional APK owner smoke and final-SHA Android/Windows/iOS CI recorded in PR #115; do not describe this as exhaustive acceptance.

**Now:** [Issue #116](https://github.com/aleks-nl5/andrey-ceilings-android/issues/116) — owner-approved P4C2 new v2/v3 revisions. Canonical [developer handoff](P4C2_REVISION_HANDOFF.md), feature branch feat/p4c2-measurement-sourced-revisions; one Draft PR. Version previews use **current saved measurement + active local catalog**, not preceding frozen version; old snapshot for read-only comparison and optional **explicit validated** transfer of supported manual adjustments. Explicit atomic append under the existing series number, no counter increment; new immutable full source/drawing/rows/Long amounts, strict latest+status CAS/idempotency/rollback; revision history by exact UUID, and current status becomes DRAFT only after commit. Shared KMP/CMP and real SQLCipher v16→v17 migration/backup tests for Android/Windows/iOS. Do not use legacy Double append path for exact vN.

**Following independent slices:** P4C3 — individual frozen revision PDF/reprint; P4C4 — frozen-only user-selected room/revision consolidated PDF. Previous references reserving **P4C2 for PDF** are superseded. Umbrella #44 stays open. Future catalog conflict/manual price overrides #35, issuer/company #114, UX redraw #95, arbitrary angles #70, hosts #42 remain separate.

**Delivery:** This P4C2 PR starts **docs only**. Codex implements there, records real same-final-SHA Android + Windows/iOS CI, then independent review and owner APK testing. Owner alone marks Ready/Merge and handles issue closure. No new feature or CI acceptance is claimed yet.

---

# HISTORICAL roadmap — P4C1 active, Draft PR #115 (08.11.2026)

**Accepted baseline:** [PR #112](https://github.com/aleks-nl5/andrey-ceilings-android/pull/112) P4B2 MERGED into `main` (merge `cfe4bbc97c7503fa3e30a4de7923d7b8ca205fa8`), owner APK works, final feature SHA `42662e3` with Android #1191 and Windows/iOS #943 SUCCESS, review PASS; [#110](https://github.com/aleks-nl5/andrey-ceilings-android/issues/110) closed. [#106](https://github.com/aleks-nl5/andrey-ceilings-android/issues/106) also closed after merged PR #111. Schema is v15.

**Now:** authorized [P4C1 Issue #113](https://github.com/aleks-nl5/andrey-ceilings-android/issues/113) → [Draft PR #115](https://github.com/aleks-nl5/andrey-ceilings-android/pull/115), branch `feat/p4c1-immutable-quote-v1`. Required [Codex handoff](P4C1_CODEX_HANDOFF.md). One explicit atomic individual Save from transient P4B2, one independent immutable v1, frozen source/geometry+financial exact cents/milli, full/partial omissions+one overall discount, settings-based mandatory suffix+internal UUID, idempotent number reserve, persisted four-way independent status, saved v1 read-only from measurement/object/global Quotes. No v2 editing, no PDF. Keep legacy estimate history unbroken and test real SQLCipher v15→next migration, backup/WAL/restore, Android/Windows/iOS CI.

**Next independent steps:** financial edit as explicit new immutable revision v2/v3 (not P4C1); P4C2 individual PDF/reprint and frozen-only selected-room consolidated document, only after suitable frozen v1 foundation. Umbrella [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44) remains OPEN. Future issuer/company/initials [#114](https://github.com/aleks-nl5/andrey-ceilings-android/issues/114); other existing #70/#71/#76/#78/#95/#42 independent.

**Codex delivery:** implement in #115 only. Same-final-SHA Android & Windows/iOS CI, independent review, owner APK. Owner alone merges. This documentation-only PR is **not** a completed feature and has no functional CI acceptance yet.

---

# HISTORICAL roadmap — P4B2 merged PR #112 (08.11.2026)

- [PR #111](https://github.com/aleks-nl5/andrey-ceilings-android/pull/111) merged into `main` (SHA `2f14392e0c000aef9a8d762944a450adddb49491`), after successful same-SHA Android and Windows+iOS CI and owner APK checks. P4B1 #109 was already merged; schema remains v15.
- **Now active:** [Issue #110](https://github.com/aleks-nl5/andrey-ceilings-android/issues/110) → [Draft PR #112](https://github.com/aleks-nl5/andrey-ceilings-android/pull/112), branch `feat/p4b2-transient-individual-estimate`. Detailed [Codex handoff](P4B2_CODEX_HANDOFF.md). This is a one-measurement transient CMP quote preview with optional+discussing selections, selected billable overrides, one global % discount, in-page partial confirmation, memory session cleanup on leaving measurement, sticky-top sum animated to full summary at scroll bottom. No Save/number/PDF/schema changes.
- **After this, separately:** P4C1 atomic saved immutable quote/revisions/frozen drawings and status metadata; P4C2 individual PDF/reprint and selected-room frozen-only consolidated PDF. Umbrella #44 remains open; #70 solver, #95 redesign, #42 hosts and #71/#76/#78 backlog remain separate.
- Delivery: Codex works only in #112, verifies pure+physical platform tests and same-final-SHA Android/Windows/iOS CI; independent code review and owner APK acceptance precede owner-only merge. Documentation alone is not feature implementation.

---

# Історичний план після merged P4B1 (#109) — 07.11.2026

**Підтверджено:** [PR #107](https://github.com/aleks-nl5/andrey-ceilings-android/pull/107) P4A read-only core та [PR #109](https://github.com/aleks-nl5/andrey-ceilings-android/pull/109) P4B1 typed roles, CMP калькулятор у замірі, SQLCipher **v15** об'єднані. P4B1 merge SHA `977577f5b2739ea73c5d096009410ec1b7026615`; Android #1167 і Windows/iOS #921 SUCCESS, independent review PASS, власник підтвердив роботу APK; [issue #108](https://github.com/aleks-nl5/andrey-ceilings-android/issues/108) closed/completed.

**Найближчий крок:** маленьке окреме виправлення [#106](https://github.com/aleks-nl5/andrey-ceilings-android/issues/106) — набір `.5`, `.007` без потреби вводити початковий нуль: за новим owner UX перший роздільник одразу показує `0.`/`0,` (signed `-.` → `-0.`), paste `.007` показує `0.007`; integer `шт.` без кнопки роздільника. Це діє в усіх відповідних числових KMP/CMP полях із правильними проміжними editable states та domain precision; ніяких змін БД/кошторисів. [Handoff](LEADING_DECIMAL_INPUT_106.md) і feature `fix/shared-leading-decimal-input` створені від вже об'єднаного `main`, один Draft PR. Це попередник нових quantity inputs у P4B2, а не заміна P4B2.

**Наступний функціональний етап:** [P4B2 Issue #110](https://github.com/aleks-nl5/andrey-ceilings-android/issues/110) — CMP *попередній індивідуальний кошторис* у конкретному замірі: selection підтверджених optional rows, окремо potential, явний per-quote measured/billable override CANVAS/PRIMARY_PROFILE, partial omitted-list acknowledgment, guarded transient source/catalog tokens, **0 writes to estimate history**. Створюємо Draft PR від актуального `main` лише після об'єднання #106.

**P4C1** — явне «Створити кошторис» із transactional recheck і immutable price+quantity+**drawing** snapshot / номером. **P4C2** — окремий PDF/повторний друк і object-level зведений PDF: checkbox кімнат, лише вибрані saved individual revisions; невибрані без кошторисів не блокують; без repricing/автозбереження, один сумарний total.

[#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44) лишається umbrella open до P4C; [#71](https://github.com/aleks-nl5/andrey-ceilings-android/issues/71), [#76](https://github.com/aleks-nl5/andrey-ceilings-android/issues/76), [#78](https://github.com/aleks-nl5/andrey-ceilings-android/issues/78) — широкі незавершені product umbrellas. [#95](https://github.com/aleks-nl5/andrey-ceilings-android/issues/95) — комплексний UX після P4; #70 solver та #42 native hosts окремо. Кодекс не закриває umbrella/не робить merge/не маркує smoke від власника.

---

# Архівний зріз — P4B1 до приймання (07.11.2026)

У гілці `feat/p4b1-measurement-live-calculator` реалізується явна persisted business role каталожного елемента заміру та read-only CMP калькулятор. Схема v15: legacy v14 ролі залишаються null, нові create/link потребують явного вибору; SQL CHECK + partial UNIQUE індекси захищають сумісність і максимум одне активне полотно/основний профіль. CAS, UUID, POINT/LINE/AREA та frozen history збережені.

У Details заміру — «Погоджено», умовні «Можливі роботи», причини непрорахованих позицій і готовність майбутнього індивідуального кошторису. Ціни/ролі/геометрія читаються однією транзакцією; під час dirty/error/loading старі суми не видаються за чинні. Інфоблок нічого не створює в estimate tables. [Технічний handoff і перевірки](P4B1_IMPLEMENTATION.md), [контракт](P4B1_MEASUREMENT_LIVE_CALCULATOR.md).

P4B2 composition/partial ack/room selection та P4C atomic Save/frozen drawing/PDF — наступні окремі зрізи. #44 залишається відкритим. Приймання #109: незалежний review, same-final-SHA CI Android/Windows/iOS, окремий owner APK smoke; merge лише власником.

---

# Актуальний етап — P4A, Draft PR #107 (07.11.2026)

Реалізація issue #104 у наявній feat/p4a-kmp-live-pricing. [Остаточний контракт власника](https://github.com/aleks-nl5/andrey-ceilings-android/pull/107#issuecomment-6704739545) та [LIVE_ESTIMATE_P4A.md](LIVE_ESTIMATE_P4A.md), [implementation](P4A_IMPLEMENTATION.md), [handoff](P4A_CODEX_HANDOFF.md) замінюють попередні mixed live+frozen proposals.

P4A: read-only калькулятор **одного заміру** з повним coherent source/current catalog, confirmed/potential, typed quantities/roles/overrides/readiness. Окрема individual selection потребує included confirmed CANVAS + PRIMARY_PROFILE для full і partial; optional omissions — тільки future explicit ack. Valid zero-price pair дозволена. Неповний замір можна переглядати. Reader closeReads — suspending admission/drain перед заміною DB session.

Окремий frozen-only API: вибрані кімнати + ONE exact verified saved individual revision кожної. Невибрана кімната без кошторису не блокує. Empty/selected missing/duplicate/ambiguous/cross-project/stale/provenance errors блокують. Зведення зберігає всі frozen рядки/креслення/details/subtotals та сумує **saved subtotals** без live repricing/geometry/current role policy. Попередження про changed current tokens окремі й не блокують історичний друк. Старий mixed ProjectPricingEngine видалено.

v14 не зберігає typed roles або достатній individual/drawing proof; ROLE_UNDETERMINED / PROVENANCE_MISSING без inference. Схема, SQLCipher/WAL/backup, measurement CAS/receipts і історичні PDF незмінні. Нових UI/writers/PDF/DDL або #106 немає. Final-SHA CI/results — у PR; green CI не є owner acceptance.

**P4B acceptance (відкладено):** memory-only one-measurement calculator/individual override/ack; object print dialog із checkbox room selection та exact revision choice. Empty/selected missing блокує; можна зняти вибір або перейти до заміру для створення. **Діалог друку не створює/не зберігає кошториси.** Live changes дають вибір: друкувати старий frozen документ без змін або перейти до заміру; жодного silent latest.

**P4C acceptance (відкладено):** explicit individual Save у замірі після atomic source/catalog/selection/override/ack recheck створює immutable revision/number і frozen drawing version поряд із цінами/кількостями. PDF/reprint незалежний від mutable measurement/catalog. Consolidated PDF — пакет повних frozen секцій із загальною сумою; без автоматичної нової consolidated series, source mutation/renumbering чи print-dialog autosave.

Після P4 — owner UX #95; solver #70, hosts #42 і decimal entry #106 окремі. P3C5 #103 є прийнятою базою, schema v14. #71/#76/#78 залишаються відкритими. One existing Draft PR → common/physical Android/Windows/iOS та same-SHA CI → independent review/owner acceptance → owner merge. Не маркувати manual smoke виконаним.

---

# Архівний зріз — P3C5 до фінального приймання (05–06.11.2026)

**Windows CI follow-up (06.11.2026):** на `f06db67` Android #1132 та iOS/macOS завершились success, але Windows #889 мав чотири Desktop scene failures. У цьому ж PR виправлено startup/refresh race: co-editor спостерігає один транзакційний документ, не partial LINE/AREA UI lists; вибір і Canvas не скидаються від запізнілих observers. Є детермінована регресія зі штучною затримкою та перевірки готовності input. Схема v14 і writer незмінні. Новий final-SHA CI та owner APK smoke залишаються pending; після push Codex не відстежує runs за інструкцією власника.

**Уточнення власника 06.11.2026:** зелені CI на `fe079b9` не замінили APK приймання: знайдено P1 — POINT недоступний після dirty LINE/AREA drag у Details. У цьому ж #103 уніфікуються всі POINT/LINE/AREA gestures через чинний `MeasurementEditModel`, зі staged рухом до одного «Зберегти креслення», shared selection/history та реальними mixed-order Android/Desktop regression. Схема v14 незмінна; новий CI і повторне owner APK приймання pending. За інструкцією власника після виправлень/документації Codex запускає GitHub CI та зупиняється без відстеження запусків.

**Фактична прийнята база:** P3C4 [PR #101](https://github.com/aleks-nl5/andrey-ceilings-android/pull/101) об'єднаний у `main` (merge `f6d3993e55c1bc99c1baeab24e39e371ae033cbd`, 05.11.2026), SQLDelight/SQLCipher **v12**. Android [run #42037345796](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/42037345796) та Windows/iOS [run #42037345362](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/42037345362) succeeded on final P3C4 HEAD `21b7fe3b`; власник протестував APK і сам об'єднав PR. [Issue #100](https://github.com/aleks-nl5/andrey-ceilings-android/issues/100) закрито з результатом completed. Прайс P1/P2, P3A/P3B, P3C1/P3C2/P3C3/P3C4 — базові частини завершені.

**Поточна функціональна реалізація у Draft (приймання pending):** [Issue P3C5 #102](https://github.com/aleks-nl5/andrey-ceilings-android/issues/102), branch `feat/p3c5-area-obstacles`, [Draft PR #103](https://github.com/aleks-nl5/andrey-ceilings-android/pull/103) для Codex. Повне ТЗ [MEASUREMENT_AREA_FEATURES_P3C5.md](MEASUREMENT_AREA_FEATURES_P3C5.md). У цьому ж PR додано KMP AREA domain, спільні CMP CRUD/selection/anchors, atomic POINT+LINE+AREA journal та additive v12→v13 migration. Оскільки Draft APK v13 вже опублікований, окрема v13→v14 migration закриває відтворений raw-SQL INSERT OR REPLACE bypass immutable receipts; v13 DDL і дані збережені. [Реалізаційні нотатки](MEASUREMENT_AREA_IMPLEMENTATION_P3C5.md). Перевірки й final-SHA CI тривають; приймання власником pending. Не вважати присутність коду завершеним прийманням P3C5.

**Scope P3C5:** typed `AREA` overlays: rectangle polygon preset, arbitrary simple polygons, circles із дійсним integer radius; geometry у Long-mm, stable UUID, roles `GENERAL_AREA`/`OBSTACLE`/`VOID_MARKER`, unpriced annotations або explicit catalog AREA selection; wall anchors, approximate/exact, invalid/unresolved, Review/Later та atomic `contour + POINT + LINE + AREA` Save, нова v12→v13 physical migration. Геометрична площа фігури і заявлена кількість незалежні. НІЧОГО не віднімати від основної площі стелі і не рахувати вартість позначок автоматично.

**Пріоритет після цього:** P4 [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44) — живі KMP розрахунки/нові кошториси з immutable history. Потім спільне UX-проєктування [#95](https://github.com/aleks-nl5/andrey-ceilings-android/issues/95) після функціональної архітектури — backlog із незручного LINE placement, коротких ліній, панелей і UI E2E **не в P3C5**. Umbrella [#71](https://github.com/aleks-nl5/andrey-ceilings-android/issues/71) / [#76](https://github.com/aleks-nl5/andrey-ceilings-android/issues/76) / [#78](https://github.com/aleks-nl5/andrey-ceilings-android/issues/78) залишаються відкритими.

**Обов'язкова схема приймання:** Codex у feature branch/Draft PR → unit/common/SQLCipher physical Android/Windows/iOS + same-final-SHA CI → owner APK і review → тільки owner робить merge. Усі блоки нижче описують історію попередніх етапів і не є поточним станом.

---

# Актуальний етап — P3C4: лінійні елементи стелі (05.11.2026)

**Підтверджена база:** [PR #99](https://github.com/aleks-nl5/andrey-ceilings-android/pull/99) (P3C3) merged в `main` 05.11.2026, merge SHA `0d7f0d005d85ef01879a47ecf71f63756d0c150b`, SQLDelight/SQLCipher schema **v11**. Owner після виправлення startup/migration підтвердив, що фінальний APK працює нормально; P3C3 Android/Windows/iOS final-SHA CI green. Issues P3B #89 (PR #91), P3C1 #93 (PR #94) та P3C3 #98 (PR #99) закриті **completed**; umbrella #71/#76/#78 залишені відкритими.

**Поточна реалізація на перевірці:** [issue #100](https://github.com/aleks-nl5/andrey-ceilings-android/issues/100) → [Draft PR #101](https://github.com/aleks-nl5/andrey-ceilings-android/pull/101), branch `feat/p3c4-linear-ceiling-features`. Повне самодостатнє Codex ТЗ — [MEASUREMENT_LINE_PLACEMENTS_P3C4.md](MEASUREMENT_LINE_PLACEMENTS_P3C4.md). У PR #101 додана реалізація P3C4; **платформна верифікація триває, owner APK acceptance ще не виконано**. Codex має продовжувати **цей самий** Draft PR.

**Межі P3C4:** typed прямолінійні сегменти `LINE` із незалежними stable UUID; два world-mm endpoints, optional width, виміряні wall anchors на кожен endpoint, приблизне й точне розміщення, автоматична геометрична довжина при незалежній заявленій кількості, редагування в одному normal/fullscreen CMP Canvas, sticky unresolved і «Перевірити/Пізніше», atomic contour+POINT+LINE Save, v11→v12 міграція. Не змінювати price/pricing, історичні estimates/PDF, WAL/keys/backup format; зберегти P3C3 schema/backups/fingerprints й strict fail closed.

**Подальша погоджена послідовність:** P3C5 — площинні елементи, отвори й перешкоди (#71), далі P4 — live KMP калькулятор і нові кошториси [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44), потім повний узгоджений UX-redesign [#95](https://github.com/aleks-nl5/andrey-ceilings-android/issues/95). Геометричний solver #70 й hosts #42 — окремо. Не вважати #71/#76/#78 закритими до реалізації всього погодженого scope.

**Правило доставки:** одна feature branch / один Draft PR → common/CMP/SQLCipher Android/Windows/iOS proofs і final-SHA CI → ручне owner APK acceptance → лише власник робить Ready/Merge. Не переписувати цей історичний P3C3 зріз нижче: це архів, не актуальний поточний статус.

---

# Актуальний стан — P3C3: виправлення owner startup blocker (05.11.2026)

P3C1 [PR #94](https://github.com/aleks-nl5/andrey-ceilings-android/pull/94) та P3C2
[PR #97](https://github.com/aleks-nl5/andrey-ceilings-android/pull/97) об'єднані.
Актуальна база P3C3 — `c34a2d35348a9534a620728be3cec0a1e85ae566`, schema v9.
Власник підтвердив детальне успішне тестування APK P3C2; його final-SHA Android
та Windows/iOS CI успішні. Це не ручне приймання наступного етапу.

**Поточна робота:** [#98](https://github.com/aleks-nl5/andrey-ceilings-android/issues/98),
[Draft PR #99](https://github.com/aleks-nl5/andrey-ceilings-android/pull/99): єдиний CMP
редактор контуру й точок, реальні монтажні відстані, persistent wall identities,
атомарний remap і durable «Перевірити / Пізніше». [Контракт P3C3](MEASUREMENT_WALL_ANCHORS_P3C3.md).
Міграція v9→v11 включає виправлений вхід із v9 і corrective v10→v11 для вже
розданих APK. Legacy без вигаданих anchors, unresolved без втрати UUID/відстаней,
окремі valid count і reserved capacity. Owner APK на `9aa8db4` не відкрив БД:
це блокер, попередні green CI не означають runtime acceptance. Відтворено збій
wall seeding на старих нечислових вершинах; точний збій пристрою потребує
діагностики. Власник на `f1e3cc8` повідомив `DB-MIGRATE-10-11`; відтворено
несумісність початкового v10 з `2bc7641`: два guards відрізняються від пізнішого
v10 без зміни version. Новий fix мігрує обидва повні відомі fingerprints у v11,
не змінює даних і відхиляє невідомі/гібридні схеми до DDL.
Додаються production filename/Keystore/WAL/restart/release proofs для обох v10,
санітизовані коди startup і rollback-preserving recovery без live session.
Нові CI й повторне owner APK acceptance pending; статус і APK — у PR.

Наступні ширші роботи залишаються окремими: UX #95, solver #70, live pricing й
нові кошториси #44, hosts #42. Не закривати #71/#76/#78 на підставі вузького етапу.
SQLCipher/keys/WAL/backup format, captured precision та historical estimates/PDF
зберігаються. Архівні зрізи нижче описують стан на свої дати, а не поточний main.

---

# Актуальний стан — P3B завершено; наступний P3C1 (04.11.2026)

**Завершено:** Прайс 2.0 P1/P2 — [PR #81](https://github.com/aleks-nl5/andrey-ceilings-android/pull/81), [#85](https://github.com/aleks-nl5/andrey-ceilings-android/pull/85), [#86](https://github.com/aleks-nl5/andrey-ceilings-android/pull/86). P3A (KMP + SQLDelight v7 модель елементів) — [PR #88](https://github.com/aleks-nl5/andrey-ceilings-android/pull/88), #87 closed. P3B (спільний CMP розділ «Елементи стелі») — [PR #91](https://github.com/aleks-nl5/andrey-ceilings-android/pull/91), merged у `main` комітом `a0c4b6317a4feca7905cb50a0cb2f7d69bbd909d`; [#90](https://github.com/aleks-nl5/andrey-ceilings-android/issues/90) closed/completed. P3B реалізує реальний active price UUID picker, Wish→Catalog, Unknown/Exact/Range/derived, precise comma/dot→Long milli, редагування/видалення, CAS і session-only drafts. [Контракт P3A](MEASUREMENT_ELEMENTS_P3A.md) / [P3B](MEASUREMENT_ELEMENTS_P3B.md).

**Перевірки P3B:** фінальний feature HEAD `8293d7ceec0498d4fa83aae64fe232dc25308eb9` — [Android #41844117096](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41844117096) і [Windows/iOS #41844117404](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41844117404) **success**. PR власник об'єднав. Не прирівнювати CI до докладного ручного APK checklist: окремого підтвердження кожного пункту немає. SQLDelight v7, geometry, immutable estimates/PDF, SQLCipher WAL/backup/keys не змінені P3B. Review hardening: `placementKind` validated in selected catalog metadata, Windows close drains in-flight Save.

## Запропонована послідовність після P3B

1. **P3C1 — точкові розміщення (самодостатнє Codex-завдання [#93](https://github.com/aleks-nl5/andrey-ceilings-android/issues/93), вузький етап [#71](https://github.com/aleks-nl5/andrey-ceilings-android/issues/71)).** Issue створено; реалізацію ще не розпочато. Після погодження задачі — одна feature branch / Draft PR. Це ще **план**, а не реалізований функціонал. Вибрати діючий `MeasurementElement` із `placementKind=point`; явно увімкнути режим розміщення, поставити або прибрати окремі точкові маркери, зберегти й відкрити повторно. Початкова область: точкові елементи з `Exact` цілою кількістю в `шт.`; без обов'язкового введення відступів, вартості й інших типів.
2. **P3C2+ — розширений Canvas у #71:** вибір і редагування точних координат/відступів, wall anchors, drag/resize/rotate, Undo/Redo, лінійні/площинні елементи та відображення у fullscreen; поетапно та тільки після P3C1. Ніякої автоматичної зміни площі/периметра через значки; потрібні окремі перевірені геометричні правила.
3. **P4 — живий KMP калькулятор і формування нових кошторисів з актуального прайсу [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44).** Прив'язка UUID/code, quantity/unit/price і frozen snapshot/revision в окремому PR після погодження, без зміни виданих документів. Фінанси не включати у P3C1.
4. **Паралельно / окремо:** runnable iOS host та desktop packaging [#42](https://github.com/aleks-nl5/andrey-ceilings-android/issues/42); повні кути/constraint solver #70, інші UX покращення й зворотні сумісності лише у відповідних issues. [#76](https://github.com/aleks-nl5/andrey-ceilings-android/issues/76) і [#78](https://github.com/aleks-nl5/andrey-ceilings-android/issues/78) — відкриті продуктова/umbrella задачі, не закривати після P3B.

## Архітектурний контракт P3C1 — для підготовки окремої задачі

- **Стан starter прайсу:** на поточному `main` усі початкові позиції, включно з `light.spot` і `light.chandelier`, мають `PlacementKind.NONE`! У #93 визначено явне налаштування POINT та правила для нових інсталяцій; не виводити point із назви чи коду й не переписувати старі snapshots автоматично.
- **Домен і БД:** існуючий `MeasurementElement.uuid` лишається джерелом ідентичності запису прайсу/побажання. Ввести незалежні typed point-placement records зі stable UUID, FK/association до element UUID і координатами **цілими міліметрами в координатній системі контуру**. Окремий SQLDelight/SQLCipher repository + Flow, без зберігання пікселів/UI іконок у `drawingJson`. Очікується адитивна schema v7→v8 (точну структуру, індекси, CHECK/FK, delete/tombstone й міграції визначити у майбутній issue). Не створювати другий price catalog.
- **Єдиний Canvas transform:** використати `MeasurementGeometryView.Captured` + `measurementDrawingContour`, `layoutMeasurementDrawing` та `MeasurementViewport`; перевірити єдине відображення world↔screen при fit/zoom/pan на Android і Windows. На першому етапі дозволяти розміщення лише на validated captured polygon, не на історичній геометрії з вигаданою точністю; відмовляти у створенні поза контуром. Режим placement має бути явний і не ламати поточне виділення стін, fullscreen/scale/pan/IME.
- **Семантика кількості:** один валідний point-placement = один екземпляр `шт.` = **1000 milli**, незалежно від UI масштабу. За `Exact(6000)` дозволено від 0 до 6 активних маркерів; `2/6` означає два фізично розміщених і чотири не розміщених. Транзакційно узгоджувати placements із `placedQuantityMilli`, `ElementPlacement`, версією parent і soft-delete, захистити double tap/retry/CAS; не обчислювати quantity з виду Canvas поза транзакцією. Wish, Unknown, Range, derived і `none/line/area` у P3C1 лишаються unplaced/0, без неявних конвертацій.
- **Наближеність і редактор:** розміщення простим тапом відмічати як **приблизне**, а не «точне»; точні прив'язки/ввід відступів — P3C2. Дати явне видалення маркера, стабільне виділення/підсвітку пов'язаного елемента, зрозумілий empty/disabled стан і read-only перегляд у fullscreen до реалізації там окремого режиму. Уникати другої копії списку чи другого editor state.
- **Контур змінено:** world-mm точки не переміщувати автоматично разом із UI; за зміненої геометрії потрібні явна переоцінка/ознака «перевірити розміщення» або відмова за stale outline version. Не залишати видимий стан `exact` чи коректну кількість, якщо placements стали невалідними. У майбутній issue визначити точний fingerprint/version контурів і атомарний контракт геометрії та placement; contour write CAS лишається чинним.
- **Гарантії:** не змінювати area/perimeter, captured precision, existing geometry edit CAS, прайс/ціни, нові/історичні кошториси й PDF, шифрування, WAL, резервні копії або видаляти БД. Нові записи потрапляють у повні SQLCipher snapshots через чинний backup pipeline. Протестувати відповідність міграції на Android/Windows/iOS без auto reset; часткова/невідома схема — fail closed. Платформи зберігають thin host і спільну CMP/KMP логіку.

## Definition of Done для майбутнього P3C1 PR

- [ ] Один збережений каталоговий point-element, `Exact(6000)` у шт.: створити 2 позначки на його контурі, показати **2/6**, вийти/перезапустити → ті самі UUID/координати/лічильник.
- [ ] Прибрати 1 позначку → **1/6**, видалити element/measurement → приховані або tombstoned placements, без сиріт чи перезапису інших стель. Попередити при спробі 7-го маркера; double tap/retry не створюють дубля.
- [ ] Вибір позначки відображає пов'язаний запис елемента; панорамування/масштаб/fit не змінюють збережені координати. Поза контуром/невалідна геометрія/інший parent/wish/line/range/unknown не запускають write.
- [ ] Конкурентна зміна parent/quantity/geometry, soft-delete, помилка SQLCipher/restore і закриття сесії не допускають розходження кількості, dangling records або stale writes; при зміні контуру є видиме рішення щодо потреби перевірки.
- [ ] KMP common tests координат/валідності/кількостей/CAS; JVM + Windows SQLCipher roundtrip і migration, Android encrypted WAL/backup/restore, iOS Simulator SQLCipher/migration; CMP scenes у двох темах. **Фінальний HEAD:** Android APK CI та Windows/iOS CI — success. Власник окремо перевіряє Android обидві точки входу, світлу/темну теми, редактор, fullscreen/scroll/IME.
- [x] Окреме самодостатнє implementation issue [#93](https://github.com/aleks-nl5/andrey-ceilings-android/issues/93) створене та пов'язане з #71/#76/#78 (саме погодження й виконання ще попереду); окремий Draft PR не містить live pricing, line/area drawing, історичних PDF змін або нових платформних host.
 
**Початок P3C1 для Codex:** використати повний контракт у [issue #93](https://github.com/aleks-nl5/andrey-ceilings-android/issues/93), не історичні зрізи як нове завдання.

**Правило доставки:** один короткий функціональний етап → feature branch/Draft PR → final-SHA Android + Windows/iOS gates → ручний APK smoke власника → його рішення про merge. Документаційні зміни цього плану не дорівнюють реалізації P3C1.

Нижче — історичні зрізи; їхні старі «поточні PR/issue» є архівними й не визначають новий стан.

# Історичний стан після merge PR #81 (03.11.2026)

**P1 виконано та об'єднано з `main`:** [PR #81](https://github.com/aleks-nl5/andrey-ceilings-android/pull/81),
final `de8dddde`, merge `b4907ff`. Один спільний KMP/SQLDelight каталог,
5 редагованих груп і 22 початкові позиції, незалежні параметри позицій,
транзакційний одноразовий seed/marker та контрольована заміна тільки старого
тестового прайсу (v4→v5). Інші SQLCipher-таблиці, WAL, backup/restore,
immutable кошториси/ревізії/PDF не скидаються. 
[Контракт P1](PRICE_CATALOG_P1.md).
Фінальний Android та Windows/iOS CI — успішні; власник підтвердив APK smoke
без видимих проблем. Деталізовані ручні сценарії не слід автоматично
вважати підтвердженими лише з цього повідомлення.

**Постмердж-аудит — потребує окремого вузького виправлення:**
- [#82 — Unicode-безпечна унікальність назв груп і позицій](https://github.com/aleks-nl5/andrey-ceilings-android/issues/82): SQLite NOCASE не покриває український регістр.
  Унікальність активних груп та **назв активних позицій глобально в каталозі**, а не тільки в межах груп. Заплановані KMP нормалізація + атомарні unique constraints, безпечна v5→v6
  міграція/колізії, спільні Android/Windows/iOS тести. Ні reset БД, ні повторного seed.
- [#80 — технічний scope P1](https://github.com/aleks-nl5/andrey-ceilings-android/issues/80)
  тримати **відкритим до приймання #82**, потім звірити критерії та закрити.
- [#78 — Прайс 2.0](https://github.com/aleks-nl5/andrey-ceilings-android/issues/78)
  лишається відкритою продуктовою ініціативою.

**Послідовність наступних етапів:**
1. #82 — вузьке виправлення фундаменту, окремий Draft PR.
2. [#83 — P2, повноцінний CMP редактор груп і позицій](https://github.com/aleks-nl5/andrey-ceilings-android/issues/83):
   керування defaults, індивідуальні `unit/quantityMode/placementKind`, group move,
   пояснення несумісних одиниць і дублікатів назв; UX погоджує власник. Жодних toggle «опцій».
3. P3 — вибір позицій прайсу у стелі/замірі, відкладене розміщення й робочі кількості
   ([#76](https://github.com/aleks-nl5/andrey-ceilings-android/issues/76)).
4. P4+ — KMP живий розрахунок і зв'язок із кошторисами [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44),
   Canvas [#71](https://github.com/aleks-nl5/andrey-ceilings-android/issues/71);
   runnable iOS host залишається #42.

**Правило доставки:** Git feature branch → Draft PR → фінальні Android/Windows/iOS
gates → ручне APK приймання власником → лише його рішення про merge.
Для цього price scope актуальне рішення власника **виключає CI
benchmarks/cache/time comparisons**; не послаблювати тести.
Нижчі зрізи — історичні; їхні назви «поточний PR» не мають пріоритету над
цим розділом або чинними issues.
---

# Чинна дорожня карта — після merge PR #72 (03.11.2026)

PR A [#72](https://github.com/aleks-nl5/andrey-ceilings-android/pull/72) **merged**
у main `55fb717`; final `b9effed` має green Android/Windows/iOS CI та власницьке
APK приймання. Shared create із Project Details, три форми, чотири точності,
validated geometry, SQLDelight/SQLCipher і safe-save navigation вже прийнято.
[Контракт створення](CMP_MEASUREMENT_CREATE.md).

**Поточний PR B1, #73:** read-only за замовчуванням, явний typed edit route,
одна чернетка/геометрія, numeric edit і L-derived relations, Undo/Redo,
Save/Cancel/dirty guard, atomic updatedAt CAS/ownership/active-parent,
незалежний fullscreen/zoom/pan/fit/selection. [Контракт B1](CMP_MEASUREMENT_EDIT.md).
Фінальний SHA/CI й APK acceptance відстежуються в окремому Draft PR B1.

**Наступний окремий PR B2:** після owner testing і merge B1 — глобальна вкладка
«Заміри», quick-create та calculator parity; повне вилучення Android-only редактора
лише після перевірки паритету. #60/#57/#73 не закривати цим B1.

**PR C, #70:** довільні кути/Snap OFF, точний constraint solver та drag geometry.
**PR D, #71:** typed overlays світильників/ніші/обводи/вентканали та калькулятор #44.
Не розширювати B1 цими етапами, PDF, кошторисами чи переписуванням драйверів.

Власник підтвердив: уся поточна БД тестова. Legacy Room/Go/drawing/archive migration
не потрібна; автоматичний DB reset заборонений. Зберегти нові geometry records,
captured precision, UUID/tombstones, SQLCipher/WAL/backup та immutable estimates/PDF.
PR #66/#68 також merged; #67 closed. Повний Predictive Back #56 і runnable hosts #42
залишаються окремими. Далі — реальні події #49 та CMP калькулятор/кошториси #44.

Цей верхній розділ і AGENTS.md — чинний стан; історичні зрізи нижче — хронологія.

## Правило для кожного нового PR: контроль оптимізації CI (02.11.2026)

> **Перед створенням і перед злиттям будь-якого PR:** перевірити, чи не викликає зміна зайвої компіляції, повторних Gradle-викликів, повторного завантаження SDK / Kotlin/Native та втрати кешу; порівняти час Android APK, Windows і iOS із останніми успішними запусками. Відмітити перевірку в [шаблоні PR](../.github/pull_request_template.md) і в описі PR, навіть якщо оптимізація не потрібна.

- **Не скорочувати тестове покриття заради швидкості:** Android unit + SQLCipher emulator + Debug/Release APK, Windows/JVM + encrypted CRUD, iOS framework + iOS Simulator SQLCipher залишаються воротами перевірки перед merge.
- **Порівняння має бути вимірюваним:** ID останнього успішного run, тривалість jobs та найповільніших кроків; у разі прискорення — цифри до/після, для кешу — hit/miss. Враховувати чергу GitHub runners і скасовані попередні коміти окремо.
- **Будь-яке поліпшення CI тестувати окремо:** не змінювати Gradle/AGP/Kotlin версії та SQLCipher-конфігурацію без причини, не ховати помилки за `continue-on-error`, не вимикати iOS або емулятор. Новий PR не вимагає правок CI, але **вимагає короткого аудиту часу й кешів**.
- Орієнтир для базового порівняння з повністю зеленого PR #62, SHA `797cdc0f`: Android ~11 хв 53 с; Windows ~4 хв 52 с; iOS/macOS ~16 хв 51 с (критичний етап iOS framework-link ~10 хв). Це історична база для вимірювання, а не норматив і не гарантія.
- Зберігати `cancel-in-progress` для застарілих комітів, а фінальні Android/Windows/iOS CI обов'язково перевіряти на **одному останньому SHA**, після якого користувач тестує APK.


## Актуальна виміряна база CI: фінальний PR #68

Final SHA `51ae870` — [Android run 41610329852](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41610329852) **10m19s**, [Windows/iOS run 41610329870](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41610329870) Windows **4m19s**, macOS/iOS **17m55s**. Усі платформи success; Windows native encrypted CRUD/`RETURNING` regression, Android unit/emulator/APK, iOS framework+Simulator. Gradle home hit на трьох платформах, Android AVD hit; macOS `~/.konan` LLVM download залишається. Для нового PR порівнювати час/кеш на останньому SHA; не скорочувати тести.

## Історична виміряна база CI: фінальний PR #66

Final SHA `30f9cd3`: Android **7m10s**, Windows **3m36s**, macOS/iOS **17m46s**. Повні [Android CI](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41546212509) та [Windows/iOS CI](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41546212250). Історичний еталон, а не поточний пріоритет.

## Історична виміряна база CI: фінальний PR #65

SHA `a36d979`, успішні [Android 41533897104](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41533897104)
та [Windows/iOS 41533897297](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41533897297).
Без черги runners: Android **11m26s** (emulator 4m53s), Windows **2m59s**
(JVM/Desktop/CRUD 1m51s), iOS/macOS **14m17s** (framework 9m17s, Simulator 2m16s).
Усі Gradle home cache hits; Android AVD hit; Native/LLVM на macOS завантажувалися
окремо. Історичні цифри PR #65/#62 залишено для контексту; чинна база — PR #66 вище.

---

# Історичні зрізи попередніх етапів

## Завершено: KMP/CMP навігація — PR #55 / issue #48

- [PR #55](https://github.com/aleks-nl5/andrey-ceilings-android/pull/55) **об'єднаний з `main` 01.11.2026**. [Issue #48](https://github.com/aleks-nl5/andrey-ceilings-android/issues/48) закрито: спільний `AppNavigationState` / `AppRoute`, Android + Windows host navigation, quick-create/Back/Escape, Android `rememberSaveable`.
- Початкова CMP-поверхня Predictive Back і Android gesture bridge впроваджені, але **не** підтверджені візуальним Android 14+/15+ smoke; завершення справжнього preview після міграції CMP екранів — [#56](https://github.com/aleks-nl5/andrey-ceilings-android/issues/56).
- На фінальному SHA PR #55 зелені Android APK/JVM/SQLCipher instrumentation і Windows/iOS KMP CI; iOS framework/simulator tests не рівнозначні runnable iOS застосунку.

## Поточна робота: завершення CMP «Об'єкти та клієнти» — issue #58 / PR #59 (02.11.2026)

- [Draft PR #59](https://github.com/aleks-nl5/andrey-ceilings-android/pull/59), гілка `feature/cmp-objects-clients`: спільний CMP екран та KMP CRUD **реалізовані** на справжніх SQLDelight/SQLCipher Flow. Android — тонкий host; Windows використовує реальну зашифровану БД; iOS — спільна компіляція/тести (runnable host за #42). Детальна історія — [docs/CMP_OBJECTS_STAGE.md](CMP_OBJECTS_STAGE.md), [#58](https://github.com/aleks-nl5/andrey-ceilings-android/issues/58).
- Затверджені UX-функції: роздільні «Об'єкти» / «Клієнти», спільний локальний пошук і підказки, статус робіт та незалежний статус оплати (адитивна SQLDelight міграція `3.sqm`), компактні картки, діалоги, безпечні свайпи, зовнішні дії, кругла FAB без артефактів тіні.
- **Останні уточнення:** кожне перемикання вкладок відкриває список зверху, стан прокрутки іншої вкладки не використовується; «Клієнти» мають український алфавітний індекс із тапом/проведенням, коректне сортування і KMP-тести. Додано запобіжник видаленню об'єкта з активними замірами, щоби не залишати прихованих «сиріт».
- Власник підтвердив відмінну поведінку FAB на Android у світлій темі після CMP-градієнтної тіні; **фінальний APK smoke потрібен на останньому SHA**, включно з перемиканням вкладок, алфавітним покажчиком, видаленням і двома темами.
- **Перед merge:** зелені Android та Windows/iOS CI на фінальному HEAD, новий APK smoke, ручне рішення власника. Windows GUI — за доступності; runnable iOS host окремо #42. Не змінювати SQLCipher WAL, ключі, backup/restore, immutable revisions, PDF та калькулятор.
- Типізовані вкладені маршрути відкласти до реального CMP-екрана деталей [#57](https://github.com/aleks-nl5/andrey-ceilings-android/issues/57) / [#60](https://github.com/aleks-nl5/andrey-ceilings-android/issues/60). Повний live Predictive Back — [#56](https://github.com/aleks-nl5/andrey-ceilings-android/issues/56).

## Після об'єктів

1. **CMP сторінка об'єкта зі списком прив'язаних замірів 1:N** — [#60](https://github.com/aleks-nl5/andrey-ceilings-android/issues/60), типізований Back/маршрути — #57; далі міграція спільного редактора форм/креслень замірів.
2. Реальні робочі події з SQLDelight і CMP календарем — [#49](https://github.com/aleks-nl5/andrey-ceilings-android/issues/49).
3. CMP калькулятор/кошториси та актуальна ціна прайсу для **нових** кошторисів — [#44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44), не змінюючи історичні ревізії.
4. Паралельно розвивати Windows та runnable iOS host — [#42](https://github.com/aleks-nl5/andrey-ceilings-android/issues/42). Lifecycle SQLCipher аудит [#54](https://github.com/aleks-nl5/andrey-ceilings-android/issues/54) лише за наявності реальної потреби, не повторна міграція.

---

# Історичний зріз — дорожня карта після PR #52 (01.11.2026)

## Поточний етап: KMP/CMP спільна навігація — issue #48

- Окремий PR із гілки `feature/kmp-shared-navigation` від main після PR #52: типізовані маршрути, back stack та одноразові quick-create дії в shared/commonMain.
- Android і Windows використовують єдиний контракт. Windows має лише реальні Панель/Прайс; Android root-tab Back повертає на Панель, а вкладені маршрути мають історію.
- Compose rememberSaveable Android зберігає лише публічні ID маршрутів, без ключів, приватних даних або повторного запуску quick-create після відновлення стану.
- Продовження: Windows Escape/keyboard, покриття Android Back/predictive back, перевірки обох тем, ротації та quick-create; runnable iOS host залишається окремою задачею #42.
- Приймання: commonTest, Android/Windows/iOS CI, Android APK smoke та ручне схвалення власника. SQLCipher WAL, backup/restore, immutable кошториси й PDF не змінювати.

# Історичний зріз — дорожня карта після PR #29 (31.10.2026)

## Наступний крок після PR #47 — CMP курси валют (issue #51, 31.10.2026)

- Після об'єднання [PR #47](https://github.com/aleks-nl5/andrey-ceilings-android/pull/47) завершено CMP-контент головної «Панелі»: курси monobank (USD/UAH, EUR/UAH, EUR/USD) перенесено з Android-only CurrencyRatesCard.kt у shared/commonMain/dashboard. Попередній Android-only компонент видалено.
- Єдині CMP UI, парсер ISO-4217 пар, сумісний із попереднім Android JSON-кешем формат, 30-хвилинне обмеження оновлення, повідомлення про збої та offline fallback; фіктивні курси/дати не використовуються.
- **Мережа в commonMain:** один Ktor Client 3.6.1 через `ktor-client-engine-defaults`, HTTPS monobank, однакові таймаути та HTTP-обробка для Android / Windows / iOS. У платформах більше немає копій HTTP-запиту; спільний `MonobankCurrencyGateway` делегує тільки фізичний запис кешу.
- **Кеш у commonMain:** формат старого Android JSON, 30-хвилинний cooldown, fallback, часткове об'єднання курсів та повідомлення — спільні. Android зберігає чинні `SharedPreferences("currency_rates") / monobank_currency_cache` без міграції, Windows — OS user preferences, iOS — NSUserDefaults (адаптер для майбутнього runnable host #42). Публічні курси окремі від SQLCipher.
- **Дата/час у commonMain:** `kotlinx-datetime` і `kotlin.time.Clock`; спільні українські назви місяців, дата головного екрана, місцевий часовий пояс і формат курсу `dd.MM, HH:mm`. Android і Windows більше не викликають свої SimpleDateFormat / java.time для панелі.
- Додатково: Ktor MockEngine JVM тести HTTPS/HTTP failure, commonTest часових поясів та локальних дат.
- Додано common/JVM тести: валідні, часткові й пошкоджені відповіді API, кеш, throttle, offline, повторний запуск, захист від застарілих таймерів повідомлень.
- Після ручного оновлення курсів коротке повідомлення про успіх/відсутність змін/помилку автоматично прибирається через 5 секунд. Нове повідомлення має окремий ідентифікатор, тому таймер попереднього не сховає наступне.
- Щоб уникнути миготіння на старті SQLCipher, повідомлення «Захищена база даних недоступна» з'являється лише якщо стан недоступності триває 2 секунди; реальна довготривала проблема не замовчується.
- **Полірування старту Панелі (01.11.2026):** прибрано проміжний рядок «Завантаження статистики…». Поки SQLDelight Flow не повернув підсумок, картки статистики залишаються на своїх місцях і показують «—»; надалі значення заповнюються без вертикального стрибка валютного блоку. Двосекундне попередження про реальну недоступність SQLCipher залишається.
- До злиття: зелений Android APK CI + Windows desktop + iOS Simulator framework; ручна перевірка Android у двох темах (у тому числі без мережі, стара кешована версія, таймер, ручне оновлення). Злиття з main лише після приймання власником.
- Незмінні SQLDelight, SQLCipher WAL, резервне копіювання, кошториси та PDF. Навігація #48 і планові події #49 — окремі роботи.


## Заплановано: CMP координатор ініціалізації SQLCipher — issue #54 (01.11.2026)

- **[Issue #54](https://github.com/aleks-nl5/andrey-ceilings-android/issues/54)**: винести у `shared/commonMain` *логіку* відкриття / закриття / відмови / readiness стану зашифрованої БД, узгодити конкурентний доступ, повторне відкриття після restore, життєвий цикл сесії, тести. Не переносити секрети у UI/логи.
- Платформне шифрування й робота з ключами **залишаються нативними**: Android Keystore + SQLCipher, Windows JDBC + захищений механізм ключів, iOS Keychain + Native SQLCipher (пов'язано з #42).
- Незмінні SQLDelight схема, SQLCipher WAL/backup/restore/надійність відновлення, immutable revisions і PDF. Не переписувати чинну стабільну ініціалізацію у PR #52; етап виконати окремо із Android instrumentation, Windows та iOS runtime tests.

## PR #47 — фінальне спрощення CMP-панелі і стан перед злиттям (31.10.2026)

- Із `shared/commonMain/dashboard/DashboardScreen.kt` прибрано декоративні заголовки **«ШВИДКІ ІНСТРУМЕНТИ МАЙСТРА»** та **«КОРОТКО ПРО РОБОТУ»**, а також зайвий текст «За активними об’єктами та їхніми замірами в локальній базі.»
- Збережено робочі кнопки, реальні SQLDelight показники, компактний календар та службові повідомлення про завантаження/недоступність БД. Зайві порожні блоки не створювалися.
- Обсяг PR #47: CMP Dashboard із реальними показниками; CMP верхня/нижня навігаційні панелі та їх платформні адаптери; компактний календар і обробка майбутніх подій без mock; завершальний UI polish. **Не** входять: спільна маршрутизація (#48), SQLDelight події та їх CRUD (#49), повноцінний runnable iOS host / Windows packaging (#42), CMP валютний блок. Додаткового розширення PR не планувати.
- Критерії merge: усі CI Android APK + Windows + iOS на фінальному SHA мають бути зелені; Android ручна перевірка фінального вигляду (світла/темна тема, навігація, ripple/haptic/довгий тап, календар, повернення, статистика); перевірити відсутність конфліктів із main. Об’єднання робить власник.

## PR #47 — підсумкова компактність календаря та швидких інструментів (31.10.2026)

- **Порожній стан календаря** в `shared/commonMain/dashboard/UpcomingEventsCard.kt`: висота рядка скорочена з 58dp до **44dp** (≈24%), збережені іконка, локальна дата та перехід «Календар»; контент не переноситься на другий рядок, системний Compose touch-target expansion зберігає комфортний натиск.
- **Головні швидкі інструменти CMP** в `DashboardScreen.kt`: `Заміри`, `Калькулятор`, `Об’єкти`, `Кошториси`. На «Заміри» прибрано `+ новий`; «Об’єкти та клієнти» скорочено до «Об’єкти» для одно-рядкового підпису без зменшення читабельного шрифту, сам розділ клієнтів/об'єктів не змінено. «Налаштування» замінено «Кошторисами» з іконкою документа.
- **Реальна навігація Android**: кнопка «Кошториси» тепер відкриває чинний `AppTab.ESTIMATES`, решта — як раніше. **Windows**: `onEstimates = null` до появи справжнього CMP-хоста кошторисів, показує недоступну дію, без mock переходу. Курс валют, дані БД, календар, нижнє меню не переробляли.
- Перед злиттям потрібні зелені Android/Windows/iOS CI та візуальна перевірка APK в обох темах, особливо на вузькому екрані.

## PR #47 — компактний блок найближчих подій на головній CMP-панелі (31.10.2026)

- **Залишаємо нагорі:** компактна інформаційна картка стоїть перед швидкими інструментами, щоб центр і низ екрана були зручними для роботи пальцями.
- **Поточний порожній стан:** один горизонтальний рядок — іконка календаря ліворуч, **поточна локальна дата без годинника**, справа перехід на календар. Реальний Android CalendarScreen відкривається як і раніше; на Windows, доки екран календаря не реалізований, посилання не виконує вигаданої дії.
- **CMP future-ready:** `UpcomingEventsCard` у `shared/commonMain` підтримує `UpcomingWorkEvent` і виводить **до 4** майбутніх подій: перша деталізована (дата, плановий час, опис, об'єкт, клієнт, перехід «До об’єкта» тільки за наявності робочого callback), нижче **до 3** компактних рядків із датою/часом/типом; показувати тільки реальні записи.
- **Важливість за часом:** 7+ днів — бліда підкладка дати; 1–7 днів — виразніша; до 24 годин — яскравіша; 0–3 години — помаранчеве м’яке пульсування **лише плашки часу**, не всього екрана. Правила сортування та порогів покриті `commonTest`. Точний колір/амплітуду й доступність руху остаточно відрегулювати з реальними подіями.
- **Немає фальшивих подій:** у поточній SQLDelight БД `createdAt` відбиває історію створення, **не планові роботи**. Схему не змінювали, live data stream для подій ще немає. Повноцінний CRUD, дата/час, типи подій і реактивна інтеграція календаря та головної панелі — **[issue #49](https://github.com/aleks-nl5/andrey-ceilings-android/issues/49)**.
- **Обов’язково до злиття:** Android APK, Windows/iOS CMP CI, Android ручний UX smoke в обох темах. Майбутнє відкриття конкретного об'єкта пов'язати зі спільною маршрутизацією [#48](https://github.com/aleks-nl5/andrey-ceilings-android/issues/48).

## Наступний CMP-етап: спільна навігаційна логіка — issue #48

**[Issue #48](https://github.com/aleks-nl5/andrey-ceilings-android/issues/48)** — спільна маршрутизація після візуального CMP-етапу [PR #47](https://github.com/aleks-nl5/andrey-ceilings-android/pull/47). **Заплановано, не реалізовано в PR #47**: спільні панелі уже винесені до `shared/commonMain`, але рішення, який екран відкрити, і back stack поки приймають окремі Android/Windows hosts.

- **Спільний типізований маршрут і стан** у `shared/commonMain`: головні й вкладені екрани, активний маршрут, `navigate/back/replace`, історія переходів, захист від дублювання, без Android `NavController`/Context у commonMain.
- **Відновлення стану навігації** після перевідкриття UI/ротації/фонового режиму без витоку паролів, ключів, приватних даних чи обходу SQLCipher unlock.
- **Швидкі дії** `створити об'єкт` і `створити замір`: однакова семантика на всіх платформах, але реальне відкриття форм і перевірка наявності об’єкта — через підключений host/спільний екран, без mock.
- **Тонкі платформні адаптери**: Android системний Back / predictive back (коли доступний), Windows клавіатура/Escape, iOS back/жести після runnable host (#42); haptics, insets, file permissions — платформні.
- **Поетапна міграція UI**: не переносити всі Android-екрани одночасно; Windows не показує непідключені розділи, iOS framework compilation не вважати runtime-прийманням.
- **Приймання**: common/KMP навігаційні тести, Android APK (та сама навігація, форми, back, 2 теми), Windows live host, iOS Simulator CI та наступний UI smoke після #42; усі три CI платформи перед merge. Не змінювати SQLDelight/SQLCipher WAL, backup/restore, PDF і незмінні ревізії кошторисів.

**Порядок:** спершу завершення/ручне приймання PR #47, потім окремий контрольований PR для #48. Злиття тільки за рішенням власника.

## PR #47 — перенесення оболонки головного екрана у CMP (31.10.2026)

На прохання власника в поточному PR (а не в наступному) винесено **верхню й нижню панелі навігації до спільного Compose Multiplatform**:
- `shared/src/commonMain/kotlin/com/andreyceilings/shared/navigation/AppChrome.kt`: `AppHeader` із тими самими назвою, матеріальними діями та градієнтом до межі статус-бара; `AppFloatingNavigation` з тим самим овалом, кольорами, внутрішніми відступами, штатним ripple тільки на капсулі, без доданої анімації активного стану, підтримкою коротких і довгих натискань; `AppDestination` без Android залежностей.
- Android `AppRoot.kt` викликає спільний `AppHeader`; `FloatingNavigationBar.kt` став тонким адаптером до спільного `AppFloatingNavigation`, передає системні `navigationBars` відступи, конкретні вкладки, `VIRTUAL_KEY` / `LONG_PRESS` через `android.view`. Переходи і реальні форми створення об’єктів/замірів не перероблено.
- Windows host після SQLCipher unlock тепер теж використовує **ці ж спільні** header + floating bar. Наразі на Windows доступні лише реально реалізовані розділи «Панель» та «Прайс», інші не пропонуються як вигадані переходи.
- iOS компілює спільний код через `iosSimulatorArm64` / `iosArm64`, але повноцінного iOS host ще немає — відповідальність #42.
- Обов’язково: зелені Android/Windows/iOS CI після останнього коміту, ручна перевірка Android APK, тест кліків/довгого тапу/ripple/haptics, скролу й двох тем. Без автоматичного злиття.

#### Корекція від 31.10.2026: штатний M3 ripple без зайвої анімації та межа верхнього градієнта

- Навігаційні вкладки **не використовують `animateColorAsState`**: вибраний стан і колір капсули змінюються одразу. **Рідний Material 3 ripple повернуто** на овальний індикатор через `Modifier.indication(interactionSource, ripple(bounded = false))` із єдиним спільним `MutableInteractionSource`; батьківський `combinedClickable` із `indication = null` зберігає повну сенсорну область, коротке/довге натискання без другого ripple поверх усієї вкладки. Нативна тактильність обох жестів збережена з урахуванням налаштувань телефону.
- Верхній градієнт більше не переміщується цілком за `heightOffset`: його верх залишається на фізичному краю екрана, а нижня межа стискається за `collapsedFraction` і при повністю згорнутому `TopAppBar` зупиняється точно на нижньому краї системного статус-бара (`statusBarInset`). Це не змінює розмір контенту або системні insets.
- Візуальне приймання: на Android перевірити **один штатний ripple усередині капсули** при торканні, без додаткової анімації зміни кольору/позиції, збереження haptics, повне/часткове згортання градієнта й коректне повернення в обох темах.

### Уточнення UI в PR #47 — навігація й верхній градієнт (31.10.2026)

- Плаваючий овальний Android bottom bar збережено, висоту зменшено з 68dp до 64dp, додано внутрішні 10dp відступів від округлених країв; кожна з п'яти вкладок залишається з повновисотною сенсорною областю (64dp). 
- За підсумками ручного Android тесту анімацію 180 мс **прибрано**: активна бірюзова капсула й колір підписів перемикаються миттєво; «Калькулятор» у вузькій панелі — «Кальк.», повна назва для accessibility. Тактильний відгук: нативний `VIRTUAL_KEY` на короткий тап кожної вкладки і `LONG_PRESS` під час створення об’єкта/заміру (поважає системні параметри вібрації).
- Довге натискання «Об’єкти» одразу відкриває **справжній** діалог «Новий об’єкт», «Заміри» — «Новий замір»; якщо ще немає об'єктів, користувач потрапляє в реальний діалог створення об'єкта з поясненням. Дії за відсутньої БД блокуються.
- Висоту top app bar зменшено до 56dp, екранні відступи підлаштовані; edge-to-edge та enterAlwaysScrollBehavior залишилися. Під top bar/status edge малюється вертикальний градієнт фону: щільний біля фізичного верхнього краю й майже прозорий внизу; **градієнт тепер рухається за `TopAppBarState.heightOffset` і зникає за `collapsedFraction` разом із верхньою панеллю** — не залишається постійною затемненою смугою.
- Тема, Inter, SQLCipher WAL, PDF, backups, immutable estimates та iOS/Windows CMP збірки не змінені. Приймання: Android APK обидві теми, маленький екран, довгий тап, клавіатура й повернення, CI Android + Windows/iOS.

## CMP — головний екран після злиття PR #43 (issue #46, 31.10.2026)

Після об'єднання [PR #43](https://github.com/aleks-nl5/andrey-ceilings-android/pull/43) із `main` розпочато окремий [issue #46](https://github.com/aleks-nl5/andrey-ceilings-android/issues/46) / `feature/cmp-dashboard`.

- Єдиний CMP `DashboardScreen` із адаптивними плитками; Android host продовжує надавати реальні навігаційні callbacks і незмінний Android `CurrencyRatesCard` (monobank HTTP/cache/refresh). Повний CMP курс валют — **окремий майбутній крок**, без видалення робочого Android блоку.
- Замість демонстраційних «3 об'єкти / 5 замірів / 86,4 м²» — реактивна статистика SQLDelight `DashboardStore`: активні об'єкти, заміри активних об'єктів, сума валідних площ.
- Замість вигаданої найближчої події — пояснення про відсутність дат **запланованих** робіт у поточній моделі. Події календаря за датою створення не вважати запланованими монтажами.
- Windows host після реального SQLCipher unlock відкриває головну CMP панель і прайс; переходи до ще не перенесених екранів вимкнені, без mock-навігації.
- iOS commonMain збирається й тестується; runnable iOS host / Keychain / UI smoke — як і раніше #42. Для #46 обов'язкові успішні Android/Windows/iOS CI і ручна перевірка Android APK перед злиттям.
- Не змінювати схему, SQLCipher WAL, історію кошторисів, backup/restore. Android UI-оболонку перенесено в CMP з Android-адаптером для системних ефектів; #42 та #44 лишаються окремими.

> **Поточний пріоритет власника: завершити KMP + CMP на Android, Windows та iOS.** Розробку системної діагностики [#30–#34](https://github.com/aleks-nl5/andrey-ceilings-android/issues/30) відкладено до наступних етапів; ці issues залишаються відкритими. **PR #29 успішно об'єднаний із `main` 31.10.2026** (merge `6f901eca648be2ab3a5254875998a00fe9fd180f`); попередні «PR #29 Draft/чекаємо CI» нижче — історичні записи, **не актуальні blockers**. Issues #24–#26 закриті після merge.

## Завершений перший CMP-етап — прайс (#36 / PR #43, 31.10.2026)

**[Issue #36](https://github.com/aleks-nl5/andrey-ceilings-android/issues/36) закрите як Completed за рішенням власника. [PR #43](https://github.com/aleks-nl5/andrey-ceilings-android/pull/43) підготовлено до злиття; `main` поки не змінювали, merge робить власник окремо.**

- [x] Один адаптивний CMP `PriceCatalogScreen` і один KMP `PriceCatalogStore` у `commonMain` для Android, Windows та майбутнього iOS host. Пошук/категорії/одиниці, custom values, full/quick редактор, явне збереження, soft-delete та захист незбережених даних.
- [x] Android замість старого екрана використовує спільний CMP UI з SQLCipher/SQLDelight; власник успішно перевірив фізичний APK, CRUD, перезапуск, фінальне компонування (60/40 категорія/одиниця; 65/35 повідомлення/ціна), відступи, тему й заголовок.
- [x] Windows — той самий CMP екран із реальною шифрованою SQLCipher БД і password unlock; CI CRUD/wrong-password/reopen. **Windows GUI smoke / installer ще не завершені**, перенесені до #42.
- [x] iOS commonMain/Simulator framework та SQLCipher CI; **runnable iOS host/Keychain/UI smoke не реалізовані**, перенесені до #42.
- [x] KMP/SQLDelight CRUD із Flow, UUID і атомарним version-checked update/delete; вихідна схема `price`, Android WAL, backup, immutable revisions і PDF не змінені.
- [x] Контрольний функціональний коміт `afd643226944b9537fdb16e52b3c783fc64b9017` пройшов [Android CI #41217205314](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41217205314) та [Windows/iOS CI #41217205280](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41217205280). Пізніші зміни документаційні; остаточна перевірка CI — умова Ready/merge.

**Незавершене винесено в окремі issues:** [#42 — Windows/iOS hosts, Inter та GUI smoke](https://github.com/aleks-nl5/andrey-ceilings-android/issues/42), [#45 — опціональний UiState/Intent/Presenter](https://github.com/aleks-nl5/andrey-ceilings-android/issues/45), [#44 — ціни прайсу в нових кошторисах](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44), [#37 — розширені фінансові поля](https://github.com/aleks-nl5/andrey-ceilings-android/issues/37); категорії/масові операції/CSV/історія — #38–#41. **Наступні екрани CMP:** клієнти й об'єкти → заміри/креслення → калькулятор/кошториси/PDF → налаштування/навігація.

Специфікація першого етапу: [CMP_PRICE_LIST_DESIGN.md](architecture/CMP_PRICE_LIST_DESIGN.md), загальний план: [CMP_KMP_MIGRATION.md](architecture/CMP_KMP_MIGRATION.md).

## Після ручного приймання CMP-прайсу — розмежування етапів (31.10.2026)

- [x] Власник фізично перевірив **створення, редагування, видалення та збереження позицій прайсу після перезапуску Android**.
- [x] `commonMain` KMP price CRUD використовують Android та Windows; той самий KMP код компілюється для iOS, але **реального iOS host ще немає**.
- [x] До Draft PR #43 додано **атомарний** SQLDelight compare-and-swap для `UPDATE/soft DELETE` прайсу за `id + code + updatedAt`, а також KMP/JVM тести. Схема БД та immutable кошториси не змінюються; CI цього інкременту потребує окремого підтвердження.
- [ ] **Прайс і кошториси ще не мають універсального наскрізного зв'язку.** Деякі старі Android-коди використовують підстановку окремих цін у калькулятор, але це **не** повне формування всіх нових кошторисів з прайсу. Подальша реалізація — окремий [issue #44](https://github.com/aleks-nl5/andrey-ceilings-android/issues/44), тільки спільний KMP-домен, з незмінними історичними v1/v2/v3/PDF.
- [ ] Приймання PR #43: останній Android/Windows/iOS CI, регресія Android APK після нового KMP write guard, Windows GUI smoke; iOS host, Keychain і файлові адаптери — #42.
  

> **Аудит першого CMP прайсу (31.10.2026):** `commonMain` містить один `PriceCatalogScreen` та `PriceCatalogStore` з атомарними SQLDelight price update/delete, захистом незбережених змін, пошуком, категоріями, одиницями та швидким редактором. Android використовує спільний екран/SQLCipher і фізично перевірений. Windows запускає той самий екран через справжній зашифрований локальний каталог з паролем, компіляція й CRUD round-trip CI успішні, але **GUI smoke/installer/OS credential manager — ще не завершені**. iOS framework/Simulator SQLCipher tests зелені, **runnable iOS UI — окремо #42**. **Функціональна прив'язка прайсу до нових кошторисів — #44**, не виконана в #43; розширена модель цін — #37. Історичні чекбокси нижче відображають проміжні стани й не є фактичним статусом CI.

## Погоджена цільова модель прайсу — розширена, але тільки одна обов'язкова ціна

**Остаточне уточнення власника (31.10.2026):** у майбутній розширеній моделі **ціна продажу обов'язкова**, а **закупівельна ціна, монтаж, інші прямі витрати, націнка — необов'язкові**. Користувач може зберегти лише продажну ціну (наприклад 290 ₴/м²), як і зараз. Собівартість, прибуток і маржа — похідні показники **лише якщо достатньо відомих витрат**; `null` не є `0`. Історичні immutable кошториси/PDF не переписувати, внутрішні ціни/маржу не друкувати у клієнтському PDF без окремого рішення. Реалізація — **після** першого CMP UI прайсу, окремий [issue #37](https://github.com/aleks-nl5/andrey-ceilings-android/issues/37).

## Подальші CMP етапи та відкладені можливості

1. [#42 — Windows/iOS product hosts](https://github.com/aleks-nl5/andrey-ceilings-android/issues/42): реальний iOS Xcode host/захищене зберігання, Windows packaging, платформні адаптери файлів/PDF/backup. Поступово, окремими перевіреними PR.
2. Поекранний перехід на CMP: **клієнти та об'єкти → заміри/креслення/календар → калькулятор/кошториси/PDF → налаштування і навігація**. Android UI зберігати як еталон до заміни кожного екрана. Не переписувати вже готове KMP-ядро.
3. [#38 — Керування категоріями](https://github.com/aleks-nl5/andrey-ceilings-android/issues/38): створення, перейменування, переміщення без зміни stable code/UUID; у першому PR — лише вибір/введення назви категорії.
4. [#39 — Масові операції](https://github.com/aleks-nl5/andrey-ceilings-android/issues/39): зміни продажної ціни за %/сумою через попередній перегляд і явне підтвердження, rollback.
5. [#40 — Імпорт/експорт прайсу](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40): безпечний CSV із перевіркою коду/UUID, preview та окремими платформними file-адаптерами, не плутати з `.stpb`.
6. [#41 — Історія змін цін](https://github.com/aleks-nl5/andrey-ceilings-android/issues/41): внутрішній аудит змін, окремий від immutable ревізій кошторисів.
7. [#35 — Ручне вирішення конфліктів прайсу при перерахунку](https://github.com/aleks-nl5/andrey-ceilings-android/issues/35) — пізніше. [#30–#34 — діагностика й стан застосунку](https://github.com/aleks-nl5/andrey-ceilings-android/issues/30) — пізніше. Майбутня синхронізація — ще окремий етап.

---

## Нижче — історія попередніх PR та технічних рішень

> Ці записи збережено для аудиту. Старі позначки «Draft», «не об'єднано», «очікуємо CI», а також стан `DELETE` у Android SQLCipher відносяться до моменту їх написання, не є актуальним статусом після merged PR #29. Поточні пріоритети й межі — **вище**.

## Наступний етап після PR #28 — один Draft PR: SQLCipher WAL + ревізії кошторисів (29.10.2026)

> **Актуальний статус PR #29 (31.10.2026):** див. [підсумковий аудит, матрицю CI та критерії Ready](PR29_RELEASE_READINESS.md). **Власник підтвердив повне ручне приймання нового багатокутника. Обидві фази справжнього ENOSPC — під час restore та безпосереднього WAL INSERT із `SQLITE_FULL`, відкатом і cold reopen — успішно пройшли Android CI [#41179759728](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41179759728). Windows/iOS [#41179759740](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41179759740) також зелені.** Технічне приймання завершено; залишилося тільки окреме рішення власника щодо Draft → Ready та merge. Нижче наведено **хронологію PR**, де старі «чекаємо CI», незавершені checkbox і застарілі пропозиції X/Y вже замінені новими рішеннями та не вважаються актуальним переліком завдань.

### Приймання останнього WAL-інкременту — успішно (31.10.2026)

**CI зелені на функціональному коміті `8ea56bb2`:** [Android #41182469785](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41182469785) і [Windows/iOS #41182469861](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41182469861). **Власник підтвердив працездатність APK та показ нової WAL-діагностики.** Ізольований тест `SqlCipherWalOperationalPolicyTest` пройшов разом із перевірками SQLCipher WAL/backup/restore/ENOSPC; збережено штатні параметри SQLite/SQLCipher і відсутність автоматичних повторів неідемпотентних транзакцій. Питання SAF вирішено без додаткових тестів заповнення користувацького зовнішнього сховища; обробка невдалого експорту залишається. **Технічний обсяг PR #29 завершено.** Далі — лише окреме рішення власника щодо Draft → Ready та merge. Актуальна матриця — [PR29_RELEASE_READINESS.md](PR29_RELEASE_READINESS.md).

### WAL без зайвої автоматизації та SAF як окремий експорт — погоджено (31.10.2026)

**В межах PR #29:** налаштування → діагностика БД тепер **лише читає** фактичні `busy_timeout`, `wal_autocheckpoint`, `synchronous` і фізичні розміри `.db/-wal/-shm`, з результатом останнього ручного `PASSIVE` checkpoint. Ізольований Android `SqlCipherWalOperationalPolicyTest` перевіряє незмінність параметрів, зростання WAL за 160 записів, `PASSIVE`, цілісність і cold reopen. **Не встановлюємо** вигаданих таймаутів/лімітів і не додаємо фонового checkpoint worker: користуємося штатним SQLite/SQLCipher auto-checkpoint, а `FULL` залишаємо лише для контрольованих сценаріїв. **Нові CI мають пройти**.

**Рішення щодо SAF:** реальна SQLCipher БД/журнал живуть у внутрішній приватній пам'яті. Автоматичний backup у користувацьку папку, переносна `.stpb` та PDF використовують SAF і повинні коректно сигналізувати про невдалий запис; **не проводимо окремий стрес-тест повної SD-карти/хмарного SAF** у PR #29. Описано в [політиці WAL](architecture/WAL_OPERATION_POLICY.md) і [аудиті](PR29_RELEASE_READINESS.md). Два технічні питання #26 таким чином узгоджені.

### Незмінна точність кожної роботи — остаточне рішення (31.10.2026)

**Погоджено власником: не реалізовувати зміну точності вимірювання в перерахунку існуючих робіт**, ні у PR #29, ні як майбутню окрему функцію. Точність вибирається під час створення заміру/роботи й зберігається у версіонованому геометричному знімку; той самий крок точності використовується для усіх ревізій кошторису та історичних PDF. Якщо користувач згодом змінить загальну точність у налаштуваннях, нове значення застосовується **тільки до нових робіт**; давні заміри, кошториси, геометрія, ревізії, друк і резервні дані лишаються незмінними. Іншу точність можна отримати лише для **нового заміру**, а не шляхом переписування історії. Пункт старої [issue #24](https://github.com/aleks-nl5/andrey-ceilings-android/issues/24) про явний precision override **скасовано рішенням власника**, а не відкладено як побажання. **Не блокує PR #29**.

### Побажання для пізнішої розробки — конфлікти прайсу (31.10.2026)

**Погоджено власником:** ручне вирішення проблем прайсу при перерахунку — **не критерій PR #29**. Окремо відкладено у [issue #35](https://github.com/aleks-nl5/andrey-ceilings-android/issues/35): явна заміна відсутньої/несумісної позиції, ручна ціна для нової версії, вилучення рядка лише з підтвердженням. **У поточному PR зберегти блокування**, коли прайс не дозволяє безпечно створити нову immutable-ревізію; ніколи не підставляти нуль або чужу позицію автоматично. Початковий запит описано в [issue #24](https://github.com/aleks-nl5/andrey-ceilings-android/issues/24).

### Приймання багатокутника та ізольований реальний ENOSPC (30.10.2026)

**Ручне приймання нового багатокутника — успішне (підтвердження власника):** «2. Провести повне ручне приймання нового багатокутника — Працює». Включає погоджений сценарій приймання сторін/поворотів, креслень, збереження, кошторису, ревізій, PDF і резервування; власник підтвердив його як виконаний. Android [#41137038122](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41137038122) та Windows/iOS [#41137038029](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41137038029) завершились успішно для попереднього SHA `b417b80f`.

**У роботі — справжній Android `ENOSPC`, не лише fault injection:** додано ізольований `SqlCipherRealFullPartitionEnospcTest`, який запускається окремим `ci/verify-sqlcipher-enospc.sh` тільки на **одноразовому CI-емуляторі** наприкінці Android-сценарію. Він резервує майже всі доступні блоки `/data` через реальний системний `posix_fallocate(2)` **після preflight**, щоб реальний SQLCipher restore stage повернув OS `ENOSPC`, а не синтетичний `IOException`. Після очищення перевіряються незмінність активної БД/ключа, відсутність незавершених файлів і marker, `integrity_check`, WAL, успішний backup/restore і cold reopen. Тест заблоковано поза debug-емулятором і без окремого CLI-прапорця; у загальний `connectedDebugAndroidTest` він не входить.

**Застереження:** CI на новому коміті ще **не підтверджено**, а перевірка може виявити специфічні обмеження образу Android (наприклад, `posix_fallocate`). У такому разі проблему треба виправити, а не називати synthetic fault injection за повний ENOSPC proof. `main` не змінювати, PR Draft.

### Приймання виправлення v3 та додаткова наскрізна регресія (30.10.2026)

**Успішні CI на коміті `75778c42`:** [Android #41128915568](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41128915568) та [Windows/iOS #41128915482](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41128915482) завершилися `success`. Власник підтвердив: **«Тести успішні, АПК працює»**. Це ручна перевірка працездатності APK; не прирівнювати її до окремо не підтверджених сценаріїв з усіма ревізіями/резервуванням саме для нового типу багатокутника.

**Після цього у гілці додано лише регресійний Android-тест `MeasuredSidesV3EstimateRegressionTest`**: для v3-заміряних сторін і поворотів перевіряє створення та дублювання кошторису, v1→v2→v3 перерахунок з незмінними вихідними сторонами, три історичні PDF, перевідкриття SQLCipher WAL і відмову від підробленої геометрії. Зміни production-логіки не вносили; **CI після додавання тесту треба підтвердити окремо**. Статус PR — Draft; злиття в `main` тільки за окремим погодженням.

### Реалізація погодженого UX: сторони + повороти + креслення (30.10.2026, PR #29)

**Впроваджено в гілці, але новий APK ще не прийнятий:** замість X/Y у формах багатокутника тепер вводяться **всі довжини сторін** та їхні повороти **ліворуч/праворуч на 90°**. KMP `OrthogonalSideContour` перетворює ці виміри на замкнений контур у цілих міліметрах; перевіряє замикання довжин і напрямку, точність, повні ребра, самоперетини. Не домальовує останню сторону автоматично. В UI замірів і калькулятора спільний редактор сторін; новий read-only `MeasurementDrawingPreview` масштабовано відображає справжній контур і довжини стін, також у списку збережених замірів.

**Новий строгий `geometrySchemaVersion=3` тільки для замірів багатокутника за сторонами:** до незмінних похідних `vertices`, площі й периметра додається `sides: [{lengthMm, turnAfter}]`, щоб зберегти саме оригінальні вимірювання. `geometrySchemaVersion=2` та `kmp-polygon-v1` збережені для старих знімків; старі прямокутники й L-форми продовжують працювати. Креслення збереженого v2-багатокутника можна переглянути, але **не можна вигадати відсутні вихідні виміри сторін**. Нові PDF виводять сторони й повороти, старі PDF з вершинами не переписуються. Обов'язкові KMP + SQLCipher/WAL регресійні тести та Windows/iOS/Android CI.

**Не в цьому PR:** інші шаблони (T, U, трапеція), непрямі кути/діагоналі й окремий інтерактивний режим малювання.

### УЗГОДЖЕНО: замір багатокутника за СТОРОНАМИ, креслення для всіх замірів (30.10.2026)

**Пріоритетне UX-рішення власника; замінює попередню пропозицію вводити вершини X/Y.** Майстер вводить **довжини сторін і поворот після кожної сторони (ліворуч/праворуч 90°)**. Нині в PR #29 обмежуємося **ортогональними багатокутниками**; для непрямих кутів у майбутньому знадобляться діагоналі або виміри кутів. Користувач не повинен вводити координати: X/Y — лише внутрішня модель KMP для геометрії, креслення й зберігання. Контур має замкнутися на підставі виміряних даних; заборонено мовчки домальовувати чи підміняти останню сторону.

**Креслення для кожного заміру:** автоматичне пропорційне прев'ю реальної геометрії, підписи сторін і довжин, площа/периметр, перегляд збереженої схеми; не плутати габаритну рамку з контуром. Впровадити для вже наявних прямокутника, L-форми та ортогонального багатокутника. **Окремий режим «Накреслити кімнату»** з візуальним редагуванням і точними вимірами — **в іншому PR**; наявне геометричне ядро і компонент відображення використати повторно. **T/U, трапеція, інші шаблони** — теж окремі пізніші PR. Прямокутник і L-форма вже реалізовані та залишаються.

**Стан реалізації на дату рішення:** технічний UI X/Y уже є в поточній гілці, але **підлягає заміні**, а не вважається погодженим UX. Для сторін+поворотів необхідно окремо версіонувати збереження вихідних вимірів: поточна v2-схема для `shape=polygon` не приймає їх у `measurementsMm`. Не ламати історичні immutable-ревізії, PDF, SQLCipher WAL чи `.stpb`; CI на Android, Windows та iOS і перевірка APK залишаються обов'язковими.

**Повна узгоджена специфікація та критерії приймання:** [Заміри за сторонами та креслення](architecture/MEASUREMENTS_SIDES_AND_DRAWINGS.md). Вказівки нижче про введення X/Y описують **попередній технічний стан**, а не поточну UX-вимогу.

### Довільний багатокутник у замірах і калькуляторі (30.10.2026)

**Код додано в PR #29, приймання нової збірки очікується.** В Android доступне покрокове введення координат вершин X/Y у метрах (3–128 вершин), додавання/видалення/редагування вершин, автоматичне з'єднання кінця контуру з початком, площа/периметр з одного KMP-рушія. Заборонені повторні вершини, самоперетини, дотики сторонніх ребер, неправильна вимірювальна сітка й недопустимі координати. Користувач може створити та відредагувати замір з вибором прямокутника/L-форми/довільного багатокутника.

**Спільне зберігання:** `drawingJson` заміру використовує перевірений `geometrySchemaVersion=2` із тими самими `vertices`, `measurementsMm`, `areaSquareMeters` і `perimeterMeters`, що й незмінний `sourceMeasurementJson` кошторисів; додано `precisionStepMeters` заміру. Відображення замірів не видає габаритну рамку за реальну геометрію. Кнопка **«Розрахувати»** завантажує замір до калькулятора зі збереженням його початкової форми та точності; далі новий кошторис має власний незмінний знімок. Історичні ревізії не змінюються. Окремі SQLCipher/WAL instrumentation-тести перевіряють створення, зміну та відкриття контуру після перезапуску зашифрованої БД, відмову від зіпсованих даних; `commonTest` перевіряє довільні форми, сітку та самоперетини.

**Ще потрібно:** зелені Android/Windows/iOS CI після цього інкременту і ручна перевірка Release APK (заміри → «Розрахувати» → кошторис → PDF → дублювання/ревізії → `.stpb`). Реалізація T-подібної форми, трапеції та криволінійних ділянок — наступні етапи. PR лишається **Draft**, `main` без змін.

### Приймання універсальної геометрії в PR #29 — 30.10.2026

**Статус: Android та Windows/iOS CI успішні для коміту `cce36edc`.** Перевірено [Android run #41116946000](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41116946000) та [Windows/iOS run #41116945962](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/41116945962).

**Ручне приймання APK на телефоні — успішне (підтвердження власника):** запуск застосунку; розрахунок прямокутної та L-подібної стель; створення, збереження й дублювання кошторисів; незмінні ревізії; експорт PDF; резервна копія і відновлення `.stpb`. Це підтверджує перевірені користувачем сценарії, а не означає завершення всіх майбутніх форм.

**Реалізований фундамент v2:** один KMP-рушій багатокутників, шаблони введення, універсальні `vertices` + `measurementsMm` у незмінному `sourceMeasurementJson` SQLDelight, спільне відновлення для ревізій і PDF. Історичні `geometrySchemaVersion=1` лишаються сумісними. Не потрібно створювати окремі таблиці для кожного типу стелі.

**Оновлена UX-вимога (див. рішення вище):** технічний ввід X/Y замінити у PR #29 на введення довжин сторін та ортогональних поворотів; для всіх замірів додати креслення-прев'ю. T-подібну, трапецію та решту шаблонів перенесено в окремі PR. Криволінійні ділянки потребують окремої версії моделі сегментів. PR залишається **Draft**, злиття в `main` тільки після окремого погодження.

**Єдиний рушій прямолінійної геометрії — інкремент PR #29 (30.10.2026):** `CeilingPolygonCalculator` у `shared/commonMain` обчислює площу та периметр простих багатокутників за вершинами у цілих міліметрах. Перевіряє впорядкованість, замкнення останньої сторони, самоперетини/накладання, повторні вершини, координатні межі і точність. `CeilingShapeTemplates` містить впорядковані параметри, підписи і перетворення `rectangle`/`l_shaped` у вершини, а калькулятор Android будує всі поля з цього реєстру й використовує загальний KMP-розрахунок. Збережені історичні `geometrySchemaVersion=1` і `kmp-v1` не переписуються: для них лишається старий шлях перевірки, щоб PDF/v1/v2/v3 не змінилися. Цей етап був виконаний: додано `geometrySchemaVersion=2` з `vertices` + `measurementsMm`, спільне збереження/читання/PDF/ревізії; наступним залишається UI довільних вершин і нові шаблони. Тестування Android+Windows+iOS після цього коду обов’язкове.

**Реальна L-подібна геометрія в Android (30.10.2026, PR #29):** додано перемикач форми і **4 поля A–D**, причому E = A − C і F = B − D обчислюються за прямими кутами автоматично; всі розміри проходять сувору KMP-перевірку (округлення, ортогональне замикання, мінімальна площа без fallback). Початковий кошторис зберігає **повні шість сторін** у незмінному SQLDelight-знімку з версією геометричної схеми; звичайний рядок калькулятора зберігає лише габаритний прямокутник як сумісність. Читання переліку та дублювання L-кошторисів відновлюють саме збережені сторони, а історичні v1/v2 PDF друкують їх замість оманливого «довжина × ширина». Прямий експорт PDF v1 переведено на незмінний знімок. Додано KMP-тести, Android WAL-перевірки першого запису, дублювання, перерахунку v1→v2 та формування PDF. **CI після впровадження v2 успішні; власник підтвердив перевірку APK на телефоні.** Подальші зміни теж мають пройти Android/Windows/iOS CI. Інші фігури — поступово, окремими контрактами.

**Фундамент розширюваної геометрії (30.10.2026, PR #29):** у спільному KMP визначено `FrozenCeilingShape` та `FrozenGeometrySnapshotSchema` із `geometrySchemaVersion=1` і точними полями для прямокутників та L-форми. Нові Android-кошториси записують версію і `shape=rectangle` у незмінний знімок; Android-читач перевіряє схему через KMP і відхиляє неповні/чужі поля або невідомі версії. Для T/U, трапеції, полігонів, дуг та комбінованих форм потрібні окремі повні геометричні контракти, формули, тести та UI. Нові типи **не змінюють** історичні документи чи PDF. Жодних міграцій лише заради поточної тестової БД.

**Правило для тестової БД (30.10.2026):** допускаємо скидання поточної локальної тестової БД і старих тестових `.stpb` без міграції. **Не допускаємо** перезапису або автоматичного перерахунку створених версій кошторисів, втрати їхніх знімків/PDF, послаблення захищеного резервування/відновлення, гарантій SQLCipher WAL або вимог CI/приймання. Робочі дані, створені за новою схемою, мають зберігати незмінність v1/v2/v3; `main` лише після погодження власника.

**PR #28 злитий у `main`** (`07d60f5`). Новий PR ведеться лише в `feature/wal-and-estimate-revisions`; `main` не змінюємо до ручного погодження.

- [x] Узгоджено спільний PR для задач [#24](https://github.com/aleks-nl5/andrey-ceilings-android/issues/24) (історія v2/v3, ручний перерахунок) і [#26](https://github.com/aleks-nl5/andrey-ceilings-android/issues/26) (SQLCipher WAL).
- [x] Додано чистий KMP preview «було/стало/різниця» з перевіркою UUID/code, назви, одиниць, відсутніх позицій, небезпечних fallback/legacy; preview **не пише БД**.
- [x] Додано ізольований Android proof-test WAL + encrypted `VACUUM INTO`, без зміни робочого журналювання.
- [x] Консистентний SQLCipher backup через перевірений `VACUUM INTO` для portable/automatic і ручного експорту; без plaintext fallback.
- [x] Підготовлено захищене відновлення через staging, encrypted rollback і маркер попереднього ключа з автоматичним відкатом після перерваного імпорту.
- [x] Android: encrypted backup/restore, захист транзакцій, конкурентні тести та ін'єкції збоїв. **Android CI `41026323125` успішний: 30 звичайних тестів і 2 окремі реальні SIGKILL/cold-recovery перевірки після заміни БД і ключа**. Windows/iOS CI `41026323146` успішний. Наступний крок — тест безпечного відкриття старої зашифрованої DELETE-БД у режимі WAL, snapshot/checkpoint і повторне відкриття (очікує новий CI).
- [x] Ізольований DELETE → WAL перехід, перевірка режиму при відкритті, checkpoint, snapshot, reopen — Android CI `41028113998` та Windows/iOS CI `41028114121` успішні. Додано поєднаний стрес-тест двох незалежних SQLCipher-драйверів із паралельними записами й вісьмома encrypted snapshots (очікує CI).
- [x] Android CI `41029919623`, Windows/iOS CI `41029919687` підтвердили стрес-тест: два незалежні WAL-драйвери, 48 записів, 8 encrypted snapshots.
- [x] Android kernel EPIPE тест успішний: CI `41032741563`; Windows/iOS CI `41032741538` теж успішний. Реальний full-partition ENOSPC залишається відкритим.
- [x] Android інтеграційний тест WAL з DAO, SQLDelight-сповіщеннями, кошторисом і `.stpb` backup успішний: Android CI `41034664301` (34 тести + 2 реальні SIGKILL), Windows/iOS CI `41034664102`.
- [x] Облік розміру `.db` + `-wal` + `-shm` під час попередження/backup/restore: Android CI `41036424004`, Windows/iOS CI `41036423974` успішні.
- [x] **Android production WAL увімкнено у Draft PR #29** на єдиній точці відкриття SQLCipher, з подвійною перевіркою `journal_mode=wal`, без зміни схеми/ключа і без впливу на Windows/iOS. Додано production-singleton тест резервування/відновлення та перевірки WAL після реального SIGKILL. **Очікує CI й перевірку APK на телефоні.**
- [x] Android production WAL CI `41038446557`, Windows/iOS CI `41038446587` успішні; crash після імпорту `.stpb` усунуто в `0fa78021`. **Android CI `41041270404`, Windows/iOS CI `41041270441` успішні, власник підтвердив відновлення на Release APK на фізичному телефоні.**
- [ ] Реальний full-partition ENOSPC, повна перевірка CRUD/Flow/checkpoint/backup/restore на фізичному Android та остаточне погодження; `main` не змінено.
- [x] Read-only preview із актуального SQLDelight-прайсу й останньої ревізії, кнопка «Перерахувати — перегляд» на екрані Android; жодних змін у v1.
- [x] Підсилено KMP preview: зміна стабільного коду ціни за того самого UUID блокує майбутнє v2/v3 (можлива зміна типу матеріалу/роботи), безпечне перейменування за сталих коду/UUID дозволене. Додано commonTest/JVM SQLDelight регресії, CI очікується.
- [x] Перший чистий KMP-кандидат нової ревізії для простого прямокутника (полотно + профіль): повторна KMP-геометрія, збережена точність, перевірка кількостей, сум, округлення, і заборона неповних/складних/legacy-вхідних даних. Додані commonTest; очікує CI. **Кандидат ще не записується до БД і не підмінює detailsJson.**
- [x] Android read-only адаптер із реальних збережених `sourceMeasurementJson`, `detailsJson` та SQLDelight v1 підтверджено Android CI `41055076047` і Windows/iOS CI `41055076027`.
- [x] Додано перевірку **додаткових робіт** для прямокутників: ненульові канонічні опції мають точно відповідати рядкам історичного кошторису (код/одиниця/кількість), а суми повторно перевіряє KMP. Encrypted WAL Android тест — 2 світильники, v1 132, кандидат 230; заблоковано втрачені/помилкові опції. Очікує CI; v2/v3 ще не зберігаються.
- [x] Перевірки додаткових робіт пройшли Android CI `41061082564` і Windows/iOS CI `41061082568`.
- [x] **Внутрішнє транзакційне підтвердження v2/v3** для підтримуваних прямокутників (`a87b3eab`, `6dfe22bc`): перед INSERT звіряється повний стан прайсу, поточна ревізія і знімок; у межах однієї транзакції вставляються заголовок і всі immutable-рядки. Android WAL-тест: v1=132 → v2=230 → v3=240, незмінний номер, заборона повторного підтвердження, застарілих цін і перевірка повного відкату після INSERT. Очікує CI, кнопки підтвердження в UI поки немає.
- [x] Реалізовано **явне підтвердження v2/v3 в Android** (лише для повністю перевірених прямокутників з опціями): кнопка `Створити vN` з’являється після read-only перегляду, перед INSERT повторно перевіряються ревізія/прайс/геометрія/рядки в одній транзакції; помилка змушує повторити перегляд. Додано **історію версій v1/v2/v3** з датами, сумами і збереженими рядками без внутрішніх UUID. Очікує CI та перевірку Release APK.
- [x] **Експорт PDF конкретної збереженої версії v1/v2/v3** з історії: дані з immutable SQLDelight snapshot, перевірка зв'язку серії й ревізії, зафіксованих рядків, дат і сум; короткий номер документа не містить UUID. PDF зі списку як і раніше відповідає v1. Додано Android encrypted-WAL регресію для трьох версій після зміни поточного прайсу та холодного повторного відкриття, перевірку самих PDF-файлів. **Очікує CI й перевірку Release APK на телефоні.**
- [x] Додано **інтеграційний Android-тест фактичного `.stpb` backup/restore для v1/v2/v3**: виробничий SQLCipher WAL → переносна зашифрована копія з паролем → перевірка пароля → staged restore → історія та PDF-дані кожної версії → холодний перезапуск. Після бекапу тест змінює прайс і додає v4, а після відновлення переконується, що у копії залишились рівно v1/v2/v3. Початкова зашифрована БД тестового застосунку відновлюється в `finally`. Новий CI очікується.
- [x] Android CI `41079813853` та Windows/iOS CI `41079813857` успішно підтвердили повний `.stpb` round-trip v1/v2/v3.
- [x] Розширено перевірку зашифрованої БД під час резервування й імпорту: на ізольованій SQLCipher-копії перевіряються таблиці історії, foreign keys, наявність v1 в кожній серії, узгодженість підсумків із незмінними рядками та правильний ланцюг parent v1→v2→v3. Додано Android WAL тест із навмисно зіпсованими підсумками й підміною батьківської ревізії з іншого кошторису. Нові CI ще очікуються.
- [x] Додано **перерахунок багаторівневих і криволінійних робіт на прямокутних стелях**: вхідна складність береться з immutable `sourceMeasurementJson`, довжина роботи 35%/25% від периметра з мінімумом 2 м перевіряється за KMP і збереженою точністю, ціна та суми перевіряються за всіма рядками в KMP-калькуляторі. Common KMP тести й Android encrypted WAL-тест підтвердження v2 для обох типів, відмови при підміні довжини; нові CI ще виконуються.
- [x] Перший безпечний KMP-крок до L-форми (`5b636e56`, `a8acff09`): окремий перевірений контракт усіх шести збережених сторін, контроль замикання кутів, точності, KMP-геометрії, площі/периметра, історичних позицій і округлення. Додано `commonTest` для правильного перерахунку та відмови при неповних/підмінених даних; **CI очікується, Android UI/INSERT для L-форми ще НЕ ввімкнено**.
- [x] Android SQLDelight read adapter для **повного знімка L-форми** (`a20dca7c`): розпізнає тільки всі шість сторін, геометрію й історичні рядки; новий encrypted WAL-тест (`4d71484a`, `5c7c783f`) проходить сценарій v1→v2→v3, перевіряє незмінність старих версій і відхилення неповного/підміненого знімка. Після виправлення конфлікту імен `complexity` (`3898c9d1`) **очікуємо CI**.
- [ ] Android калькулятор та UI створення L-кошторису мають почати записувати всі шість реально введених сторін у новий immutable source snapshot. Старі тестові БД/архіви сумісними робити не потрібно, проте жодного відновлення відсутніх сторін за площею/периметром. Довільні полігони/діагоналі окремо; перед merge потрібні зелені CI, ручне приймання v1/v2/v3, PDF та `.stpb` на Release APK й окреме погодження власника.
- [ ] Android/Windows/iOS CI, фізичний Android, усі варіанти backup/restore, підтвердження власником і тільки після цього merge.

**Стан:** Draft, функціонал ще не завершено. У цьому PR Android production відкриває SQLCipher в `WAL` (очікує нові CI й фізичний APK); `main` досі в `DELETE`. Старі v1, короткі номери та PDF не змінені. Детальна специфікація: [WAL_AND_ESTIMATE_REVISIONS.md](architecture/WAL_AND_ESTIMATE_REVISIONS.md).

---

## PR #28 — відокремлення друкованого номера від службового UUID (29.10.2026)

- [x] За запитом власника **UUID не друкується** та не копіюється як номер для клієнта. Повний UUID v4 залишається у внутрішньому `documentNumber`, `seriesUuid` та immutable SQLDelight-контракті.
- [x] Друкований короткий номер обчислюється з уже збереженого незмінного internal number. Старі номери/резервування залишаються незмінними, а в PDF відображається коротка форма без UUID; подібно у списку, при копіюванні та у назві PDF.
- [x] Додано 6 комерційних шаблонів: `КШ-2026-0125`, `AC-2026-00125`, `2026/0125`, `КШ/2026/0125`, `КШ-0125`, `2026.0125`. Префікс підтримує українські літери, номер можна редагувати через `{prefix}`, `{year}`, `{sequence}`.
- [x] Для **нових** номерів KMP `render` автоматично додає повний UUID *тільки* до службової ідентичності. У друкованому шаблоні `{sequence}` обов'язковий; старі `{uuid}`-шаблони працюють без міграції БД.
- [x] Тести: KMP короткі та службові номери, старі шаблони зі змінним місцем UUID, нові номери й незмінність попередніх; Android емулятор перевіряє public numbers.
- [ ] Фінальні CI цього HEAD, новий APK на телефоні: короткий номер у списку/PDF/назві PDF, копіювання, відсутність UUID в експорті, відновлення.
- [ ] У майбутньому UI кошторису показати UUID в окремому блоці службової інформації, не на друці.
- [ ] У синхронізації забезпечити координацію коротких офлайн-номерів між пристроями: поточні короткі номери **можуть збігатися** на різних пристроях. Практичний тимчасовий спосіб — префікси `КШ1`, `КШ2`.

Рішення: без нової SQLDelight-міграції, без зміни розрахунків, SQLCipher/backup і `WAL` (#26). [Архітектурний опис](architecture/ESTIMATE_NUMBER_SETTINGS.md).

---

## PR #28 — налаштовуваний формат номера кошторису (29.10.2026)

**PR #27 успішно об’єднаний із `main` (merge `b6a01dcf`).** Власник перевірив APK і роботу нумерації, дублювання, PDF та backup/restore на телефоні. Далі — невеликий незалежний PR #28 від актуального `main`.

- [x] Редактор формату в **Налаштуваннях** Android із готовими шаблонами і власним введенням `{prefix}`, `{year}`, `{sequence}`, `{uuid}`.
- [x] Налаштування префікса та ширини локальної послідовності 1–12, перевірка KMP валідатором.
- [x] Показ прикладу номера **без резервування** UUID чи лічильника; явне збереження та скасування незбережених змін.
- [x] Збереження у спільній SQLDelight/SQLCipher БД; **раніше присвоєні номери та знімки v1 не перегенеровуються**. Не потрібна міграція, Room та WAL не зачіпаються.
- [x] JVM-тести на зміну політики, відмову некоректних шаблонів, незмінність старих номерів; Android SQLCipher integration на перезапуск, нові номери й `.stpb` backup/restore.
- [ ] CI останнього commit Android/Windows/iOS, фізичний Android: шаблон/preview/save, новий кошторис, PDF, copy, відновлення БД.
- [ ] Після merge PR #28: окремий PR із читанням історії та ручним preview перерахунку (v2/v3) за #24.

Деталі: [ESTIMATE_NUMBER_SETTINGS.md](architecture/ESTIMATE_NUMBER_SETTINGS.md). Старі нижні розділи є історичними snapshot-планами, де статуси могли бути вже виконані.

---

## PR #27 — Android integration of numbered immutable v1 (29.10.2026)

- [x] Підключено звичайне Android створення кошторису та дублювання до `ImmutableEstimateRepository`: старий UI-рядок і нові numbered series/v1/snapshot створюються атомарно, без часткового запису.
- [x] Додано адитивну SQLDelight міграцію `2.sqm` і `estimates.seriesUuid`, старі локальні записи без номера читаються як раніше.
- [x] Список і PDF показують повний номер та v1; PDF зберігає початкову назву й дату створення. Дублювання отримує новий номер.
- [x] Заборонено непомітне оновлення сум/розмірів нумерованого документа через старий update; перейменування картки не змінює v1.
- [x] Коригування округлення зі знаком мінус підтримується в ревізіях; видалення залишає номер зарезервованим.
- [x] Додано SQLCipher instrumentation та shared JVM регресійні тести на створення, дублювання, rename, rollback, міграцію, вміст після відкриття.
- [ ] CI нового HEAD Android/Windows/iOS, ручна перевірка номера і PDF на телефоні та backup/restore після створення.
- [ ] Окремий наступний етап: інтерфейс налаштування шаблону; preview ручного перерахунку, v2/v3 історія та PDF конкретної версії. WAL #26 не чіпати.

---

# Після PR #23 — пріоритети розробки (2026-10-29)

**PR #23 об’єднано з `main`.** Android використовує спільний KMP-рушій без Go/AAR, SQLDelight/SQLCipher; власник підтвердив розрахунки, кошториси й PDF на телефоні. Повні Windows/iOS UI ще попереду. Нижче збережено історичний зріз PR #23 для аудиту.

## Активна робота — KMP-контракт нумерації кошторисів (#25), окремий PR

- [x] Створено окрему гілку від `main`, без втручання в злитий PR #23.
- [x] Додано спільний `EstimateNumberPolicy` і детермінований `EstimateNumbering`: повний UUID v4 у номері, шаблон `{prefix}-{year}-{sequence}-{uuid}`, перевірка й preview.
- [x] Додано KMP common-тести: 10 000 офлайн-ідентичностей із однаковим локальним лічильником, навмисна колізія UUID, неправильні шаблони, некоректні ідентичності, незмінність згенерованого номера після зміни політики.
- [x] Описано контракт і залежності: [ESTIMATE_NUMBERING_FOUNDATION.md](architecture/ESTIMATE_NUMBERING_FOUNDATION.md). Поки це **лише pure domain**, без переходу БД чи UI.
- [ ] CI Android/JVM/iOS та перевірка PR перед об’єднанням.
- [x] **Розширено PR #27:** SQLDelight `estimate_series` / `estimate_revisions` / snapshot lines (#24 + #25), `UNIQUE(documentNumber)`, атомарне створення v1 / додавання v2, колізії та rollback, tombstones і додаткова міграція схеми без перезапису наявних даних. JVM тести й Android SQLCipher instrumentation додано; **результат нових CI ще очікується**.
- [ ] Під'єднати створення/дублювання Android кошторисів до immutable-series без часткового dual-write; узгодити `detailsJson` / lineItems та Android PDF. Поки Android використовує старий `estimates` repository.
- [ ] Перед історією версій: фіналізувати immutable захист схеми, надійний preview/price revision token і повну перевірку backup/restore з новими таблицями.
- [ ] Наступний UI PR: налаштування шаблону, номер і версії у кошторисах і PDF (після транзакційного сховища).

## Паралельна черга, без змішування PR

1. **CMP UI — спочатку прайс:** перенести real CRUD на спільний екран із збереженням Android UX, теми, шрифтів та SQLDelight; потім клієнти/об’єкти/заміри/кошториси.
2. **#24 історія кошторисів:** незмінні ревізії, ручний preview diff, підтвердження v2/v3, PDF кожної версії; узгодити з #25.
3. **#26 WAL hardening:** Android SQLCipher нині у `DELETE`. Увімкнення `WAL` тільки після перевіреного консистентного backup/restore, конкурентних записів і instrumentation тестів; Windows/iOS окремо.
4. **Windows/iOS hosts та майбутній sync:** поступово після стабільного shared UI/сховища, офлайн-поведінка зберігається.

---

## Історичний стан перед об’єднанням PR #23

**Етап 1 (PR #22, SQLDelight/SQLCipher Android) уже в `main`.** PR #23 (`feature/kmp-calculation-parity`, Draft) — поточний етап: на прохання власника **Android runtime переключено на Kotlin Multiplatform**, видалено Go-код, gomobile/AAR, Go-збірку та залежності. На кодовому HEAD `ae326a73` **Android/Windows/iOS CI успішні**, власник підтвердив роботу **нового KMP APK на фізичному Android** (розрахунки, кошториси, PDF). Окреме покриття всіх чотирьох варіантів точності та backup на пристрої ще не підтверджено.

- [x] Реалізовано shared KMP геометрію/вартість і збережено золоті тестові вектори, сформовані раніше під час Go/KMP parity.
- [x] Переключено Android `CeilingCalculator` → `KmpCeilingCalculator` зі збереженням обраних цін і всієї додаткової складності/опцій.
- [x] Прибрано `go-core/`, AAR Gradle dependency, `scripts/build-android-aar.sh`, Go/gomobile steps у GitHub Actions; оновлено назву рушія в Android UI.
- [x] Додано Android instrumentation перевірку KMP-адаптера (усі 4 точності, ціни прайсу, кошторис, сума) та перевірку незмінності збереженого кошторису після змін прайсу.
- [x] До видалення Go: успішні [Android 40897166522](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/40897166522), [Windows/iOS 40897166664](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/40897166664); власник підтвердив, що **попередній Go APK** розраховував усе на телефоні.
- [x] Фінальна CI KMP-only кодового HEAD `ae326a73`: [Android APK + instrumentation 40903911505](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/40903911505), [Windows JVM + iOS Simulator 40903911291](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/40903911291) — обидва **success**.
- [x] Фізичний Android: власник підтвердив, що **новий KMP APK працює, розрахунки, кошториси та PDF працюють**.
- [ ] Додаткові ручні граничні сценарії, окремо не підтверджені: кожен із 4 кроків точності, усі додаткові роботи, зміна прайсу, дублювання, повторне відкриття та backup.
- [ ] Перевірити відсутність регресій і отримати окремий дозвіл власника на merge PR #23.
- [ ] Наступний великий напрямок: поступово перенести реальний UI у CMP (спочатку прайс), далі повні Windows/iOS host.

Технічні критерії та тести: [GO_TO_KMP_PARITY.md](architecture/GO_TO_KMP_PARITY.md). Режим Android SQLCipher `DELETE` → майбутній окремий [WAL PR #26](https://github.com/aleks-nl5/andrey-ceilings-android/issues/26), не змішувати з калькулятором.

---

## SQLDelight hardening — майбутній перехід Android із DELETE на WAL

**Статус: заплановано, не реалізовано.** Технічний план і критерії приймання: [GitHub Issue #26 — безпечне ввімкнення SQLCipher WAL](https://github.com/aleks-nl5/andrey-ceilings-android/issues/26). Виконувати **окремим PR після стабілізації PR #23**, не змішувати з Go → KMP.

**Факт із фізичного Android (29.10.2026):** власник запустив «Налаштування → Діагностика бази даних → Перевірити БД і кількість записів» та підтвердив **`PRAGMA journal_mode = delete`**. Це не помилка. Поточний `createEncryptedPrototypeDriver` не виконує `PRAGMA journal_mode=WAL`; у застосунку вже є діагностика поточного journal mode та `checkpoint(PASSIVE/FULL)`, але наявність checkpoint API **не означає ввімкнений WAL**.

- [ ] Перш ніж перемикати режим, перевірити всі шляхи збереження та відновлення зашифрованої БД: автоматичні backup-тригери, згортання, ручний `.stpb` export, перевірку, імпорт і атомарну заміну файла.
- [ ] Усунути ризик, що **`checkpoint(FULL)` + копіювання основного `.db`** збереже неповні дані під час конкурентного запису; використати тестований консистентний snapshot / контроль одночасних записів; не видаляти чинний `-wal/-shm` при відкритому драйвері.
- [ ] В окремому Android PR явно ввімкнути WAL у SQLCipher-драйвері й перевіряти реальну відповідь `PRAGMA journal_mode`; налаштувати checkpoint/busy handling лише за тестами.
- [ ] Додати Android instrumentation тести на паралельні читання/запис, зайнятий WAL, PASSIVE/FULL checkpoint, crash/restore, auto backup, export/import, повторне відкриття, відсутність втрат підтверджених транзакцій та захист SQLCipher.
- [ ] Перевірити Debug/Release CI і APK на телефоні; Windows/iOS journal mode перевіряти й змінювати **окремо** у відповідних драйверах.

**Поточне рішення:** поки залишити робочий `DELETE`, не змінювати backup/restore заради формального переходу на WAL. Деталі: [ROOM_TO_SQLDELIGHT_CUTOVER.md](architecture/ROOM_TO_SQLDELIGHT_CUTOVER.md) і [Issue #26](https://github.com/aleks-nl5/andrey-ceilings-android/issues/26).

---

## Запланований етап — глобально розрізнювані номери кошторисів

**Статус:** заплановано, не реалізовано. [GitHub Issue #25 — глобальна нумерація та налаштовуваний формат](https://github.com/aleks-nl5/andrey-ceilings-android/issues/25). Пов'язано з [Issue #24 — immutable snapshots, ручний перерахунок і історія версій](https://github.com/aleks-nl5/andrey-ceilings-android/issues/24).

**Що вже існує:** у SQLDelight `estimates.uuid TEXT NOT NULL UNIQUE` для записів, але `documentNumber`, настроюваного шаблону й міжпристроєвої послідовної нумерації **немає**; локальний `id` не є глобальним номером.

**Коли:** створення immutable estimate-series разом із моделлю версій, **після стабілізації PR #23**, до переходу до реальних замовлень. Номер має бути єдиним на Android, Windows та iOS через спільний KMP-сервіс, не через незалежні платформні алгоритми.

- [ ] Розділити `estimateSeriesUuid` (глобальна ідентичність документа), `documentNumber` (незмінний номер для людини), `revisionUuid` і `revisionNumber` (версія після перерахунку).
- [ ] Налаштування шаблону тільки для майбутніх документів: префікс, рік, зручний локальний номер, обов'язкова **повна** унікальна складова із series UUID. Зміна шаблону не перенумеровує старі документи.
- [ ] У повному офлайновому номері зберігати весь 128-бітний UUID (без усічення, допускається компактне кодоване подання); короткий alias може бути зручним, але **не гарантує** відсутності збігів. UUID v4 практично унікальний, але теоретично ймовірність колізії не нульова.
- [ ] Для **абсолютної** глобальної унікальності коротких послідовних номерів потрібна централізована реєстрація/розподілені наперед простори номерів (майбутній sync-етап); **не обіцяти математичної гарантії** на незалежних офлайн-пристроях без координації.
- [ ] Генерувати номер один раз атомарно зі збереженням кошторису; `UNIQUE(documentNumber)`, інваріант незмінності, перевірки колізій під час імпорту/відновлення й майбутньої синхронізації без тихого перезапису чи зміни номера.
- [ ] Перерахунок створює v2/v3 під **тим самим номером документа**; дублювання створює **новий номер**. Видалений номер ніколи не перевикористовувати.
- [ ] Показувати номер+версію в списку, деталях, пошуку, PDF/назві файлу; копіювати повний номер. Старі збережені PDF залишаються незмінними після зміни шаблону.
- [ ] KMP тести кількох офлайн-пристроїв, конкурентного створення, ін'єкції однакового UUID, soft delete, перезапуску, backup/restore і історії версій; Android/Windows/iOS CI та перевірка APK.

**Залежність:** [специфікація #25](https://github.com/aleks-nl5/andrey-ceilings-android/issues/25). **Реалізацію не включати до PR #23**.

---

## Запланований окремий етап — незмінні кошториси, ручний перерахунок та історія версій

**Статус:** заплановано, реалізацію не починали. **Трекер та повна специфікація:** [GitHub Issue #24](https://github.com/aleks-nl5/andrey-ceilings-android/issues/24).

**Коли:** після стабілізації KMP-розрахункового ядра (PR #23) і контрактів збереження кошторису; інтегрувати з майбутніми CMP-екранами кошторисів. Не чекати завершення всіх Windows/iOS host-етапів. Оформлювати як окремі невеликі PR, **не додавати реалізацію в PR #23**.

**Головний принцип:** кожна версія кошторису є незмінним історичним знімком (розміри, одиниці, кількості, назви, стабільні ID, ціни, точність, суми, правила округлення). Зміни в прайсі, поточному замірі чи налаштуваннях не змінюють уже створених документів і PDF. Перерахунок — тільки на вимогу користувача, з попереднім переглядом різниці; підтвердження створює **нову версію**, не перезаписує оригінал. Замір і кошторис — різні сутності; один замір може мати декілька кошторисів.

### Підетап A — фіксовані знімки й SQLDelight

- [ ] Узгодити модель estimate-series і immutable revisions, UUID зв'язки, нумерацію версій, точні дані на момент розрахунку та незмінні рядки.
- [ ] Зберігати знімок використаних входів, прайсу, назв, одиниць, технічних кодів, кількостей, цін, точності, алгоритму й фінансових результатів.
- [ ] Не міняти старі версії після редагування/перейменування/видалення позицій прайсу, замірів чи налаштувань.
- [ ] Передбачити атомарне збереження версії та її рядків, унікальність номера, відповідні FK/індекси, коректне дублювання й backup/restore.

### Підетап B — KMP перерахунок без побічних дій

- [ ] Окремий `preview` сервіс з актуальними цінами за стабільними code/UUID і вихідними вимірюваннями зі збереженого snapshot.
- [ ] Показати «Було / Стало / Різниця» по кожній позиції та загалом; підтримати зміну назв без зміни ідентичності.
- [ ] Якщо позиція зникла, змінена одиниця або ціна невідома — не підставляти мовчки нуль чи іншу позицію; вимагати явного рішення користувача.
- [ ] Вибрана точність старого документа лишається стандартом перерахунку; змінювати її можна тільки явною дією.
- [ ] Повторно перевірити актуальність прайсу/джерела при підтвердженні; не допускати дублювання номерів версій або часткового запису.

### Підетап C — CMP UI, версії й PDF

- [ ] «Перерахувати» відкриває preview без змін у БД. «Скасувати» не записує нічого.
- [ ] «Зберегти нову версію» створює v2/v3/… лише після підтвердження, з незмінним v1.
- [ ] Історія версій із датами, цінами, переглядом та експортом PDF окремо для кожної версії.
- [ ] Схвалення після зелених KMP Android/Windows/iOS тестів, перевірки транзакційності й тестування APK на фізичному Android.

**Не входить:** автоматичний або масовий перерахунок, серверна синхронізація, міграція старих тестових записів. Для майбутніх **реальних** даних при зміні схеми потрібна безпечна міграція, не скидання БД.

Див.: [задача #24](https://github.com/aleks-nl5/andrey-ceilings-android/issues/24) — технічні контракти, тестові сценарії та критерії приймання.

---

## Уточнення власника — точність і коди (2026-10-29)

- [x] Додати один крок точності вимірювань (10 см / 1 см / 5 мм / 1 мм) для геометрії, розмірів, лінійних робіт, довжин складних конструкцій, замірів і нових кошторисів.
- [x] У нових кошторисах зберігати обраний крок для однакового відображення на екрані та в PDF.
- [x] Уніфікувати машиночитані коди опцій, не залежні від написів UI. Замість GX53 — «Точковий світильник», код `light.spot`.
- [x] Оновити Go/KMP і Android-контракти: `spotCount`, `lightLineMeters`; у збережених деталях використовувати тільки коди з `EstimateOptionId`.
- [x] Не додавати міграцію чи alias старих тестових записів — рішення власника.
- [ ] Підтвердити нові сценарії CI на останньому HEAD та на телефоні.
- [ ] Відокремити за потреби майбутнє налаштування округлення гривень: крок вимірювань не повинен впливати на одиниці грошей.

Деталі: [GO_TO_KMP_PARITY.md](architecture/GO_TO_KMP_PARITY.md).

---

# Актуалізація roadmap — PR #22 / стабілізація SQLDelight (2026-10-29)

**Етап 1 (Android SQLDelight, PR #22): основні критерії приймання виконані на `f905dd85`.** Ця секція має пріоритет над історичними записами нижче, де Room ще названо робочою БД або SQLDelight — лише прототипом.

- [x] Робочий Android перейшов на SQLDelight 2.4.1 + SQLCipher; Room runtime та KSP Room compiler видалені.
- [x] Підтверджені користувачем запуск на телефоні, базові CRUD, автоматичне резервування, експорт, перевірка та імпорт.
- [x] Є спільна SQLDelight-схема й репозиторії для 5 бізнес-сутностей; iOS Simulator та Windows JVM перевіряють спільні зашифровані репозиторії.
- [x] У новій схемі додано стабільні UUID v4, час змін та `deletedAt` tombstones, без запуску мережевої синхронізації.
- [x] Прибрано застарілий Room-подібний Android `openHelper`/`invalidationTracker`, залишено тільки необхідний UI-адаптер для старих екранів.
- [x] Додано автоматичні тести soft-delete, UUID та негативні сценарії резервування.
- [x] Успішні Android Debug/Release APK, emulator/instrumentation, Windows JVM та iOS Simulator workflows на кодовому HEAD `f905dd85`: [Android 40877796304](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/40877796304), [Windows/iOS 40877796098](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/40877796098).
- [x] Власник перевірив APK на фізичному Android після змін: створення/видалення записів, редагування прайсу, збереження після перезапуску, автоматичні резервні копії, експорт і відновлення БД та PDF — працюють.
- [ ] Окремі додаткові перевірки перед production-релізом: аварійне відновлення, конкурентні записи/зайнятий WAL, обробка збою під час заміни БД. Ці сценарії не слід вважати підтвердженими ручною перевіркою.
- [ ] PR лишається Draft; злиття з `main` лише після окремого дозволу власника (технічні критерії етапу 1 виконані).

**Важливо:** тестову базу з попереднього SQLDelight/Room не мігруємо за рішенням власника. Нова БД має ім'я `andrey_ceilings_sqldelight_v2.db`; попередні файли не видаляються, але новий застосунок використовує чисту тестову БД. Це НЕ процедура переходу реальних production-даних.

**Наступний етап після злиття PR #22:** Go/AAR → Kotlin Multiplatform з parity-тестами; поступове перенесення справжніх екранів в CMP; Windows/iOS host і адаптери; майбутня синхронізація лише після стабілізації платформ.

Деталі: [CMP_KMP_MIGRATION.md](architecture/CMP_KMP_MIGRATION.md) · [ROOM_TO_SQLDELIGHT_CUTOVER.md](architecture/ROOM_TO_SQLDELIGHT_CUTOVER.md).

---

> **Історичний roadmap:** записи нижче фіксують рішення та хід роботи попередніх етапів і не завжди відображають поточний стан PR #22. Зокрема старі пункти «Room використовується», «SQLDelight лише прототип» і «CI очікується» не слід трактувати як актуальні.

# План розвитку Andrey Ceilings

Цей файл — робочий чекліст проєкту. Перед завершенням кожного етапу перевіряємо критерії приймання, CI та APK на реальному Android-пристрої. Позначаємо пункт `[x]` лише після фактичної перевірки.

## Принципи роботи

- [ ] Кожен етап або незалежну групу змін оформлювати окремим Pull Request (PR).
- [ ] Не зливати PR без перевірки diff, успішної CI-збірки та потрібних тестів.
- [ ] Після значних змін збирати APK і перевіряти його на телефоні.
- [ ] Не поєднувати великий редизайн, зміни архітектури та нову бізнес-логіку в одному PR.
- [ ] До завершення міграції поточний Android UI на `main` є еталоном; цільовий напрямок — поступовий перехід на Compose Multiplatform + Kotlin Multiplatform для Android, iOS і Windows. План: `docs/architecture/CMP_KMP_MIGRATION.md`.
- [ ] Ціль — перенести розрахунки з Go в Kotlin Multiplatform; Go/AAR видаляти лише після parity/regression tests.
- [ ] Зберігати offline-first та готувати модель даних до можливої майбутньої синхронізації, але не реалізовувати її на цьому етапі.
- [ ] Цільова БД має бути зашифрована на Android, iOS і Windows. Фото, креслення та PDF окремо шифрувати не потрібно.
- [ ] Планова заміна Room → SQLDelight; поточні записи — лише тестові й можуть бути скинуті під час міграції. Шифрування SQLDelight перевірити окремо на кожній платформі.
- [ ] Не вважати функцію готовою лише тому, що проєкт компілюється: перевіряти її поведінку на пристрої.

---

## Поточна реалізація Room → SQLDelight у PR #22 (2026-10-29)

**Робочий план і таблиця залежностей:** [ROOM_TO_SQLDELIGHT_CUTOVER.md](architecture/ROOM_TO_SQLDELIGHT_CUTOVER.md). Попередні записи про пошук драйверів — історичні. Після успішного Windows SQLCipher POC обрано SQLDelight 2.4.1 + платформні SQLCipher-драйвери. **Історичний етап:** Room використовувався до перемикання Android UI/backup. Актуальний результат наведено в наступному розділі.

- [x] Створено п'ять SQLDelight таблиць, спільні CRUD-репозиторії, тест Windows SQLCipher з каскадним видаленням та транзакціями.
- [x] Виявлено й виправлено проблему Windows JDBC із `foreign_keys` на різних з'єднаннях; Windows CI після виправлення був успішний.
- [x] Виявлено причину збою Android-емулятора — відсутність прав доступу до `/dev/kvm`; налаштування виправлено, run 40854881292 успішний.
- [x] Додано SQLDelight API-паритет з Room DAO: сортування, підрахунок, пошук, статус, ID при вставці, прайс upsert та реактивні `Flow`.
- [x] Додано виконувані через `:app:connectedDebugAndroidTest` тести усіх п'яти SQLDelight-репозиторіїв.
- [x] Додано ізольований Android SQLDelight session на чинному ключі Android Keystore.
- [x] Додано логічний транзакційний імпорт п'яти Room таблиць у окрему SQLDelight stage-БД зі збереженням ID, перевіркою кількості записів і тестом відкату за FK-помилки.
- [ ] Підтвердити всі вищенаведені нові тести **на одному фінальному коміті**: Android, Windows, iOS; запустити APK на реальному телефоні.
- [ ] Додати консистентний *offline* snapshot Room-в2, валідацію існуючих `.stpb` та crash-safe атомарний cutover.
- [ ] Замінити Room DAO/Entity залежності екранів і `MainActivity` на спільний data-access і SQLDelight `Flow`.
- [ ] Перенести backup/restore, діагностику, автоматичні backup-тригери й `AutomaticBackupWorker` на SQLDelight/SQLCipher.
- [ ] Лише після перевірки повного Android сценарію відмовитись від Room/KSP та прибрати їх із Gradle.
- [ ] Перевірити iOS/Windows native payload ліцензії, реальні пристрої й сумісність переносних копій окремо.

**Увага:** поточний Room файл має версію схеми 2, SQLDelight прототип — 1; пряме підключення до чинного файлу не допускається без тестованої конверсії. Тестові дані можна явно скинути лише в development, але не автоматично в production.

---

## Room → SQLDelight: Android-код переведено (PR #22, 2026-10-29)

**Робочий коміт:** `fa7cf5d` та подальші виправлення PR #22. Статус: **Android-код переведено; CI всіх трьох платформ і перевірку на реальному телефоні пройдено**. Історичні пункти нижче описують попередні етапи, а не поточні обмеження.

- [x] Android production використовує `:shared` SQLDelight і SQLCipher Android замість Room runtime.
- [x] Room runtime, Room KSP/compiler, Room-анотації та виклики Room DAO прибрано з Android-коду.
- [x] Android Compose екрани переведені через сумісні UI-адаптери на SQLDelight `Flow` і CRUD.
- [x] Збережено Android Keystore для SQLCipher, поточні доменні сутності й Go/AAR розрахунки.
- [x] Додано контрольоване перенесення старих зашифрованих файлів Room schema-v2 у **новий** SQLDelight файл зі збереженням ID; оригінал не видаляється.
- [x] Підтримано перевірку і конвертацію старих `.stpb` резервних копій без Room runtime.
- [x] Перенесено резервування після зміни БД на SQLDelight listener, файлову діагностику та перевірку snapshot.
- [x] Windows/iOS продовжують використовувати **ту саму** SQLDelight схему/репозиторії, але окремі SQLCipher-драйвери.
- [x] Android, Windows та iOS CI на коміті `4fa4632` успішні (GitHub Actions: Android `40868367460`, CMP/KMP `40868367549`).
- [x] Користувач підтвердив на реальному Android-телефоні: APK встановився й запустився, стара БД імпортована, автоматичне резервування, експорт БД, перевірка експортованого файла та імпорт працюють.
- [x] Користувач перевірив на реальному Android: створення та видалення клієнтів, об'єктів, замірів і кошторисів працюють.
- [x] Користувач перевірив на реальному Android: створення, редагування та видалення позицій прайсу працюють.
- [ ] Редагування клієнтів, об'єктів, замірів і кошторисів **ще не реалізоване в інтерфейсі**; це окремий функціональний етап, а не регресія SQLDelight.
- [ ] Додатково перевірити тривалі сценарії резервування, WAL-конкурентність, crash-recovery і поведінку БД за одночасних операцій.
- [ ] Розширити end-to-end перевірки ручного відновлення `.stpb`, падіння посеред запису, WAL-конкурентності та автоматичного тригера Worker.
- [ ] Завершити реальний desktop/iOS UI host; наразі є фундамент і платформні DB-тести, а не повний UI.
- [ ] Для **синхронізації записів між пристроями** потрібен окремий SyncEngine/API; SQLDelight сам її не виконує.

Деталі: [ROOM_TO_SQLDELIGHT_CUTOVER.md](architecture/ROOM_TO_SQLDELIGHT_CUTOVER.md).

---



**Мета:** мати контрольовану базу для подальших змін.

- [x] Злити PR #14 із рефакторингом Kotlin-файлів після фінальної перевірки.
- [x] Переконатися, що CI для `main` проходить.
- [x] Перевірити, що APK збирається та встановлюється.
- [x] Переконатися, що рефакторинг не змінив наявну поведінку екранів.
- [ ] Використовувати окремі PR для наступних етапів.

**Критерії завершення**
- [x] PR #14 злито.
- [x] CI на актуальному `main` успішний.
- [x] APK запускається, основні екрани відкриваються, збережені дані доступні.

## Етап 2. Виправити навігацію та прокручування

**Мета:** зробити поведінку переходів передбачуваною.

- [x] Кнопка Android «Назад» із вкладки повертає на головну панель; застосунок не закривається завчасно.
- [x] На кореневому екрані перше натискання «Назад» показує підказку, повторне протягом 2 секунд виходить.
- [x] Після переходу на іншу вкладку її вміст починається згори.
- [x] Позиція прокручування скидається послідовно при зміні вкладки.
- [x] Перевірити навігацію між усіма основними вкладками, а також відкриття й закриття діалогів.
- [ ] Додати або оновити тести навігації, якщо це практично для поточної архітектури.

**Критерії завершення**
- [x] Кнопка «Назад» не закриває застосунок, коли очікується повернення всередині нього.
- [x] Вкладки відкриваються у визначеній позиції прокручування.
- [x] Ручна перевірка навігації та прокручування на телефоні пройдена (підтверджено користувачем після PR #16).

## Етап 3. Діагностувати й усунути затримки БД та промальовування

**Статус: завершено в поточному обсязі 2026-10-25; подальшу оптимізацію перенесено на Етап 7.**

**Мета:** показувати дані швидко, не блокуючи головний потік UI.

- [x] Зібрати базові вимірювання часу відкриття основних екранів, завантаження даних і кадрів під час прокручування.
- [ ] Визначити джерело затримки: запити Room, повторне завантаження, перетворення даних, головний потік чи Compose.
- [ ] Перенести важкі операції читання/запису та обробки даних із головного потоку.
- [ ] Перевірити, чи не виконується той самий запит повторно без потреби під час кожної навігації.
- [ ] За результатами вимірювань оптимізувати запити та індекси, якщо це потрібно.
- [ ] Використовувати узгоджений потік стану даних (наприклад, Flow/StateFlow), якщо це відповідає архітектурі екрана.
- [ ] Додати стан завантаження лише там, де він потрібний, і не маскувати ним повільну роботу.
- [x] Повторно зібрати вимірювання після оптимізацій PR #18; результати та обмеження інтерпретації зафіксовані в робочій розмові.

**Рішення щодо обсягу етапу (2026-10-25)**

- У PR #18 додано діагностику часу першого кадру, статистики кадрів і фаз Go-розрахунку, а також виконано цільові оптимізації підготовки списків кошторисів, об'єктів/замірювань і прайсу.
- CI успішний; користувач перевірив Release APK на реальному пристрої та підтвердив, що він працює добре.
- Вимірювання показують різну поведінку між першими й повторними проходами; вони не дають достатньо контрольованих доказів, щоб приписати всі зміни конкретним оптимізаціям.
- На прохання власника проєкту етап закривається в поточному обсязі. Подальше профілювання, додаткова оптимізація та фінальне порівняння продуктивності переносяться на Етап 7 — комплексне тестування. Не вважати ці відкладені перевірки виконаними.

**Критерії завершення**
- [ ] Основні екрани не блокують UI під час завантаження.
- [ ] Немає непотрібних повторних запитів, підтверджених профілюванням/перевіркою.
- [ ] Час завантаження перевірено до та після змін.

## Етап 4. Послідовний редизайн UI

**Статус:** частково виконано; PR #19 злито, базову систему теми та низку узгоджених компонентів перевірено на пристрої. Повний редизайн усіх екранів ще триває.

**Мета:** створити цілісний, сучасний і послідовний інтерфейс.

- [ ] Узгодити структуру головного меню, вкладок і переходів.
- [x] Запровадити спільні світлу й темну палітри та підтримку режимів «Світла», «Темна» і «Системна».
- [x] Зберігати вибір теми та синхронізувати перемикач у верхній панелі з налаштуваннями.
- [x] Підключити локальний шрифт Inter до типографіки застосунку (ваги 400, 500, 600 і 700); не змінювати стандартний міжлітерний інтервал.
- [x] Уніфікувати форми карток і кольори поверхонь для списків об’єктів, замірів і кошторисів відповідно до теми.
- [x] Узгодити в календарі кругле виділення вибраної дати та зменшити вертикальні відступи між рядами.
- [x] Оновити картку валют: компактні назви USD/EUR, форматування значень і гривневих позначень, а також підписи часу встановлення/оновлення.
- [ ] Спочатку переробити головний екран як еталонний приклад і перевірити концепцію.
- [ ] Після затвердження підходу послідовно переробити калькулятор.
- [ ] Завершити редизайн екранів клієнтів та решти форм роботи з об’єктами й вимірюваннями.
- [ ] Завершити редизайн кошторисів і форм створення/редагування.
- [ ] Переробити прайс-лист і редактор позицій.
- [ ] Завершити оформлення налаштувань і решти екранів у спільній системі стилів.
- [ ] Уніфікувати порожні стани, індикатори завантаження, валідацію, підтвердження видалення та повідомлення про помилки.
- [ ] Перевірити різні розміри екранів, системні шрифти та екранну клавіатуру.
- [ ] Переконатися, що редизайн не порушив навігацію та роботу з даними.

**Критерії завершення**
- [ ] Усі основні екрани використовують спільні компоненти й правила оформлення.
- [x] Зміни PR #19, календар і кольори карток на вкладках «Об’єкти», «Заміри» та «Кошториси» перевірені користувачем на телефоні.
- [ ] Перевірено решту основних сценаріїв на телефоні.
- [ ] CI та APK успішні для фінального обсягу етапу.

## Етап 5. Реалізувати розрахункове ядро на Go

**Мета:** мати одне джерело істини для всіх обчислень.

- [ ] Зафіксувати моделі вхідних даних, параметрів і результатів розрахунку.
- [ ] Реалізувати в Go розрахунки площі та периметра.
- [ ] Реалізувати в Go розрахунок вартості матеріалів і профілів.
- [ ] Реалізувати в Go коефіцієнти складності та додаткові опції/роботи.
- [ ] Визначити єдині правила округлення, кількостей, одиниць виміру та грошових сум.
- [ ] Під'єднати Kotlin UI до Go-ядра через визначений API.
- [ ] Прибрати тестову/дубльовану розрахункову логіку з Kotlin після перевірки Go-реалізації.
- [ ] Додати автоматичні тести для типових, граничних і некоректних вхідних даних.
- [ ] Перевірити, що додаткові роботи входять до підсумків у UI та збереженому кошторисі.
- [ ] Перевірити, що редагування, дублювання й повторне відкриття кошторису не змінюють його суму несподівано.

**Критерії завершення**
- [ ] Розрахунки виконує Go-ядро, а не дубльований код Kotlin.
- [ ] Автоматичні тести розрахунків проходять.
- [ ] Суми в UI та збережених даних узгоджені, включно з додатковими роботами.

## Етап 6. Реалізувати та перевірити PDF-експорт

**Мета:** формувати PDF, що відповідає кошторису.

- [ ] Визначити структуру PDF і набір даних, які мають потрапляти в документ.
- [ ] Формувати PDF із збереженого кошторису та перевірених результатів розрахунку.
- [ ] Виводити позиції, кількості, одиниці виміру, ціни, додаткові роботи й підсумки.
- [ ] Перевірити українські символи, форматування чисел і грошових сум.
- [ ] Перевірити перенесення довгих списків на наступні сторінки.
- [ ] Перевірити створення, відкриття, збереження та поширення PDF на Android.
- [ ] Зіставити суми в PDF із сумами в застосунку для однакових тестових кошторисів.

**Критерії завершення**
- [ ] PDF коректно формується для короткого й довгого кошторису.
- [ ] Суми в PDF збігаються з перевіреними сумами в застосунку.
- [ ] Ручна перевірка PDF на пристрої пройдена.

## Етап 7. Безпека та комплексне тестування

**Мета:** перевірити готовність застосунку до реального використання.

- [ ] Перевірити, що база даних фактично зашифрована, а не лише має назву/налаштування, пов'язані із шифруванням.
- [ ] Перевірити безпечне зберігання та використання ключа шифрування.
- [ ] Перевірити збереження даних після перезапуску застосунку.
- [ ] Перевірити створення, перегляд, редагування, дублювання та видалення клієнтів, об'єктів, вимірювань і кошторисів.
- [ ] Перевірити арифметику всіх позицій, додаткових робіт і підсумків.
- [ ] Перевірити навігацію, позицію прокручування та швидкість завантаження.
- [ ] Перевірити PDF на кількох сценаріях.
- [ ] Перевірити помилки та граничні випадки: порожні дані, некоректне введення, великі списки й повторні операції.
- [ ] Зібрати фінальний APK і пройти повний сценарій на реальному пристрої.
- [ ] Зафіксувати результат фінальної перевірки.

**Критерії завершення**
- [ ] CI успішний.
- [ ] Усі критичні ручні й автоматичні перевірки пройдені.
- [ ] Шифрування БД підтверджене перевіркою.
- [ ] Фінальний APK перевірено на пристрої.

---

### Перевірки PR #20 — оновлення Android/Go та системних панелей (2026-10-27)

- [x] CI для поточного HEAD PR #20 підтверджено користувачем.
- [x] Перевірку на Android-пристрої для edge-to-edge, системних відступів і екранної клавіатури на основних екранах підтверджено користувачем.
- [ ] Повністю перевірити резервне копіювання та відновлення: правильний пароль, неправильний пароль, пошкоджений файл і цілісність даних. **Відкладено до пізнішого етапу — після рефакторингу сторінки налаштувань.**
- [ ] Окремо підтвердити, що всі розрахунки виконуються в Go і немає резервної/дубльованої розрахункової логіки в Kotlin.
- [ ] Після внесення цих змін власник проєкту самостійно зливає PR #20; до цього не змінювати `main`.

## Журнал перевірок

| Дата | Етап / PR | CI | Перевірка на пристрої | Результат / примітки |
|---|---|---|---|---|
| 2026-10-25 | PR #16 / Етап 2 | Успішний CI на `main` (run 40212866813) | Підтверджено користувачем | PR #16 злито; Android «Назад» і скидання прокручування працюють. |
| 2026-10-25 | PR #18 / Етап 3 | Успішний CI на `main` (run 40236524688) | Користувач перевірив Release APK; підтвердив, що працює добре | PR #18 злито. Додано діагностику продуктивності й виконано цільові оптимізації. Подальше профілювання та оптимізацію відкладено до Етапу 7; результати вимірювань не трактуються як доказ гарантованого прискорення. |
| 2026-10-27 | PR #19 / Етап 4 | Перевірити/зафіксувати за результатом CI | Підтверджено користувачем | PR #19 злито. Користувач підтвердив, що тема, картки, календар і зміни інтерфейсу працюють на телефоні. Відзначено базові світлу/темну/системну теми, Inter, оформлення списків, календар і валютну картку; повний редизайн лишається незавершеним. |
| 2026-10-27 | PR #20 / технічне оновлення та системні панелі | Підтверджено користувачем для поточного HEAD | Підтверджено користувачем | CI та перевірки edge-to-edge, системних відступів і клавіатури підтверджено. Повну перевірку резервної копії/відновлення відкладено до рефакторингу налаштувань. Перевірка відсутності Kotlin fallback для розрахунків ще відкрита. PR #20 залишається на окремій гілці до злиття власником проєкту. |

## Поточний фокус

**Історичний фокус (2026-10-27):** початок CMP/KMP-міграції. Актуальний фокус PR #22 — завершення стабілізації SQLDelight на Android; дивіться верхню секцію цього документа.

Не переходити до наступного етапу, доки не виконані критерії завершення поточного, або доки явно не задокументовано, чому певний пункт відкладено.


## CMP/KMP migration — new baseline (2026-10-27)

- [x] Створено `architecture/cmp-kmp-migration-v2` від актуального `main`; стара гілка PR #21 не зливається і не переноситься цілком.
- [x] Додано оновлений план `docs/architecture/CMP_KMP_MIGRATION.md` з архітектурними рішеннями, фазами, вимогами до збереження UI/даних, тестами та критеріями злиття.
- [x] Зафіксувати успішний базовий Android CI/build без CMP/KMP змін (run `40584526142`, success).
- [x] Перевірити офіційну сумісність Kotlin/Compose/AGP/Gradle; початковий toolchain підібрано під Kotlin 2.4.21 / Compose Multiplatform 1.12.2 / AGP 9.3.1 / Gradle 9.7.0. KSP 2.3.12 і фактичний Android/shared build підтверджені успішним CI run `40586217184`.
- [ ] Додати shared, desktop та iOS foundations без заміни поточного Android UI; завершити CI для відповідних платформ. `:shared` KMP/CMP, JVM-тести, Android APK і компіляція `:desktopApp` успішні (runs `40595076763`, `40595098996`). `.github/workflows/cmp-kmp-platforms.yml` успішно перевірив iOS simulator framework, Compose Desktop і shared JVM tests (run `40651441699`). Повноцінний iOS host/Xcode-проєкт і Windows-пакет ще не створені.
- [ ] Переносити domain-логіку й екрани невеликими частинами з регресійними тестами.


### CMP/KMP — спільні доменні моделі (2026-10-28)

- [x] Додано до `:shared` платформонезалежні моделі клієнта, об’єкта та заміру.
- [x] Додано спільну валідацію обов’язкових назв, ідентифікаторів і числових полів заміру.
- [x] Додано common-тести для коректних і некоректних даних, зокрема NaN та від’ємних розмірів.
- [ ] Дочекатися CI для нового коміту й перевірити всі платформи.
- [ ] На наступному кроці додати явне відображення між Room-сутностями Android і shared-моделями, не змінюючи схему БД.

**Обмеження:** це перший ізольований доменний шар. Android UI і Room-сутності поки не підключені до нього; Go залишається єдиним джерелом геометричних і кошторисних розрахунків. Не вважати це завершеною міграцією екранів або бізнес-логіки.


## CMP/KMP — рішення щодо БД, Go та майбутньої синхронізації (2026-10-28)

- [x] Зафіксовано SQLDelight як основного кандидата на заміну Room для спільних Android/iOS/Windows SQL-схеми, запитів і типобезпечного API.
- [ ] Підтвердити CI для прототипу SQLDelight 2.4.1: схема `prototype_client`, типобезпечні CRUD-запити й JVM in-memory CRUD-тест. Це перевіряє згенерований SQL/API, але не шифрування.
- [ ] На Android перевірити на пристрої створення й читання саме зашифрованого файлу через SQLCipher-фабрику та наявний менеджер ключа.
- [ ] Знайти й перевірити зашифровані драйвери для iOS та Windows/JVM. До цього не підключати SQLDelight до production-репозиторіїв і не замінювати Room. Сам SQLDelight не шифрує файл БД.
- [x] Зафіксовано, що поточна БД містить тільки тестові дані; їх можна не переносити в нову схему. Скидання даних має бути явним і обмеженим етапом тестової міграції.
- [x] Зафіксовано ціль відмовитися від Go/AAR після перенесення розрахунків у Kotlin Multiplatform і підтвердження відповідності результатів тестами.
- [x] Зафіксовано майбутню синхронізацію як окремий етап: зараз без сервера та мережевої синхронізації, але з offline-first і без прив’язки до конкретного провайдера.
- [ ] Наступний крок: ізольовані encryption-spike тести для iOS і Windows/JVM на основі кандидатів, описаних у `docs/architecture/SQLDELIGHT_ENCRYPTION_SPIKE.md`; перевірити cipher probe, зашифрований файл, close/reopen і неправильний ключ. Не підключати до production-репозиторіїв.


### SQLDelight — перший технічний прототип (2026-10-28)

- [x] Оновлено SQLDelight до 2.4.1 у `:shared` і тестову таблицю клієнтів з CRUD-запитами.
- [x] Додано Android-фабрику драйвера з SQLCipher; ключ передає наявний менеджер застосунку, фабрика не створює відкриту БД як резервний варіант.
- [x] CI успішно перевірив SQLDelight 2.4.1, shared KMP/JVM-тести та Android APK на коміті `5bd9e704`.
- [x] Додано Android instrumentation-тести для SQLCipher-прототипу: перевірка заголовка файлу, читання після повторного відкриття та відхилення неправильного ключа.
- [x] Додано запуск `:app:connectedDebugAndroidTest` на Android emulator у CI.
- [ ] Перевірити результат нового emulator CI; тестовий код додано, але його успіх ще не підтверджений.
- [ ] Підтвердити зашифровані драйвери для iOS та Windows/JVM. До проходження цього бар'єра Room лишається робочою БД застосунку.

### CMP/KMP — актуальний статус після перевірки SQLCipher (2026-10-28)

Цей запис уточнює старі чеклісти вище, які могли залишитися зі статусом «CI очікується» до завершення останніх прогонів.

- [x] SQLDelight оновлено до 2.4.1; ізольований `prototype_client` має типобезпечні CRUD-запити.
- [x] Android SQLCipher instrumentation test пройшов у CI на емуляторі: файл не має plaintext SQLite header, дані читаються після close/reopen, неправильний ключ відхиляється.
- [x] Android APK workflow успішний на HEAD `f61685d0`: JVM-тести, Android emulator test, debug APK та release APK.
- [x] CMP/KMP workflow успішний на HEAD `f61685d0`: iOS simulator framework, Compose Desktop compile та shared JVM tests.
- [x] Додано `docs/architecture/SQLDELIGHT_ENCRYPTION_SPIKE.md` із платформною матрицею, критеріями приймання та варіантами для дослідження.
- [x] Додано окремий Windows CI job для `:desktopApp:compileKotlin` і `:shared:jvmTest`; workflow run `40682625544` завершився успішно. Це підтверджує компіляцію desktop host і JVM-тести на Windows, але ще не перевіряє зашифрований Windows-драйвер.
- [ ] Підтвердити шифрування на фізичному Android-пристрої та інтегрувати виробничий менеджер ключів у драйвер.
- [ ] Вибрати, перевірити та задокументувати encrypted driver для iOS і Windows/JVM, включно з ліцензією, упаковкою й негативним тестом неправильного ключа.
- [ ] Вирішити вимоги до перенесення encrypted DB backup між платформами; не припускати сумісність форматів без тесту.
- [ ] Не підключати SQLDelight до робочих репозиторіїв і не замінювати Room до проходження всіх платформних encryption gates.
- [ ] Go/AAR залишається чинним джерелом розрахунків до окремої KMP parity/regression міграції.

Останні перевірки підтверджують Android-емулятор і наявний CMP/KMP scaffold, але **не** означають, що база вже готова до production на всіх платформах. PR #22 залишається відкритим Draft; `main` не змінюється.


### Результат дослідження драйверів шифрування (2026-10-28)

- [x] Підтверджено, що Windows Desktop CI успішний на коміті `cf87f5cd` (workflow run `40682625544`); це ще не encryption proof.
- [x] Задокументовано офіційний SQLCipher JDBC для Windows як Enterprise-only варіант і `toxicity-io/sqlite-mc` як open-source кандидат, який потребує окремої перевірки.
- [x] Задокументовано ранній SQLDelight KMP SQLCipher драйвер для iOS; його README прямо зазначає, що Android та iOS формати БД не є переносними один до одного.
- [ ] Наступна технічна робота: побудувати ізольовані iOS simulator та Windows/JVM encrypted CRUD proofs; зберегти Room і чинну Android SQLCipher фабрику без змін, доки перевірки не пройдуть.


### SQLCipher license review (2026-10-28)

- [x] Перевірено ліцензійні декларації iOS-кандидата `io.github.yet300:sqlcipher-driver:0.1.0`: код драйвера Apache-2.0, вбудований SQLCipher Community Edition — BSD-style з обов'язковими повідомленнями та текстом ліцензії.
- [x] Зафіксовано вимогу додати доступний користувачу розділ сторонніх ліцензій (наприклад, **Налаштування → Про застосунок → Відкриті ліцензії**) і перевірити `NOTICE` та транзитивні залежності до релізу.
- [x] Перевірено, що `toxicity-io/sqlite-mc` декларує Apache-2.0, але це SQLite3MultipleCiphers, а не сама реалізація Zetetic SQLCipher.
- [x] Задокументовано сумісність версій як окремий ризик: кандидатний `sqlite-mc` plugin описаний для іншої лінійки SQLDelight, ніж поточна 2.4.1; не змінювати плагін/версію SQLDelight без перевірки сумісного релізу.
- [ ] Наступний технічний крок: перевірити фактичну сумісність Windows/JVM-кандидата з поточним toolchain і зібрати ізольований encryption proof. Паралельно підготувати окремий iOS simulator proof для кандидата SQLCipher KMP, з перевіркою link symbols, `cipher_version`, encrypted file, close/reopen і неправильного ключа.
- [ ] Перед релізом провести повну перевірку ліцензій усіх транзитивних залежностей і додати потрібні повідомлення в застосунок.

Ліцензійна перевірка є попередньою інженерною оцінкою, а не юридичною консультацією. До проходження платформних encryption gates Room і поточна Android SQLCipher фабрика залишаються без змін.

### Windows/JVM encryption follow-up (2026-10-28)

- [x] Перевірено обмеження офіційного SQLCipher Community Edition: Zetetic не надає публічної підтримки або офіційних інструкцій для складання Community Edition під Windows; такий шлях означає власну відповідальність за native build/JNI/JDBC і його підтримку.
- [x] Повторно перевірено `toxicity-io/sqlite-mc`: останній опублікований реліз `2.1.0-2.2.3-0` пов'язаний із SQLDelight 2.1.0; поточний проєкт використовує SQLDelight 2.4.1. Репозиторій показує snapshot `2.1.0-2.2.3-1-SNAPSHOT`, але сумісного опублікованого релізу для 2.4.1 не знайдено.
- [x] Зафіксовано, що рецепт `sqlite-mc` передбачає застосування власного Gradle-плагіна замість поточного SQLDelight-плагіна; тому це не безпечна зміна лише однієї залежності.
- [ ] Не додавати `sqlite-mc` до app/shared і не знижувати SQLDelight глобально лише заради проби.
- [ ] Наступний крок: ізольовано перевірити сумісність драйвера/плагіна з поточним toolchain або оцінити окремий Windows/JVM proof із власною збіркою SQLCipher Community Edition. Після цього — автоматизувати cipher probe, перевірку зашифрованого файлу, close/reopen та неправильного ключа.
- [ ] Паралельно провести iOS simulator proof; чинну Android фабрику SQLCipher, Room і production-репозиторії не змінювати до проходження всіх platform encryption gates.

Підстава: [офіційне обговорення Zetetic щодо Windows Community Edition](https://discuss.zetetic.net/t/sqlcipher-build-on-windows/4576/2), [релізи sqlite-mc](https://github.com/toxicity-io/sqlite-mc/releases), [версія toolchain sqlite-mc](https://github.com/toxicity-io/sqlite-mc/blob/master/gradle.properties). Це інженерна оцінка, не юридична консультація.

## Майбутня синхронізація між пристроями — архітектурна підготовка

**Статус: спроєктувати зараз; серверну синхронізацію реалізовувати окремим етапом.** Зберігати offline-first поведінку. Синхронізувати бізнес-дані та зміни через API, а не копіювати SQLite-файли між пристроями. Серверна технологія ще не обрана.

### Принципи та вимоги

- [ ] Зберегти локальну базу як робоче джерело даних під час офлайн-роботи; мережа не має бути потрібна для основних операцій із клієнтами, об'єктами, замірами та кошторисами.
- [ ] Перевірити поточні моделі й спланувати стабільні глобально унікальні ID (наприклад UUID) для синхронізованих сутностей; не покладатися на локальні автоінкрементні ID як на глобальну ідентичність.
- [ ] Зберігати стабільні посилання між клієнтами, об'єктами, замірами та кошторисами, щоб синхронізація могла відновлювати залежності без дублікатів і осиротілих записів.
- [ ] Узгодити часові мітки створення/оновлення в UTC та модель версій. Час клієнтського пристрою не використовувати як єдиний авторитет для вирішення конфліктів.
- [ ] Спроєктувати транзакційний Outbox: бізнес-зміна та запис про необхідність синхронізації мають фіксуватися в одній локальній транзакції. Для кожної операції передбачити стабільний ID та ідемпотентну обробку повторів.
- [ ] Визначити tombstone-підхід для видалень, щоб офлайн-пристрій не відновлював запис, видалений на іншому пристрої.
- [ ] Визначити правила конфліктів за типами даних. Для критичних фінансових полів не перезаписувати зміни мовчки; забезпечити виявлення та контрольоване розв'язання конфлікту.
- [ ] Відокремити майбутній SyncEngine/API від UI та бізнес-логіки; не прив'язувати доменні репозиторії до конкретного серверного постачальника.
- [ ] Передбачити версіонування API й контрольовані міграції локальної схеми, щоб різні версії Android, iOS і Desktop могли тимчасово співіснувати.
- [ ] Окремо визначити автентифікацію, права доступу користувачів, транспортний захист HTTPS, зберігання серверних даних і аудит.
- [ ] Узгодити модель ключів і резервного копіювання: ключі локального шифрування не передавати як звичайні поля синхронізації; визначити сценарії втрати пристрою, відновлення та відкликання доступу.
- [ ] Не припускати, що зашифровані файли SQLite можна переносити між платформами. Якщо потрібен переносимий backup, визначити та перевірити окремий формат експорту/імпорту.
- [ ] Не додавати зараз сервер, мережеві залежності, Outbox або SyncEngine до production-коду лише заради підготовки. Спочатку завершити аналіз моделей і локальної БД, а потім реалізовувати мінімально необхідні частини окремими PR.

### Заплановані майбутні етапи

1. **Підготовка моделей:** стабільні ID, зв'язки, часові мітки та політика видалення — після перевірки поточної схеми.
2. **Прототип синхронізації:** окремий API і один тип сутності; перевірити повторні запити, офлайн-чергу, перезапуск застосунку та конфлікти.
3. **Розширення:** клієнти, об'єкти, заміри й кошториси з перевіркою прав доступу та цілісності зв'язків.
4. **Надійність і безпека:** відновлення після втрати мережі/пристрою, резервні копії, аудит і тести сумісності версій.

**Критерій готовності до старту реалізації:** узгоджені модель даних, ID і зв'язки, правила конфліктів/видалення, вимоги до безпеки та мінімальний контракт API. До цього моменту серверна синхронізація не вважається реалізованою.


## HISTORICAL — P8A E2–E5 owner-approved scope (29.11.2026)
E1 owner acceptance: all 3 targeted retests OK; QUICK #353 success at 4ccfe9e. 33.03 MB archive, two owner stopwatch samples create 11.8/13.2 s, verify 11.5/12.5 s, restore 37.9/45.7 s. No phase/peak-RAM evidence. Owner approved consolidated E2–E5 after E1, including external backup branding moved from #171 into #190. Android production minimum supported database schema is explicitly v26 (not auto-advanced); reject older/future version before migrating/replacing, preserve current data and future migration mechanism. Legacy generated migrations/isolated fixture APIs remain for SQLDelight version/build verification and historical proof; no production Room backup conversion. No destructive reset. External .lbrb manual Libellaro_yyyyMMdd_HHmmss, automatic Libellaro_auto_yyyyMMdd_HHmmss, recommended Libellaro/Backups (existing SAF URI unchanged). Legacy .stpb content accepted only for supported schema. Keep reserved legacy worker name recognition for ordinary retention and explicit disable; never rename existing files. Format/magic/KDF/AES-GCM/Keystore/WAL/rollback unchanged. One-time clean DB and approved default estimate/catalog/work types/settings import is separate prerelease task, not executed or authorized as a destructive operation. No FULL, Ready or merge without owner approval. Do not claim physical acceptance or measured speedup until E6. See docs/P8A_TECHNICAL_AUDIT.md.

P8A E follow-up: routine QUICK/FULL v26 current-only coverage policy (see `docs/CI_134_SCOPED_COVERAGE.md`); archive pre-v26 upgrade-only tests, keep current data preservation, corruption/refusal and recovery checks, SQLDelight schema verification and current platform-specific encrypted reopen. QUICK #354 failed only at Android instrumentation test compilation; fix coroutine test scope and update CI in one follow-up commit. E6 and owner-authorized FULL remain pending.


## F review pass 1 — 29.11.2026
Scope: inspected PR file inventory (78), Android backup/restore/session/version-floor paths, shared frozen audit equivalence, SAF lifecycle, automatic triggers, calendar type deletion and reminder settings, palette/navigation/settings/dashboard/price dialog patches, localization and CI alignment. Owner E6 functional acceptance 18/18 on QUICK #355 / 4fb0566. Version 0.6.4 explicitly authorized by owner; retain CI monotonic versionCode, package/signing identity and schema v26. Findings addressed: P2 automatic worker publication race with disable or second worker: process-local epoch and publication mutex, check mode/folder/generation/cancellation immediately before publication, serialize retention and disable cleanup, atomically disable both modes, run SAF enumeration/deletion off main, disable auto controls while cleanup runs; no manual files affected by changed matcher. P2 abandoned read-only SAF validation now checks coroutine cancellation between bounded reads and phase transitions; native SQLCipher/KDF and a blocking provider read may still finish before cancellation, no unsafe interruption of confirmed restore. P3 restore phase updates posted to UI scope, failed payload allocation wipes copied passphrase. Tests for epoch invalidation/cleanup lock and cancellation/spool cleanup; new messages resource-backed. Version history in app and repo updated. Remaining review limitations: no local Gradle/emulator execution, actual WorkManager/provider races and current native recovery require FULL/targeted physical retest, large legitimate archives may still approach heap limits (streaming design #193), abrupt process death can leave private encrypted temporary artifacts (bounded ownership/cleanup requires separate audit; never delete rollback). Exact E6 timing samples recorded in prior PR comment were not independently supported by the explicit owner checklist message; use confirmed raw measurements only after owner verifies them. No assertion of final performance/RAM acceptance, no FULL/Ready/merge or DB reset.
