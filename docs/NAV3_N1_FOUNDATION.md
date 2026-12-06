# N1 — shared navigation foundation (#205)

06.12.2026. Base main `1932adb6cbf14a3da064b4d3da0d374e9399c826` (owner merged #204; swipe acceptance 6/6). Version 0.6.7; DB v31/floor v27. N0 accepted, HUD excluded.

## First increment — motion
- Move the accepted Objects Shared Axis transform into common navigation motion policy; 225 → 300 ms, unchanged 24dp RTL-aware offset, fade, no scaling, matching forward/pop/predictive spec. System-driven finger progress and dispatcher/guard ownership untouched.
- Update stale comment only in optional frame diagnostic, no new frame assertions. CI and physical acceptance pending. This is not completion of N1.

## Remaining N1 audit and design
- Current AppRoot renders root content under a single route-slot saveable provider. Canonical Objects scene separately supplies parentChrome with header/bottom bar; non-Nav3 paths render chrome outside the route. Wrapping the current whole content in Crossfade would animate duplicate chrome and risk concurrent write/command/effect owners. First establish stable root chrome and explicit entry ownership, then apply approved peer 300ms Crossfade to content only. Preserve existing layout, scroll, dirty guards and single-session ownership. Do not mount live editors twice or use a screenshot as editable state.
- Nav3ObjectsScene uses typed keys projected from AppNavigationState, saveable decorator and single-pane scene; it explicitly guards preview/outgoing entries and same-key reopen generation. Preserve these semantics when generalizing. Audit every concurrent effect/subscription for N2; prepare multi-pane-compatible identities without actual multi-pane product UI.
- Preserve current modal visuals and dismissal/IME/Back priority; general modal motion and sizing deferred to Adaptive UI.
- Cold start: MainActivity opens DB on IO; AppRoot explicitly blocks safe navigation while databaseOpening. Audit readiness split, never permit writes or null-session editors, preserve restore/session/dirty gates. Startup & Performance proposal requires explicit scope approval; no DB/cache changes here.
- N2 one package/PR, N3 verification and cleanup. No dependencies/schema/version changes. Required exact-head QUICK, functional contract as appropriate, owner APK acceptance. No autonomous FULL, Ready or merge.

## Second increment — reusable entry ownership (06.12.2026)
- QUICK #540 (https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47665412516) completed 5/5 SUCCESS on exact `252f34a3340ea5b0455cbda4fbe10f8d5d17fd08`; 300ms motion physical acceptance still pending.
- Extract the already-used single-pane role classification, generation check and nonforeground visual input boundary into NavigationEntryOwnership.kt. Existing Objects host delegates to it; no change to scene selection, project write gate, visual dispatcher, saved-state decorators or key identity. Existing Objects role alias deliberately retained until N2 call-site migration. No claim that focus/semantics/pointer boundary alone stops effects or modal windows. Explicit effect/admission guards still required; lifecycle and stable chrome integration remain pending.
- Add deterministic shared policy coverage to existing Nav3ObjectsSceneTest; QUICK selects that class plus Nav3PreviewAttemptTest (previously compiled but not selected by this workflow's filtered task). No new workflow or frame-based tests, no FULL dispatch. New exact-head CI pending.
