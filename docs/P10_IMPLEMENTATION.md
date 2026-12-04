# P10 — CSV прайс Libellaro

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

[Issue #40](https://github.com/aleks-nl5/andrey-ceilings-android/issues/40) · [Draft PR #198](https://github.com/aleks-nl5/andrey-ceilings-android/pull/198) · [Продуктовий контракт](P10_PRICE_CSV_SPEC.md) · [Пакети A–F](P10_CODEX_HANDOFF.md)

## CSV v2 — 20 погоджених рішень (03.12.2026)

Цей контракт замінює wire-format v1 і суперечливі вимоги нижче/в історичному handoff. Власник погодив реалізацію в #198. Без підтримки CSV v1, без міграції БД.

1. Дев’ять колонок, спільні параметри груп/позицій. Нові позиції успадковують порожні параметри групи; наявні зберігають їх.
2. Один UUID на рядок, код окремо, належність позиції — за нормалізованою назвою категорії.
3. Експорт за мовою UI, імпорт розпізнає UK/EN незалежно від UI.
4. Експорт ;, імпорт ; або , через розбір заголовка.
5. Нова категорія потребує окремого рядка; не створювати неявно.
6. Довільний порядок, порожні рядки ігноруються.
7. Вбудована інструкція «Як редагувати CSV», без коментарів у файлі.
8. Колонки в будь-якому порядку; необов’язкові можна видалити.
9. Помилки з рядком, назвою, колонкою, значенням, допустимими варіантами.
10. Старий формат повністю замінено.
11. Тип запису обов’язковий.
12. Обов’язковий заголовок UUID (v2), клітинки можуть бути порожні.
13. Десяткова кома на експорті, кома/крапка на імпорті.
14. Перейменування групи: старе ім’я як однозначний alias, показати в preview, конфлікти відхиляти.
15. Невідомі колонки ігнорувати без повідомлень.
16. Нові групи без параметрів: шт., вручну, без розміщення.
17. Для нового запису порожня одиниця автоматично узгоджується зі способом кількості; явно несумісні значення відхиляти.
18. Prices only: тип, UUID (v2), ціна; код необов’язковий при однозначному UUID.
19. Full: порожня ціна існуючої позиції зберігає ціну; нова позиція і price-only existing вимагають ціну.
20. Очищення типової одиниці існуючої групи лише в UI.

Канонічний UK header: `Тип запису;Категорія;Назва позиції;Ціна;Одиниця;Розрахунок кількості;Розміщення;UUID (v2);Код`.
EN: `Record type;Category;Item name;Price;Unit;Quantity method;Placement;UUID (v2);Code`.
UTF-8 BOM, CRLF, escaping і межі 10 MiB / 50 000 рядків / 16 KiB на клітинку збережено; додаткова межа 256 колонок, невідомі ігноруються. Дублікати розпізнаних заголовків — структурна помилка. Короткі рядки дозволені лише як відсутні кінцеві клітинки; надлишкові — структурна помилка. Номер рядка фізичний (з урахуванням багаторядкових quoted cells). Невідомий тип — відхилення рядка. Формульний escape, tombstones, stale preview, atomic write, frozen documents, currency exclusion без змін. Зміна формату не змінює seed version, SQLCipher, WAL, схему або CI. Підготовка англійських ресурсів не вмикає глобальний EN selector до P11.

## Приймання #502 / 6b5040f4 — 03.12.2026

Xiaomi 12X, QUICK #432 SUCCESS. Власник: 38/57 пройдено, 1 помилка H2 (поворот), 18 пропущено. A1–A4, B1–B8, C1–C4/C6–C7, D1–D2, E1–E3/E6/E8, F1–F3, G1–G7, H1/H3/H4 успішні. A5, C5, D3–D9, E4/E5/E7, F4–F9 не зараховувати. Додатково: підстрибування при chooser, скидання маршруту при повороті в усіх розділах, хибні повідомлення про недоступність БД під час cold start. C5/D5–D7 відхилено структурною перевіркою файлу; D4 — некоректні параметри. Власник вважає причиною незрозумілий CSV UX; фактичний файл не надано, дефект codec не доведено. Згодом погоджено 20 рішень CSV v2, див. вище. CSV v1 та правила ідентичності в цьому технічному виправленні не змінено.

Технічне виправлення за результатами приймання: після підготовки CSV app dialog закривається до Android chooser, з двома кадрами для завершення зміни UI; Activity утримує route state, snapshot лише route IDs; Compose обробляє rotation/window-size без звичайного перестворення Activity; на старті явний індикатор до завершення відкриття SQLCipher, cancellation не є помилкою, чинний шлях diagnostics/restore при реальній помилці збережено. Додано native route/manifest regression; compile/run та повторне фізичне приймання ще потрібні. Після справжнього process death незавершені файлові операції не відтворюються. Повний аудит P11 залишається окремим.

## Демо-прайс — уточнення після APK #502

Усі 22 позиції вже мають ціну, одиницю, спосіб кількості та явний placement (none — допустимий). Для нового каталогу всі п’ять груп отримують явно задані типові одиниці, quantity mode і placement: Полотна — м²/ceiling_area/none; Профілі — м.п./ceiling_perimeter/none; Освітлення — шт./manual/point; Роботи та Додаткові роботи — м.п./entered_length/none. Змішані групи мають типові значення для найпоширенішого сценарію, конкретні позиції лишають власні параметри. Ціни, коди, UUID та семантика наявних позицій не змінені. Marker seed v1 збережено: існуючі каталоги не переписуються автоматично. Спільний persistence proof перевіряє всі п’ять default tuples. У v2 спільні поля GROUP/ITEM, див. погоджений контракт вище.

## Сценарій

Меню ⋯ поруч із категоріями відкриває імпорт та експорт з монохромними іконками. На вузьких екранах і зі збільшеним шрифтом кнопка категорій набуває вигляду іконки з доступною назвою. Діалоги використовують тему прайсу. Пошук і фільтр визначають лише видимий список.

- **Імпорт.** Вибрати файл у системному діалозі → вибрати «Лише ціни» або «Усі параметри» → переглянути п’ять лічильників. Деталі рядків, причини та зміни «було → стало» відкриваються за потреби. Підтвердження змішаного файлу явно застосовує коректні рядки. Якщо прайс змінився, потрібен новий попередній перегляд. Успіх показує коротке повідомлення, частковий успіх відкриває компактний звіт.
- **Експорт.** Вибрати всі або окремі категорії, зокрема порожні → прочитати попередження про відкритий файл → зберегти системним діалогом або відкрити системне меню поширення.
- Ресурси P10 мають українські та англійські варіанти. Поточна продуктова настройка мови зберігає український інтерфейс. Англійський варіант можна перевірити через середовище ресурсів CMP. Android має файловий адаптер. Desktop не показує меню CSV, бо цей host не має чинної інтеграції з платформними діалогами файлів. Наявний iOS стенд перевіряє KMP і SQLCipher.

## Чинний формат v2 та інваріанти запису

CSV v2 використовує дев’ять локалізованих колонок із погодженого контракту вище. Експорт UTF-8 BOM, semicolon, CRLF, десяткова кома. Імпорт UTF-8 з BOM або без нього, LF/CRLF, semicolon або comma за заголовком, десяткова кома/крапка (кома в comma-separated клітинці потребує лапок). Ціна має до дев’яти цілих і двох дробових цифр. Порожня ціна існуючої позиції у full mode зберігає ціну; для нової позиції та prices-only existing обов’язкова. Явний нуль зберігається. Ліміти 10 MiB, 50 000 рядків, 16 KiB UTF-8 на клітинку, 256 колонок. Деталі порціями до 100 рядків з фільтром відхилених.

Початковий апостроф або формульний префікс текстової комірки екранується додатковим апострофом. Імпорт розпізнає це екранування й відхиляє неекранований формульний текст у полях, які застосовує. Для редагування в табличному редакторі зберігайте заголовок, UTF-8, UUID та stable codes як текст. Редактор може видалити апостроф, перетворити ідентифікатор або змінити роздільник.

Ідентичність позиції визначають UUID і стабільний код. Ідентичність категорії визначають UUID і нормалізована назва. Зіставлення враховує soft-delete записи й відхиляє суперечливі та неоднозначні збіги. Нові UUID з файлу мають бути v4. Новий зовнішній код починається літерою ASCII або підкресленням і може далі містити цифри, крапки, підкреслення й дефіси. Для нових позицій із двома порожніми ідентифікаторами застосунок генерує UUID і `custom.UUID` за чинним правилом. Якщо назва вже зайнята, рядок відхиляється. Наявні UUID і коди зберігаються дослівно. Валюта та дані кошторисів поза CSV.

Попередній перегляд прив’язаний до сесії та повного знімка рядків каталогу, включно з tombstones. Підтвердження отримує чинний допуск до БД, захоплює writer lock, звіряє знімок і записує категорії та позиції в одній транзакції SQLDelight. Збій до commit відкочує всю підмножину. Зміни записуються в каталог і доходять до наявних спостерігачів live pricing та P9. Збережені кошториси, ревізії та snapshots вибору позицій зберігають початкові значення. Запити CSV додаються до наявної схеми v31 без міграції.

## Особливості Android

Читання, підготовка preview, експорт і передача файлу мають кнопку скасування; після підтвердження транзакції імпорту окремого скасування немає, щоб не повідомляти про скасування вже виконаного commit. Скасована операція не повертає застарілий результат у новий діалог. Блокувальний SAF I/O використовує best-effort interruption і перевірку cancellation між порціями; сторонній провайдер може ігнорувати переривання. При скасуванні збереження показується попередження про можливий неповний файл. Системне збереження залежить від SAF-провайдера. Провайдер може залишити порожній або неповний файл після помилки чи переривання. Поширення передає тимчасовий дозвіл на читання одного CSV через виділений FileProvider. Відкриття меню поширення підтверджує передачу системі. Приватний кеш поширення зберігається до наступної очистки після 24 годин під час запуску застосунку чи нового поширення. Це дає одержувачу час відкрити URI навіть після закриття системного меню. Звичайний поворот обробляється без recreation Activity, щоб зберегти відкритий діалог та активний сценарій. Вихід із прайсу або справжнє знищення процесу скасовує незавершений сценарій; автоматичний повтор імпорту заборонений.

## Перевірки

Точкові JVM-тести збирають CSV без нового пакета залежностей. Спільний доказ працює на двох файлових базах і підключений до наявних Android, Windows та iOS перевірок SQLCipher. На попередньому HEAD f0825bf3 QUICK #430 був успішним, але shared CSV класи лише компілювалися. Після погодженого рев’ю до вибіркового JVM запуску QUICK додано PriceCsvCodecTest, PriceCsvPolicyTest і PriceCsvPersistenceTest та policy regression їх включення. Додано regression пагінації й переривання блокувального файлового I/O. QUICK #432 SUCCESS на 6b5040f4; новий head після фізичних зауважень потребує окремого QUICK. FULL JVM-набори Android/CMP не змінено. Android file I/O unit-тести входять у чинний `:app:testDebugUnitTest`. Фізичне приймання та FULL очікують окремого рішення власника.

### Локальні результати

| Перевірка | Результат |
| --- | --- |
| Фільтрований `:shared:jvmTest` | Історичний звіт Codex у цьому документі: 23; пізніший опис PR #198: 64. Різні звітні підрахунки локальних запусків не звірено за первинними результатами; не сумувати і не зараховувати як виконання нового HEAD. |
| Фільтрований `:app:testDebugUnitTest` | 3 тести пройшли. Межа читання, скасований picker, помилки доступу, читання й запису. |
| Android debug APK, Android instrumentation compilation, Desktop JVM compilation | Збірка й компіляція успішні. |
| `:shared:verifySqlDelightMigration`, localization guard | Успішно. |
| SQLCipher Android / Windows / iOS, фізичний APK | Виконання очікується на відповідних платформах. Linux WAL-перевірки виконано на JDBC SQLite. |

Після P9 [Android FULL #1416](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47136280505) успішний. [CMP FULL #1153](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/47136280453) також успішний. Статус цих прогонів стосується P9. Статус P10 QUICK прив’язаний до HEAD [Draft PR #198](https://github.com/aleks-nl5/andrey-ceilings-android/pull/198/checks).

## Приймання APK власником

- [ ] Відкрити прайс і ⋯ у світлій та темній темах, на вузькому екрані й зі збільшеним шрифтом. Перевірити категорії, пошук, фільтри, прокручування, FAB та доступні назви дій.
- [ ] Зберегти CSV всього каталогу й окремої вибірки з порожньою категорією при активному фільтрі. Перевірити попередження, системний файл `Libellaro_prices_YYYYMMDD.csv`, відкрити вкладення через системне поширення та перевірити скасування обох дій.
- [ ] Змінити одну ціну зовні та імпортувати в режимі «Лише ціни». Перевірити «було → стало», явний нуль, незмінність назви, категорії, одиниці, UUID і коду, а потім повторити імпорт.
- [ ] Імпортувати «Усі параметри» в незалежний каталог. Перевірити зіставлення демо-позицій, перенесення в іншу категорію, параметри, порожню категорію, новий рядок без ідентифікаторів і повторний імпорт без дублювання.
- [ ] Перевірити файл із коректними, відхиленими та конфліктними рядками. Скасувати попередній перегляд, повторити й підтвердити лише коректні рядки. Перевірити звіт. Окремо перевірити пошкоджений CSV, недоступний файл, помилку запису, скасування та повернення з файлового діалогу після повороту.
- [ ] Скасувати читання/підготовку/запис під час очікування; після скасування не має з’явитися старий preview або повідомлення про успіх. Перевірити попередження про неповний файл, повторний запуск та відсутність кнопки скасування під час commit. Переглянути понад 100 змін і відхилення після них, перемикання сторінок та фільтр відхилених.
- [ ] Порівняти раніше збережені індивідуальні та зведені кошториси, ревізії, PDF і параметри збереженого вибору після імпорту. Перевірити, що новий розрахунок і P9 використовують актуальну ціну, а загальна валюта лишається тією самою.
