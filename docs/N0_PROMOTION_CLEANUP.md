# N0 promotion cleanup register — 05.12.2026

Owner explicitly requires removal of temporary experiment naming before production promotion. Keep current identifiers for reproducible isolated A/B evidence; do not rename, enable by default, delete comparison tooling or merge until owner accepts N0 and authorizes promotion. This register is mandatory to reconcile against final git diff and a repository-wide symbol/reference search. Names below are proposed, not a separately approved implementation.

## Selected runtime and tests
| Current file / identifier | Proposed production disposition |
| --- | --- |
| shared/src/androidMain/.../navigation/AndroidNav3ObjectsProbe.kt; AndroidNav3ObjectsProbe, rememberAndroidNav3ObjectsProbe, Provide | AndroidObjectsNavigation.kt; AndroidObjectsNavigation, rememberAndroidObjectsNavigation; remove experiment-only naming, retain public API separation |
| shared/src/commonMain/.../navigation/Nav3ObjectsSceneProbe.kt; Nav3ObjectsSceneProbe, Nav3ObjectsExperiment, LocalNav3ObjectsExperiment | Nav3ObjectsScene.kt; Nav3ObjectsScene, Nav3ObjectsHost, LocalNav3ObjectsHost (final names review); retain typed Nav3ObjectsKey and role helpers |
| N0ProjectOperationGate (inside Nav3ObjectsSceneProbe.kt), nav3ProjectOperations | ProjectOperationGate, projectOperations; consider dedicated file, retain narrow main-thread admission and token semantics |
| shared/src/commonMain/.../navigation/Nav3ObjectsPreviewBridge.kt; Nav3ObjectsPreviewBridge, Nav3PreviewOrigin, Nav3PreviewAttempt, Nav3VisualCompletion | keep descriptive Nav3 names if appropriate; rename experiment comments, not semantics |
| shared/src/commonMain/.../navigation/Nav3CompileProbe.kt; Nav3CompileProbe, Nav3ProbeKey, nav3ProbeKeys | evaluate removing compile-only prototype and redundant tests after retaining useful contract tests; no production mount |
| shared/src/commonTest/.../navigation/Nav3ObjectsSceneProbeTest.kt | Nav3ObjectsSceneTest.kt |
| shared/src/commonTest/.../navigation/Nav3PreviewAttemptTest.kt; Nav3ProbeTest.kt | keep descriptive preview test; reconcile compile-only test with retained coverage |
| app/src/androidTest/java/com/andreyceilings/app/Nav3ObjectsTransitionTest.kt | keep descriptive test; replace probe variable names, expand real host coverage |
| AppRoot.kt: nav3Probe, nav3Mounted, nav3ProjectBusy, nav3RouteGeneration, nav3Database, LibellaroN0 logging | production semantic names; preserve stale-origin checks; remove/gate temporary verbose diagnostics |
| ObjectsClientsScreen.kt, ObjectsClientsStore.kt, ProjectDetailsScreen.kt, MeasurementEditScreen.kt, MeasurementDrawing.kt, MeasurementCreateNavigationGuard.kt, calendar and estimate helpers | audit experiment/probe/N0 naming and comments, baseline branches and debug-only guards; keep real safety/retention logic |

## Build, CI and diagnostics
- app/build.gradle.kts: NAV3_N0_PROBE, nav3N0Probe, nav3N0Baseline, nav3N0ReleaseProbe, nav3N0ReleaseBaseline, nav3N0ReleaseTest, n0ReleaseLauncherLabel; app/src/n0Release/AndroidManifest.xml; app/src/debug/AndroidManifest.xml changes; .github/workflows/nav3-n0-test-apk.yml. Retain isolated experimental evidence and packages; production promotion needs explicit feature-default/rollback decision, normal application ID, normal signing and version identity. Never install a diagnostic package over production.
- HUD branch spike/n0-performance-hud: .github/workflows/n0-performance-hud-apk.yml, app/src/n0Performance/kotlin/com/andreyceilings/app/N0PerformanceHost.kt, app/src/n0PerformanceTest/kotlin/com/andreyceilings/app/N0FrameHistogramTest.kt, docs/N0_PERFORMANCE_HUD.md. Diagnostic HUD is not a production feature by default. Keep or remove isolated build-only sources after final evidence; if retained rename to descriptive performance names and ensure no production manifest/BuildConfig/dependency coupling.
- Rejected branch spike/n0-single-dispatcher: .github/workflows/n0-single-dispatcher-contract.yml, app/src/androidTest/java/com/andreyceilings/app/N0SingleDispatcherContractTest.kt, docs/N0_SINGLE_DISPATCHER.md. Preserve historical proof separately, do not integrate candidate or its experiment-only workflow.
- Preserve docs/NAV3_N0_PROBE.md, docs/N0_HUD_REVIEW_CHECKPOINT.md and this register as historical evidence (N0 in historic document names is legitimate); update live handover/plan/AGENTS and all references.

## Promotion checklist (open)
1. Owner N0 go/no-go, explicit scope and rollback approval.
2. Enumerate added/renamed/modified files relative to accepted main, search N0/n0/Probe/Experiment and BuildConfig references, including resource labels, test filters, Gradle and CI. Record every retained temporary name and reason; avoid blind replacement of historical evidence or unrelated probes.
3. Dedicated mechanical rename/removal commit, preserve package/data schema/route serialization compatibility or document explicit migration; verify typed key serialization, saved state and route guards. Do not mix with new features.
4. QUICK and targeted tests on exact renamed source; reconcile dependency versions; final owner physical acceptance for actual promoted build before release. FULL, Ready, merge and N1–N3 require separate authorization.

- P2.3 additions: `.github/workflows/nav3-n0-transition-contract.yml` (isolated targeted evidence), `Nav3AppRootBackTest.kt` (retain useful real-host test), `LocalMeasurementPanelDrawObserver` in `MeasurementEditScreen.kt` (internal null-by-default draw instrumentation; evaluate removing or retaining for regression tests, no production observer).
