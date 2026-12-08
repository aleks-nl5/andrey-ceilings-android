# Startup & Performance — Package D: RAM and resource lifecycle

08.12.2026 · Issue #214 / Draft PR #215 · 0.6.8 · Android-first

## Scope and evidence

Decision 07 and 04: retain useful light UI state, bounded session RAM caches; release heavy inactive editor/geometry/image/PDF/navigation resources; handle supported Android memory signals where useful. No forced GC, artificial cap, persistent cache, data loss or speculative architecture. Keep accepted Nav3 300 ms motion, draft/write guards, session retirement and exact read verification. E (frame performance) and F (profiles/tooling) remain separate.

Existing nine PERF v1 mixed-workload samples show median first/peak/last PSS MiB: 12X 164.2/176.2/175.4, Pad 211.1/223.2/214.3, Note 9 Pro 132.5/136.8/131.3. Last sample not guaranteed to follow 30s idle. Later v3/v4 nonidentical runs show transient PSS variation; no proven leak. Earlier N0 tablet repeated contour cycles were a material overhead signal but architecture has changed since then. See STARTUP_PERFORMANCE_PHYSICAL_BASELINE.md and N0_HUD_REVIEW_CHECKPOINT.md; do not compare these as exact same workload.

## Initial static inventory at cfb2c133

- ObjectsClientsStore: one session, many exact last-read snapshots plus contour cache capacity 160; closeProjectReads retires the caches, price catalog if initialized, dashboard finance and pending picker state. CeilingContourCache retains full exact source identity (individual drawing JSON up to 262144 chars) plus derived contours; count bound does not bound actual retained bytes. Inspect representative data and access patterns before deciding whether to shrink or evict; preserve equality, null projections, cancellation and closed publication.
- CalendarStore: bounded upcoming cache 16 keys and bounded period cache, session close clears caches and scope. Check settings/options and retired flow ownership; avoid broad clearing on each navigation.
- NavigationSceneDisplay uses stock NavDisplay and saveable-state decorator. Audit retained scene/editor models, actual composition retirement, and drawing resources. Do not remove live outgoing continuity or dirty drafts.
- MainActivity onStop/onDestroy currently handles lifecycle/PERF stop; no onTrimMemory/onLowMemory found in default-branch search. Recheck exact candidate and supported Android trim levels before proposing eviction. Do not close encrypted DB or cancel accepted writes on memory pressure.
- Calculator / PDF and image resources: next audit actual lifetimes, retained document artifacts, render buffers and disposal. Do not infer native allocations from source names or assume disk cache is RAM.
- PERF captures first/peak/last sampled process PSS at ~5 s intervals off Main; no exact peak, heap attribution, leak proof or compositor FPS.

## Focused current baseline (owner, no PC, existing PERF #13)

Use the existing isolated candidate cfb2c133, same synthetic dataset and device settings; do not clear data or install a new baseline build. Prefer Redmi Pad 2 Pro first because prior tablet retention signal; optional 12X comparison later only if evidence warrants. Ensure audit idle, no unrelated apps/workload, similar thermal/power conditions. Start PERF after DB ready on Dashboard. Idle ~15 s; navigate Objects → same saved project → same saved ceiling → Back to project, repeat 10 times, with a brief zoom/pan if practical. Do not edit/save. Return Dashboard, idle 60 s without leaving app, STOP and copy report. Record device and whether same workflow/data; manual pace approximate. One targeted report first, repeat only if inconclusive. The last sample is an observed post-idle proxy, not guaranteed reclamation or evidence of leak. No new diagnostic code/build needed. Optional later focused resource checkpoints if first/peak/last insufficient to isolate a real signal.

## Next implementation decision

Compare within the same device/scenario before/after any candidate, not old mixed v1 measurements as matched controls. Audit high-cost retained entries/owners and release paths; only implement bounded, justified lifecycle/resource changes. Consider trim signal only for reconstructible inactive caches with exact session and cancellation protections; never evict necessary draft/transaction state. Use existing selected regression suites for any concrete change. One integrated D/E physical comparison if appropriate; do not ask owner to retest A/B/C absent regression. No runtime change or D speedup/retention improvement claimed at this checkpoint. No FULL, merge, or Ready without owner authorization.

## Current D baseline — PERF #13, received 08.12.2026

Exact source cfb2c133ae0398bb59594046c0635d0ead88f84d; com.andreyceilings.app.perf, 0.6.8-ci48138111-perf. Owner provided three reports in response to the focused repeated-ceiling/open-back and idle procedure. Individual action counts/actual idle duration not instrumented; do not treat as matched automated workloads. All sessions manually stopped with frame listeners attached. One run per device.

| Device / API / Hz | Wall / CPU ms | PSS samples | First / peak / last KiB | Last sample ms | Frames / mean ms / p95 upper bin ms / drops |
| --- | --- | --- | --- | --- | --- |
| Xiaomi 12X / 33 / 120 | 98881 / 23535 | 20 | 255534 / 255534 / 177549 | 95676 | 1050 / 11.845 / 38 / 0 |
| Redmi Pad 2 Pro / 36 / 120 | 108217 / 21970 | 22 | 192750 / 258233 / 191766 | 105591 | 1958 / 16.881 / 46 / 4 |
| Redmi Note 9 Pro / 31 / 60 | 112231 / 41007 | 23 | 134653 / 163659 / 151283 | 110885 | 553 / 36.88 / 134 / 0 |

First/peak/last PSS MiB: 249.5/249.5/173.4; 188.2/252.2/187.3; 131.5/159.8/147.7. Peak-to-last decreases 76.2/64.9/12.1 MiB; first-to-last -76.2/-1.0/+16.2 MiB. Last sample 3.205/2.626/1.346 s before STOP. 12X first already equals sampled peak, not necessarily steady-state baseline. Pad returns near initial PSS, no observed accumulation in this run. Note audit pending 1590, running 2618, paused 3629, complete 73766 ms Activity-relative; first root accepted 23107 ms. Observations PENDING39 RUNNING39 PAUSED2 COMPLETE1. Concurrent audit is a material confound, not a proven explanation for all retained memory or frame costs. Other devices audit complete before interaction. Process PSS includes proportional shared pages, native/managed/code etc.; sampled peak not exact and not a leak detector. CPU/wall ratios 23.8/20.3/36.5% one core-equivalent, not utilization. Frame duration not compositor FPS; dropped callbacks counted, not dropped display frames.

Startup first committed window frame 275/297/559 ms; DB ready 1377/1444/1568; business ready 1436/1513/1777; gate waits all zero; acquisition built, owner activity_get, purpose foreground all three. No startup regression inferred from single runs. Root-to-frame proxies Objects/Dashboard 87/68,84/53,229/190 ms. E should investigate Note frame tail only with comparable audit-idle conditions if necessary; no automatic performance gate.

### Further static inventory

Exact candidate source inspected: MeasurementEditStore retains in-flight/delivered operation models by token with explicit release; cannot blindly evict. QuickCalculatorSession intentionally retains catalog/calculation across route switches and retires with session; keep warm behavior absent measured cost. CalendarStore has 8 period and 16 upcoming key bounds. Stock NavDisplay saveable decorator and AppRoot route saveable state removal protect retained UI and transitions. EstimateDocumentExport PDF closes in finally; staged PDF cache is disk, not RAM. AndroidIssuerImagePicker downsamples, recycles intermediate transformed/scaled bitmaps; shared profile preview decodes on Default. No confirmed lifetime leak in inspected portions, no claim of exhaustive audit. Contour cache count cap 160 and per-source 262144 char guard allow theoretical ~40 Mi characters at extreme; not observed typical allocation, do not shrink based solely on a theoretical bound. Assess representative retained geometry and ownership before any resource budget change. No blanket cache clearing, onStop DB close or forced GC; do not add trim hooks until reconstructible targets and publication race behavior justified. No further owner baseline rerun now.
