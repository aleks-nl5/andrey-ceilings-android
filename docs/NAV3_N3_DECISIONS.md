# Libellaro — N3 owner-approved cleanup

06.12.2026. **6/6 decisions approved; implementation requires separate authorization after N2 merge.**

1. Remove legacy Android navigation and rollback only after inventory/dependency checks; preserve shared KMP logic and required Windows/iOS compatibility.
2. Targeted cleanup of obsolete motion, N0 experiments/diagnostics, unused components and duplication. Remove obsolete N0/N1/N2 identifiers from active code, reconcile tests and CI; preserve historical records. No unrelated refactor.
3. AppNavigationState remains the single authoritative navigation state; use standard Android Nav3 rendering and remove redundant intermediaries where safe. Preserve write/session/dirty/operation/IME/modal/restoration guards and exactly-once commands.
4. Prepare for future multi-pane Scenes without implementing Adaptive UI now or adding speculative abstractions.
5. Inventory old paths, QUICK and Android/CMP FULL, short targeted physical phone/tablet checks of main routes, predictive back, state and dirty guards. Extend only for confirmed risks; no artificial animation tests.
6. One owner-authorized Draft PR: assistant prepares inventory/contract, Codex implements, assistant independently reviews and checks evidence; owner performs physical acceptance and authorizes integration.

Preserve accepted motion: root Crossfade 300ms with stable chrome, ordinary nested Shared Axis X 24dp RTL/300ms, eligible predictive physical-edge 25% shift, scale .965, final 100ms fade and stock settle. Do not remove rollback until N2 integration and N3 safety evidence. No changes to code or CI in this planning checkpoint.
