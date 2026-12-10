# Libellaro — Security, Quality & Release Readiness Audit

## CURRENT — P11B acceptance is not final security audit (10.12.2026)

P11B owner physical 23/23 and final OEM-button removal; exact runtime ccb72c8d QUICK #683, Android FULL #1449 and CMP FULL #1187 SUCCESS, bounded self-review complete. This is functional stabilization evidence, not completion of #191 security/quality/dependency/license/SBOM or release audit. No scanners or expanded audit authorized. Preserve final R8/RC sequencing. PR #218 pending owner merge.

## CURRENT — G: R8 roadmap placement approved (10.12.2026)

10.12.2026 — Owner approved adding R8 to the roadmap and delegated sequencing. Schedule separate G — Android R8 & release hardening after all APK-changing functional stages (P11B, branding, Firebase/distribution integration, final historical DB cleanup, reset/demo, App Lock and in-app Help), before bounded #193 performance control, #191 final security/quality audit and the sequential final signed APK API30–latest/16 KiB matrix. External showcase assets may be finalized against RC. Do not mix G with P11B or implement it now; begin with a dependency/reflection/JNI and build/signing audit when reached. See R8_RELEASE_HARDENING_PLAN.md for scope and acceptance. Earlier statements that G is unapproved are superseded for roadmap inclusion; implementation remains a separate stage with owner-controlled final checks/merge. No runtime, Gradle, CI, schema, version or release changes in this planning checkpoint.

## CURRENT — additional owner decisions (06.12.2026)

**5/5 final audit decisions + 1 post-release support decision approved.** Existing SQ0–SQ6 risk model, candidate tools, privacy and approval constraints remain; no scanners or implementation authorized by this checkpoint.

1. Bounded comprehensive Android-first audit: architecture, code quality, security/privacy, DB/crypto/integrity, backup/restore, measured performance/resources, dependencies/licenses, test relevance and release readiness. Existing Windows/iOS shared compatibility only, no native physical acceptance gate.
2. P0/P1 mandatory fix; P2 assess real impact and remediation risk, residual P2 explicitly approved by owner; P3 fix if simple/safe otherwise document; P4 recommendation nonblocking. Avoid speculative rewrites. Existing known security/data/financial blockers remain binding.
3. Two independent passes by assistant and Codex under existing private-code/security constraints; deduplicate and substantiate findings, Codex implements agreed fixes, assistant reviews independently. Consolidate report in SECURITY_QUALITY_AUDIT.md with evidence and residual risks, retaining this planning record. After fixes re-audit changed components and related risks, not whole audit every time.
4. Review tests/CI: remove obsolete/duplicate/unjustified checks, align with actual code, fix flaky root causes, add critical business/security/integrity regressions, optimize QUICK/FULL. No arbitrary coverage target or endless UI tests. CI modifications require separate implementation approval.
5. Release gates: no unresolved P0/P1, owner-approved P2 risks, successful exact-source Android/CMP FULL, physical acceptance, sequential Android API30–latest stable at release on same signed APK if unchanged (incl 16KiB runtime/native alignment), verified backup/restore/encryption/update, successful closed testing, owner final decision. Renew affected evidence if APK changes. No delay for cosmetic or purely theoretical improvements.

Post-release (1/1): first stabilize Android, fix confirmed issues, monitor stability/performance/data integrity using approved privacy-conscious means, prioritize real installer needs, maintain backup and forward DB migration compatibility; full iOS/Windows adaptation after stable Android.

Before final #191 audit: complete functional stages, final historical DB cleanup with first published stable schema floor, reset/demo and App Lock; #193 later bounded performance control only (main optimization in Startup & Performance). Exact sequence of the new data/lock stages remains to be resolved before execution. Release channel selected separately. This planning text does not claim audit, beta or release completed.

Дата: 29.11.2026. Статус: **погоджено планування**, не запуск чи інтеграцію сканерів. [Issue #191](https://github.com/aleks-nl5/andrey-ceilings-android/issues/191), дочірня задача Android-first release roadmap [#138](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138). Методологічний орієнтир: [Deye Village Security & Quality Audit v2](https://github.com/aleks-nl5/Deye-Village/blob/staging/network-api33-evidence/docs/SECURITY_QUALITY_AUDIT_V2.md); не копіювати Go/network-specific scope, тарифи чи неперевірені висновки.

## 1. Вихідний стан і ціль

Libellaro — Android-first KMP/CMP, локальна SQLCipher БД, Android Keystore, WAL, переносні password-protected .stpb, SAF, PDF, календар і native інтеграції. Planning baseline main `a0698275a95cc342bdc50c646bbaade8123e4f86`, schema v26; #189 merged, Android FULL #1401 / CMP FULL #1138 SUCCESS на цьому SHA. Це історична planning baseline, не release candidate. P8A #190 у розробці, P8B #177/#114 — заплановано; аудитувати профіль/issuer snapshots/зображення/номерний конструктор після реалізації. Firebase #174, branding #171, автономний CMP калькулятор #139 та інші release scope за #138 і рішеннями власника. Не додавати в release scope відкладені продуктові Windows/iOS hosts #42 чи team sync #123.

Поточні workflows у main: android-debug-apk.yml, cmp-kmp-platforms.yml, draft-impact-feedback.yml, pr-sign-release.yml, cleanup-actions-history.yml. Чинні QUICK/FULL, scoped CI receipts, exact-source proof, Android SQLCipher/backup/restore, shared Windows/iOS compile/integration та APK signing — основа, яку доповнюємо. Історичні докази: docs/CI_134_SCOPED_COVERAGE.md, docs/PR29_RELEASE_READINESS.md, docs/architecture, P5B_DEEP_AUDIT_2026-11-23.md, P5D_TECHNICAL_AUDIT.md, P7B_IMPLEMENTATION.md. Не стверджувати наявність або повноту SAST/SCA/SBOM, APK audit, vulnerability scans чи pentest без інвентаризації. SQ0 перевірить фактичні checks, версії, coverage, artifacts, прогалини та залишки Android-only UI. Не повертати видалений Go тільки для аудиту.

Ціль — встановити перевірювані докази безпеки, якості та готовності саме фінального Android RC, не обіцянка абсолютної безпеки. Відомі реліз-блокери виправляти під час поточної розробки; інвентаризацію можна підготувати раніше, повний аудит — після завершення обов'язкових функцій і фіксації RC.

## 2. Засоби (кандидати; не встановлено)

| Інструмент | Призначення / умова |
|---|---|
| Gitleaks | Секрети в tracked code, Git history, CI/logs/artifacts; redacted output, при витоку ротація ключа, не лише видалення рядка. |
| Semgrep CE | Kotlin/Java та інші підтримувані мови, rule-based SAST, local runner без login/cloud/telemetry, перевірити coverage й ліцензії правил. |
| Android Lint, Detekt | Android/API/resources/manifest, Kotlin quality/coroutines, commonMain та native source sets за реальною підтримкою toolchain; type resolution окремо. |
| OSV-Scanner / OSV API | Gradle/Maven прямі й транзитивні resolved dependencies, build/test/tooling і native components з окремою ідентифікацією; не покладатися лише на version catalog. |
| actionlint, zizmor, ShellCheck, Bandit | Workflows, untrusted inputs, minimal permissions, injection, shell/Python scripts, third-party actions provenance. Лише на фактично наявних мовах/скриптах. |
| CycloneDX Gradle, Syft (якщо потрібен) | SBOM build/test/tooling окремо від shipped APK; звірити resolved artifacts, AAR/JNI/.so, runtime version та license/NOTICE. |
| MobSF Static, native ELF/APK checks | На disposable private runner без публічного upload: manifest, exported components, permission/storage/network flags, bundled resources/native libs, 16 KiB ELF/ZIP alignment, signature, release configuration. Перевірити storage/time limits. |
| Focused KMP/JVM + Android harness | Детерміновані regression/property/fuzz, concurrency, synthetic malformed .stpb/PDF/image/geometry fixtures, bounded resource limits, фізичний Android acceptance. |

Перед впровадженням перевірити актуальні upstream версії, ліцензії, advisories, SHA/digest, сумісність з AGP/Kotlin/SQLDelight/SQLCipher та квоти. Не припускати безкоштовність hosted tiers або доступність GitHub Code Security/CodeQL/SARIF для приватного repo. OSS CLI пріоритет. Dependabot alerts/security updates — перевірити доступність і налаштування, no auto-merge. Не активувати trials/paid APIs/нові apps без окремого дозволу.

## 3. Threat model та предметний аудит

- Активи: персональні дані клієнтів/об'єктів, адреси й контакти, креслення, прайси, frozen фінансові дані, календар, профіль/IBAN/підпис, DB key, backup password, signing key, CI secrets. Межі довіри: локальна encrypted DB, Android Keystore, зовнішні SAF providers, календарні provider/permissions, share/print/PDF, exchange-rate network data, Gradle/CI supply chain; Firebase тільки якщо увійде у фінальний RC. Не вигадувати серверну auth чи sync.
- SQLCipher/Keystore/WAL: key generation/storage/rotation policy, fail-closed open/wrong key/corruption, no plaintext fallback/auto-reset, native ABI/version, transactions/FKs/constraints, concurrent access/session close, checkpoint/snapshot, process death/low storage/ENOSPC, restart and restore rollback. Не послаблювати security guards.
- Backup .stpb: encryption/KDF/integrity/authentication та format validation, tampered/truncated/oversized/wrong-password input, supported migration boundaries, restoration only after verification/confirmation, no stale session writes, rollback and key ownership, auto backup two modes/retention/folder grants, safe deletion only auto copies. Verify actual post-v22 records and supported earlier backup restore policy; do not revive obsolete pre-v22 test-only fixtures. Password/keys/logs/memory/cache/temp file lifecycle, no user data in diagnostics or artifacts.
- P8B profile/documents: encrypted persistence/backup, optional logo/signature images (not digital signature), safe decode/crop/size limits, immutable issuer snapshots per version, stale edit/conflict guards, allocator atomic uniqueness per numbering policy, no fallback/suffix or retroactive renumbering, global PDF styles vs transient export overrides. Prior versions with no profile remain unchanged. PDF preview/export/print/share: file URI grants, private temp lifecycle, malicious text/filenames, actual disclosure of chosen groups. PDF/photo/drawing exports may be plaintext by product design; document disclosure boundary, no silent leakage.
- Domain correctness: geometry for supported shapes and invalid/degenerate polygons, element placement, precision and agreed rounding, price changes/discounts, individual/consolidated totals, revision consistency/immutability, approved versions, stale preview and transactional Save, data linkage/deletion. Differential/property tests with independently derived expected results, no new financial rules.
- Calendar P7: time zones/DST/recurrence/multiday, exact alarms and permission revocation, snooze, lockscreen privacy, read-only busy data vs managed export ownership, duplicate avoidance, destination moves, canceled/restarted workers, restore pauses sync until reconfirmation, no unsafe writes or access to unrelated events. Synthetic/local provider, no real external calendar data.
- Android boundary: manifest exported activities/services/receivers/providers, intents/deep links, permissions/min-target SDK, SAF, content URIs/FileProvider, OS backup/extraction rules, network cleartext/TLS and external untrusted data, secrets in logs/release APK, DEBUG-only features, dependency integrity, signing and update provenance. Review Firebase Crashlytics/App Distribution consent/data flow/retention if included; no default collection of PII, no new backend.
- Usability/quality: full owner E2E from client to PDF/calendar/restore, offline/cold restart/recreation, Back/scroll/IME/narrow screens, accessibility, localization resources, light/dark, no dead controls. Performance: agree fixture sizes (e.g. 100/1,000 ceilings) and budgets before measurement; cold/warm startup, registry scroll, pricing/summary, backup/restore/PDF, memory and long operation cancellation, actual data and hardware/environment labels. No claim measured until evidence.
- Release compatibility: actual supported Android API floor/target and channel requirements at RC, representative API matrix and ARM64 phone, 16 KiB devices/runtime where available plus native binary checks; emulator x86_64 does not prove ARM64 behavior. Check versionCode/versionName, package/signature continuity, release minification/resources, signed APK identity/checksum (AAB if selected channel requires it), installation/update preservation, offline operation. No automatic Google Play/Firebase publication. Windows/iOS existing KMP/SQLCipher checks remain; native GUI release deferred.

## 4. Planning sequence

| Stage | Work | Evidence |
|---|---|---|
| SQ0 | Fixed baseline inventory, source sets/tools/resolved deps, current CI and permissions, threat model, coverage/budget gaps | Baseline SHA, inventory, prioritized risk and bounded tool plan |
| SQ1 | Secrets, SAST, lint/static analysis, workflow supply chain | Redacted findings with pinned versions/rule identifiers |
| SQ2 | Dependency CVEs, SBOM, licenses/NOTICE, APK/ELF/JNI static audit | Exact artifact hash, shipped vs tooling inventory, coverage gaps |
| SQ3 | Manual architecture and domain/security review | Paths/lines, reproducible scenarios, confirmed vs unconfirmed |
| SQ4 | Bounded negative/fuzz/concurrency/performance/compatibility, owner physical APK | Synthetic fixture and runtime evidence, limits, actual hardware matrix |
| SQ5 | Optional additional independent AI review | Sanitized fixed-snapshot task after opt-in; verified findings, no autonomous changes |
| SQ6 | Triage/fixes/re-audit exact RC and existing gates, release report | Evidence links, residual risk, owner decision |

A preliminary audit can expose defects early; changes invalidate affected evidence. Re-run affected checks and final exact-head mandatory CI rather than duplicate all runs by default. Final report covers actual final source and signed release artifact. Do not equate historical green CI, draft acceptance, or a scanner's exit code alone with current release readiness.

## 5. Execution, budget and confidentiality

Owner can work from phone: GitHub/ChatGPT review and GitHub-hosted CI; no PC required for bounded CLI/static analysis. Physical device acceptance requires phone; heavy dynamic lab, GPU inference, extensive soak/fuzz or unsupported device matrix may need separately approved resources. Default no paid services/API/extra Actions minutes/storage. Check usage and quotas before dispatch; stop at budget/resource cap and record coverage gap. No external service onboarding without explicit data handling, retention/training/deletion, scopes, billing and revoke review. No private APK upload to online scanners, no real client data/backup/password/key/token/logs to external AI. Advisory lookup sends minimum package coordinates. Independent AI is optional, not proof: compare path/line/reproduction/severity/confidence with source and tests; no auto-fixes, no auto-merge. ChatGPT/Codex review is not an independent professional penetration test.

Plan separate manual-only audit workflow after owner authorizes implementation: sequential/bounded jobs, read-only least-privilege token, pinned scanner/action/rules/containers, no untrusted script execution, sanitized test data, redacted private artifacts short retention, scanner errors visibly distinct from findings and coverage exclusions. No new heavy check on routine QUICK/FULL; retain exact CI gates and owner minimal UI test policy. No changes to existing workflows now.

## 6. Findings and release gate

Finding record: stable ID, RC SHA, artifact hash if applicable, path/line, tool/version/rule/CVE, component scope (shipped/build/test), severity and confidence, reachability/impact, reproduction/fixture, confirmed/false-positive/needs-investigation, fix SHA/regression evidence, owner disposition. Deduplicate findings by root cause. Keep coverage matrix with pass/fail/skipped/not applicable/blocked and reason; never hide scanner failures.

Block release for confirmed unresolved Critical/High security risks, secrets/PII exposure, unsafe restore/data loss, wrong financial totals/frozen history mutation, unauthorized calendar writes, unsupported required Android behavior, missing or mismatched mandatory release/CI evidence. Unverified AI claims require investigation rather than automatic severity. Lower risks documented with owner-approved disposition. Re-audit changed code, verify final RC SHA and artifact signing/hash, successful exact-head existing Android and CMP gates, owner physical APK acceptance. Final report docs/SECURITY_QUALITY_AUDIT_REPORT.md (future): summary, inventory, scope, threat model, findings, fixes, evidence, coverage gaps, residual risks, GO/NO-GO recommendation; owner alone decides release. No claim of perfect security.

## 7. Candidate upstream references for future SQ0 validation

- https://github.com/gitleaks/gitleaks ; https://github.com/semgrep/semgrep ; https://detekt.dev/ ; https://developer.android.com/studio/write/lint
- https://google.github.io/osv-scanner/ ; https://github.com/CycloneDX/cyclonedx-gradle-plugin ; https://github.com/anchore/syft
- https://github.com/rhysd/actionlint ; https://docs.zizmor.sh/ ; https://www.shellcheck.net/ ; https://bandit.readthedocs.io/
- https://github.com/MobSF/Mobile-Security-Framework-MobSF ; https://developer.android.com/guide/practices/page-sizes ; https://mas.owasp.org/

Candidate references only; no claim about current availability, prices, versions, license terms or results. Verify when implementing SQ0. This document approves planning only. No scanners, workflow changes, paid services or release executed.
