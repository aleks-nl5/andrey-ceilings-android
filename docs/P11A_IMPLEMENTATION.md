# P11A — реалізація та перевірки

## CURRENT — P11A merged; Navigation 3 N0 authorized (05.12.2026)

- Owner merged [PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200) into main `60653eda5bf4d63ef28e6a39f21bb0cf6bb39064`. Accepted pre-merge exact code/test SHA `034ab4a5835352274a70665a4e2da3e58a89bf8c`. Libellaro **0.6.7**, Android-first KMP/CMP, SQLDelight/SQLCipher/WAL, schema v31/floor v27. P9/P10/P11A delivered; P11B and live-screen #56 remain open.
- Final pre-merge [QUICK #490](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47502772717) SUCCESS 5/5, [Android FULL #1424](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47503099818) SUCCESS 3/3, [CMP FULL #1161](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47503118550) SUCCESS 4/4, all on the same SHA. Both receipts verified FULL and exact source/expected SHA; Android instrumentation and signed production open/recovery passed; Windows/macOS/iOS successful. No local Gradle execution claimed.
- Automatic post-merge [Android FULL #1425](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47506535562) and [CMP FULL #1162](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47506535617) IN_PROGRESS when verified on `60653eda5bf4d63ef28e6a39f21bb0cf6bb39064`. Owner explicitly says proceed without waiting; do not cancel or duplicate these runs. Reconcile results at next checkpoint; pending is not success.
- Physical owner evidence: initial 19/23 confirmed (A1 3/3, A2 0/3 confirmed, A3 3/3, A4 4/5, A5 4/4, A6 5/5). Follow-up 8/8 on 0.6.6 checklist `3d9380b1` and 6/6 on 0.6.7 checklist `42ecde8f`. Exact installed artifact identity not independently established. Later changes removed optional animation debug label and corrected tests only. See [final acceptance](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7436009553). Owner accepts remaining limitations: interim Back may fall back to ordinary guarded Back, no further UX repair before Nav3; positive native readback not guaranteed/proven. Specialized physical TalkBack tests deferred until user demand, retain accessibility labels, font scaling and contrast. Do not mark deferred cases as passed.
- Final UI follow-ups: compact region selector and examples, English PDF slogan and duplicate consolidated title, price action icons, work type fields, single English About slogan; quick measurement project picker shared cards, Back/Search FAB docking, local filter preserving scroll/anchor, CREATE FAB without opening flicker, isolated source header, direct measurement creation including new project. Version history UK/EN updated. Test fixes: `b73b995c` seeded catalog stable-ID validation and full unchanged snapshots; `034ab4a5` wrapped PDF title fragment counts and conditional safe Back frame contract; no runtime/CI/schema changes in these test commits.
- Next **N0 only**, authorized by owner on 05.12.2026: separate branch/draft PR for feasibility, begin current dependency/host audit and evidence plan; no production migration until go/no-go and separate N1–N3 approval. Preserve authoritative AppNavigationState, dirty/save guards, SQLCipher/security, versions, CI, existing routes and UI. See docs/NAV3_ADAPTIVE_UI_PLAN.md. Adaptive UI design/implementation separately approved after Nav3 decision (include systematic visual UI review on phone/tablet both themes). P11B follows, including reminder reliability and consideration of heads-up notification channel/user preferences (not implemented or approved). Then #171/#174, #193, historical DB cleanup, #191, sequential API30–latest stable + actual 16 KiB release matrix. No autonomous FULL, Ready, merge, issue closure or release. All older CURRENT/STOP checkpoints below are historical where inconsistent.

## HISTORICAL — P11A static audit complete; QUICK #480 green; review pending (04.12.2026)

- Main `198c24a5183ae521a375a1ef1feff5e83b316159`; open [Draft PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200), branch `feat/p11a-kmp-ux-localization`, mergeable at verification. Latest **code** HEAD `2baa8554a83c736f2c9919e29833897855519e52`. This is a Markdown-only handover; earlier CURRENT/STOP sections are historical. Owner requested documentation and new-chat snapshot; stop implementation until explicit resume.
- P9/P10 completed; P11A A1–A6 original scope implemented. Combined A1/A4 targeted controller/test migration and static localization audit completed, **not final acceptance**. Preserve Libellaro 0.6.6, KMP/CMP Android-first, SQLDelight/SQLCipher/WAL, schema v31/floor v27. No new language, schema/version/security/CI/guard change, manual FULL, Ready/merge/closure.
- Exact-code [QUICK #480](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47402257007) **SUCCESS 5/5**: risk/localization guard, Android release candidate and JVM unit checks, iOS framework/Simulator test compilation, Windows/Desktop/JVM test compilation, quick receipt. This does not prove execution of all migrated shared/native/JDBC proofs, instrumentation or physical signed APK acceptance. #479/#478/#475/#474/#467 cancelled (not successful); previous #462 and #459 remain historical green evidence. A docs-only push may trigger a new QUICK; verify actual current HEAD and separate code evidence. No local Gradle execution or FULL performed in this checkpoint.
- On explicit resume: first verify PR HEAD and CI, then conduct cumulative independent code/test review of **all A1–A6** (including earlier review fixes and the controller migrations). Inspect migrated tests' runtime assumptions, save/restore/receipt, CAS/conflict/undo and session drain; verify typed localized validation and quote retry state, data invariants, localization/resource parity, language/region, accessibility, navigation/back-frame invalidation and PDF/calendar/export. Correct confirmed issues in existing Draft PR, not in new feature scope. Final exact HEAD QUICK, owner physical UK/EN + independent region + PDF/calendar/notification/accessibility/Back/IME APK acceptance, then Android FULL and CMP FULL only with separate explicit owner approval, prepare owner merge/closure. Do not repeat product planning. QUICK #480 is green for the current code, not for future review corrections.
- Interim Predictive Back remains limited to trustworthy actual captured Settings/Appearance parent frames; ordinary guarded Back otherwise. After P11A acceptance/merge: isolated Nav3 N0 PoC, conditional approved N1–N3, separate Adaptive UI planning/implementation approval, P11B, branding/Firebase, optimization, historical DB cleanup, final security/quality audit, sequential Android API30–latest stable + 16 KiB matrix, release. No Nav3/adaptive/P11B changes now.

### Combined A1/A4 — completed changes and audit evidence

- Creation editor migration and retirement: `542cd394`, `3708e7be`, `8d8a5980`, `5804255a`, `f7aa6bbd`. Active MeasurementEditModel/Store now owns the former controller paths; MeasurementCreateStore persists actual creation and retains parent/UUID checks.
- Element/placement test migration (five components): `5807176e`, `b0f05c8c` MeasurementElementsModelTest; `b5d45610` PointPlacementSessionTest; `fbc7c9a9` PointPositionJdbcTest; `a2fe3fb6` BusinessRoleJdbcTest; `ab1781e8` MeasurementElementsPresentationProof (shared proof entry point). Retained relevant repository wish/link guarantees without simulating retired UI. Coverage migrated to actual workspace for staged quantities, materials, point placement/movement, undo/redo, CAS/stale source, explicit Save, retry, reattachment, close/drain, geometry stability and parent isolation. [Migration checkpoint](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7420496689).
- `0635a42d` retired MeasurementElementsModel, PointPlacementState, MeasurementPricingState, obsolete Store methods/registry, guard bindings and quantity/position presentation state. 9 paths +46/-783 (net -737). Preserved ElementRoute/ElementCatalogItem, active individual/consolidated quote/revision and pricing lifecycle APIs, actual edit/quote guards, decimal/geometry/drag primitives and repository contracts. MeasurementElementsStore remains required. Legacy wish-link picker snapshot proof replaced by repository stale-version/current catalog/unavailable checks and active stale-create snapshot checks. Do not delete the entire Store.
- `ee6e4a97` contour validation uses nameMissing + semantic issue codes/fields/walls, not Ukrainian strings; exact length rules and shared geometry preserved. Shared language-neutral template wall references AB/BC/EF/BC+DE and resource-driven UI; common tests assert typed issues.
- `3ad9248a`, `097d7693` quote-save state uses typed Rejected(reason)/Uncertain, resolves current language in UI; distinguish unavailable source/DB and uncertain receipt with two new UK/EN resource pairs. Preserve operation UUID, retry and deferred reads; do not imply an earlier attempt never committed. [Checkpoint](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7420783793).
- `509ed7c8` catalog validation uses shared typed reasons through write boundary and UI; remove duplicate Ukrainian wrapper text. Tests cover eight existing reason resource mappings in both languages and rejected input preserving canonical rows. `2baa8554` removed unused quantity/placement label properties and legacy text validator, migrated required-field checks to current ConfiguredPriceDraft.validationProblem including deleted group. [Catalog checkpoint](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7420917244); [indirect sink checkpoint](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7421041614).
- Static localization evidence: original heuristic inventory 292/292 production Kotlin files, 104 native UK/EN keys, previous 28 CMP XML files (14 pairs) / 1,556 ordinary strings per locale checked for key/recognized placeholder parity, no empty/duplicate ordinary entries within checked groups. Two additional UK/EN pairs added since that inventory, both verified present; do not infer a freshly enumerated total. Targeted follow-up traced exception/diagnostic sinks, object/client and project status, quote/measurement/catalog validation, accessibility and drawing labels, Android Toast/chooser/clipboard/notifications, PDF/share, native backup/restore/settings diagnostics and storage guard. Inspected paths use resources, typed diagnostics, localized context or OS chooser; brand/custom/user content, canonical units/wire IDs/CSV, seed catalog and frozen values intentionally preserved. Static search and added-patch scan are not a complete compiler call graph, translation/plural/layout or accessibility proof. Keep internal diagnostics internal. No new issue confirmed in final indirect sink pass.
- Review priorities: verify all migrated tests against actual workspace API and runtime semantics, especially pricing basis vs stale source/reload, staged point/quantity/approval operations, undo/redo grouping, close/drain, reattachment/receipt and shared platform proof expectations. QUICK #480 confirms the quick pipeline on exact code only; FULL-only proof execution and physical acceptance remain open. No autonomous FULL, Ready or merge.

## HISTORICAL — P11A combined A1/A4, creation controller retired; handover (04.12.2026)

- Main `198c24a5183ae521a375a1ef1feff5e83b316159`; [Draft PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200), branch `feat/p11a-kmp-ux-localization`, mergeable at verification. Exact latest **code** HEAD `f7aa6bbdc7ab3738c6c1a4eeeb180ba2385ce8ca`. This handover commit changes Markdown only; earlier CURRENT/STOP sections are historical. Owner requested documentation and new-chat snapshot; stop implementation until explicit resume.
- P9/P10 completed. P11A A1–A6 original scope implemented; final A1/A4 cleanup and test alignment are NOT accepted/complete. Preserve 0.6.6, KMP/CMP Android-first, SQLDelight/SQLCipher/WAL, schema v31/floor v27. No new language, schema/version/security/CI change, manual FULL, Ready/merge/closure.
- Last verified green code run: [QUICK #462](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47385010505) SUCCESS on `bde960e0d1801aa0d15e31e38fa6416eca1e7dc4`; earlier #459 green on `7d15ea03`. #461/#463/#464/#466 cancelled, not successful. Exact latest-code [QUICK #467](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47389854018) IN_PROGRESS at verification. A docs-only push may supersede this run; reconcile exact current HEAD and latest code evidence, do not infer success from older commits. QUICK compiles platform tests and executes selected JVM tests, not the migrated FULL-only controller proofs. No local Gradle, native FULL or physical APK acceptance in this checkpoint.
- On resume: check actual PR HEAD/CI first, review recent test migrations and correct any compile/runtime expectation issues; then audit/migrate `MeasurementElementsModel` callers and its five model tests to the active editor, keeping repository and quote contracts, and remove only proven obsolete controller infrastructure. Classify `measurementTemplateFieldLabel`/validation diagnostic strings and other indirect display sinks; preserve geometry rules, typed issue identities and user/DB/CSV data. Finish cumulative independent A1–A6 code/test review, fix verified issues, reconcile final QUICK, owner physical UK/EN/region/PDF/calendar/accessibility/Back/IME APK acceptance; then Android/CMP FULL only with separate explicit owner approval, prepare owner merge.
- Interim Predictive Back remains limited to trustworthy captured Settings/Appearance parent frames, ordinary guarded Back otherwise. After P11A acceptance/merge: isolated Nav3 N0 PoC, conditional approved N1–N3, separate Adaptive UI planning/implementation approval, P11B, branding/Firebase, optimization, historical DB cleanup, final security/quality audit, sequential Android API30–latest stable + 16 KiB matrix, release. No Nav3/adaptive/P11B changes now.

### Combined A1/A4 changes and evidence

- `c2080bd1`: localized eight typed quote-save failure reasons (three new UK/EN resources plus existing numbering resources), JVM assertions; no persistence change.
- `bde960e0`: removed four orphaned presentation helpers (`areaDescription`, `areaRoleLabel`, `pointPlacementExplanation`, `parameterError`), 29 deleted production lines. Audit base search + 102 changed Kotlin files; QUICK #462 green.
- `542cd394`: current-workspace creation/pricing regression for both entry routes, shape/precision, staged materials, save, navigation, no duplicates, contour and pricing.
- `3708e7be`: modern creation navigation proof, accepted write pause, reattachment, Back/tab/close/duplicate Save, exact delivery, receipt read, dirty draft discard.
- `8d8a5980` and `5804255a`: shared creation persistence/draft, JVM rollback/retry/closed DB, Windows/Android SQLCipher creation/reopen, read-only receipt recovery and conflicting UUID. Creation journal advances version beyond createdAt; assert committed row is unchanged on recovery, not old version equality. Actual tests not yet executed. Check these assumptions and the active workspace save behavior at re-review.
- `f7aa6bbd`: removed `MeasurementCreateModel` and `MeasurementCreateState`, private retention map and exclusively obsolete navigation guard branches (net -88 production lines). Indexed unchanged base + 111 non-removed changed Kotlin files at parent `5804255a`: no surviving references outside the definitions/guard, previous test references migrated. `MeasurementCreateStore.observeParent/create/createAt` source preserved byte-for-byte; it remains a live persistence primitive used by `MeasurementEditStore` and legitimate repository fixtures. Current edit/quote/element protection retained. This is static search, not compiler proof.
- Localization: 292/292 original production Kotlin files heuristically screened, 104 native UK/EN resource keys checked previously, 28 CMP XML files (14 pairs) checked for 1,556 ordinary strings per locale, exact key sets and recognized percent-placeholder multisets; no empty ordinary entries or duplicates within checked groups. Does not prove complete call graph, plural/translation quality, accessibility or runtime coverage. Earlier confirmed localized calendar export/notification labels, contact errors, search/status labels, geometry/units/region and PDF paths remain in effect. Preserve canonical data, custom labels, Ukrainian seed catalog and frozen values.
- `MeasurementElementsModel` remains in `MeasurementElementsStore.model` and navigation guard; five legacy tests cover in-flight/reattachment and duplicate writes, retry UUID, stale selection/deletion, concurrent placement-kind changes and shutdown drain. Map each guarantee to actual current workspace tests before migrating/removing; do not delete the whole store (active quote and other APIs). `measurementTemplateFieldLabel` still feeds validation error text and tests of L-shape EF/BC+DE; keep semantic geometry and typed issue codes while eliminating only obsolete text dependence.

## HISTORICAL — localization audit checkpoint; QUICK #459 green (04.12.2026)

- Main remains `198c24a5183ae521a375a1ef1feff5e83b316159`; open Draft PR #200, branch `feat/p11a-kmp-ux-localization`, mergeable at verification. Exact latest **code** SHA `7d15ea035576cf59f465cac81d1e922609061e63`. This handover commit changes Markdown only; earlier CURRENT/pause sections are historical.
- Independent primary heuristic screening: 292/292 production Kotlin files enumerated at the original inventory; not a complete call graph or proof of full localization. Follow-up fixes `491165759aa253f14f6d441524a197610daa14ae` and `7d15ea03` are published. See [PR audit checkpoint](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7415791422).
- Calendar export now uses current app language for built-in work types, shared with notification label resolution; custom labels stay verbatim. Ordinary managed-event reconciliation may update the title; no special rewrite of one-time exports or previously delivered notifications on language change. Client card contact errors retain StringResource, not previously translated text. Workspace catalog/declared quantities and drawing-to-quantity confirmation use localized semantic labels, standard display units and independent regional number format. Persisted units, calculations, user data and frozen values unchanged.
- Static follow-up checked 104/104 native Android UK/EN string/plurals keys, PDF explicit-language/independent-region paths, notification delivery language and main-screen accessibility sinks. Existing brand/seed names intentionally unchanged. Remaining legacy helper/caller classification, final cumulative review and physical accessibility/PDF/notification acceptance are open; do not claim exhaustive coverage. Added/extended P11aLocalizationAndroidTest, CalendarProviderIntegrationTest and AppLanguageResourcesTest. No local Gradle execution.
- Exact-code [QUICK #459](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47364203137) **SUCCESS 5/5**: risk/localization guard, iOS framework/Simulator test compilation, Windows/Desktop/JVM test compilation, Android unsigned release/JVM unit checks/instrumentation-source compilation, quick receipt. This is not instrumentation execution, FULL or physical signed APK acceptance. QUICK #456/#457 cancelled; superseded runs not needed as evidence. Verify new documentation HEAD CI separately; retain #459 evidence against the exact code SHA.
- Owner requested documentation/handover and a new-chat snapshot only. Next on explicit resume: finish remaining legacy/indirect caller classification and independent cumulative code review; fix proven defects, reconcile exact HEAD QUICK, verify actual APK identity and run owner physical UK/EN + independent region + PDF + calendar/notification + accessibility/Back/IME checks. Then FULL only with separate owner approval, owner merge/closure. No new language requested; no product questionnaire repetition. No manual FULL, Ready/merge/closure, Nav3/Adaptive UI/P11B, version/schema/security/CI/guard change in this checkpoint.
- Preserve Libellaro 0.6.6, SQLCipher/WAL, schema v31/floor v27. Interim Predictive Back remains limited to trustworthy actual Settings/Appearance frames; ordinary guarded Back otherwise. Sequence after P11A: isolated Nav3 N0, conditional separately approved N1–N3, separate Adaptive UI planning/approval, P11B, branding/Firebase, optimization, historical DB cleanup, final audit and sequential API30–latest stable/16 KiB matrix, release.

## HISTORICAL — independent localization audit resumed (04.12.2026)

- Owner explicitly resumed P11A work. Main remains `198c24a5183ae521a375a1ef1feff5e83b316159`; Draft PR #200, branch `feat/p11a-kmp-ux-localization`. New code checkpoints `4c69f399b824fe04842b6de357f0135b4bfc4552` and `c696a761b9dc6780cfa3865586a565e01486066d`. This documentation update is Markdown only.
- Primary heuristic screening completed for all 292/292 production Kotlin files (previous 108 + remaining 184); not a complete parser, indirect-caller, accessibility or native-resource audit. Confirmed user-visible defects fixed, but final audit acceptance remains open. See [audit progress](P11A_LOCALIZATION_AUDIT_PROGRESS.md).
- Changes: localized project stage/payment filters and active-language status matching in object/suggestion/global registry search; precision options; L-shaped wall formulas; editor exit and wall-anchor errors; dashboard area, selected wall/offset labels, displayed geometry quantities and independent regional number formatting. Focused search, resource, dashboard and region regression tests added. Canonical DB/CSV units, wire IDs, user data, frozen values and demo price catalog unchanged. Search status matching deliberately follows the selected app language, not an additional bilingual search policy.
- Last known successful code baseline remains QUICK #452 on `b79b021d`. QUICK #455 was in progress on `4c69f399`; exact latest code checkpoint: QUICK #456: in_progress at verification. New tests and guard not verified locally (no available local checkout/Gradle execution). Do not count unverified runs as successful. Reconcile exact HEAD and CI before further work.
- Next: finish indirect display-sink and native XML/accessibility/PDF/notification checks and classify remaining legacy diagnostic candidates; fix any confirmed omissions, review cumulative diff, obtain exact-head QUICK and physical APK acceptance, then separately owner-authorized FULL and owner merge. Do not start Nav3, Adaptive UI or P11B. Preserve 0.6.6, schema v31/floor v27, security and CI/guard. No manual FULL, Ready/merge/closure.
- Earlier pause and 108/292 sections below are historical, superseded by this checkpoint.

## HISTORICAL — handover checkpoint, implementation paused (04.12.2026)

- Main `198c24a5183ae521a375a1ef1feff5e83b316159`; open Draft PR #200, branch `feat/p11a-kmp-ux-localization`. Last code commit `b79b021d2678ee8c1885d6cf458bba73c2f6a750`; prior documentation checkpoint `a3289ace003c25b29767fd6ba062f2eefae904d9`. This handover update changes Markdown only. P9/P10 closed; P11A not accepted or merged.
- Both follow-up review findings (calendar integration warning invalidation and immediate-transition frame regression test) addressed in code; exact-code [QUICK #452](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47353200358) SUCCESS 5/5. #451 CANCELLED. Documentation-head [QUICK #453](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47358494845): QUEUED at handover verification; do not treat pending/cancelled as success. No manual FULL. Actual instrumented execution and owner APK acceptance outstanding.
- Owner requested pause, then handover/documentation only. Independent hardcoded-message audit: 108/292 production Kotlin files screened heuristically, 184 remain; candidate call paths not classified fully; no localization changes during this audit. [Resume inventory](P11A_LOCALIZATION_AUDIT_PROGRESS.md). Previous Codex UK/EN resource parity (1547 CMP/104 Android) and guard results do not prove all display sinks localized. On explicit resume, finish inventory and caller audit independently, fix confirmed omissions and add focused tests; then exact-head review/QUICK, physical APK, separately authorized FULL and owner merge. Do not restart completed product planning.
- Interim Predictive Back limited to valid actual Settings root/Appearance parent frames; normal guarded Back otherwise. #56 live destination remains separate. [Nav3 and adaptive plan](NAV3_ADAPTIVE_UI_PLAN.md): isolated N0 after P11A, conditional approved N1–N3, separate tablet design and implementation approval, then P11B. No migration or Adaptive UI implementation yet.
- Preserve Libellaro 0.6.6, schema v31/floor v27, SQLCipher/WAL, existing tests/CI, frozen values and CSV, Ukrainian seed catalog and user data. No autonomous implementation, version/schema/security/CI change, FULL, Ready/merge/closure. Resume only on owner instruction. Older status sections are historical when inconsistent.

## HISTORICAL — independent follow-up fixes; work paused by owner (04.12.2026)

- Draft PR #200, branch `feat/p11a-kmp-ux-localization`; [second independent review](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200#issuecomment-7414103746) on `16a580b7a46df634d0aef68a4cd13c92aeed30f7` found 1 remaining P2 + 1 P3. Owner authorized both fixes and an independent hardcoded-message audit.
- Both follow-up fixes published in `b79b021d2678ee8c1885d6cf458bba73c2f6a750`: AppRoot.kt keys the preview session on existing LocalCalendarIntegrationWarnings, invalidating stale calendar-health pixels without adding a database observer. P11aBackFrameAndroidTest.kt uses warning-state invalidation and adds immediate depart+route update regression (valid parent pixels or safe ordinary Back; not a promise of frame availability). No production navigation delay or cache redesign; full live #56 remains planned Nav3 work. Actual instrumentation/physical gesture not yet verified.
- Exact code-head [QUICK #452](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47353200358) SUCCESS (5/5 jobs successful at verification); prior [#451](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47351150036) CANCELLED, not green. New documentation-only commit may automatically trigger QUICK. No manual FULL. Do not equate QUICK with physical instrumentation acceptance.
- Independent localization audit paused at owner's explicit request. Enumerated 292 production Kotlin files across Android/shared/desktop/iOS; scanned 108 selected files (six batches of 18) for quoted Cyrillic/multiword English candidates, and in later batches exception-message access. This is a partial heuristic audit, not a complete Kotlin parser, call-graph or accessibility audit. No localization code changes yet. Historic ci/localization-baseline.json retains old literal entries; parity/guard does not prove complete coverage. Remaining candidates and resume instructions in [P11A_LOCALIZATION_AUDIT_PROGRESS.md](P11A_LOCALIZATION_AUDIT_PROGRESS.md).
- **STOP:** no further implementation/review/CI dispatch/merge/Ready/closure until owner resumes. Next: finish independent literal/caller audit, fix proven user-facing omissions, verify exact HEAD QUICK and owner APK acceptance before authorized FULL. Nav3 PoC and separately approved Adaptive UI then P11B remain as documented. Version 0.6.6, schema v31/floor v27, security and CI untouched.

## HISTORICAL — незалежне рев’ю та виправлення

Виправлення внесено в Draft PR #200 поверх `52cb1e254551c027f0da388114d818f09616ffbe`.
Попередній [QUICK #449](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47307387574)
пройшов 5/5 на перевіреній незалежним рев’ю базі `99d6e978ef9344dcd4f95f30883202152a67b388`.
Вимоги до цих виправлень наведено в [P11A_REVIEW_FIXES.md](P11A_REVIEW_FIXES.md).

| Зауваження | Реалізація |
|---|---|
| P2.1 | Android показує попередній намальований CMP-кадр лише під час повернення до фактичного батьківського екрана **Налаштування** або **Вигляд і персоналізація**. Решта маршрутів використовує звичайний Back із чинними перевірками. У жесту є одна спроба переходу. Скасування скидає анімацію. Зміна маршруту або блокування протягом жесту анулює спробу. Повноцінний live Back лишається в #56. |
| P2.2 | Мовний стан Android охоплює основний UI та системно-залежні діалоги Activity. Стан БД, причина збою, попередження про місце та результати фонових операцій зберігають ресурс і дані. Помилки видалення, контактних дій, зміни статусу, читання й експорту PDF перекладаються під час показу. Desktop використовує спільний ресурс назви застосунку. Android Launcher читає ресурс через ОС. У цих двох місцях чинне ім’я продукту однакове для обох мов. |
| P2.3 | Один кадр в оперативній пам’яті до 32 МіБ. Точний стан джерела і дочірнього маршруту, розмір та чинність запиту перевіряються до публікації кадру. Повторний draw, інший перехід, зміна конфігурації чи презентації, непридатний розмір, пауза Activity або заміна сесії скидають відповідний кадр або запит. Об’єкти, вкладка клієнтів, редактор календаря й конкретні ревізії кошторису використовують Back без кадру. |
| P2.4 | Прев’ю бере мову з поточних `options.pdf.language`. Зміна документа, оформлення, мови чи регіону створює новий результат розмітки. Save, Share і Print використовують спільний результат. Перед передаванням Android повторно перевіряється відповідність сторінок поточному прев’ю після асинхронної підготовки. Налаштування демо, переносність, глобальні параметри та заморожені дані ревізії збережені. |
| P3.1 | Спільні формати для місяця, дат, годин, інтервалів через північ, довжин креслення, курсів валют, знижок і копіювання розрахунку. Для 12-годинного дня календар показує північ із позначкою наступного дня. Сповіщення й текст при копіюванні вказують наступну дату, якщо робота переходить через північ. Точні стандартні коди одиниць відображаються через ресурси. |
| P3.2 | Додано common/JVM перевірки життєвого циклу кадру, переходу й скасування, точного маршруту та розміру, вибраної в прев’ю мови, усіх явних регіонів, System і чисел. Android-інструментація перевіряє пікселі кадру, перемикання мови активних повідомлень і рендер PDF із налаштуванням редактора. |

### Інвентар локалізації та форматування

| Поверхня | Що перевірено |
|---|---|
| Налаштування та Android | `MainActivity.kt`, `AndroidSettingsOperations.kt`, `AndroidDatabaseDiagnostics.kt`, `AndroidSettings.kt`. Переклад відкриття, відмови, резервного копіювання, відновлення, WAL, експорту журналу, діагностики й підпису буфера обміну. Ресурси отримують ті самі числа й коди, звіт не включає повідомлення винятків або дані клієнта. |
| Реєстри, редактори й доступність | `RegistryScreen.kt`, `ProjectDetailsScreen.kt`, форми замірів і калькулятора, календар, прайс, Profile/Numbering/PDF Settings. Підписи, повідомлення валідації, дії та їхні описи використовують CMP-ресурси. Android-редактор дати використовує поточну мову для назв календаря зі збереженням дати й місяця. `MeasurementCreateDraft.kt` також містить внутрішні повідомлення винятків. UI основного редактора відображає структуровані коди валідації. |
| Копіювання, поширення та PDF | `QuickText.kt`, `WorkCalendarScreen.kt`, `EstimateDocumentPreview.kt`, `EstimateDocumentExport.kt`, `WorkspaceQuotes.kt`, `PdfSettings.kt`. Вбудовані одиниці застосовуються до рядків калькулятора й PDF через точне зіставлення. Зберігаються відмінні помилки створення, збереження, можливого часткового файла й незавершеного експорту. |
| Сповіщення | `CalendarReminderRuntime.kt`. Мова й регіон читаються під час нової доставки. Типи з `label = NULL` отримують ресурс за кодом, власні назви беруться з даних. Приватність екрана блокування, вміст уже доставлених сповіщень, перевірки дій, payload та канал залишаються за чинною поведінкою. |
| Desktop та iOS | Desktop перевірено за `desktop/Main.kt` та спільними компонентами. iOS використовує ті самі CMP-ресурси й метадані Foundation для System. У `iosApp/` є лише README, перевірку на Apple-хості Linux не надає. |

Паритет ресурсів підтверджено для 1 547 CMP і 104 Android ключів разом із
типами та позиціями параметрів, включно зі спільними формами множини.
Інвентар і перевірка нових літералів виконуються штатним `ci/localization.py`.
Контракти-винятки: UUID, route ID, testTag, wire keys, SQL, CSV і назви
файлів (`BackupFileNames.kt`, `AndroidPriceCsvFiles.kt`), ідентифікатори
діагностики `DB-…`, WAL і debug-лог, латинські літери вершин креслення,
`vN` у номері PDF, monobank, наявне ім’я продукту, назви та одиниці користувача й історичний
демо-каталог (`StarterPriceCatalog.kt`). Внутрішнє представлення геометрії
та редаговані десяткові значення не замінюються форматованим текстом.
Явні параметри валюти й точності застосовуються до тих самих цілих копійок.

`SettingsScreen.kt` показує на двох дозволених джерелах посилання,
версію збірки та локальні параметри вигляду. `SqlDelightChangeTracker` у
`CeilingsDatabase.kt` не є повним сигналом для всіх таблиць. Тому маршрути
з даними не кешуються, а для дозволених джерел не створюються спостерігачі БД.

### Перевірки виправлень

- Код виправлень: `8a1a7ecc267cad319e3502743837f7124398554e`.
- `PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s ci/tests -p test_localization.py -v` — 8 успішних тестів.
- `python3 ci/localization.py check --base 198c24a5183ae521a375a1ef1feff5e83b316159 --head 8a1a7ecc` — без нових неперекладених літералів.
- `gradle --offline --continue --no-daemon --max-workers=1 -Dorg.gradle.jvmargs='-Xmx5g -Dfile.encoding=UTF-8' -Pkotlin.compiler.execution.strategy=in-process :shared:jvmTest :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin :desktopApp:compileKotlin` — цільовий локальний прогін запущено. Підсумок прогону та автоматичний QUICK зафіксовано в описі PR.
- На Linux не виконувалися запуск Android-інструментації на пристрої та перевірки macOS/iOS.

### Для повторного рев’ю й приймання APK

- Back зліва і справа з `Settings → Appearance`, скасування на півдорозі,
  повернення після повороту чи фонового режиму. Відкрити стару ревізію,
  завершити або скасувати Back у календарі, перевірити діалоги, IME,
  чернетку, збереження чи відновлення в процесі та прокрутку списку.
- Перемкнути System/UA/EN, перевірити статус БД, помилки резервування й PDF,
  незбережений ввід, ярлики доступності та нове нагадування на екрані
  блокування. Звірити зовнішній вигляд уже доставленого нагадування.
- Відкрити той самий документ у кожному режимі мови PDF, перевірити
  індивідуальний, зведений, попередній і демо PDF. Звірити Save/Share/Print,
  перенесення налаштування та незмінні суми, валюту й вибрану ревізію.
- Перевірити US 12h і SE 24h на переході через північ, UA/UK/PL/DE/System
  для дат, українські й англійські стандартні одиниці поруч із власними,
  десятковий ввід, курсор та формат CSV.

Розділи A1–A6 нижче описують початковий етап до незалежного рев’ю.

## A1 — інвентар викликів

Пошук за іменами у всіх відстежуваних source sets Android, shared, desktop та
iOS на початковому `3f6a3185` знайшов лише визначення `ObjectsScreen`,
`EstimatePreviewDialog`, `MeasurementDrawingPreview`, `SaveEstimateDialog`
і `SectionTitle`. Це Kotlin-функції з видимістю `internal`. У Swift, XML,
platform adapters та тестах посилань на них немає.

`writeEstimatePdf` має п’ять викликів у трьох інструментальних тестах:
`ImmutableEstimatePdfSnapshotTest`, `EstimateRevisionPortableRestoreTest`
та `MeasuredSidesV3EstimateRegressionTest`. Рендерер переміщено до
`androidTest` зі збереженням викликів і тіла. Поточні preview, export та
print використовують окремий рендерер у `EstimateDocumentExport.kt`.

Супутні legacy-функції Android-форматування та
`loadImmutableEstimatePdfSnapshot` також перенесено в `androidTest`.
Для завантаження snapshot знайдено сім викликів у трьох наявних
інструментальних тестах. Незалежний шлях перевірки збережених ревізій
і PDF залишено придатним для виконання.

Повторний інвентар A1 під час локалізації підтвердив відсутність викликів
старих компонентів `MeasurementElementsSection`, `MeasurementElementEditor`,
`DetailsDrawingControls`, `rememberDetailsDrawingEditor`,
`DetailsDrawingExitDialog`, `PointPositionEditor`, `LinePlacementControls`
та `AreaFeatureControls`. Пошук за цілими іменами охопив shared, Android,
desktop та iOS разом із тестами. Чинний workspace використовує інші
компоненти для тих самих операцій.

## A2 — Predictive Back

Активний CMP-екран записує останній намальований кадр. Під час виходу з
маршруту з нього створюється знімок в оперативній пам'яті. Під час жесту
попередній маршрут представлений цим кадром без семантики, фокусу й
другого дерева компонентів. Кеш обмежений чотирма кадрами та 32 МіБ.
Зміна сесії БД, теми, вибраної мови або регіону скидає кеш. Повернення виконує
чинний навігаційний guard після завершення жесту.

Після прямого відкриття, відтворення Activity або витіснення кадру з кешу
жест із відсутнім кадром виконує звичайний Back без анімації. Dialog-вікна
календаря відновлює чинний механізм повернення після завершення жесту.
Фізична перевірка повноекранних жестів і відновлення scroll ще потрібна.

## A3 — фокус та IME

Спільний helper у `input/FormFieldFocus.kt` реагує на отримання фокусу й
зміну меж IME. Текст, позиція курсора та сам факт введення символу не є
тригерами прокрутки. Наявний override viewport для полотна й калькулятора
збережено. Компактні текстові й десяткові поля тепер застосовують helper
без обгортки з боку форми.

Інвентар форм: клієнти й об’єкти використовують компактні поля, контакти
мають Next до примітки. Геометрія, POINT/LINE/AREA і калькулятор
використовують компактні й десяткові поля, а прокрутка до вибраного
елемента на полотні лишається окремою дією. Назва та знижка кошторису,
редактор календаря й документів використовують спільні поля або modifier.
Редактори прайсу та категорій застосовують modifier у прокручуваних
діалогах. CSV-імпорт використовує вибір файла та параметрів, без полів
для редагування CSV-вмісту. Налаштування профілю, нумерації, PDF і
календаря використовують спільний фокус у чинних layout.

Власниками inset лишилися наявні scaffolds і модальні контейнери.
Потрібна перевірка останнього поля, Back/IME, малого портрета, landscape,
великого шрифту та обох тем на APK.

## A4 — українська й англійська

Селектор підтримує System, UA та EN. Мовні ресурси змінюються через
чинний CMP resource environment зі збереженням дерев Compose і чернеток.
Непідтримувані коди системної мови використовують українську. Налаштування
зберігається на пристрої. Перекладено ресурси навігації, реєстрів,
редакторів, календаря, налаштувань, калькулятора, прайсу та PDF. Підписи
шарів, значення інтерфейсу, частину legacy-помилок, а також UI Desktop
перевіряли окремо від паритету XML.

Android отримує мову з приватних налаштувань під час доставки нагадування.
Перекладено вбудовані типи робіт, дії, множину й групові нагадування.
Вибір мови не переплановує нагадування та не замінює вже показані
сповіщення. Android керує системними параметрами наявного каналу.
Ідентифікатор каналу, видимість на екрані блокування та перевірки дій
збережено. Власні назви робіт і контакти залишаються даними користувача.

Прайс і назви категорій лишаються дослівними, включно з українським
демо-прайсом. Локалізуються тільки точні відповідники стандартних одиниць
на екранах і в PDF. Паритет XML не доводить покриття всіх legacy-шляхів.
Серед залишків для наскрізної перевірки є повідомлення окремих
доменних помилок поза основним редактором заміру, діагностичні рядки
і форматування значень на спеціалізованих екранах.

## A5 — регіон, числа й час

У «Вигляд і персоналізація» доступні System, Україна, Велика Британія,
США, Швеція, Польща та Німеччина. На Desktop ця картка доступна через
кнопку налаштувань у заголовку. Регіон читається з локальних preferences.
Режим System використовує метадані форматування ОС на Android та Desktop.
iOS-адаптер використовує поточний ідентифікатор регіону, фізичний iOS-хост
не перевірявся.

Грошові суми форматуються з цілих копійок. Регіон визначає десятковий
розділювач і положення валюти в режимі AUTO. Явні параметри коду,
розташування та двох десяткових знаків мають пріоритет. Збережена валюта
історичного кошторису береться з тієї самої ревізії, що й сума.
Перемикач регіону не конвертує ціни й не записує регіон у БД. Крапка
та кома дозволені в десятковому вводі. Форматування після втрати
фокусу діє на відображення, залишаючи текст чернетки й позицію курсора
під час редагування. CSV і формати запису дат, часу, геометрії та
фінансових значень лишаються за чинними контрактами.

## A6 — мова PDF та переносне відновлення

Наявне поле `language` у JSON `document_preferences.pdfDefaults`
підтримує `ui`, `uk` та `en`. Збережене `uk` і старі записи
без поля далі обирають українську. Невідомий код відхиляється. Значення
переноситься разом з іншими налаштуваннями документа. Попередні збірки,
які розуміють лише `uk`, не можуть прочитати новий вибір `ui` або
`en`. Відновлення старих підтримуваних копій бере чинні дані без
міграції DDL. Налаштування UI та регіону лишаються на пристрої.

У спільному рендері окремо готуються локалізовані підписи для
індивідуального, зведеного, попереднього PDF та демо у налаштуваннях.
Останній вибір мови PDF й регіону застосовується до повторного рендера.
Save, Share та Print використовують результат рендера. Заголовки,
легенди, стандартні одиниці та причини виключень локалізуються без
заміни назв і даних зі збережених ревізій. Суми, джерела замірів,
номери, версії та профілі надалі читаються з чинних frozen-проєкцій.
Наявні PDF-файли не переписуються при зміні параметрів.

## Автоматизовані перевірки

- `git diff --check` і чинний `ci/localization.py check` від бази
  `198c24a5183ae521a375a1ef1feff5e83b316159` пройшли.
- Паритет UK/EN перевірено для 1 544 спільних і 103 нативних
  Android-ключів. Збігаються імена й типи ключів та позиційні параметри
  рядків і англійських plural forms.
- Цільовий локальний прогін Android, Desktop і JVM виконується на
  кодовій ревізії `93228be6887cf1654e1e6610be114544c025170c`.
  Результати прогону та автоматичний QUICK за фінальним SHA
  наведено в [Draft PR #200](https://github.com/aleks-nl5/andrey-ceilings-android/pull/200).
- Android-регресії охоплюють дві мови PDF й новий регіон при повторному
  рендері тієї самої ревізії, та збереження PDF language під час
  переносного відновлення БД. Локальний emulator і Apple simulator
  для запуску цих сценаріїв недоступні.

## Перевірка власником на підписаному APK

- Зовнішня ревізія коду. Особливо перевірити потік Back під час зміни
  сесії та що попередній кадр існує тільки в оперативній пам'яті.
- На Android із підтримкою Predictive Back провести від обох країв,
  скасувати й завершити жест. Перевірити scroll реєстру, підвкладку
  клієнтів, вкладені маршрути, точну ревізію, повернення в календар,
  забруднену чернетку, звичайний Back та пріоритет IME/діалогу.
- Перевірити останнє поле кожної форми у вузькому портреті,
  landscape, зі збільшеним шрифтом і в обох темах.
- Перемкнути System/UA/EN з відкритою чернеткою. Перевірити довгі
  підписи, фокус, accessibility, помилки та нові нагадування у
  закритому процесі. Окремо оглянути вже видані сповіщення.
- Перемкнути регіон під час редагування, ввести кому і крапку, знову
  відкрити екран і перевірити точну суму, валюту та десяткові знаки.
- Перевидати ту саму ревізію PDF з іншою мовою і регіоном. Перевірити
  кожний тип документа, сторінки, логотип, довгі написи, нульову знижку,
  суми, Share, Save, Print і відновлення portable backup.

У цьому середовищі не виконувалася фізична перевірка підписаного APK.
Власник погоджує ручний FULL після окремого рев’ю та приймання.
