# N1 — shared navigation foundation (#205)

06.12.2026. Base main `1932adb6cbf14a3da064b4d3da0d374e9399c826` (owner merged #204; swipe acceptance 6/6). Version 0.6.7; DB v31/floor v27. N0 accepted, HUD excluded.

## First increment — motion
- Move the accepted Objects Shared Axis transform into common navigation motion policy; 225 → 300 ms, unchanged 24dp RTL-aware offset, fade, no scaling, matching forward/pop/predictive spec. System-driven finger progress and dispatcher/guard ownership untouched.
- Update stale comment only in optional frame diagnostic, no new frame assertions. CI and physical acceptance pending. This is not completion of N1.

## Initial N1 audit and design
- Current AppRoot renders root content under a single route-slot saveable provider. Canonical Objects scene separately supplies parentChrome with header/bottom bar; non-Nav3 paths render chrome outside the route. Wrapping the current whole content in Crossfade would animate duplicate chrome and risk concurrent write/command/effect owners. First establish stable root chrome and explicit entry ownership, then apply approved peer 300ms Crossfade to content only. Preserve existing layout, scroll, dirty guards and single-session ownership. Do not mount live editors twice or use a screenshot as editable state.
- Nav3ObjectsScene uses typed keys projected from AppNavigationState, saveable decorator and single-pane scene; it explicitly guards preview/outgoing entries and same-key reopen generation. Preserve these semantics when generalizing. Audit every concurrent effect/subscription for N2; prepare multi-pane-compatible identities without actual multi-pane product UI.
- Preserve current modal visuals and dismissal/IME/Back priority; general modal motion and sizing deferred to Adaptive UI.
- Cold start: MainActivity opens DB on IO; AppRoot explicitly blocks safe navigation while databaseOpening. Audit readiness split, never permit writes or null-session editors, preserve restore/session/dirty gates. Startup & Performance proposal requires explicit scope approval; no DB/cache changes here.
- N2 one package/PR, N3 verification and cleanup. No dependencies/schema/version changes. Required exact-head QUICK, functional contract as appropriate, owner APK acceptance. No autonomous FULL, Ready or merge.

## Second increment — reusable entry ownership (06.12.2026)
- QUICK #540 (https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47665412516) completed 5/5 SUCCESS on exact `252f34a3340ea5b0455cbda4fbe10f8d5d17fd08`; 300ms motion physical acceptance still pending.
- Extract the already-used single-pane role classification, generation check and nonforeground visual input boundary into NavigationEntryOwnership.kt. Existing Objects host delegates to it; no change to scene selection, project write gate, visual dispatcher, saved-state decorators or key identity. Existing Objects role alias deliberately retained until N2 call-site migration. No claim that focus/semantics/pointer boundary alone stops effects or modal windows. Explicit effect/admission guards still required; lifecycle and stable chrome integration remain pending.
- Add deterministic shared policy coverage to existing Nav3ObjectsSceneTest; QUICK selects that class plus Nav3PreviewAttemptTest (previously compiled but not selected by this workflow's filtered task). No new workflow or frame-based tests, no FULL dispatch. New exact-head CI pending.

## N1 implementation for #205

The starting head of Draft PR #206 was `7cc3e0c7`. QUICK #541 passed on the code baseline `e412387a`. The branch adds peer motion and registry admission to the shared foundation. [Baseline QUICK](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47667772584)

### Route and effect ownership

| Area | Ownership and lifetime |
| --- | --- |
| `MainActivity.kt`, `MainNavigationSession.kt`, `AppRoot.kt` | Activity retains and restores a route snapshot before rendering. `AppNavigationState.kt` owns the route and Back calculation. AppRoot owns navigation admission, session-scoped route slots, project operation revision, modal priority and system Back. Approved changes advance the Nav3 route generation. DB replacement clears saved route-slot content and invalidates callbacks tied to the old DB. |
| `AndroidObjectsNavigation.kt`, `Nav3ObjectsScene.kt`, `NavigationEntryOwnership.kt` | The adapter projects the canonical Objects → Project → Ceiling path into stable typed keys. Stock `rememberSceneState` supplies the back-stack-aware lifecycle decorator in both installed UI artifacts (AndroidX 1.2.2 and CMP Desktop 1.2.0), alongside the explicit stock saveable-state decorator for route entries. Back-stack membership alone still permits lifecycle activity, so foreground checks and generation checks remain mandatory. A retained ceiling key gets a new editor incarnation on rapid reopen. |
| `Nav3ObjectsPreviewBridge.kt` and AppRoot Back | The Activity keeps the sole system handler. The isolated dispatcher drives the stock NavDisplay seek and settle. Gesture admission checks route, session, lifecycle, IME, overlays, project writes and the loaded clean parent. Dropped or invalidated previews and ordinary guarded Back use the existing paths. A disposed bridge invalidates outstanding callbacks. Rollback still selects the legacy Objects host. |
| `ObjectsClientsHost.kt`, `ObjectsClientsScreen.kt`, `ObjectsClientsDialogs.kt`, `ProjectDetailsScreen.kt` | The Android host collects registry rows once. Both registry and project visuals read that owner. The project keeps its scoped data and write admission. The registry remains mounted when a one-shot search, client or quick-create command passes through the legacy content path. Commands check the originating route and generation before applying. Registry modal writes validate route and dialog identity before acquiring the existing operation token and hold it through completion. Dialog windows keep their Back and dismissal behavior, including the busy guard in the nested client dialog. |
| `MeasurementEditScreen.kt` and measurement/quote stores | Only the foreground editor starts load, observes edit/point/pricing flows, installs the exit guard, reconciles, consumes save/exit receipts or owns dialogs and IME. The supported outgoing visuals are read-only for the bound generation. Preview never becomes permission to mutate a draft, consume work or admit a write. Transactions already admitted retain their existing coroutine and receipt lifetimes. |
| `desktopApp/.../Main.kt` | The encrypted Desktop host owns its own route slots, live observers and session disposal. It exposes a smaller route set, uses the legacy Objects path and keeps its current transitions. Shared route classification, motion policy and entry ownership are available independently of Android's hardware drawing adapter. |

### Motion and chrome

- `NavigationMotion.kt` classifies Dashboard, Objects, Calendar, Calculator and Settings roots by authoritative route fields while preserving their Back history. Settings subpages, quick-create commands, linked returns and nested editors bypass the peer transition. Canonical nested Objects continues with 300 ms Shared Axis X, 24 dp RTL-aware translation and fade, including ordinary Back and the stock predictive settle.
- `PeerSectionMotion.kt` records only the live body in an Android hardware display list. A second layer holds the previous body for the 300 ms opacity blend, with no translation or scale. The retiring body exposes no Compose effects, subscriptions, focus, semantics or callbacks. The renderer composes the active destination once, reads back no bitmap and drops older layers on settle or session invalidation. An interruption uses the last drawn live body. A missing frame, mismatched viewport, software rendering or a blocked/overlay/IME state uses the direct route change.
- `AppRoot.kt` renders global chrome outside the peer bodies, including the Objects registry. The Objects project retains its scene-owned chrome during the eligible ceiling preview. `SettingsScreen.kt` keeps its own scaffold header and version overlay outside the body blend. Existing list scroll and FAB layout stay with their screen. The legacy Settings predictive preview rejects a mixed peer frame as a capture source.

### Cold-start admission audit

`MainActivity` displays the restored route while cache maintenance, storage preflight and SQLCipher opening run inside `Dispatchers.IO`. Once the driver opens, cold notification processing can also hold the opening flag before it is cleared. `AppRoot.updateNavigation`, `navigateTo`, `openNested` and `canGoBack` explicitly refuse input during that interval. AppRoot shows Dashboard/Prices in their existing loading modes and gates other restored routes before mounting DB-dependent editors. Switching dispatchers alone cannot remove the visible input block.

| State | Safe candidate for a separately approved follow-up | Still gated |
| --- | --- | --- |
| Opening / restore of the route snapshot | Shell and UI-only preferences, plus a loading surface for a selected section if it can be modeled without discarding the restored destination | DB queries, editors, external commands and writes |
| Failed opening | Existing failure/recovery information and UI-only actions | Queries, editors and writes until a session opens successfully |
| Ready | Existing navigation and per-route readiness/operation checks | Writes without a current session and token, dirty/IME/modal exits |
| Backup restore / DB replacement | Restore progress and existing recovery UI | Navigation and new session-bound work until the replacement is published and retired state is invalidated |

Startup behavior is unchanged in this PR. A bounded follow-up can measure first safe input and split DB open, notification dispatch and advisory cache maintenance while preserving schema, encryption, key and recovery checks.

### Signed APK acceptance

- On a phone and tablet, switch among the five roots in light and dark. Include quick repeated selections, opening Settings from two sections and returning to each. Check stable chrome, no FAB flash and existing scrolling behavior.
- Run Objects → Project → Ceiling forward and ordinary Back. On a device with predictive progress, start from both edges, cancel, repeat and commit. Check the original parent, no extra editor/read work, and one pop. Include toolbar or three-button Back as fallback.
- Reopen the same ceiling rapidly, rotate with a draft and with a scrolled list, and check one current editor plus restored state. Check dirty exit, in-flight saves, IME and dialog dismissal before the underlying route changes. Open New Project and dismiss it once.

Independent review and the owner's signed APK smoke are pending. The visual transition still needs physical phone/tablet evidence, including hardware layer retention across rapid switches. The existing Objects instrumentation covers functional Back and operation admission without frame-timing assertions.

### Local verification

The runtime tree at `0232c771` passed the following Gradle 9.7.0 / JDK 21 check. The JVM XML reports 29 tests executed across the three selected classes, with zero failures, errors or skips. Android application and instrumentation sources and Desktop Kotlin compiled. The Cloud machine had no connected Android device or KVM for local instrumentation.

```sh
gradle --no-daemon :shared:jvmTest --tests '*Nav3ObjectsSceneTest' \
  --tests '*Nav3PreviewAttemptTest' --tests '*AppNavigationStateTest' \
  :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin :desktopApp:compileKotlin
```

## Independent review remediation (06.12.2026)
- Base reviewed `c8f49c8c841adbfddd5218bba1301a4761f36207`: QUICK #543 5/5, Contract #7 4/4 (nine actual Android instrumentation tests across nav3/rollback/baseline verified), signed candidate #665 source verified. P2.1: retained registry scroll/FAB/tap callbacks now use the authoritative route/generation and host/store identity even when canonical Nav3 scene is absent. New incarnation gets a new channel/connection and idle FAB reveal; old callbacks still fail ownership. No new delay. P3.2: production modal admission uses synchronous guarded acquisition and a shared suspend helper holding the token until completion/failure/cancellation. Added deterministic tests for noncanonical A→B→A ownership and a suspended failing write, overlap and stale release. These are policy tests, not a physical end-to-end write proof.
- P3.1: retain single live composition and Android hardware display-list approach (no bitmap readback, duplicate composables or changes to gesture physics). Capturing an up-to-date outgoing body requires recording when live draw is invalidated; removing that recording without an alternative would lose the correct final scroll/viewport. No measured regression identified, no speculative renderer rewrite. Verify normal scroll and peer transitions, rapid A→B→C/A, theme/resize/background, no ghost/blank frame or excess cost on signed phone/tablet APK. If regression observed, compare with accepted N0 using focused trace/memory evidence; do not claim a performance fix from CI. FULL and physical acceptance not executed here. New exact-head CI pending.

## Owner acceptance of N1 base and separate predictive refinement (06.12.2026)
- Owner reports **20/20 PASS** on Xiaomi 12X and Redmi Pad 2 Pro for candidate `08d083fe9c087181fcd3b508c26b64692a55e7d5`, QUICK #544 success (47674198543). Passed peer Crossfade including rapid switching, stable chrome/FAB, both themes, ordinary nested transitions, both-edge predictive commit/cancel, rapid reopen, legacy registry search/scroll/FAB, swipe, single creation and guarded write, dirty/IME/dialog, qualitative 5–10 min stability, background and rotation. No quantitative memory or timing proof claimed. This acceptance is for the prior candidate only.
- Owner observed that 24dp predictive movement is barely visible, especially on tablet, and approved separate predictive visual refinement. Ordinary 24dp Shared Axis / 300ms and peer Crossfade unchanged. New stock predictive spec uses physical swipe edge, 25% of current body width, 0.965 target scale and late fade (last 100ms of 300ms transform) to avoid disappearing abruptly on commit. Actual parent scene remains live/read-only; seek/cancel/settle stay in NavDisplay and existing completion bridge uses same spec. No bitmap or parallel animation clock introduced. Up-to-20dp dynamic corner rounding is deferred: not part of stock ContentTransform; do not independently animate corners across seek/cancel/commit without verified public integration. This is a candidate, not final visual acceptance. Legacy Settings mechanism remains until N2; do not broaden eligibility or weaken guards.
- Added deterministic viewport/edge/fallback direction test to already selected Nav3ObjectsSceneTest. Verify exact-head QUICK and existing contract; focused physical retest only: phone/tablet both edges, hold/cancel/commit, dirty guard, ordinary Back unchanged, rapid reopen. No need to repeat the accepted 20-item suite unless a regression appears. No autonomous FULL/Ready/merge.
