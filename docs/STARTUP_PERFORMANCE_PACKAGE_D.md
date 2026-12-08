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
