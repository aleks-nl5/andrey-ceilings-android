# Startup & Performance — physical baseline PERF v1

07.12.2026 · #214 / Draft PR #215 · owner reports 18/18 (3 reported cold launches + 3 interaction sessions per device). Exact diagnostic source `74854a565c2ea8601b9303be4aadf3f38c8d9891`, version 0.6.7-ci47907694-perf, package com.andreyceilings.app.perf. [PERF APK #2](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47907694611), [artifact](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47907694611/artifacts/16097459232). Build, package, non-debuggable guard, v3 verification, diagnostic flag and source checks passed. v2 verification reported false; no v2 claim. Owner physical smoke 8/8, device not explicitly identified in smoke submission. [QUICK #567](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47907707526) passed all jobs. #1 compile succeeded but verification failed before v3 evidence; no artifact. No FULL or runtime optimization.

Device IDs from reports: Xiaomi 12X (2112123AG, API33), Redmi Pad 2 Pro (25099RP13G, API36), Redmi Note 9 Pro (API31). Interaction refresh endpoints 120/120/60 Hz respectively. Owner was instructed to restore the same synthetic backup and preserve it; actual backup identity/counts, thermal/charging state, exact idle duration, cold process classification and gesture equivalence not independently confirmed. Manual reports are approximate; preserve same fixture and settings for comparison.

## Startup (three reported cold observations; milliseconds)

| Metric | 12X samples | Pad samples | Note 9 Pro samples |
| --- | --- | --- | --- |
| First window frame commit | 266,251,261 | 318,347,260 | 528,535,524 |
| DB ready | 4913,4917,4967 | 3886,3987,3734 | 5143,5143,5103 |
| DB get total | 4889,4900,4950 | 3858,3939,3719 | 5118,5115,5076 |
| Driver/open/schema/WAL | 4867,4878,4930 | missing | 5090,5087,5051 |
| CPU time to DB ready | 5912,5952,5971 | 4509,4556,4440 | 7392,7427,7408 |
| Bootstrap end | 21,13,14 | 12,40,10 | 22,22,24 |

Cold DB-ready medians 4917 / 3886 / 5143 ms; DB-get medians 4900 / 3858 / 5115 ms; median per-run DB-get share 99.65% / 99.28% / 99.47%. First-frame medians 261 / 318 / 528 ms. Activity-relative, not platform TTID/TTFD. Pad cold reports have only total DB get, not detail; captureDatabase uses ThreadLocal around Activity get while singleton may already be opening in worker; contention/reuse is a hypothesis, not confirmed. Do not impute missing phases.

## Interaction sessions (three observations)

| Metric | 12X samples | Pad samples | Note 9 Pro samples |
| --- | --- | --- | --- |
| DB ready ms | 4994,5044,5015 | 3914,3788,3791 | 5184,5295,5212 |
| Driver/open/schema/WAL ms | 4952,5005,4976 | 3764,3737,3705 | 5133,5237,5155 |
| Session wall ms | 63788,54908,55598 | 56014,56464,56353 | 66777,61438,60952 |
| Process CPU ms | 21268,18404,17465 | 15226,18014,16851 | 29552,25795,26044 |
| Window frames | 1863,1499,1384 | 2830,3196,3056 | 1255,911,912 |
| Frame mean ms | 8.849,9.141,8.781 | 12.175,11.506,12.168 | 25.844,25.384,26.321 |
| Frame p50 upper bin ms | 8,8,8 | 11,11,11 | 22,22,23 |
| Frame p95 upper bin ms | 15,20,15 | 19,16,19 | 40,49,43 |
| First PSS KiB | 172621,161040,168124 | 216172,192720,228514 | 134296,140266,135646 |
| Peak sampled PSS KiB | 181052,179584,180390 | 252696,224563,228514 | 139519,140266,140118 |
| Last PSS KiB | 174283,179584,180390 | 247500,219451,195479 | 131742,134432,140118 |
| PSS samples | 13,11,12 | 12,12,12 | 14,13,13 |
| Last PSS at ms | 60311,50222,55262 | 55374,55336,55382 | 65337,60579,60409 |

All nine frame listeners attached, no reported callback drops, manual stop. Median per-session mean frame duration 8.849 / 12.168 / 25.844 ms; median session p95 upper bin 15 / 19 / 43 ms. Nominal refresh intervals 8.33 / 8.33 / 16.67 ms, but FrameMetrics is not compositor FPS or an exact missed-vsync measure. Median CPU/wall ratios per session 33.34% / 29.90% / 42.73% of one core-equivalent, not total CPU utilization. Median first/peak/last PSS MiB: 164.2/176.2/175.4; 211.1/223.2/214.3; 132.5/136.8/131.3. These are sampled process PSS, not exact peak or proof of leakage. Last sample is not guaranteed to represent 30 s of idle.

Root-to-next-frame proxies (ms; Objects, Dashboard, Calendar, Calculator, Dashboard):
- 12X: 85/67/74/88/52; 93/69/59/110/51; 96/68/64/91/60. Medians 93/68/64/91/52.
- Pad: 73/61/64/89/48; 74/60/67/93/52; 76/56/62/92/44. Medians 74/60/64/92/48.
- Note: 231/129/128/266/118; 232/168/172/226/142; 252/152/166/240/129. Medians 232/152/166/240/129.

All recorded first root attempts were AFTER DB-ready; no early input evidence. Proxy is not finished animation, populated content or input-to-photon. No pooled p95 claim from three reports. No exact FPS or comparison of devices as if identical hardware.

## Evidence-led next steps

1. Main priority: DB acquisition dominates measured startup on all three devices. Grouped driver phase contains System.loadLibrary, lazy SQLCipher open/configure (including key derivation/connection initialization), foreign-key/read checks, PriceCatalogSchema.verifyStructure (six subgroups), verifyFrozenEstimateContents, verifyCalendarContents, WAL verification. Inspect individual duration before changing anything. Do not attribute 5 s to encryption/KDF alone. Preserve encryption, KDF, gate/restore, schema/floor, WAL, corruption and content validation. Investigate singleton wait/worker ownership and record whether build or reuse; missing Pad phase data is not zero.
2. Approved safe root readiness split remains a priority: allow safe root navigation during DB opening, keep dependent screens/writes gated, preserve restoration, notification, modal/dirty/IME/operation gates. First window frame is fast relative to DB; measure early accepted root tap explicitly. Do not alter Nav3 motion.
3. Note 9 Pro frame and route proxy values justify targeted profiling, not wholesale UI rewrites. Pad PSS varies; no leak evidence. Avoid speculative cache or memory tuning. Standard profiles/Perfetto later.
4. Proposed next diagnostic checkpoint: narrowly split DB group and singleton wait/build/reuse, capture worker-open phases safely across threads with bounded test-only numeric metrics, no business data. Prefer a small focused startup-only check (one cold launch per device initially, repeat only if needed), not a repeat of the 18-report campaign. Ephemeral signing may require uninstalling PERF ONLY; preserve synthetic backup. Keep the v1 baseline as comparator, label v2 instrumentation differences. No FULL, Ready, merge or unrelated changes.

## PERF v2 — focused startup evidence, 07.12.2026

Source `4e4e588cd7002a4a4648ec09303341615b2ed557`, 0.6.7-ci47920322-perf. [PERF #4](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47920322789) success, [QUICK #570](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47920335741) success. #3 and QUICK #569 Android compile failed on nullable inline observer; noinline correction and push filters for DB diagnostic files fixed it. Owner supplied one report per device (3/3); same package, exact source, no interaction session or early root evidence. V2 contains instrumentation only, not optimization. Data/thermal comparability not independently verified.

| ms | Xiaomi 12X API33 | Redmi Pad 2 Pro API36 | Redmi Note 9 Pro API31 |
|---|---:|---:|---:|
| super_on_create | 3 | 1 | 4 |
| bootstrap_end | 16 | 16 | 23 |
| set_content_return | 20 | 18 | 29 |
| first_window_frame_commit | 268 | 290 | 525 |
| database_ready | 4745 | 3817 | 5305 |
| cpu_to_db_ready | 5794 | 4531 | 7609 |
| cache_prune | 0 | 1 | 1 |
| storage_preflight | 1 | 0 | 0 |
| db_gate_wait | 0 | 3798 | 0 |
| db_singleton_wait | 0 | 0 | 1 |
| db_recovery | 1 | 6 | 1 |
| db_key | 10 | 144 | 19 |
| db_filename | 3 | 1 | 1 |
| driver_load_library | 5 | 4 | 4 |
| driver_construct | 2 | 0 | 0 |
| driver_first_open_foreign_keys_on | 569 | 658 | 724 |
| driver_foreign_keys_verify | 1 | 1 | 0 |
| driver_master_read | 0 | 0 | 1 |
| driver_schema_structure | 317 | 371 | 398 |
| driver_estimate_contents | 3804 | 2653 | 4119 |
| driver_calendar_contents | 6 | 3 | 4 |
| driver_wal_verify | 0 | 0 | 0 |
| db_driver_open_schema_wal | 4705 | 3690 | 5250 |
| db_session_verify | 5 | 4 | 4 |
| db_calendar_watch_setup | 1 | 0 | 0 |
| db_build_total | 4725 | 3845 | 5275 |
| db_get_total | 4725 | 3798 | 5277 |
| build_start_activity_ms | 18 | -31 | 28 |
| build_end_activity_ms | 4743 | 3814 | 5303 |

12X and Note: acquisition=built, build_owner=activity_get. Pad: acquisition=reused, build_owner=other_get; actual session built by another caller beginning 31 ms before Activity timing, Activity waits at production gate 3798 ms. Confirms alternate caller in this observation, not identity or explanation for every v1 sample. Do not sum overlapping gate wait and build phases. Durations are integer ms, 0 is below timer resolution, not absent work. First-open phase includes lazy driver initialization, not pure KDF. 

Primary hotspot: verifyFrozenEstimateContents (3804/2653/4119 ms, ~80.2/69.5/77.6% of Activity DB-ready, or 80.5/69.0/78.1% of build time). Full audit in shared/db/FrozenRevisionAudit.kt: foreign_key_check, issuer assets/snapshots/preferences/numbering, relational provenance queries, consolidated historical reads, all numbering reservations, tombstones/workflow, individual frozen payloads/normalized fields/receipts. decodeFrozenIndividualEstimate performs JSON parse, decode, canonical re-encode/content proof and full geometry/pricing validation; verifyFrozenRevisionReceipt serializes already decoded calculation then parses it again. contentToken is collision-free length-prefixed string encoding, NOT cryptographic hash. Repeated work is a code-level candidate, not a measured internal attribution. Consolidated reads and issuer assets also candidates; no row counts or subphase timings yet.

Next: retain fail-closed complete audit, especially import/restore/migration; prioritize eliminating redundant work with equivalent validation, inspect query plans and bounded within-audit reuse only with consistent snapshot and proven safety. Reuse existing corruption/provenance regression tests, targeted additional test only for real semantic change. Profile subgroups using reproducible synthetic fixture in automated/local benchmark where feasible, not another full manual campaign. Keep approved safe navigation-before-DB split separate; no persistent verified flag or bypass, no changes to crypto/KDF/WAL/schema without separate decision. Theoretical remaining Activity time subtracting full audit = 941/1164/1186 ms, NOT forecast or attainable target. No runtime optimization yet, no FULL/Ready/merge.

## PERF v3 — Package B physical observations (08.12.2026)

Source ea8bd14fa8337b7f9e003ca8a61e9e451f2e75f8, PERF #7 / artifact 16168237339, owner reports 6/6 (first cold + interaction per device). Compared against one v2 startup observation and v1 session medians; manual workload, fixture/thermal/cold equivalence not independently proven.

| Device | v2 DB ready ms | v3 first / second ms | First change | v3 audit/admission ms | business ready ms first / second |
| --- | ---: | ---: | ---: | ---: | ---: |
| 12X API33 | 4745 | 1326 / 1301 | -72.1% | routine 300 / 293 | 1381 / 1348 |
| Pad API36 | 3817 | 3689 / 3580 | -3.4% | full 2451 / 2469 | 3758 / 3648 |
| Note9Pro API31 | 5305 | 1564 / 1755 | -70.5% | routine 353 / 415 | 1757 / 1967 |

Pad both reused other_get, build begins -22/-43 ms, gate waits 3670/3540 ms; v2 alternate owner -31 ms. First tap accepted 1460, business-ready 3758 (2298 ms earlier; 18 ms placeholder next-frame proxy, not content-ready). Note first tap at 1755/1756, nearly simultaneous with business-ready marker 1757; do not treat as substantial early-input proof. All six observed COMPLETE only, no RUNNING contention proof. Calendar/reminder and backup default verified live opens found; actual Pad owner not identified. Hold S1B final acceptance.

| Device | v1 mean/p95 ms | v3 mean/p95 ms | v3 wall / CPU ms | v3 PSS first / peak / last KiB |
| --- | --- | --- | --- | --- |
| 12X | 8.849 / 15 | 9.124 / 17 | 50411 / 17550 | 509515 / 509515 / 195299 |
| Pad | 12.168 / 19 | 11.972 / 19 | 55917 / 15714 | 212131 / 230449 / 226169 |
| Note | 25.844 / 43 | 27.388 / 80 | 42459 / 13331 | 128336 / 143694 / 143261 |

One nonidentical interaction run each; Note p95 regression signal not confirmed, 12X transient high PSS warrants later RAM profiling, not leak proof. Pad one callback drop, others zero. Proceed with ordinary live caller correction and fixed purpose diagnostic before targeted Pad retest.

## PERF v4 — alternate opener fixed and manual audit exercise (08.12.2026)

Exact runtime 0730df4e, QUICK #606 5/5; PERF #8 artifact 16173422982. Pad cold build_purpose=calendar_reminder, starts -32ms, routine admission248ms, DB ready1357 vs v2 3817 (-64.4%, 2.81x), early accepted1023 vs business ready1420. Another foreground launch DB ready1345 / admission253; manual audit report RUNNING28/PENDING27/COMPLETE2, first running5799/pending5880 (observed interval81ms). Session wall34836/CPU23982 ms; 4372 frames mean11.255 p95 bin17, drops0; PSS170879/251665/251665KiB. Owner no perceived stalls, reports only flickering status/button. Nonidentical workloads, no exact per-slice/worker proof. Startup across all devices (v3 smartphones/v4 Pad) and bounded manual audit interaction accepted as performance evidence, UI follow-up required; native/FULL acceptance distinct.

## CURRENT — Package D baseline received; C automated acceptance (08.12.2026)

Owner provided all three D baseline reports from installed PERF #13 exact cfb2c133ae0398bb59594046c0635d0ead88f84d, version 0.6.8. See docs/STARTUP_PERFORMANCE_PACKAGE_D.md for raw metrics, caveats, inventory and decision. 12X PSS first/peak/last 255534/255534/177549 KiB; Pad 192750/258233/191766; Note9Pro 134653/163659/151283. Pad returns near initial level; 12X initial equals sampled peak and falls substantially; Note +16630 KiB from initial with audit overlapping the measurement (PENDING/RUNNING/PAUSED/COMPLETE, completion Activity +73766 ms). No confirmed leak or evidence for blanket eviction/forced GC. Single run per device; manual workload, sampled PSS, no heap attribution. No repeat required now. D continues with targeted resource lifetime audit rather than speculative changes. E should revisit Note frame-tail signal (p95 upper bin 134 ms, 60Hz, audit confound); do not change navigation motion or infer FPS.

C owner physical acceptance previously recorded; QUICK #619 (48140910264) independently verified all five jobs success at 69b27e8ace4e333e8aabc4cd4970dc8b65b202a2 following calendar fixture seeds. C physical + routine automated gate satisfied; broader cross-package final review/FULL remains separate. Current documentation-only checkpoint; no runtime, version, schema, CI workflow or signing changes. No local execution or new PERF build; no FULL/Ready/merge. D then E/F under existing issue/PR.
