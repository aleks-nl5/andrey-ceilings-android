# Libellaro — Adaptive UI: owner-approved product decisions

**Current 09.12.2026:** owner authorized implementation #216 / Draft PR #217, then specified work without Codex. ChatGPT implements directly and performs a separate review pass; owner accepts Android and merges. Only executor changed; all 19 decisions and other guards remain binding. Historical planning-only statements below are superseded by this authorization.

Date: 06.12.2026. **19/19 decisions agreed. Planning only; no runtime implementation authorized yet.**
Dependency: N1 integration, N2 route parity, N3 verification/cleanup; proposed separate Startup & Performance stage requires explicit scope approval. Adaptive UI remains an independent later product phase, not a reason to expand N2 or delay accepted N1. This document supersedes older tentative Adaptive UI descriptions where inconsistent.

## Platform priority (owner clarification)

**Android-first.** Android smartphones are the primary product; Android tablets are the primary adaptive target. Support Android touch, mouse and keyboard without assuming that input type equals OS or display width. Preserve KMP/CMP common-code portability, Windows compilation/integration-test compilation and iOS compilation under current CI. Windows/iOS platform-specific UX and physical acceptance are later work, not blockers to Android Adaptive UI acceptance. Do not add platform abstraction layers, dependencies or UI variants solely for hypothetical future desktop/iOS needs. Keep existing compatibility and security contracts; use supported stock APIs, with simple fallbacks where necessary.

## Agreed decisions

| ID | Owner choice | Binding product direction |
|---|---|---|
| 01 | C | Global navigation: bottom bar for compact windows, compact icon rail for medium, expanded labeled side navigation for wide windows. Based on available window dimensions rather than device model. |
| 02 | C | Objects: list–detail; list left, selected object information and ceilings right when space permits. Compact keeps sequential navigation. |
| 03 | C | Ceiling editor: adaptive canvas workspace, compact tool controls and collapsible parameter side pane. Preserve familiar compact touch interaction. |
| 04 | C | Calendar: adaptive planner with month/week/day modes and collapsible side pane showing selected day's work and event details. Retain compact workflow. |
| 05 | C | Dashboard: adaptive cards of useful different widths, calendar/upcoming work priority, preserve existing customization. Do not invent unrelated data widgets just to fill space. |
| 06 | C reversed | Calculator: **fixed/continuously visible calculation result LEFT, input fields RIGHT** (canvas illustrations were schematic); result updates as values change. Existing compact single-column workflow unchanged. |
| 07 | C | Settings: category list left and selected category content right; compact sequential navigation. |
| 08 | C | Price catalog: category tree + responsive cards/table. On wide windows table displays name, units, price; compact retains existing cards. Existing business semantics unchanged. |
| 09 | C | Adaptive dialogs/forms: short confirmations remain centered dialogs; large create/edit forms use side pane or separate screen depending on space and existing route semantics. Keep dirty/write/Back/IME/focus safeguards. |
| 10 | C | User-resizable pane widths, saved independently per section, bounded by comfortable minimum widths and current window, reset to defaults. |
| 11 | C | Seamless re-layout preserves route/selection, unsaved edits, scroll, canvas zoom/pan, selected tool and open panels where space permits. |
| 12 | C | Mouse/keyboard: context menu and hover/tooltips where useful, focus navigation, common shortcuts and editor commands, wheel zoom, middle-button pan, context menu alternatives to card swipes, shortcut reference. Touch unchanged. Android attached peripherals are in scope; desktop-specific polish later. |
| 13 | C | Shared adaptive Libellaro Motion System: consistent tokens, responsive pane motion, system reduced-motion preference, interruptible/reversible effects, stock Compose/Nav3 preferred. Preserve accepted N1 navigation motion unless owner separately approves change. |
| 14 | C | Appearance & personalization density options: Auto (default), Comfortable, Compact. Auto considers space/input without degrading touch targets/readability. |
| 15 | C | Local workspace configuration: per-section widths, collapsed/expanded panes, calendar mode, side navigation state, density; adapt to current size; reset defaults. No change to start destination rules or business data persistence. |
| 16 | C | Stock foundation with selective customization: Material 3 Adaptive, CMP, Nav3 Scenes where supported; reuse Libellaro components. No custom UI framework. |
| 17 | C constrained | Practical accessibility without excessive complexity: standard semantics, readable scalable text, contrast, keyboard focus, basic screen-reader support, alternatives to gestures, meaningful non-color-only indicators. Short representative checks. No bespoke full screen-reader CAD workflow or exhaustive specialized tests without demonstrated need. Do not ignore critical accessibility defects. |
| 18 | A | **One implementation stage, one Draft PR**, logical reviewable commits, no mandatory per-screen PR/physical acceptance cycles. Codex implements; assistant independent review; owner Android acceptance and merge. |
| 19 | B modified | Practical comprehensive acceptance **without physical Windows testing**: Android phone/tablet, portrait/landscape, window resizing/split-screen, light/dark, state and draft preservation, touch and available attached mouse/keyboard, short accessibility smoke, QUICK + final authorized FULL and independent review. Windows/iOS compile via existing CI. Full API/release matrix remains separate. |

Owner decisions use Ukrainian А/Б/В; C denotes В above. Decision 06 direction, 17 bounded accessibility, 18 single package, 19 Android-only physical acceptance, and Android-first clarification override earlier assistant proposals.

## Implementation guardrails

- Determine window size from usable bounds, not hardware identity. Validate stock window-size classes and actual pane minimums before implementation. Exact breakpoints, pane ratios, widths, calendar grid details, rail styling, shortcuts, density tokens and modal sizes are not approved numerical specs. Use existing theme and conventions; choose conservative stock defaults and document decisions. No need for another lengthy questionnaire unless a consequential product tradeoff emerges.
- One authoritative navigation state and one active editing/write owner. Additional visible panes must not duplicate subscriptions, commands, dialogs, focus owners or database mutations. Preserve guards, route identity, saved state and cancellation/re-entry/session reset. Resizing changes representation, not business data or editor incarnation. Never silently discard a draft or make an inactive pane writable.
- Keep Android compact layouts familiar; prefer progressive disclosure rather than more controls. Use common UI state and component reuse. Workspace configuration is device-local UI preferences; no new DB schema/sync/cloud authority without separate approval. Respect localization, RTL, font scale, themes and system motion settings.
- Accepted N1 motion reference: peer Crossfade 300ms with stable global chrome; ordinary nested 24dp RTL Shared Axis 300ms; eligible predictive Back follows physical edge, 25% viewport-width shift, target scale 0.965, late fade, stock NavDisplay seek/settle, live parent. Dynamic corner rounding deferred. Do not treat old Settings bitmap behavior as design target.
- Suggested internal implementation order within the ONE PR (not separate packages): shared adaptive shell/state and motion tokens → registry, settings, price, dashboard/calendar/calculator → editor and input → integration/cleanup. Each commit coherent, CI focused on changed logic; no parallel edits to N1/N2/N3. Calendar week/day modes and input functionality are product scope, not permission to redesign persistence or domain models.
- Tests should prioritize deterministic width/ownership/state/guard rules and functional contracts. Reuse existing CI and tests; no fragile frame timing, pixel-perfect snapshots or blanket exhaustive UI matrix. Verify representative transitions between compact/wide including draft, selection, zoom/pan, focus and pane restore. Physical Android phone/tablet is required; Windows/iOS physical work deferred. No blanket dismissal of data loss, security, crash, broken primary workflows or critical accessibility defects. Minor uncommon polish may be documented for later if owner agrees.
- No autonomous FULL, Ready, merge, issue closure or implementation before owner authorization. No version, DB or dependency change by default. Dependency/API verification is part of future implementation preparation. Android-first and risk-based acceptance are non-negotiable.

## N1 parallel-planning checkpoint

N1 #206 remains Draft at `82f1e22d8666b8fec0412ff233f52e96ee4651dc`. Owner physical acceptance 20/20 for 08d083fe on Xiaomi 12X and Redmi Pad 2 Pro; focused predictive refinement 21b132e8 accepted, QUICK #545/signature #671 verified. Android FULL #1430 on 818ab4d3 failed common metadata compile; two CancellationException calls corrected at 82f1e22d. Android FULL #1431 (47687154766) verified 3/3 SUCCESS, common metadata compiled, Android instrumentation passed on first AVD. CMP FULL #1168 (47687184031) latest observed pending; older #1167 is different source and cannot satisfy new gate. QUICK #547 cancelled, not PASS. No exact-head CMP success claimed; no N1 merge inferred.

This planning checkpoint is intentionally on an isolated docs branch so N1 exact-source verification is not invalidated. Integrate the planning documentation with main after N1 merge, reconciling any newer checkpoints. No separate Adaptive UI implementation branch/PR yet.

## 09.12.2026 — next-stage confirmed UI defects

Startup & Performance A–F physically accepted, final CI evidence in [closure](STARTUP_PERFORMANCE_CLOSURE.md). Owner requests prepare #215 for merge and proceed after actual merge without waiting for post-merge FULL. Adaptive UI remains separate, 19 agreed decisions unchanged, no implementation authorization implied by closure.

Additional owner-reported fixes to include in the next Adaptive UI package ([PR comment](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215#issuecomment-7548531669)):
- Individual estimate read-only UI: one localized percent symbol only (e.g. 6.6% %, corrected to 6.6%). Verify embedded workspace and saved/registry preview, fractional/zero discounts, supported UA/EN locales.
- Consolidated estimate read-only preview: hide whole discount information row when the stored discount is zero, including zero amount and information icon. Preserve nonzero discount and final amount; editable mode must still permit setting a discount.
- Check mid-word wrapping of Amount due caption in compact and wide layouts (assistant-observed polish check, not a separate owner decision).

Presentation only; no changes to calculation, frozen history, persistence or PDF. Verify both themes, compact/wide and current/historical revisions as appropriate. Do not expand #215 runtime.



## Owner physical acceptance corrections — 09.12.2026

APK #842: 7 passed, 7 defective, 1 not verified. Owner directs stable side system insets in phone landscape; reliable rail width toggle (not dashboard scroll), width based on longest label word; resize affordances centered on pane boundaries; Objects default width +1/3 within bounds, smaller gap, clear selected project on Clients, no intermediate stretch when opening editor; Settings stable category pane and Back/title in detail; same local Back/title rule for other split layouts; wider Calendar agenda, create event/installation in end-side form; no extra editor collapse button, explicit fullscreen with right tools/side overlay on landscape, portrait unchanged, tab spacing; consistent quote visual surfaces and Back placement. Price category-management button explicitly retained. Keep accepted ownership/dirty rules, compact UI and business/DB/PDF invariants. Owner authorizes version 0.6.9. One F correction batch, no new stage. Numerical 427/400dp defaults selected by implementer and clamped; modal side form uses existing protected editor. Exact visual outcomes still require owner reacceptance.


Owner refinement after 0.6.9 first candidate: Clients must retain identical left width as Objects, blank right until selection, then reuse the existing client read card in the detail pane. View Calendar events in the right-side presentation too. In horizontal fullscreen keep Contour and Elements only, avoid zoom overlap. Center PDF sheet horizontally on all devices without changing PDF output. Preserve smooth Settings category and child transitions and actual prior viewport during editor entry/exit (video 328–331). No new package or version bump.


Owner acceptance update: previous reported adaptive defects confirmed resolved and smooth on tested devices after QUICK #667 candidate; only Settings subgroup flash remains. All already-mounted Settings pages should finish their visual retirement without expanding preview/command authority. Keep 300ms motion and existing guard behavior. Final focused subgroup recheck after automatic QUICK, no repeat whole physical matrix merely for this correction.

## F — final focused owner acceptance (09.12.2026)

09.12.2026 — Owner reports successful focused APK retest after the final Settings subgroup retirement correction; no remaining reported flash or other defect in the accepted scope. Runtime candidate `e4d2b6aa80bf26cba46ce4116913eb63dc80276d`; [QUICK #668](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48419602657) completed SUCCESS on that exact SHA. Owner did not supply the final APK build number or separate per-device matrix, so no additional coverage is inferred. F bounded physical acceptance complete; no repeat of previously accepted physical checks. Mouse/physical keyboard and complete predictive Back coverage remain unconfirmed; mouse-only Auto density and additional large-form adaptation remain documented limitations. Separate self-review, not independent second-agent review. Final FULL (Android/CMP) awaits explicit owner authorization; PR #217 remains Draft, mergeable at inspection, owner alone marks Ready/merges. No runtime, DB, PDF, version or CI policy changes in this documentation checkpoint.
