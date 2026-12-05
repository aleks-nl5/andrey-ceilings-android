# N0 HUD and independent review checkpoint — 05.12.2026

## Source identity and evidence scope

HUD v1 on `spike/n0-performance-hud`, source `55465edff565edcfea6c5069937e6a92f41a815b`, build [#2](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47546765831) SUCCESS, version 0.6.7-ci47546765-nav3-n0-release[-baseline], version_code 47546765. Two separate non-debuggable release packages, .nav3n0release and .nav3n0releasebaseline. Old architecture before Codex live-outgoing implementation, not evidence for d49b2b66 or Single Dispatcher. Owner confirmed HUD works; diagnostics in separate test-only source set, no new permissions/telemetry, quiet recording preferred. Initial CI failure Maven Central HTTP429; retry exposed nonexistent testReleaseUnitTest task; corrected to existing testDebugUnitTest in 55465edf. See [HUD implementation notes](https://github.com/aleks-nl5/andrey-ceilings-android/blob/spike/n0-performance-hud/docs/N0_PERFORMANCE_HUD.md).

## Owner-supplied raw report fields (quiet, refresh min/max 120 Hz, thermal first/last/max 0, listener attached=true, estimated deadlines/first draw excluded/invalid frames 0 in all reports)

| Device / scenario | Nav3 | Stop | elapsed ms | frames | mean ms | P95 upper ms | P99 upper ms | deadline miss % | CPU ms | CPU one-core % | PSS first KiB | PSS last KiB | PSS sampled peak KiB | samples | drops |
|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| Xiaomi 12X API33 mixed/long baseline | off | pause | 112706 | 6054 | 13.4 | 32 | 46 | 22.3 | 60996 | 54.1 | 142254 | 179824 | 185498 | 23 | 0 |
| Xiaomi 12X API33 10 ceiling open/close cycles | off | manual | 33919 | 1022 | 12.9 | 53 | 80 | 10.0 | 15207 | 44.8 | 136164 | 170899 | 182568 | 7 | 0 |
| Xiaomi 12X API33 mixed including 10 cycles | on | manual | 127533 | 7037 | 12.4 | 25 | 40 | 15.5 | 73064 | 57.3 | 136328 | 194441 | 199422 | 26 | 0 |
| Xiaomi 12X API33 10 ceiling open/close cycles | on | manual | 31787 | 486 | 15.4 | 49 | 67 | 30.2 | 13557 | 42.6 | 144467 | 189012 | 189251 | 7 | 0 |
| Redmi Pad 2 Pro API36 long manual | on | manual | 130482 | 14536 | 15.3 | 25 | 40 | 0.0 | 76285 | 58.5 | 213690 | 361668 | 431040 | 26 | 0 |
| Redmi Pad 2 Pro API36 long manual | off | manual | 115674 | 15673 | 14.6 | 22 | 34 | 0.0 | 74305 | 64.2 | 262182 | 362948 | 362948 | 23 | 1 |

All deadline_samples equal frames. Devices report Xiaomi 2112123AG / 25099RP13G. Source HUD reports main window only, excludes first draws, 1ms upper histogram buckets (1000 overflow), recorded callbacks not compositor FPS, CPU one logical core equivalent, PSS sampled ~5s not exact peak/final snapshot, HUD overhead and pending-callback exclusion. No thermal throttling status reported, not proof identical CPU frequencies or thermal history.

Interpretation:
- Phone long recordings: Nav3 mean -7.5%, P95 -21.9%, P99 -13.0%, deadline misses -6.8 pp, CPU +3.2 pp, sampled peak PSS +13.6 MiB (+7.5%). Nav3 included ceiling cycles; baseline ended on pause, tasks not fully matched. Do NOT label pure scrolling comparison.
- Phone 10 cycles: Nav3 mean +19.4%, P95 -7.5%, P99 -16.3%, miss fraction +20.2 pp, CPU -2.2 pp, sampled peak +6.5 MiB. 486 vs 1022 callbacks, roughly 147 vs 102 misses, different rendering workloads. Elapsed includes user input, not navigation latency.
- Tablet long recordings: Nav3 mean +4.8%, P95 +13.6%, P99 +17.6%, CPU -5.7 pp, sampled peak +66.5 MiB (+18.8%), last PSS ~353.2 vs 354.4 MiB. Temporary peak, no leak proven. Both reported 0.0% misses despite slow tail and baseline 135.5 callbacks/s at sampled 120 Hz; one callback drop. Deadline interpretation/timestamp validation open. Do not use API36 jank as acceptance evidence yet. Device comparisons not controlled benchmarks.
- Owner explicitly notes manual gestures cannot be reproduced exactly. These are rough control points, not 100% exact; subjective smoothness and repeated comparable workloads matter. Suggested triage heuristics (not statistical confidence or hard acceptance thresholds): within ~10% likely comparable, 10–20% investigate trends, >20% repeat targeted scenario; persistent worsening merits analysis. Never override guard/security failure based on performance. Reuse matching data/refresh/theme/orientation/temperature/warm state, alternate A/B, repeat selected scenarios, separate idle/scroll/10 cycles, report all runs and conditions, no claim of external instrumentation. Stop testing old APK for now.

## HUD v2 work, not implemented yet

Investigate actual FrameMetrics DEADLINE distribution, missing/zero/sentinel/units and rounding, intended-vsync/vsync timestamp ordering, duplicate/nonmonotonic callbacks, elapsed window alignment and rate derived from valid distinct samples where supported; verify semantics against current official API/source. Report raw counts and diagnostic confidence, distinguish estimated fixed-refresh slow-frame indicator from true deadline misses and compositor FPS. Never silently substitute one metric for another. Keep quiet mode minimal, no graph or external dependencies/permissions needed, local share, test-only production exclusion. Add synthetic/unit cases and confirm actual Android behavior on API33/36. A later matched pair must be built from selected reviewed architecture; do not merge old N0 code from HUD branch.

## Review and architecture decisions

Exact code `d49b2b66bf9e02507f51e64d54b228c4cdf500a0` / [PR #201](https://github.com/aleks-nl5/andrey-ceilings-android/pull/201); four Codex commits / 19 changed files since 3b30f64a. [QUICK #506](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47547226515) SUCCESS. Codex reports 35 Android JVM +49 selected shared JVM tests locally, instrumentation compiled not confirmed executed. Independent static review: no confirmed P1, not a proof of safety.
| ID | Finding | Required follow-up |
|---|---|---|
| P2.1 | MeasurementEditScreen 426–428 returns when inactive outside contourCanRetire; non-contour ordinary pop may lose outgoing visual | After architecture selection, safe retained read-only visual or documented safe fallback, no bitmap, physical continuity |
| P2.2 | ProjectDetailsScreen 683–691 does not check separate ProjectConsolidatedEstimates 94–105 delete busy flag | Phase 2 overlap: audit admission/receipt and all project writes; no proven DB corruption |
| P2.3 | Nav3ObjectsTransitionTest checks route/DB/semantics after commit, not intermediate animation nor real AppRoot dispatch | Phase 2 overlap: controlled animation clock, interruption, same ID reopen, actual host integration |
| P3.1 | Registry/project ownership mostly key based, not incarnation | Phase 2 overlap: stale callbacks and ABA |
| P3.2 | Shared code changes affect baseline and non-Android | Flag-off and cross-platform regression review after architecture selected |
| P3.3 | Desktop/iOS exact dependency resolution pending | Phase 2 task; verify fresh stable and per-target selection |

Single Dispatcher branch `972bc96bb3288852648a7a24a3b9ca69b7760161`, [contract #1](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47551671990) SUCCESS; logs show selected Android core/compose NavigationEvent 1.2.0, UI Nav3 1.2.2, 3 tests actually executed on API35. Updated callback receives new epoch, persistent toy lease rejects same-turn ABA/guard recovery, removed input late events ignored. No live editor proof. Old NavigationEvent 1.1.1 was transitive; owner requires proactive stable currency disclosure, including actual selected graph and reasons. Latest stable dates previously recorded in experiment docs; reverify on future decision. Keep CMP 1.2.0 separately versioned; no new upgrades without owner approval. 
[Phase 2 Codex specification](https://github.com/aleks-nl5/andrey-ceilings-android/pull/201#issuecomment-7443204925) published and passed to owner to dispatch. No direct dispatch or completion confirmed. Do not edit Codex branch during work. Preserve PR #201 runtime as rollback. P2.2/P2.3/P3.1/P3.3 included insofar as relevant; P2.1/P3.2 and all residuals independently review after architecture selection. If single dispatcher requires unsafe/unmaintainable complexity, retain public-API isolated visual dispatcher. HUD v2 parallel. No FULL, merge, N1–N3.
