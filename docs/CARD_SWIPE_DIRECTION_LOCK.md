# Card swipe direction lock — #203

06.12.2026. N0 merged in #201 at `79255131`. Independent follow-up before N1; no changes to navigation, animation duration (225 ms remains), version, schema or dependencies.

- Current shared card component used horizontal draggable without an explicit cross-axis ratio; this is a plausible contributor to reported accidental reveals, not a proven physical root cause.
- Candidate: common direction lock with platform touch slop, 1.7 horizontal/vertical displacement ratio, ambiguous gestures assigned to vertical scrolling, no consumption before admission, no reclassification. Pending gestures check ancestor consumption in Final. The one admitted pointer drives the existing offsets; another pointer or consumption cancels.
- Preserve tray sizes, 56% opening, 30% closing-existing rule, reversal tolerance, single-tray identity, confirmation and accessibility. One settle animation owner starts from displayed position. On cancelled gesture no new tray or action.
- Coverage: common direction-lock unit tests; actual pointer/scroll arbitration and perceived motion require CI and owner physical acceptance. Calendar period swipe is outside scope.
- Next: independent review, exact-head QUICK and appropriate scoped verification; owner tests phone/tablet deliberate swipes, rapid vertical/diagonal/curved scroll, open-tray dismissal, reversal, edge Back, cancellation and confirmations. Do not autonomously dispatch FULL or merge. N1 retains pending 300 ms transition change.
