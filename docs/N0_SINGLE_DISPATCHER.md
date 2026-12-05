# N0 Single Dispatcher — bounded contract experiment (05.12.2026)

Owner authorized an additional experiment, after reviewing Codex HEAD d49b2b66. Branch spike/n0-single-dispatcher only. Existing PR #201, HUD branch, production CI and the accepted guard/route implementation remain untouched. No N1–N3/FULL/Ready/merge.

## Dependency inventory and freshness
- AndroidX Nav3 Runtime/UI 1.2.2 (stable, 18 Nov 2026).
- AndroidX NavigationEvent previously resolved 1.1.1 on Android; latest stable 1.2.0 (7 Oct 2026). Explicitly request 1.2.0 core and compose in Android source set and focused test classpath. Verify actual selected Android release/test artifacts; this is a candidate, not an accepted upgrade.
- JetBrains CMP Nav3 UI 1.2.0 is separately published; no newer stable port confirmed. Its common POM uses JetBrains NavigationEvent Compose 1.1.0; exact JVM/iOS selected graph not yet proved. Keep non-Android coordinates unchanged. Do not mix/force duplicate AndroidX and JetBrains non-Android variants.
- Official releases: https://developer.android.com/jetpack/androidx/releases/navigation3 and https://developer.android.com/jetpack/androidx/releases/navigationevent . CMP POM https://central.sonatype.com/artifact/org.jetbrains.androidx.navigation3/navigation3-ui .
- Nav3 alpha releases are not approved; current stable line remains the target. For every future navigation dependency choice record requested, selected per target, latest stable/date, compatibility and reasons for any older selected version. Do not claim whole-stack dependency audit completed.

## Hypothesis and counterexamples
NavigationBackHandler exposes terminal callbacks and hoisted NavigationEventState; no synchronous public start callback. NavigationEventHandler exposes start but Compose state's handler linkage is internal. AndroidX documentation warns about stale enabled flags and order. The dispatcher has a public physical transitionState StateFlow. It may permit a pre-issued immutable lease, invalidated synchronously *before* every authoritative route/guard/session/lifecycle mutation, not by an asynchronous collector. Keep one registered handler stable for a gesture. A new lease must not be used by a stale terminal callback. Do not conditionally replace/re-register a handler during a gesture without proving terminal routing: removing the in-progress handler can cancel it and leave a subsequent terminal event to resolve another handler (inspect exact released behavior).

First run the real Android Activity dispatcher characterization using NavigationBackHandler on 1.2.0:
1. Change callback epoch during gesture; check whether terminal sees new lambda. Expected to demonstrate why reading latest route is insufficient.
2. Test-only persistent handler + synchronous lease invalidation during a same-main-turn ABA and guard recovery, cancel, fast commit and ordinary commit. No production navigation mutations, no actual editor. DirectNavigationEventInput is only a synthetic test input; not the implementation proposal.
3. Check disconnected input late events are ignored (1.2.0 fix).

The targeted emulator test is neither physical API36 gesture acceptance nor proof of full AppRoot safety. If successful, next design must cover every authoritative mutation, lifecycle and restore origin, guard state changes including transient dirty/clean, local Back precedence, overlay/IME, handler registration changes and ordinary Back fallback. Test with actual NavDisplay stock scene transitions and real guarded routes, actual system dispatch on API33/36. No duplicate terminal or writes, no second pop or stale callback, no unexpected Activity exit. A state-flow observer alone or updated callback is not adequate. If safe synchronization cannot be established, retain isolated visual dispatcher; do not weaken guards.

No implementation of Single Dispatcher in live AppRoot yet; current branch contains only Android dependency candidate, focused contract tests and workflow. Existing review P2/P3 and HUD integration remain separate. Verify exact source SHA and CI/test XML before drawing conclusions. 
