# P8A · Технічний аудит

База аудиту — `cd8ab6c9`, відкритий Draft PR #190. Початковий Settings має один Android scroll container та змішує Compose, SAF, SQLCipher і резервування. PR #189 відкритий окремо й змінює календарний store та його тест.

| Початкова точка | Джерело стану й інтеграція P8A |
| --- | --- |
| Тема, мова | Наявний ThemeMode з MainActivity і AppLanguageState з AndroidAppLanguageStorage. Root використовує явні меню вибору; решта AppHeader зберігає поточну поведінку. |
| Прайс | Чинний AppRoute.PRICES та його CMP редактор. Повернення через історію навігації. |
| Календар | CalendarStore, AndroidCalendarIntegrationHost, calendar_display/showWeekNumbers. Погоджені редактори й правила збереження з чинних P7 компонентів. |
| Точність, нумерація | measurement_precision із AppRoot, включно зі скиданням capturedCalculatorPrecision, та чинна інформаційна секція #143A. |
| Головна панель | dashboard_preferences/layout, наявний P6C редактор та callback збереження. |
| Резервування й відновлення | Наявні PortableBackupManager, SqlCipherRestoreManager, BackupPasswordStore, AutomaticBackupSettings і AutomaticBackupScheduler. Android володіє SAF і ресурсами, спільний UI викликає дії через callbacks. |
| Стан БД та діагностика | Чинні запити та PASSIVE checkpoint, перевірений SQLCipher snapshot і перевірка звичайним SQLite, локальний DEBUG-журнал. |
| Про застосунок | Android PackageManager для версії та збірки. Офлайн-історія з VERSION_HISTORY.md, історії versionName і задокументованих функцій. |

Дочірній маршрут Settings має стабільний ID і визначеного батька у AppNavigationState. Системний і екранний Back користуються цим самим станом. Кожна сторінка має власний збережуваний scroll state та спільний каркас з одним власником insets/градієнта на кожному краї. Native launchers монтуються поза дочірніми маршрутами. Паролі та підготовлена копія не входять до saved state; після загибелі процесу операцію з утраченими тимчасовими даними потрібно почати знову.

## Реалізація

- `CeilingsScreenScaffold`, `CeilingsPinnedContent`, тема Libellaro, `CeilingsPopupMenu` і `ContextFeedbackIcon` визначають каркас, меню та довідку. Сторінки Settings мають власний вимірюваний заголовок з Back і використовують чинний нижній градієнт та навігацію Android. Глобальний пошук доступний з інших чинних заголовків застосунку.
- Робочий календар, нагадування й системний календар стали дочірніми сторінками того самого P7 UI. Номер тижня застосовується відразу на батьківській сторінці. Дозволи й системна інтеграція залишаються в чинному Android host. Погоджений P6C редактор панелі використовується як сторінка з тією самою моделлю, перетягуванням, кнопками порядку, прев’ю та скиданням.
- `SettingsPlatform` передає в commonMain дані й команди. Android ViewModel зберігає операцію SAF під час зміни конфігурації. Паролі на екранах маскуються, зберігаються лише до підтвердження або закриття форми та не серіалізуються. Буфери пароля й вмісту очищуються після використання чи втрати контексту, а відновлена сесія доходить до чинного `onDatabaseReplaced`.
- Історія версій охоплює зафіксовані `0.6.0`–`0.6.3`. Джерела — `versionName` в історії Git, `VERSION_HISTORY.md` і реалізації P5/P6/P7 на гілці. Суфікс CI залишається у версії збірки. Наступний підтверджений випуск додається до `AboutSettings.kt` і `composeResources/values/settings.xml`.
- Офлайн-відомості про ліцензії спираються на runtime-залежності Android, репозиторій шрифту й SQLCipher Android 4.19.1. У його бінарному артефакті використовується LibTomCrypt. [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0) · [SQLCipher for Android](https://github.com/sqlcipher/sqlcipher-android/blob/v4.19.1/LICENSE) · [SQLCipher core](https://github.com/sqlcipher/sqlcipher/blob/v4.19.0/LICENSE.md) · [LibTomCrypt](https://github.com/sqlcipher/sqlcipher-android/tree/v4.19.1/sqlcipher/src/main/jni/libtomcrypt).

## Аудит тестів

QUICK збирає Android і компілює instrumentation, запускає фільтровані JVM регресії, компілює Windows та iOS на відповідних хостах. Два сценарії нового дочірнього маршруту додано до наявного `AppNavigationStateTest`, який уже входить до QUICK. Вони покривають відновлення маршруту, батьківський Back і перевірку збережених ID. Чинний тест PriceList також перевіряє повернення в корінь Settings після відновлення стану.

У тестових джерелах Android, shared, Desktop та iOS немає залежності від старого монолітного Settings UI. Наявні тести точності, панелі, локалізації, нумерації, календаря, SQLCipher, WAL, міграцій, переносної копії та календарної реактивації залишаються застосовними. Зміна не додає автоматичних UI-тестів або змін до workflow.

## Чекліст фізичного APK

- [ ] Відкрити Settings із різних екранів. Перевірити Back із кожного рівня стрілкою й жестом, скасувати predictive Back. Прокрутити корінь і дочірні сторінки та перевірити їхні позиції після повернення. Відкрити чинний прайс, прокрутити, повернутися до Settings і відкрити знову.
- [ ] На вузькому Android, зі збільшеним шрифтом і TalkBack перевірити назви, зони дотику, заголовки, прокрутку й клавіатуру. Обрати системну, світлу й темну тему та обидва значення мови, перезапустити застосунок і перевірити збереження.
- [ ] Вибрати всі чотири кроки вимірювань. Перевірити застосування до замірів та збереження після перезапуску. Відкрити пояснення нумерації й переглянути наявний кошторис.
- [ ] У налаштуваннях головної панелі змінити видимість і порядок блоку перетягуванням та стрілками, перевірити обов’язкові блоки, прев’ю, негайне застосування та скидання.
- [ ] Перемкнути номери тижнів, змінити робочі дні, часовий пояс і перший день тижня, натиснути Save, відредагувати тип роботи. Перевірити дозволи, точні нагадування, приватність, правила за типом, зайнятість і вибір календарів, поле експорту, перенесення призначення та вимкнення синхронізації.
- [ ] Створити переносну копію із замаскованим паролем. Перевірити показ і приховування пароля, скасування системного вибору файла, поворот під час SAF і успішний запис. Перевірити копію з правильним та неправильним паролем, порожнім або пошкодженим файлом. За можливості повторити перевірку при недоступній БД.
- [ ] На тестових даних запустити імпорт, скасувати фінальне підтвердження й звірити дані. Підтвердити відновлення, звірити записи та відкриття БД після перезапуску. Перевірити паузу й повторне підтвердження календарної інтеграції та попередження для підтримуваної копії до v22.
- [ ] Вибрати папку авто-копій, скасувати вибір, дати доступ до папки, зберегти пароль, перевірити денний, тижневий і місячний графіки й копію при згортанні. Вимкнути один режим за активного другого. Для останнього режиму спершу скасувати, потім підтвердити вимкнення й видалення. Звірити, що сторонні та ручні файли залишилися, а ротація утримує п’ять автоматичних копій.
- [ ] Перевірити лічильники й розміри файлів БД та результат PASSIVE checkpoint. Експортувати тестову базу SQLCipher, включно зі скасуванням SAF, і перевірити, що звичайний SQLite не читає схему. У DEBUG перевірити журнал, експорт і очищення. У release перевірити відсутність розділу журналу.
- [ ] В офлайн-режимі звірити назву, слоган, версію й номер збірки, початкове розгортання поточного випуску, доступність давніших нотаток і текстів ліцензій. Перевірити повторний вхід на сторінку після повороту.

## Незалежний review та наступне приймання — 29.11.2026

P8A is active in [Draft PR #190](https://github.com/aleks-nl5/andrey-ceilings-android/pull/190) (`feat/p8a-cmp-settings`), owner-authorized implementation. Codex delivered `03138de427dee6cbe41efb21205ca847348f6a92` (QUICK #328 passed); independent static review corrections P2.1 restore navigation lock, P2.2 activity-retained dashboard save owner, P3.1 localized automatic-backup errors, P3.2 destructive dialog order/color and P7 integration in `436452de17df95b6262c5a22a4e14f824f0f2340` passed [QUICK #330](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46241622206). Next: new exact-head QUICK after synchronization, signed APK, owner physical UI/UX and backup/restore acceptance, targeted fixes, independent review, owner-authorized Android/CMP FULL, owner Ready/merge. Do not claim APK acceptance or FULL for P8A yet. Read docs/P8A_CODEX_HANDOFF.md and docs/P8A_TECHNICAL_AUDIT.md, #145/#137/#177. P8B 25 approved product decisions remain planning-only until explicit authorization. Preserve shared resources/localization, existing CMP styles, schema v26, backup/security/CI contracts and minimal UI tests. No autonomous Ready/merge/closure, manual FULL or version bump.

Owner merged documentation-only #192 at `5f497816688ea16335c02ab120d0a502acb68e94`; #191 [security/quality release audit](https://github.com/aleks-nl5/andrey-ceilings-android/issues/191) is planned under #138, not authorized for execution. Preserve docs/SECURITY_QUALITY_AUDIT.md. No paid services, scanner integration, new workflow or external data transfer. #174 Firebase, #171 branding and #139 standalone calculator remain separate; native Windows/iOS release deferred. Automatic Android #1402 and CMP #1139 on #192 documentation merge were in progress at verification, not proven FULL; signing #366 rejected its input as not a trusted same-repository FAST workflow, not an Android build failure. Do not use #366 as signed APK proof.


## Приймання власника та UI/UX refinement — 29.11.2026

QUICK #333 passed on `b0030121ce0da6bc39b8ba6cc8dfa5b2e1f4ed76`; signing #367 produced `pr-fast-android-release-apk` (artifact 15303817666). Owner reported 24/24 physical scenarios passed (navigation/themes/language 6, functional settings 5, backup/restore 7, diagnostics/About 6); exact installed APK not separately stated by owner. Cosmetic follow-ups remain; no final P8A acceptance, no FULL authorization.

First refinement batch: UA flag + requested short label (only System/UA remain available), centered About identity, transient history/license expansions (current version remains expanded by default per original agreement), duration label and separately aligned minutes, clear restore status on exit and ignore late verification results from previous page visits. Re-test these on the next signed APK. Preserve actual restore lock, authenticated backup and rollback.

Remaining owner requests (not implemented in this batch): shared settings Back FAB for scrollable pages; price add FAB and bottom clearance, pinned search/animated collapsed filter and category control, unit dropdown chevron without circle, existing shared swipe semantics (right delete / left edit), price/action spacing; calendar +11 selectable icons, delete unused custom type only with transactional event reference check, reminder type presentation, multi-select busy calendars; optional color palette preview submenu (requires product decision), raw SQLCipher test dump visibility (recommend DEBUG only, retain diagnostics), navigation policy (current tabs deliberately return to dashboard; assess separately). Reminder screenshot mentioned by owner was not attached to the available message. Backup performance audit: measure snapshot, staged verification, KDF, payload allocations, SAF, rollback and reopening independently; inspect redundant checks/copies with no weaker encryption or crash recovery; no performance claim without measurements. Branding #171 records approved `.lbrb`, separate implementation; no format change in P8A.
