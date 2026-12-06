# Card swipe direction lock — #203

06.12.2026. N0 merged in #201 at `79255131`. Independent follow-up before N1; no changes to navigation, animation duration (225 ms remains), version, schema or dependencies.

- Current shared card component used horizontal draggable without an explicit cross-axis ratio; this is a plausible contributor to reported accidental reveals, not a proven physical root cause.
- Candidate: common direction lock with platform touch slop, 1.7 horizontal/vertical displacement ratio, ambiguous gestures assigned to vertical scrolling, no consumption before admission, no reclassification. Pending gestures check ancestor consumption in Final. The one admitted pointer drives the existing offsets; another pointer or consumption cancels.
- Preserve tray sizes, 56% opening, 30% closing-existing rule, reversal tolerance, single-tray identity, confirmation and accessibility. One settle animation owner starts from displayed position. On cancelled gesture no new tray or action.
- Coverage: common direction-lock unit tests; actual pointer/scroll arbitration and perceived motion require CI and owner physical acceptance. Calendar period swipe is outside scope.
- Next: independent review, exact-head QUICK and appropriate scoped verification; owner tests phone/tablet deliberate swipes, rapid vertical/diagonal/curved scroll, open-tray dismissal, reversal, edge Back, cancellation and confirmations. Do not autonomously dispatch FULL or merge. N1 retains pending 300 ms transition change.

## Review checkpoint — QUICK #536

- Exact candidate `fd688760`: [QUICK #536](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47659087726) 5/5 SUCCESS. Android release and JVM tests, Windows and iOS compile jobs and receipt green. Inspection of actual Gradle command shows the selected common JVM test filters did **not** include CardSwipeDirectionLockTest or CardSwipeStateTest. New tests compiled but their execution was not established by that run.
- Follow-up adds both classes to existing selected common JVM test command; no test removed, no gesture/runtime changes. Require exact follow-up QUICK and actual execution evidence before physical acceptance. Static review of admission, consumption, terminal handling, single-tray identity and settle ownership found no additional confirmed defect in the bounded review; physical pointer arbitration, multi-touch/system cancellation and desktop input remain unproven. Do not equate unit direction classifier with real UI acceptance.
- Post-merge N0 main `79255131`: Objects Navigation Contract #5 SUCCESS; Android #1428 and CMP #1165 still running at inspection, no replacement dispatched.

## Owner acceptance — 06.12.2026

- Exact candidate `20297a3785a1a54d7d7a6c4f085ba00087a00761`: QUICK #537 5/5 SUCCESS; actual Gradle command includes both swipe test classes and shared JVM task completed successfully. Trusted signer #656 succeeded, linked to candidate SHA and FAST run #537. Owner reported APK working, ceiling forward/back preserved, and all six physical checks passed: fast vertical scroll, diagonal scroll, deliberate left/right swipe, scroll dismisses open tray, reversal closes, taps/action buttons unchanged. Device identities and installed SHA not explicitly supplied; no claim of separate multi-touch, edge cancellation or desktop physical acceptance. Ratio 1.7 accepted for tested usage. Static review found no other confirmed defects in scope. No further runtime change. Draft pending owner Ready authorization and merge.
