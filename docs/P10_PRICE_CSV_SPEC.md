# P10 — CSV прайс Libellaro

**P10 final review corrections (03.12.2026):** owner approved all four findings on `8e6b02c6` (QUICK #440 SUCCESS, all five jobs; actual log includes all three CSV test classes). P2.1 rejected GROUP references now block both old and requested names and implicit existing membership in ALL_PARAMETERS; prices-only unaffected. P2.2 explicit price read Loading/Ready/Failed, localized retry, write guards until ready, cancellation propagated. P3.1 actual invalid/duplicate UUID/code/title/group column diagnostics. P3.2 current v2 docs and status reconciled. Added policy and read-state regression tests to already selected QUICK classes. New exact-head CI and targeted APK verification pending; FULL not dispatched. No schema, security, version or CI configuration change. #199 separate.

**03.12.2026 — 16 основних продуктових рішень та уточнення UUID/конфліктів погоджено власником. Первинне планування v1; дозвіл на реалізацію v2 надано після приймання #502.** Один етап / один Draft PR після завершення P9 (#139, PR #197), перед залишковим #138. Android-first, shared KMP/CMP. #37, #39, #41, #42 поза scope. Не змінювати завершений P9, фінансові інваріанти чи CI.

## Погоджені рішення (канонічні)
1. Merge/upsert, без видалення відсутніх у файлі.
2. Лише CSV UTF-8, не XLSX.
3. Експорт усіх активних або вибраних категорій разом з позиціями, включно з порожніми категоріями.
4. Повні чинні параметри позицій і категорій, immutable UUID/code; без розширених фінансових полів.
5. Валюта НЕ експортується/імпортується; числа без FX, загальна валюта застосунку не змінюється.
6. Тільки версіонований власний формат Libellaro, доступний для редагування у сторонніх редакторах; без mapping wizard/окремого шаблону.
7. Два режими: лише ціни / всі параметри.
8. Лише ціни: існуючі позиції, нові пропускаємо; не створюємо/редагуємо категорії.
9. Позиції: UUID або stable code; якщо різні записи — конфлікт. Не match by title. Не переписуємо існуючі UUID/code.
10. Категорії: UUID або нормалізована назва, якщо різні записи — конфлікт. Існуючий UUID зберігаємо.
11. Відхиляємо невалідні/конфліктні записи, дозволяємо коректну підмножину лише після явного підтвердження; структурно пошкоджений файл блокує весь імпорт.
12. Чинна валідація ручного редактора; жодного обходу. Frozen individual/consolidated/revisions/PDF і measurement selection snapshots не перезаписуються. Live pricing використовує актуальний сумісний каталог і чинні drift warnings.
13. Мінімалістична статистика new/updated/unchanged/skipped/rejected, деталізація згорнута за замовчуванням; old→new та причини.
14. Меню ⋯ на головному екрані прайсу, монохромні іконки, остаточне місце перевірити в UI.
15. Повний успіх — коротке сповіщення, частковий — компактний звіт із згорнутою деталізацією.
16. Експорт: системне збереження або поширення.

17. Новий ITEM без UUID і code: у full mode генерувати UUID і stable code як при ручному створенні; якщо назва вже зайнята — rejected/conflict, не match/update by title. Новий GROUP без UUID: match за normalizedNameKey або generate UUID. Ідентифікатори наявних рядків незмінні; користувач не генерує UUID вручну. ITEM може посилатися на нову категорію без UUID через однозначну нормалізовану назву GROUP. У price-only нові записи пропускаються. Повторний імпорт файлу без ідентифікаторів не дублює позиції: конфлікт назви, не автоматичне оновлення; повторний експорт видає згенеровані ID. Ізолювати політику matching від parser/UI/persistence для майбутньої зміни за відгуками.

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

## Початковий статичний аудит (main f4defb225476c17c1f09da273cb17ba5b6ffe31c)
- `shared/.../db/BusinessRepositories.kt`: PriceRepository.createInGroup генерує newRecordUuid(), updateConfigured має CAS id/uuid/code/updatedAt, updateSalePrice змінює тільки price. Для імпорту потрібен вузький shared API створення з перевіреним зовнішнім UUID; не змінювати UUID наявних рядків і не ламати звичайний create.
- `shared/.../db/PriceGroupRepository.kt`: create теж генерує UUID, update CAS; normalizedNameKey, defaults і active group ownership. `PriceGroups.sq` має insertConfiguredItem з UUID, insertGroup з UUID, claimCatalogWrite, унікальність активних назв, monotonic updatedAt. Спочатку writer gate, потім coherent read/revalidation і один write transaction. Перевірити всі unique indexes, tombstones, nested transactions і session lifecycle на актуальному main після P9.
- `shared/.../prices/PriceCatalogScreen.kt`: shared pinned header з back/title/subtitle/«Категорії», search та адаптивні фільтри, add FAB. Рекомендоване місце ⋯ праворуч від «Категорії» в наявному заголовку; перевірити вузькі екрани, EN/UK, font scale і обидві теми; не додавати toolbar, не змінювати FAB/scroll/search. CeilingsPopupMenu та наявні діалоги/іконки.
- Android `PriceListScreen.kt` і desktop Main.kt — hosts shared screen; Android file adapters thin, commonMain без Context/Uri/FileProvider. `EstimateDocumentExport.kt` є прикладом системного save/share, не розширювати PDF provider до довільних шляхів. #42 native product не входить.
- `MeasurementElementProof.kt` має assertion, що catalog edits не перезаписують selection snapshot. P4A/P5D specs фіксують immutable documents / live calculation. Це статична перевірка, не нові результати тестів.

## Чинний технічний контракт v2
- Єдиний підтримуваний wire-format — дев’ять локалізованих колонок CSV v2, визначених вище. Один UUID на GROUP/ITEM; ITEM посилається на категорію за нормалізованою назвою. Не експортувати local IDs, timestamps, tombstones, currency, фінансові документи, клієнтів чи інші дані. Порожні параметри наявних записів зберігаються, нові використовують погоджені defaults; ціна обов’язкова для нового ITEM і наявного ITEM у prices-only, явний нуль допустимий. Канонічні golden fixtures v2; внутрішні enum tokens стабільні, зовнішні UK/EN локалізовані.
- RFC 4180-подібне quoting, strict UTF-8 (optional BOM на читанні, BOM на експорті), semicolon canonical output, імпорт semicolon/comma за заголовком, CRLF export, LF/CRLF import, десяткова кома на експорті, кома/крапка на імпорті без grouping/scientific значень. Не locale-dependent parse. Не обрізати текст мовчки. Reversible formula-safe escape для текстових клітинок (=,+,-,@,tab,CR/LF та початковий apostrophe), точний roundtrip; quoting сам по собі не захист.
- Proposed bounded parser: max 10 MiB raw, 50k records, 16 KiB/cell; перевірити на фактичних обмеженнях UI/БД, bounded errors/preview, strict UTF-8, reject unsupported version/header/invalid quoting/truncation, не покладатися на filename/MIME. Semantic invalid row — rejected; структурний збій — весь файл rejected. Усі ліміти задокументувати, no partial write.
- Strict identity: supplied UUID/code validate; blank UUID+code explicitly allowed for new ITEM, blank UUID allowed for GROUP per decision 17. Якщо заповнено лише один item identity field, дозволяти безпечний match за ним, але для справді нового ITEM з неповною ідентичністю — rejected (консервативний технічний default, перевірити до коду). Не генерувати ID замість невалідного непорожнього значення. detect duplicate source UUID/code/title keys/group keys, conflicting matches, tombstones/retired UUID/code не воскресають; reject ambiguous mappings і залежні ITEM від rejected GROUP у full mode. Зберігати imported UUID/code для справді нових рядків; для existing target зберігати його UUID/code. Не використовувати UUID/code як довільний SQL. Повторний імпорт ідентичного файлу з ID — no-op; для записів без ID повторний імпорт не створює дублікатів (див. 17); не bump updatedAt для unchanged. Group name matching через чинний normalizedNameKey; item title тільки uniqueness validation. Консервативно reject колізії перейменування (без swaps/автоматичного overwrite). Full mode validate dependencies; price-only не змінює структуру, match identity/price, reject identity conflicts, ignore non-price edits, report skipped new. Валідувати price через PriceCatalogRules, PriceParameters та DB constraints; exact 0 allowed.
- Preview без DB writes: coherent catalog incl identity/tombstone state, immutable plan bound to session and content fingerprint, old/new details on demand; before apply take writer gate then reread same relevant state, reject stale plan and require fresh preview. Accepted subset writes group first then items in one SQLDelight transaction, rollback on unexpected DB/IO/cancel error before commit; no silent runtime skipping. Distinguish committed success from cancelled/unknown UI response; no duplicate apply, no partial database state. Test same-timestamp changes, concurrent edit/restore, session retirement, cancellation and repeated confirm. Reuse shared validation/CAS and DB locks; no raw SQL bypass or destructive reset. No schema migration presumed necessary, confirm on final audit; no version bump/schema floor change without owner approval.
- File UX: choose source via SAF, mode and preview; no URI lifetime past session, bounded IO off Main, parser on bounded Default, stale results suppressed. Export from coherent snapshot, whole/selected categories independent of search, show plaintext privacy warning before save/share (prices, no SQLCipher protection, no currency conversion). Use text/csv, sanitized Libellaro_prices_YYYYMMDD filename, narrow share cache path/temporary grants, cleanup after safe lifetime, no plaintext logs; handle cancel/permission/short write/ENOSPC/provider errors honestly (external SAF provider may retain partial file; do not claim atomic external write). Existing UI patterns, shared resources UK/EN, accessibility, compact error states; no paid services or new libs unless justified.
- Regression: common parser golden, BOM/UTF8, delimiter/quoted comma/newline/quote, invalid headers/encoding/size/number/formula escape, empty groups, zero, duplicates, tombstones, UUID/code and group conflicts, price-only, full add/update/move/defaults, no-op/roundtrip two independent DBs, partial preview and dependency errors, atomic rollback after injected failure, stale preview and concurrent/restore lifecycle. Assert frozen individual/consolidated docs and selection snapshots identical, live pricing refreshed. Real encrypted Android/Windows/iOS shared persistence tests, targeted Android SAF/share and minimal UI tests per existing policy. Exact-head QUICK, owner APK, independent review, owner-authorized FULL. No autonomous manual FULL, Ready/merge/closure.
- Acceptance: import/export full and subset incl empty category, edit price externally and reimport, new/matched categories across devices, no duplicate repeated import, price-only no structural changes, mixed valid/invalid with confirmation, malformed rejected, frozen history identical, save/share and cancellation, both themes/UK/EN and narrow screens. Do not mark checks passed until evidence.

## Order / handover
P9 PR #197 merged; main `734d5f14`, version 0.6.5/v31. P10 implementation in Draft PR #198, version 0.6.6/v31, final review follow-up approved. P11 planning #199 separate; reconcile current handover/roadmap before P11. Then P10 → #138/P11A/P11B as approved → separate #171/#174 → #193 → historical DB cleanup → #191 → Android release gate. No autonomous FULL, Ready, merge or issue closure.
