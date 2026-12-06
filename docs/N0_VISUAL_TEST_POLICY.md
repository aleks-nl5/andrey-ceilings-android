# N0 — functional acceptance and opt-in visual diagnostics

06.12.2026. Owner explicitly agreed to separate brittle frame assertions from required navigation safety tests, consistent with prior project minimum UI-test policy. This is a scope change to test evidence, not a production fix or blanket waiver.

## Exact evidence

- Runtime candidate ce5b82a277f53cc2d4aba2551451e4070a6922e8; isolated release APK #6 6b8ffe84d1cd1e2c1b4ce1c7f82988eee9fd577c [build](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47587000936) green. Owner accepted Shared Axis X; repeated slow same-edge hold/cancel/repeat/commit looked identical on API36 tablet. Short physical gesture ~1cm cannot establish exact platform progress; no proof of all frames or API35 equivalence.
- Pair #5 (70513821) passed 16/16 physical checks; tablet peak total PSS KiB 211357 vs 215406, final 208083 vs 202638; old repeated ~51% overhead not reproduced; residual frame-duration tail difference, uncertain cause. #6 changed only motion spec and tests; no new performance evidence.
- Contract #7 failed Nav3 marker continuity at commit (0.062745094 → 0.062745094); #8 failed already at second seek (start 1.0, x539, then 0.062745094/NaN). #9 same result at +32/48/64ms, first seek 0.9019608 x545. No new editor draw observer callback during second seek; reused layers may not redraw. No proven app-level alpha/z-order, capture or timing root cause. Baseline #9 separate SnapshotStateObserver multithreaded access and emulator color-buffer warning; causation not established. QUICK #525 green. See [PR evidence](https://github.com/aleks-nl5/andrey-ceilings-android/pull/201#issuecomment-7456005606).

## Required gate

Both Android variants run real Activity AppRoot ordinary Back across all four panels, project operation admission (artificial held token), dirty continue/discard, restored form and new same-key incarnation, stored measurement unchanged; Nav3 also actual synthetic Activity Back both edges, cancel and repeat on same live editor, no route/data change while seeking, approved commit, exact lifecycle disposal. Separate scene contract remains unchanged. Compose clock auto-advances; no marker/color or intermediate draw oracle. Existing JVM, SQLCipher, security, migration, FULL and cross-target dependency gates unchanged. Required instrumentation can still fail; classify and diagnose rather than suppress. No claim of quantitative animation parity.

## Opt-in diagnostic

Original full AppRoot visual scenario and first-pass header layout assertion retained in `app/src/n0VisualDiagnostic/kotlin/com/andreyceilings/app/Nav3AppRootVisualDiagnosticTest.kt`. Includes prior alpha, x-position, first/subsequent frames, parent layout, outgoing draw and repeat trace assertions without weakening. Explicit debug-only property; ordinary test source collection excludes it. With an attached API35 emulator and Gradle environment:

```sh
gradle --no-daemon -Pnav3N0Probe=true -Pn0VisualDiagnostics=true :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.andreyceilings.app.Nav3AppRootVisualDiagnosticTest --stacktrace
```

Not automatically run or compiled on ordinary CI; not claimed green. If useful later, invoke this opt-in command on an isolated runner, not production release. Physical visual checks and HUD remain separate. Promotion cleanup must decide fate of opt-in experiment; keep evidence. No FULL, merge, Ready or production enablement without owner approval.
