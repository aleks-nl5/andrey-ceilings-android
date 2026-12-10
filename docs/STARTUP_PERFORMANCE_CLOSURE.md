# Libellaro — Startup & Performance closure

## CURRENT — G: R8 roadmap placement approved (10.12.2026)

10.12.2026 — Owner approved adding R8 to the roadmap and delegated sequencing. Schedule separate G — Android R8 & release hardening after all APK-changing functional stages (P11B, branding, Firebase/distribution integration, final historical DB cleanup, reset/demo, App Lock and in-app Help), before bounded #193 performance control, #191 final security/quality audit and the sequential final signed APK API30–latest/16 KiB matrix. External showcase assets may be finalized against RC. Do not mix G with P11B or implement it now; begin with a dependency/reflection/JNI and build/signing audit when reached. See R8_RELEASE_HARDENING_PLAN.md for scope and acceptance. Earlier statements that G is unapproved are superseded for roadmap inclusion; implementation remains a separate stage with owner-controlled final checks/merge. No runtime, Gradle, CI, schema, version or release changes in this planning checkpoint.

09.12.2026 · [#214](https://github.com/aleks-nl5/andrey-ceilings-android/issues/214) / [PR #215](https://github.com/aleks-nl5/andrey-ceilings-android/pull/215) · feat/startup-performance · 0.6.8 · SQLDelight/SQLCipher/WAL schema35, floor27 (installed and portable). Baseline main 65281dce143258f2e11afcf93a80cf84081e8f7b.

**Owner accepted all six packages at bounded physical scope and requested preparation for merge without waiting for post-merge FULL.** Owner performs Ready/merge. #214 closes on merge; no autonomous merge/closure, no claim of merged main at this checkpoint. This final change is documentation only.

## Accepted scope and evidence

| Package | Result and canonical record |
| --- | --- |
| [A](STARTUP_PERFORMANCE_PACKAGE_A.md) | Transactional generation-stamped finance cache, bounded audit and durable integrity evidence, migrations through v35. Full exceptional/import/backup/restore checks and exact document verification retained. |
| [B](STARTUP_PERFORMANCE_PACKAGE_B.md) | Safe shell first; routine existing canonical Android opens may defer full-history audit. Data-dependent routes and native effects retain admission/session guards; notification mailbox. QUICK #607/physical PERF #9 accepted with A. |
| [C](STARTUP_PERFORMANCE_PACKAGE_C.md) | Structured background work, useful bounded prefetch, subscriptions and startup work. QUICK #619 and owner physical acceptance. |
| [D](STARTUP_PERFORMANCE_PACKAGE_D.md) | Bounded session memory/resource lifecycle, no forced GC or blanket eviction. Three-device comparative PERF #19, one Pad repeat: high last PSS not reproduced. |
| [E](STARTUP_PERFORMANCE_PACKAGE_E.md) | UI stability, IME, search, quotes, currency updates, live pricing cache. PERF #15 14/14, follow-ups accepted. Owner explicitly confirmed remaining live-pricing checks already performed; no repeated checks requested. |
| [F](STARTUP_PERFORMANCE_PACKAGE_F.md) | Actual synthetic profile generation, packaged profiles, required installation/compilation proof and paired physical test. Owner accepted; both app-owned profiles retained. |

Devices: Xiaomi 12X API33 (120Hz), Redmi Pad 2 Pro API36 (120Hz), Redmi Note 9 Pro API31 (60Hz). Evidence is bounded, not identical manual actions or exhaustive device coverage. D/E comparison and Pad repeat documented in PR comments 7533639043 and 7533764528. F paired PERF #20 source fac909df277a24f77bb7e66df00f9ff163a8f7c8, compiled physical A/B on Note 9 Pro. Both speed-profile compiled, same source/version/signing; control retains library profiles. Profiled vs control: first frame 400 vs 394 ms, DB 1528 vs 1584 ms, business 1594 vs 1696 ms, mean frame 23.182 vs 24.672 ms, p95 upper bin 39 vs 41 ms; CPU/wall ~38.1 vs 42.9%, last sampled PSS ~149.3 vs 157.3 MiB. Mixed results, one manual session per arm, no statistical claim. Startup Profile standalone DEX layout benefit and unattended sideload dexopt timing not established. Performance #8 (48259815889) packaged checked-in profiles. R8 remains off.

## Final review and corrections

Risk-oriented source review of deferred audit, admission/restore/backup publication, generation-stamped finance, notification mailbox, startup routes, pricing and PERF tooling. No claim of exhaustive formal proof. Fix finance observer recovery after transient restriction/replay read failure (663a6429; explicit nullable Boolean compilation fix 31fb8789), fail closed and keep observing. Regression test added. Android FULL #1440 hit fixture PRAGMA race; #1441 hit shared static JDBC transaction across threads. Test-only fixes f113cbc7, cfab379e: quiesce fixture and use temporary file JDBC with WAL/connection-local FK, preserve actual corruption/restriction/repair assertions. #1442 passed shared JVM and Android unit tests, then failed at previous-schema fixture bound 27..33 while current schema35; bf6272bc uses supported previous-version range dynamically. #1443 passed native and signed-release recovery. CMP #1179/#1180 failed seven Windows native integration tests due to unsupported JDBC ResultSet.getBoolean. 5a9bbadb adds Windows-only SqlCursor adapter mapping nullable integer to Boolean; read errors propagate, no admission bypass. Native regression tests false/true/null and all three deferred-audit predicates. No Android/iOS code changes after bf6272bc. No schema/floor/version/CI policy change in these closure fixes.

## Exact receipts

| Run | Source | Result |
| --- | --- | --- |
| [Android FULL #1443](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48293340771) | bf6272bc0c06808598f2b91f8eef0fe988071e19 | 3/3 success; shared JVM, migration verification, Android unit, emulator SQLCipher instrumentation and signed release recovery successful. |
| [CMP FULL #1181](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48309189013) | 5a9bbadb35b32d17622059719e9e62772d63d305 | 4/4 success, Windows JVM/encrypted integration/Desktop and Apple simulator/macOS shared checks; new native boolean regression started and suite successful. |
| [QUICK #649](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/48309097536) | 5a9bbadb35b32d17622059719e9e62772d63d305 | 5/5 success. |

Verified comparison between the two runtime SHAs lists exactly SqlCipherWindowsDriverFactory.kt (jvmMain) and SqlCipherWindowsDriverTest.kt (jvmTest). Do not mislabel Android FULL as executed on 5a9bbadb. Owner accepts the split evidence and directs merge preparation; documentation-only successor has unchanged runtime. No repeated physical/full suite for docs alone, no branch protection change. Normal post-merge FULL still runs; owner does not want to wait before proceeding with the next stage. Inspect post-merge receipts when available and fix concrete regressions. Local Gradle was not used. No new FULL dispatched by this closure.

## Tooling and retained limitations

Both .github/workflows/performance.yml and startup-performance-apk.yml verified workflow_dispatch only; no temporary branch restriction or push triggers. Manual PERF uses isolated .perf package, ephemeral signature, no production data/keys. Benchmark fixture remains benchmark-only; ordinary release contains app-owned profiles. No production monitoring; diagnostic bytecode removal/R8 is separate proposed G, not done. No exhaustive provider/WorkManager race, unusual device, release API30–latest/16 KiB matrix or public migration proof claimed. Continue existing security and fail-closed requirements. Public-data upgrade snapshot/recovery/storage protections remain mandatory before the first applicable public migration; test-only deferral not a release waiver. See DB_MIGRATION_RELEASE_POLICY.md. No speculative performance repeat; #193 remains bounded pre-release regression control.

## Next stage

After owner merges, confirm main and prepare separately authorized Adaptive UI, [19 approved decisions](ADAPTIVE_UI_DECISIONS.md). One Draft PR, Codex implementation plus independent review, Android phone/tablet physical acceptance; preserve compact workflow, accepted Nav3 300ms motion, one authoritative navigation/editor/write owner, business/security contracts. Include owner-reported individual duplicate percent and consolidated zero-discount read-only row fixes, check Amount due wrapping, no pricing/PDF changes. P11B and remaining stages as roadmap; #212 pre-release help/showcase, G proposed separately, not implemented or sequenced.
