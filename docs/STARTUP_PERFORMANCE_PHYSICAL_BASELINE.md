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
