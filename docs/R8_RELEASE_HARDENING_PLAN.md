# G — Android R8 & release hardening

## P11B handoff (10.12.2026)

P11B accepted on ccb72c8d (physical 23/23, final OEM shortcut removal, QUICK #683 and both FULL green), PR #218 pending owner merge. R8 remains a separate later stage; branding #171 is next planned after actual P11B merge. No R8 configuration change or implementation authorization.

10.12.2026 — Owner approved roadmap inclusion and delegated placement. Planning only. Android-first Libellaro; R8 remains disabled until this stage is implemented and accepted.

## Placement

P11B → branding #171 → Firebase #174 integration and remaining functional stages (historical DB cleanup, reset/demo, App Lock, in-app Help) → **G: R8 & release hardening** → bounded #193 performance regression control → #191 final audit → final sequential signed APK Android API30–latest stable and actual 16 KiB matrix → owner-authorized stable release.

The order of the remaining functional stages is otherwise unchanged/unresolved as documented. R8 should follow the final dependency and package identity changes so that keep rules and mapping handling reflect actual release code; performance, security and compatibility evidence must refer to the optimized release candidate. Final external showcase media can use RC. Do not delay P11B, or require another full compatibility matrix solely to start G.

## Bounded implementation scope

- Audit the then-current Android Gradle plugin, R8 configuration, release vs debug/PERF/signing variants, dependency consumer rules, reflection/serialization, JNI/SQLCipher, WorkManager workers and manifest entry points, Firebase integration, PDF/fonts/resources, backup/restore and Baseline/Startup Profile packaging. Verify current official Android/Firebase guidance at implementation time.
- Enable Android release code shrinking/optimization/obfuscation and resource shrinking where compatible; use the supported optimized default and only narrow evidence-based keep rules. No blanket keep-all or warning suppression merely to obtain a successful build. Keep debug and non-production measurement semantics deliberate. No security bypass, custom obfuscation scheme or claim that obfuscation protects secrets.
- Verify release-only diagnostic tooling isolation; retain actionable production diagnostics and required recovery/admission checks. Remove only proven unused diagnostic code/resources. Preserve crash readability: securely retain per-release mapping with exact source/build identity; verify mapping upload/symbolication only if approved Firebase/Crashlytics configuration requires it, never expose private artifacts/keys or change signing identity.
- Compare matching pre/post release artifacts for size and bounded startup/runtime regression, using existing measurement tooling and the same workload/profile conditions where practical. Do not promise percentage gains. Use existing QUICK/FULL and targeted native signed-release checks; no new recurring workflow, excessive A/B matrix or test weakening. Review build warnings and dependency rules.
- On actual minified signed candidate prove install/update compatibility, startup/Navigation 3, drawing/calculation, quote/PDF/share, locale/resources, reminders and background backup, SQLCipher open/read/write/reopen, restore/recovery, App Lock and approved Firebase behavior. Test focus based on affected risks and reuse existing native tests; no full repeat of all unrelated UX checks. If R8 breaks behavior, diagnose and correct narrowly; stop if safe release cannot be established.
- Owner physical acceptance, final FULL and merge remain explicit. Final #193/#191 and release compatibility matrix are downstream evidence on the final optimized artifact, not proof inferred from G or older non-minified builds. Rebuild/retest affected evidence if subsequent changes alter the APK.

No implementation, new runner or release is authorized by this planning commit alone. G is one separate coherent release-hardening stage, not a new general performance redesign.
