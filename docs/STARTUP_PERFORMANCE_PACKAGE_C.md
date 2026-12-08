# Package C — CPU and background work

08.12.2026 · #214 / draft #215. Owner approves C/D/E/F grouping. A/B accepted: QUICK #607 5/5 on b46b0b6a, PERF #9 visual confirmation. No FULL/native acceptance inferred.

## Inventory and first correction

See PR comment 7520281171 (exact baseline b46b0b6a). CalendarStore launched initial warm and adjacent prefetch independently of screen effect; obsolete requests could queue under the same admitted mutex as actual reads. Change to caller-owned suspending work. Android dashboard warms once per session/mode/weekday after brief 400ms delay; two projections release admission between reads. Adjacent prefetch waits 300ms after foreground period Ready, no search/scroll; two sequential reads with yield and cancellation before each read and before period cache publication. Exact cache keys, bounded capacity, session checks and foreground error/read semantics unchanged; already-running synchronous native read cannot be preempted, cancellation does not roll back a valid upcoming cache entry. Desktop existing LaunchedEffect calls suspending warm. No global scheduler or new dependency. Regression in existing QUICK-selected CalendarRepositoryTest cancels obsolete request before delay completes, then proves latest two cache entries populated and close clears them. Delay values are initial conservative scheduling choices, not measured optimum. Physical latency/benefit unmeasured; test rapid range changes and return after CI.

## Remaining C work

- Contours: immutable row read then serialized pure CPU preparation, existing exact identity/cancellation/closed publication. Compare representative visible batch cache misses first; do not enable parallel dispatch if no meaningful improvement. Preserve input bounds and cache integrity, no parallel DB transaction.
- Registry finance/quote exact reads under projectRead/transaction: measure before changing; no integrity bypass or dashboard cache as authority.
- Calculator already off Main and latest-only; retained observer after first visit intentional for instant return. Avoid speculative rewrite. Dashboard finance/audit shared lease already implemented A/B; system calendar sync admission conflated; no change to backup safety or crypto.
- CPU thread traces unavailable without PC or usable benchmark environment. No claim measured C speedup. One scoped review, targeted evidence and integrated C acceptance, no routine heavyweight CI or repeated A/B matrix. D/E/F separate, no FULL/Ready/merge until authorized.
