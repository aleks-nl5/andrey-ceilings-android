# Navigation 3 — N0 isolated feasibility experiment

05.12.2026. Owner authorized N0 after merging #200; baseline main `d39f267f1ce54168b15343dbc55d8f68fb3034d8` (documentation only after accepted production merge `60653eda`), version 0.6.7. Post-merge FULL runs #1425/#1162 not awaited by owner decision. This branch is not N1, not a production migration and not approved for merge.

## Initial audit and candidate

Actual build files: Kotlin and serialization plugin 2.4.21, CMP 1.12.2, AGP 9.3.1, Android minSdk 30/compile-target 37, Android Lifecycle 2.11.0, Android Navigation 2.9.8, kotlinx-serialization-json 1.9.0. Shared targets Android, JVM, iosArm64 and iosSimulatorArm64. Google and Maven Central are already configured. Do not upgrade the stack for N0.

Published stable candidate: `org.jetbrains.androidx.navigation3:navigation3-ui:1.2.0` (Maven Central https://central.sonatype.com/artifact/org.jetbrains.androidx.navigation3/navigation3-ui/1.2.0). Its published POM references navigation3-runtime 1.2.0, lifecycle 2.10.0, savedstate 1.4.0, navigationevent-compose 1.1.0, Compose 1.10.0, Kotlin 2.2.20. These are declared requirements, not resolved project versions; verify the richer Gradle metadata and actual dependencies across all targets. Android-only Navigation3 1.2.2 must not be substituted as a CMP coordinate. JetBrains docs show multiplatform support and explicit non-JVM serialization: https://kotlinlang.org/docs/multiplatform/compose-navigation-3.html; Android basics: https://developer.android.com/guide/navigation/navigation-3/basics. Candidate not yet proven compatible.

## First probe

- `AppNavigationState.kt` (333 lines) remains authoritative: back stack plus nested flags, one-shot quick create, registry source, calendar return, settings tree and identity-only snapshot/restore. Do not simply replace it with a generic push/pop stack.
- Android `AppRoot.kt` (1089 lines) applies guarded transitions, owns PredictiveBackHandler, route saveable state and current interim captured-frame surface; Desktop `Main.kt` (599 lines) uses the same policy/guard but distinct host overlays and keyboard behavior. Only one Back owner may be enabled in the eventual experiment.
- Add a compile-only candidate dependency and unmounted shared NavDisplay adapter. Experimental key wraps existing route-ID snapshot, excludes one-shot commands, checks canonical roundtrip and derives parent chain from back(). Tests cover object/workspace, quick measurement returning directly to origin, settings, serialized identity and unsupported routes. This is a feasibility starting point, not final stable entry-key design or proof of real screen transitions.
- No changes to AppRoot, Desktop host, production screen rendering, database, security, CI, version or existing tests. The adapter has no production callers. No local Gradle execution; exact-head QUICK pending. Confirm transitive resolution and compilation before expanding the probe.

## Remaining N0 and evidence gates

1. Inspect Gradle dependency resolution for Android, JVM desktop Windows/macOS, iOS device/Simulator. Record selected Compose, lifecycle, runtime, savedstate, navigationevent and Kotlin/serialization artifacts. No upgrades or forced downgrades without owner review. Existing QUICK must pass.
2. Extend route equivalence to calendar return, registry source project, global link and invalid restore; audit whether snapshot-based keys preserve identity across route-history changes, and use stable typed keys rather than silently accepting incompatible state. A null projection means unsupported, not a fake previous route.
3. Build isolated runnable real-screen prototype: objects registry -> project details -> current measurement workspace. Bind the actual existing guards, keep only one Back owner and no duplicate write ownership, protect focus/IME/dialogs. Audit each previous/transitioning entry's effects and reads. Preview entries must not launch commands, dialogs, writes, permissions, or expensive duplicate subscriptions. Lifecycle caps alone are insufficient.
4. Physical phone/tablet evidence: normal Back, both gesture edges, cancel/commit, dirty confirmation/discard, pending Save, restoration, scroll and view state. Exact previous live CMP screen, not screenshot/mock. Measure frame timing and memory against 0.6.7, report device/API, evidence and limitations. Keep Android API30 normal Back, Desktop resize/keyboard, and native iOS compile/test scope; iOS host is separate.
5. Produce go/no-go, risks, migration scope and rollback path. Owner decides N1–N3; no auto FULL, Ready or merge. Adaptive UI and P11B separate.

See [approved plan](NAV3_ADAPTIVE_UI_PLAN.md), #56 and #138.
