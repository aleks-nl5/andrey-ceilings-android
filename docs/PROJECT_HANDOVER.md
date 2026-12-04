# Libellaro — Project Handover

## CURRENT — P10: фінальна CI-перевірка та підготовка до злиття (04.12.2026)

- PR #198 / issue #40, branch `feat/p10-price-csv`, main `734d5f14` (0.6.5); P10 0.6.6, schema v31 / floor v27, SQLCipher/WAL. Owner authorized merge preparation; owner performs merge and decides issue closure. 
- Exact tested SHA `3fc61297601d1ce86ecdb9fb024c85b4db4d065e`: [QUICK #443](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224507646) SUCCESS (5/5 jobs); [Android FULL #1419](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224673066) SUCCESS (3/3); [CMP FULL #1156](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47224707011) SUCCESS (4/4). All job conclusions and relevant verification steps checked. Android shared/JVM, encrypted emulator and signed production open/recovery; Windows JVM/SQLCipher, macOS JVM/desktop and iOS Simulator SQLCipher passed. These runs supersede #441/#1418/#1155. No Re-run or new manual FULL.
- Final review: all 2 P2 + 2 P3 fixed in `e80a0612`; follow-up `43f271fc` only adds explicit generic type to the cancellation test assertion (no weakening); tested SHA differs from that code SHA only in four Markdown files. No further code changes in this merge-preparation documentation commit; record CI evidence against the exact tested SHA, not the new docs HEAD. Normal automatic CI remains unchanged.
- CSV v2, all 20 approved follow-up decisions, nine localized columns, UK/EN, two import modes, atomic partial apply, unchanged frozen estimates/currency/identities, fresh demo seed, shared FAB 6/142 dp, version/history 0.6.6. Owner confirmed no chooser jump and no dashboard loading bars. Final physical APK SHA, final FAB height and targeted read/retry/conflicting-category physical retest not separately confirmed; do not mark unverified manual checklist as passed. CI is not physical-device acceptance.
- After owner merge record actual main SHA and automatic post-merge CI; reconcile P11 planning PR #199 with main without losing approved decisions; P11A/P11B only with separate authorization, no repeated questionnaire. Later branding/Firebase, optimization, removal of historical DB support before audit #191, Android API30–latest sequential matrix including 16 KiB, then release. No change to schema, security, CI policy or version. Earlier current/status sections below are historical where inconsistent.

## Актуальний стан P10 — 04.12.2026 (переважає історичні записи нижче)

- [Draft PR #198](https://github.com/aleks-nl5/andrey-ceilings-android/pull/198), issue #40, branch `feat/p10-price-csv`. Кодова база зрізу `43f271fc4af252bdb2c398c23147af160f68903e`; цей коміт документації не змінює production/test code. Main `734d5f14`, 0.6.5; P10 0.6.6; schema v31, SQLCipher/WAL, floor v27 без змін.
- CSV v2: усі 20 рішень погоджені й реалізовані; 9 локалізованих колонок, UK/EN import, semicolon/comma, defaults, alias matching, price-only/full, preview/partial apply, help, точні помилки. CSV v1 не підтримується. Валюта, збережені кошториси та ідентичність наявних записів незмінні. Демо 5 категорій/22 позиції, лише fresh seed.
- Власник підтвердив: системне поширення більше не спричиняє стрибка екрана; головний екран без смужок. В інших реєстрах компактний тематичний loading bar. FAB прайсу тепер має спільний якір 6 dp справа / 142 dp знизу; фізичне підтвердження остаточної висоти та нових read/retry fixes ще потрібне. Версія та історія 0.6.6 оновлені.
- Фінальне статичне рев’ю: 0 P0/P1, 2 P2, 2 P3; усі чотири виправлення опубліковані в `e80a0612` (залежності rejected GROUP, стани читання прайсу, точність діагностики, документація); регресії додано до існуючих QUICK класів.
- [QUICK #440](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47216609032) SUCCESS 5/5 на `8e6b02c6`; фактичний лог підтверджує PriceCsvCodecTest, PriceCsvPolicyTest, PriceCsvPersistenceTest. [QUICK #441](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47221244336) і [Android FULL #1418](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47221821149) FAILURE, Windows job [CMP FULL #1155](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47221860531) FAILURE на `e80a0612`: однаковий TYPE_INFERENCE_ONLY_INPUT_TYPES_ERROR, PriceCsvPersistenceTest.kt:48, до виконання тестів. CMP #1155 на момент зрізу: in_progress, iOS job in_progress; не зараховувати старий FULL. Обидва FULL були workflow_dispatch; твердження «FULL not dispatched» нижче стосуються попередніх моментів.
- `43f271fc` виправляє тільки тип очікуваного списку в assertEquals; покриття не послаблено. [QUICK #442](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47223980597) на цьому SHA: queued на момент зрізу. Документаційний коміт створить новий HEAD: перевірити фактичні exact-head runs, не переносити статус старого SHA.
- Далі: перевірити останній QUICK, за потреби виправити реальні помилки; коротке повторне рев’ю та APK (FAB, read/retry, конфліктні категорії); після зеленого QUICK — обидва FULL на актуальному HEAD за погодженням власника. Не Re-run старих #1418/#1155. Не Ready/merge/close issue самостійно; не змінювати CI, schema, security або version без дозволу.
- P11 продуктове планування завершено, окремий Draft PR #199 `docs/p11-planning-handover`, `8b77bce7`. Після P10 узгодити спільні docs з main/#199, P11A/P11B реалізувати лише за окремим дозволом, не повторювати погоджені питання. Далі #171/#174 окремо, #193, видалення історичної сумісності БД перед #191, реліз. Повна Android API30–latest матриця (включно з 16 KiB) послідовно, один APK після виправлень.

**QUICK #441 correction (04.12.2026):** run 47221244336 on `e80a0612` failed Android and Windows at shared `compileTestKotlinJvm`: TYPE_INFERENCE_ONLY_INPUT_TYPES_ERROR in `PriceCsvPersistenceTest.kt:48`; iOS and classifier passed, receipt failed as expected. Explicitly type the expected cancellation-state list as `List<PriceCatalogRead>`; same expected value, no removed/weakened assertions, no production or CI configuration change. New exact-head QUICK pending; no FULL dispatched.

**P10 final review corrections (03.12.2026):** owner approved all four findings on `8e6b02c6` (QUICK #440 SUCCESS, all five jobs; actual log includes all three CSV test classes). P2.1 rejected GROUP references now block both old and requested names and implicit existing membership in ALL_PARAMETERS; prices-only unaffected. P2.2 explicit price read Loading/Ready/Failed, localized retry, write guards until ready, cancellation propagated. P3.1 actual invalid/duplicate UUID/code/title/group column diagnostics. P3.2 current v2 docs and status reconciled. Added policy and read-state regression tests to already selected QUICK classes. New exact-head CI and targeted APK verification pending; FULL not dispatched. No schema, security, version or CI configuration change. #199 separate.

**P10 FAB follow-up (03.12.2026):** owner reports price CREATE FAB still differs vertically from Objects and Calculator. Price previously used bottom content padding + 4 dp; replace with shared `CeilingsCreateFabBottomInset = 142.dp` and existing `CeilingsCreateFabEndInset = 6.dp`. Objects and Calculator reuse the same constant without changing their positions; Calendar retains its previous safe-area lower-bound and dialog behavior. Price list reserves the complete painted FAB and Snackbar stays above it. No sizing, theme, version, database, or CI policy changes. Exact-head QUICK and physical confirmation pending.

**P10 owner follow-up (03.12.2026):** owner confirms chooser no longer jumps and dashboard loading bars are gone; exact physical APK SHA not supplied. QUICK #438 SUCCESS on `a9c8f287`. Owner approved Android versionName 0.6.6 (unchanged CI versionCode/suffix policy), UK/EN release 0.6.6 notes in About, VERSION_HISTORY.md update and price CREATE FAB aligned to shared `CeilingsCreateFabEndInset` (6 dp instead of 22 dp; vertical position unchanged). P9 calculator recorded under 0.6.5, P10 under 0.6.6. Main remains 0.6.5/v31; P10 0.6.6/v31. No schema/security/CI change, no FULL/Ready/merge/closure. New exact-head checks and final review pending.

**Owner UX revision (03.12.2026):** remove all newly introduced dashboard loading bars, including upcoming work. Preserve empty reserved value line, cached data, actual error behavior and opening guard; other screens keep the shared loading bar. Owner reports chooser jump persists. Prior confirmed HyperOS resolver workaround is P7B commit `4669ccb3` / P7B_IMPLEMENTATION.md (system bars ignoring visibility). Root already uses stable insets; extend that approach to price list, floating bottom navigation, object/client and ceiling registry Android hosts. Keep editor IME/cutout and backup/PDF/CSV export security/lifecycle unchanged. PDF dialog itself not modified; device confirmation of current chooser fix required, no claim of root-cause proof for current reproduction. Owner's latest checklist reports all other checked items passed; exact APK SHA not supplied. QUICK/FULL status belongs to exact head only.

**Shared loading indicators (03.12.2026):** owner extended startup/read loading UX to estimates, ceilings, calendar and objects/clients. Shared `CeilingsLoadingBar`: 3 dp, primary color, compact padding; used by dashboard, price list, registry lists, calendar, project details, and ceiling quote/finance placeholders. Keep cached real values and actual error/retry states; Android objects/clients now distinguishes loading, failed read and empty result via existing cache flow without changing legacy repository contracts. QUICK #436 failed localization gate on the newly introduced price DB unavailable literal; moved it to UK/EN resources, no CI/baseline change. New exact-head checks and APK acceptance pending.

**Startup UX follow-up (03.12.2026):** owner rejected full-screen spinner/technical message. Keep normal themed dashboard; small indeterminate linear indicators in loading tiles/calendar and price catalog until database/rows ready. Other restored routes keep their route and show only a compact bar until database ready. Navigation/quick-create/search guarded during startup; actual open failures still reach diagnostic/recovery UI. No change to SQLCipher opening, security, database schema, CSV policy, or CI. Physical verification pending.

**P10 CSV v2 (03.12.2026):** owner approved all 20 follow-up decisions and implementation in #198. Nine localized columns, flexible headers/delimiters, defaults, alias matching, help and row diagnostics; v1 wire compatibility removed. Existing catalog/schema/security unchanged. See P10_PRICE_CSV_SPEC.md; exact-head QUICK and physical/native acceptance pending. #199 separate; no FULL, merge, or issue closure.

**P10 demo catalog follow-up:** all five fresh-seed categories now have explicit valid defaults; all 22 existing item definitions and prices unchanged. Existing installed catalog is never reseeded (marker unchanged). Shared persistence proof checks the five tuples; new exact-head QUICK and physical/native verification pending. Simplified localized CSV v2 approved and implemented in subsequent update above.

**P10 APK #502 / 6b5040f4 (03.12.2026):** Xiaomi 12X, 38/57 pass, H2 fail, 18 skipped. QUICK #432 SUCCESS on that SHA. Owner reported chooser jump, app-wide rotation reset and false cold-start database errors; targeted host/navigation/loading/chooser fixes added, new head not yet accepted. CSV editing UX requires separate decision; C5/D4/D5–D7 not proven codec defect, do not mark as passed. CSV format and schema unchanged. See [P10 implementation](P10_IMPLEMENTATION.md). FULL not dispatched; P11 planning #199 separate.

**P10 review follow-up, 03.12.2026:** owner approved P2.1/P2.2/P3.1/P3.2. Added targeted CSV QUICK classes and policy guard, cancellable non-commit operations with stale-result suppression and best-effort SAF interruption, bounded detail pages with rejected-only filter, monochrome menu icons. Historical QUICK #430 passed on f0825bf3, not evidence for the new head. P9 post-merge Android #1416 / CMP #1153 SUCCESS. Exact-head QUICK, owner APK, re-review and authorized FULL pending. Version/schema/security and FULL gates unchanged; no manual FULL, Ready, merge or issue closure. P11 planning in #199 remains separate and must be preserved during reconciliation.

**P10, 03.12.2026.** CSV-прайс [#40](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40) реалізовано в [Draft PR #198](https://github.com/aleks-nl5/andrey-ceilings-android/pull/198) на `feat/p10-price-csv`. [Реалізація, результати та APK-чекліст](P10_IMPLEMENTATION.md) доповнюють попередній зріз P9 нижче. Для P10 потрібні незалежне рев’ю, приймання APK власником і окремо погоджений FULL.

**Історичний зріз: 03.12.2026, 16:17 CET. P9 об’єднано з main; pre-merge QUICK + Android/CMP FULL успішні, post-merge FULL ще не завершені. P10 сплановано.**

## 1. Поточний стан

- Проєкт Andrey Ceilings; застосунок Libellaro. Слоган: From measurement to masterpiece. — Від заміру до шедевру.
- Репозиторій: [aleks-nl5/andrey-ceilings-android](https://github.com/aleks-nl5/andrey-ceilings-android).
- Архітектура: KMP + CMP, Android-first; Windows/iOS — спільні контракти й CI, повноцінний продуктовий випуск відкладено.
- P9 merge / main перед документаційною актуалізацією: `235af50ce338c9cccec5c0789c8db3971ec75f5b`; історичний merge P8B #195: `78bee4944c895eb599ebdbdfe599a0c4dc4208c8`.
- Main: версія 0.6.5; БД SQLDelight + SQLCipher v31, `libellaro.db`, WAL. Мінімальна підтримувана версія встановленої БД та переносних копій — v27. Не видаляти дані автоматично; старіші й майбутні версії відхиляти без руйнування live DB.
- [PR #195](https://github.com/aleks-nl5/andrey-ceilings-android/pull/195) merged. #177, #114, #137 закриті. #143A (issue #143) та #145 закриті раніше.
- P9: [PR #197](https://github.com/aleks-nl5/andrey-ceilings-android/pull/197) merged власником; [#139](https://github.com/aleks-nl5/andrey-ceilings-android/issues/139) ще відкрито на момент перевірки, формальне закриття за погодженням. Exact tested SHA `99d39478d83c85507efb6b5c7f30bcd6a4335b6d`, 0.6.5/v31. APK #468 / cad9579c: 22/22, уточнення ручних додаткових матеріалів та загальна працездатність підтверджені окремо (точний SHA повторного APK не зазначено). P10 сплановано, реалізацію не почато.

## 2. Завершений P8B

- Зашифрований універсальний профіль майстра/компанії, логотип, графічний підпис (не КЕП), незмінні знімки реквізитів і валюти кожної ревізії.
- Конструктор нумерації, ручні префікси або ініціали, спільні/окремі річні лічильники, без повторного використання виданих номерів; preview не резервує номер.
- 132 підтримувані валютні коди з двома десятковими знаками. Зміна валюти не конвертує ціни, не переписує ревізії. Змішані валюти не сумувати.
- Єдиний PDF для індивідуальних і зведених кошторисів: графічний підпис, компактна комерційно-технічна верстка, типові примітки, умови оплати, строки робіт, гарантійні умови. Локальні правки експорту не змінюють загальні налаштування. Порожні/вимкнені блоки пропускаються.
- 15 іконок робіт, нічні події, чернетки редакторів у пам’яті під час повороту. Помаранчева точка інтеграцій #E5B971 в обох темах на спільній іконці налаштувань, батьківській і відповідній дочірній картках.
- Переносний намір використання нагадувань/free-busy та призупинення правил синхронізації. Дозволи, системні календарні ID, мапінги, будильники — локальні пристрою. Відновлення вимагає явного підтвердження, від’єднання не видаляє зовнішні події. Застарілі/невідомі наміри обробляються консервативно.
- Вузькі міграції v27→28→29→30, безпечне перейменування внутрішньої БД, незмінні ключі та формат backup. Підписки SQLDelight перенесено поза Main для збереження плавності анімацій під час restore. Демо-каталог: 22 позиції, 5 груп, одноразовий seed.

## 3. Приймання та CI

Власник підтвердив основне фізичне приймання 68/70 (коміт у звіті `eee3b5e5`, APK не ідентифікований) і точкове 35/39 (APK #442, `3b5df4a6`), в обох — 0 помилок. H4/H7 і F1–F4 пропущені: фізичне відновлення старих копій, чиста інсталяція, перенесення на інший телефон. Не зараховувати пропущене як перевірене. Окремо власник підтвердив усунення зависання анімацій після виправлення `b23d5104` (номер APK повторної перевірки не зазначено). Наступні виправлення — тести/CI/документація, не зміни runtime.

Підтверджені CI на одному кодовому SHA `cc5683d772338f07a008235c5273c3ba118172fc`:

| Перевірка | Результат |
|---|---|
| [QUICK #393](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46713337073), attempt 2 | SUCCESS |
| [Android FULL #1410](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46714218873) | SUCCESS, включно з signed release production recovery |
| [CMP FULL #1147](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46714258798) | SUCCESS, Windows/macOS/iOS |

Фінальний pre-merge SHA `73e8e1c865bd69c9868918b3cf874ff3c3c07fa9` додає виключно сім Markdown-документів. QUICK #394 скасовано; QUICK #395 на цьому SHA не зелений: Android/Windows/classifier успішні, iOS cancelled/abandoned, підсумковий guard відхилив неповне виконання. Причина скасування iOS невідома. Не приписувати цьому документаційному SHA три зелені CI; повні докази належать `cc5683d7`.

За рішенням власника PR об’єднано без очікування нових FULL. Автоматичні post-merge [Android #1411](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46724836442) і [CMP #1148](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46724836386) на `78bee494` — обидва SUCCESS, повторно підтверджено 03.12.2026. Це докази P8B, не P9. Не запускати вручну нові FULL без погодження.

QUICK після P8B додатково компілює release instrumentation без підпису та виконує вибіркові JVM-тести налаштувань документів, попереджень і підтримуваних міграцій. FULL не послаблено. Не плутати компіляцію з виконанням native тестів; мінімізувати крихкі UI-тести, зберігати доменні, фінансові, SQLCipher, recovery та PDF докази.

Деталі: [P8B_FINAL_ACCEPTANCE.md](https://github.com/aleks-nl5/andrey-ceilings-android/blob/main/docs/P8B_FINAL_ACCEPTANCE.md).

## 4. Автономні нагадування — підтверджений код, не нова задача реалізації

AlarmManager `setExactAndAllowWhileIdle` + BroadcastReceiver забезпечують пробудження процесу; WorkManager підтримує фонова актуалізацію раз на 12 годин, додатковий щоденний будильник, рухоме семиденне планування повторюваних подій і до 128 найближчих унікальних моментів пробудження. Перепланування після boot/unlock, оновлення, зміни часу/часового поясу; перевірка актуальності, dedup та privacy. Інтернет і постійний процес не потрібні. Потрібні дозволи на сповіщення й точні будильники; force-stop, гібернація, OEM обмеження, вимкнений телефон можуть перешкодити доставці. Після reboot — після першого розблокування. Передрелізний фізичний soak 24–72 години без відкриття застосунку запропоновано для #191; ще не погоджено як окрему реалізацію, не підтверджено тестом.

## 5. Завершений P9 — приймання та рев’ю

[#139](https://github.com/aleks-nl5/andrey-ceilings-android/issues/139), [PR #197](https://github.com/aleks-nl5/andrey-ceilings-android/pull/197), [актуальний продуктовий контракт](P9_CALCULATOR_SPEC.md), [реалізація та чекліст](P9_IMPLEMENTATION.md), [історичний handoff Codex](P9_CODEX_HANDOFF.md).

- Одна незалежна стеля, усі три форми, глобальна точність, явний вибір полотна/профілю (без підстановки), активний прайс, автоматичні кількості основних матеріалів з ручними overrides; додаткові полотно/профіль лише вручну без reset; знижка %/сума. Цілі копійки/міліодиниці, неповний підсумок окремо, експорт лише повного валідного розрахунку. Жодних бізнес-записів, номерів чи ревізій.
- Верхня смуга: «Калькулятор стелі» до валідності, 260 ms перехід до живої суми й дворядкових площі/периметра; сума переходить до нижньої картки при скролі, метрики залишаються. RestartAlt, COMPACT 56 dp, тема й градієнт наявних екранів. Довжини два стовпчики, IME Next, AB вертикально вгору, числові поля центровані/select-all, штатний bringIntoView.
- Картки без контурів, селектори titleMedium зліва одним рядком/ellipsis, пошук «Пошук», категорії по центру. Після вибору фокус на кількість; постійна зона скидання для основних матеріалів та інших автоматичних позицій; додаткові полотно/профіль без неї; поля кількостей 59 dp, внутрішній відступ 4 dp, проміжки 2 dp, правий відступ картки 6 dp, зони іконок 48 dp. Порожня кількість — лише червона рамка. Деталізація перед підсумком, креслення внизу.
- Share FAB без entry fade; тільки валідний результат, три дії, ×, Back/тап/дія закривають меню. Спільний правий якір Share/CREATE в калькуляторі, об'єктах, клієнтах і календарі: 6 dp до області малювання, 16 dp до кола, на 16 dp правіше попереднього; вертикальна позиція незмінна. При IME Share прихована. Діалог календаря об'єкта не змінено.
- `QuickCalculatorSession` утримує каталог і розрахунок за межами вкладки після першого входу. Результат тільки для точного збігу draft/precision/catalog; без дискового кешу, застарілих сум чи ослаблення транзакційної перевірки експорту. Чернетка in-memory, очищення при reset/кінці процесу/заміні сесії. Поворот зберігає чернетку, але не гарантувати відсутність короткого перезавантаження host.
- Три зашифровані переносні параметри: креслення екрана/PDF, деталізований текст; усі типово увімкнені. Попередній PDF A4 — дозволені реквізити/логотип, праворуч площа+периметр без кутів, креслення до 180 pt, компактні відступи, таблиця, підсумок, примітка. Нульова знижка не друкується також у copy/share. Спільний PDF BETWEEN logo піднято на 8 pt. Без клієнта/об'єкта/номера/підпису/банківських та юридичних даних/умов.
- Фінальне статичне рев’ю 03.12.2026: 0 P0, 0 P1, 1 P2, 2 P3. Власник погодив усі виправлення. Коміт коду `e9f569da`: QUICK виконує `QuickCalculationTest` і `QuickCalculatorStoreTest`, додано guard їх включення; `selectQuickCatalogInvalidations` спостерігає тільки price_items, price_groups, document_preferences. SQLDelight працює на рівні таблиць, тому інші зміни document_preferences теж можуть викликати оновлення. Регресія перевіряє відсутність інвалідацій від об’єкта, профілю майстра та окремих налаштувань калькулятора; зміни ціни, групи та валюти інвалідують. Утримання сесії, точна відповідність snapshot, повторна транзакційна перевірка експорту, схема v31 і версія 0.6.5 незмінні. FULL і решта чинних тестів/гейтів не послаблені.
- Наступний крок: перевірити post-merge FULL, за потреби розібрати регресії; P10 технічна підготовка на актуальному main, окремий Draft PR після дозволу на реалізацію. Не зараховувати неперевірене.

### Аудит FULL — рішення власника

Власник: P2.1 (додаткові фізичні міграції Windows/iOS) відкласти до окремого платформного аудиту #138, не блокувати Android-first P9; підтримувані Android v27–v31 та наявні JVM/SQLCipher перевірки залишити. P2.2 (цільовий restore-тест активної підписки калькулятора) не включати без окремого погодження: чернетка не персистується, питання лише про життєвий цикл читання/відмову від старого snapshot. Чинні загальні restore/quiescence/recovery тести та окремі retire/export тести калькулятора залишаються обов'язковими; окремий інтеграційний доказ не заявляти.

Виконано погоджені P2.3/P3.1/P3.2 у `9f2e0923` + `15d25c8f`: Android PDF instrumentation зберігає обидва zero-discount сценарії, додає percent 12.5% і fixed 123.45, перевіряє subtotal/discount/total в layout і у фактичному PDF через PdfRenderer textContents на API 35 (FULL runner API 35); A4, pagination, confidentiality та drawing-height assertions залишено. Для трьох layout entry points (individual/consolidated/preliminary) перевіряються реальні image bounds BETWEEN: y=27pt (35−8), горизонтальний центр A4. Додано тільки внутрішній read-only accessor для bounds; верстка не змінена. JVM regression: реальні зміни геометрії/елемента/розміщення точки не інвалідують каталог; перейменування групи й зміна валюти доходять до observer, чернетка та суми зберігаються, застарілий export basis відхиляється. Наявні тести/гейти, версія 0.6.5, v31, UI та бізнес-логіка без змін. Нові exact-head QUICK і Android/CMP FULL підтверджено нижче; FULL не запускати без дозволу.

### Фінальні CI P9

| Перевірка (точний SHA 99d39478d83c85507efb6b5c7f30bcd6a4335b6d) | Результат |
|---|---|
| [QUICK #426](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47111926697) | SUCCESS, 5 jobs |
| [Android FULL #1415](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47112161625) | SUCCESS, instrumentation first AVD, production signed release open/recovery |
| [CMP FULL #1152](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47116762809) | SUCCESS, Windows/macOS/iOS, receipt |

FULL #1413: PDF 12,5% vs 12,50%; виправлено спільним форматером відсотків для всього застосунку (10%, 12,5%, 12,05%, 12,55%; гроші незмінні). FULL #1414: timeout у QuickCalculatorStoreTest; тестова file-backed WAL БД, точні predicates і diagnostics, timeout не збільшено. Причина гонки не доведена. Фінальні jobs/receipts успішні; новий документаційний SHA ще не має цих exact-head доказів. Новий FULL вручну не запускати.

### Post-merge стан

Власник об’єднав PR #197 на `235af50ce338c9cccec5c0789c8db3971ec75f5b`. Автоматичні [Android FULL #1416](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47136280505) IN PROGRESS та [CMP FULL #1153](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47136280453) QUEUED на merge SHA при перевірці. QUICK #427 на документаційному 78928a70 CANCELLED, #428 QUEUED; не зараховувати як успішні. Не зупиняти поточні CI, не запускати manual FULL. Перевірити реальні результати перед наступним production merge. Новий документаційний коміт не змінює runtime, тести чи CI.

## 6. Дорожня карта після P9

| Задача | Напрям |
|---|---|
| [#40 — P10](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40) | Імпорт/експорт CSV прайсу, 16 рішень + UUID/conflict clarification; [специфікація](P10_PRICE_CSV_SPEC.md). Наступний етап перед #138; P9 merged, потрібен дозвіл на реалізацію. |
| [#138](https://github.com/aleks-nl5/andrey-ceilings-android/issues/138) | Аудит залишкових Android-only екранів, завершення Android-first CMP/KMP, end-to-end та стабілізація |
| [#193](https://github.com/aleks-nl5/andrey-ceilings-android/issues/193) | Performance & CPU Optimization: вимірювання, потоки/ядра, RAM, кеш, IO, backup/restore, енергія |
| [#191](https://github.com/aleks-nl5/andrey-ceilings-android/issues/191) | Security, Quality & Release Readiness Audit (після #193 і погодженого функціонального scope) |
| [#174](https://github.com/aleks-nl5/andrey-ceilings-android/issues/174) | Firebase App Distribution, оновлення, Crashlytics, окремі погоджені етапи F0–F6 |
| [#171](https://github.com/aleks-nl5/andrey-ceilings-android/issues/171) | Решта айдентики, юридична перевірка назви перед публічним поширенням |

Усі ці задачі відкриті. Порядок Firebase/брендингу щодо фінального RC-аудиту ще погодити, бажано щоб аудит охопив фактичний релізний scope. Windows/iOS продукт, KЕП та інші незалежні напрямки не включати автоматично. Публічний випуск не оголошено.

## 7. Правила роботи

- Спочатку актуальні `AGENTS.md`, `docs/PROJECT_ROADMAP.md`, канонічний issue і реальний GitHub state; попередні CURRENT-позначки в документації можуть бути історичними. Підтверджувати SHA та CI фактично, не припускати.
- Погодження UX/продукту → технічний аудит → bounded draft PR/CodeX handoff → незалежний review → власник тестує підписаний APK → QUICK та FULL за погодженням → власник merge. Зберігати локалізацію спільних ресурсів, узгоджені стилі та навігаційні практики; не дублювати бізнес-логіку.
- Не змінювати шифрування/restore/схему/версію без необхідності й погодження, не вводити silent destructive fallback, не створювати fake compatibility. Не переписувати незмінні ревізії. Не запускати FULL самовільно, не зливати й не закривати задачі без погодження.
- Для нового чату: P9 merged; перевірити актуальний main і post-merge CI. Прочитати AGENTS.md, PROJECT_ROADMAP.md, P10_PRICE_CSV_SPEC.md та #40. P10: технічний аудит і окремий Draft PR/завдання Codex після дозволу на реалізацію. Не повторювати продуктові питання. #139 не закривати без погодження.
