# Startup & Performance — Package E: UI frame work

Issue #214 / draft PR #215 · Android-first · 0.6.8

## Scope
Keep approved Nav3 peer crossfade 300ms, shared axis and predictive Back. Avoid arbitrary refresh caps or false FPS claims. PERF #13 Note9Pro mean 36.88 ms, P95 upper bin 134 ms with concurrent audit; tablet mean 16.881 ms and P95 46, 12X mean 11.845/P95 38. Manual workloads not identical, no attributed frame traces. See package D.

## CURRENT — D QUICK accepted; E first integrated optimization candidate (08.12.2026)

Owner reports green; independently verified QUICK #622 (48145834191) at 221b1d6892d12b9ac50b82bbf45f5f172370c705, all five jobs success. D implementation/automated gate accepted; physical comparison combined with E, no measured RAM improvement claimed. E audits drawing/registry/calendar/calculator; no accepted motion change. First concrete redundant-work changes: calendar remembers filtered exact current rows and grouped display dates by immutable inputs/zone, outgoing period uses its own cached rows and current filters, direct grouping removes intermediate pair lists and preserves order, weeks/type lookup reused. Drawing reuses pure rotation and label strings/vertex names; text measurement remains under TextMeasurer so font/density behavior is unchanged. No caching screen coordinates, no gesture or drawing-precision change. Existing selected CalendarIntegrationPolicyTest checks grouping/order/overnight/zone; existing geometry tests unchanged. The live draft pricing projection still runs in composition with exact model.state identity and reads live model methods: do not move blindly to background or drop correctness checks. Further E audit required; no assertion that these changes address the Note9Pro 134 ms tail. One combined PERF candidate triggered by temporary branch-only workflow paths; remove trigger before integration. No FULL, Ready, merge. Version 0.6.8/schema35/floor27; local Gradle unavailable.

## Next
Review actual drawing/rendering and pricing projection ownership; retain current correct guards and current-screen admission. No broad recomposition rewrites without evidence. Combined D/E physical acceptance after exact-head QUICK and review, prefer Note9Pro audit idle plus tablet/12X only where useful. No separate D build or A–C rerun. F profiles/tooling remains separate.
