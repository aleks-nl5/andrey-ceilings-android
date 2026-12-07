# N3 Android navigation cleanup

[Issue #210](https://github.com/aleks-nl5/andrey-ceilings-android/issues/210) · [Draft PR #211](https://github.com/aleks-nl5/andrey-ceilings-android/pull/211) · [Six approved decisions](NAV3_N3_DECISIONS.md) · [Handoff](NAV3_N3_CODEX_HANDOFF.md)

## Integration — 07.12.2026

Owner merged PR #211 at `633ab43c4a7298f3000233099cb809908f123b25`; #210 verified closed. N0–N3 complete. Post-merge Android #1438 running, CMP #1175 and Contract #12 queued at reconciliation; do not conflate with the accepted feature receipts below.

## Final acceptance — 07.12.2026

- Independent review at `c5cdcd90`: [P3.1](https://github.com/aleks-nl5/andrey-ceilings-android/pull/211#issuecomment-7472494790) only; corrected at `fc245b85d2a89de0e31cc07d84501a08dc5d53ad` by restoring preview-session identity to guarded BackRequest without restoring capture code. One file, +4/-1. No blocking findings.
- [QUICK #559](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47756786932) success and [trusted signer #695](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47758302043) success; signing log binds FAST run to exact source, APK v3 true, artifact 16033147585. Earlier QUICK #558/Contract #11 on c5cdcd90; four actual API35 tests executed, not exact final SHA.
- [Owner acceptance](https://github.com/aleks-nl5/andrey-ceilings-android/pull/211#issuecomment-7490148452): APK #695, Xiaomi 12X and Redmi Pad 2 Pro. Initial 9/10 plus focused predictive confirmation = 10/10. Unsaved new measurement ordinary smooth Back is intended; saved clean measurement predictive when parent ready. External calendar availability remains separately unconfirmed. No physical regression reported.
- [Android FULL #1437](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47877496306) 3/3 and [CMP FULL #1174](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47877601433) 4/4 SUCCESS on exact accepted runtime. Independently checked job statuses and receipt logs (146850229184, 146862527625): expected/actual source matches; Android, Desktop, iOS and Apple deep; FULL results success. Local Codex results remain reported evidence, not independently rerun.
- All N3 runtime acceptance gates satisfied. Documentation-only finalization; owner Ready/merge pending, no new FULL or physical suite required solely for docs changes. N3 is not yet merged. Earlier checklist below is historical.

## Reference inventory and disposition

The inventory starts at handoff `33211987a229ab7254a380aaaa0ba4b6702d2d81` on reconciled main `a3abb368d1d5b579f8ef008dc8eb9b29a587b703`. It traces Gradle flags, source sets, manifests and test selectors, then callers of the Android hosts and shared preview symbols with `git grep` and `rg` across `app`, `shared`, `desktopApp`, `iosApp`, `.github` and `ci`.

| Area | Disposition and evidence |
| --- | --- |
| Android renderer selection | `AppRoot.kt` always uses the existing Android App and Objects adapters. The removed branches selected the explicit build rollback, including a weaker callback path for editor, registry and calendar routes. The authoritative `AppNavigationState` and shared guard still decide route changes. |
| Captured motion | `PeerSectionMotion.kt` served only the rollback body. Its Settings and Objects modifier inputs had no independent callers. `AppPredictiveBackSurface.kt`, its cached frame policy, and their layer, progress and readback state served that same renderer. No Desktop or iOS caller was found. |
| Shared Back gesture | `GuardedBackGesture` still latches interruptions and admits commit once in `AppRoot`. It and its two functional tests have descriptive files. Frame recording assertions and `P11aBackFrameAndroidTest` exercised only the retired capture system. `AppNavigationStateTest` keeps the ordinary Back and identity assertions. |
| Android readiness and ownership | `AppRoot`, `AndroidObjectsNavigation` and `ObjectsClientsScreen` still use the readiness-based render path while the DB opens or the nested scene is ineligible. A registry command can temporarily bypass the inner scene within the same owner. A missing or unsafe live parent uses guarded ordinary Back. Active and retiring Calculator bodies retain their existing drawing and callback rules. |
| Typed scenes and platform consumers | `Nav3AppRoutes`, `Nav3ObjectsScene`, `Nav3ObjectsPreviewBridge`, `NavigationSceneDisplay`, `NavigationEntryOwnership` and `NavigationMotion` are active. The app and nested Objects scenes use stock `NavDisplay` and source/generation-checked preview events. The shared non-scene Objects rendering remains available to Desktop and Android fallbacks. Shared build configurations still resolve Windows/JVM and iOS targets through the existing dependency declarations. |
| N0 test packages and visual diagnostics | Removed rollback and isolated build properties, `OBJECTS_NAV3_ENABLED`, custom package/version/label overrides, isolated release manifest/workflow, and opt-in frame diagnostics. The panel draw observer only served that harness. `LocalMeasurementEditorLifecycleObserver` still serves `Nav3AppRootBackTest`. The debug providers still support the SQLCipher migration and restore tests. The main manifest supplies the launcher label and Back callback to debug and release. |
| Build and signing | Ordinary debug/release use `com.andreyceilings.app`. Existing release signing, unsigned QUICK and production instrumentation smoke paths remain. `PerformanceDiagnosticsLog` and its settings still have production callers. |
| CI and test discovery | `objects-navigation-contract.yml` keeps the production route, debug/release APK identity, release Back manifest and non-debuggable checks, API 35 `Nav3AppRootBackTest` and `Nav3ObjectsTransitionTest`, plus Desktop and iOS dependency evidence. It runs on matching main pushes or manual dispatch. The four functional tests retain one-shot command, linked Settings Back, operation/dirty guards, editor lifetime, both edges, cancellation and repeated/committed Back without DB changes. QUICK also selects `GuardedBackGestureTest` and the existing `NavigationSnapshotChainTest`. |
| Historical records | N0 comparison runs, artifact links and documents remain historical evidence. `ci/localization-baseline.json` intentionally retains the historical source entry for `AppPredictiveBackSurface.kt`. `ci/localization.py` requires this inventory to match the merge base. A source scan found no active caller for the retired symbols after cleanup. |

## Behavior for review

- Root Crossfade remains 300 ms with stable global chrome. Ordinary nested Shared Axis X remains 24 dp, RTL-aware and 300 ms. Eligible predictive Back uses the physical edge, 25% of viewport width, final scale 0.965 and fade in the last 100 ms. Stock cancellation and settling use the live parent.
- Navigation and write admission still check route, generation, DB session, lifecycle, operations, dirty edits, IME, modal priority and restore. Native dialogs keep their window priority. Route identities and return origins still come from `AppNavigationState`, including quick first save, exact quote revisions, linked calendar and Settings/Prices.
- The existing two scene boundaries keep their current responsibilities. Dependency versions, production identity, Libellaro version and schema v31/floor v27 are preserved.

## Verification

The merged N2 runtime candidate `b5fba565ee76ae4871ee8fe7b7787b170a093421` has the separate QUICK, trusted signing, Android FULL and CMP FULL evidence in the [N3 handoff](NAV3_N3_CODEX_HANDOFF.md). The earlier #1433 `performScrollTo` failure remains unexplained. External calendar availability remains physically unconfirmed.

On N2 merge `8279aae0a5ed5b1203c64f813f049be1f08a0a22`, [Objects Contract #10](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47711893906) passed 4/4 jobs. Job logs show four API 35 tests started and finished in each of the default, rollback and isolated modes, with successful Gradle tasks. The Desktop and iOS dependency job passed separately.

[Post-merge Android #1435](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47711893868) passed 3/3 jobs on the same SHA, including emulator instrumentation, signed release recovery and the scoped receipt. [Post-merge CMP #1172](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47711893966) passed 4/4 jobs, including iOS/macOS, Windows and the CMP scoped receipt.

Local Gradle 9.7.0 / JDK 21 verification used runtime commit `f37bd4c58c90e3d6b3779feab9607048c0f89d5d`.

```sh
gradle --no-daemon --max-workers=2 :shared:jvmTest \
  --tests 'com.andreyceilings.shared.navigation.*' \
  :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :desktopApp:compileKotlin
```

All 57 selected JVM tests across eight navigation classes ran with zero failures, errors or skips. Android application and debug instrumentation sources and Desktop Kotlin compiled. `:shared:compileCommonMainKotlinMetadata` passed separately. The diagnostic-only commit `c15f8601` also compiled and passed all 60 baseline navigation tests, including the three capture-policy tests retired with the renderer. The Linux Cloud host has no device, emulator or KVM for local connected tests and cannot run the iOS simulator.

The 57 CI policy tests, merge-base localization check, workflow YAML and embedded Bash syntax, reference scan and `git diff --check` passed. The existing impact classifier requests FULL for the changed build and workflow files. Exact-head remote QUICK and targeted Contract receipts belong in the PR verification record.

## Owner acceptance

After independent review, use an exact-source trusted signed APK on Xiaomi 12X and Redmi Pad 2 Pro. Record device, installed source and light/dark theme results.

- Switch rapidly between roots, including Calculator. Verify stable bars, scroll and ordinary Back.
- Open Objects → Project → Ceiling. Verify the actual parent and scroll on ordinary Back, then clean predictive cancellation, repeat and commit from both edges where supported.
- Exercise dirty exit, IME and modal dismissal priority. Verify quick measurement first-save return and linked calendar or Settings/Prices origin.
- Check restore and rapid reopen. Record external calendar availability if available.

Owner-authorized Android/CMP FULL, physical acceptance and integration have separate gates. The final API 30–latest and 16 KiB release matrix is outside N3.
