# P7B · Інтеграції календаря

[Draft PR #187](https://github.com/aleks-nl5/andrey-ceilings-android/pull/187) · [Issue #49](https://github.com/aleks-nl5/andrey-ceilings-android/issues/49) · `feat/p7b-calendar-integrations`

## Реалізація

- Адитивна SQLDelight/SQLCipher міграція v25→26. Окремі таблиці зберігають глобальні налаштування, правила за типами і правила за ключем повторення та областю редагування. Запис правил роботи входить у транзакцію P7A. Заводські налаштування діють для наявних записів. Перевірки структури підтримують обидві версії, а переносна копія містить бізнес-налаштування в зашифрованій БД.
- Android планує точні нагадування через AlarmManager після явного дозволу. Семиденне вікно обмежує тригери серій із урахуванням випередження, а разові роботи плануються незалежно від дати. Окреме поповнення розкладу працює у фоні. Перед доставкою повторно читається точна робота. Snooze має власний ідентифікатор і не змінює решту нагадувань. Одна категорія звуку та вібрації, група Libellaro та одне оновлюване сповіщення на роботу.
- Зайнятість читається незалежно від синхронізації. Android повертає часові інтервали без деталей сторонніх подій. Перед Save перевірка проходить повторно, а підтвердження прив’язане до поточної пропозиції і результату читання. Для редактора використовується той самий розрахунок дат і винятків, що для конфліктів P7A.
- Експорт використовує один запис на timed день або один UTC-інтервал для багатоденної all-day/date-only роботи. У date-only виставлено FREE. Звичайний експорт містить тип, дату й час. Для керованих подій перевіряються ідентичність календаря, системний ID та маркер. Алгоритм враховує повторну спробу після перерваного запису, зовнішнє редагування, видалення, завершення, зміну призначення та зупинку синхронізації.
- Restore встановлює локальну паузу в межах існуючого блокування заміни БД, змінює покоління дій і прибирає попередні будильники, сповіщення та snooze. Системні дозволи й календарні прив’язки належать пристрою. Підтвердження перевіряє збережені прив’язки та дозволи перед поновленням.

## Інвентаризація UI

| Наявний компонент або практика | Застосування у P7B |
| --- | --- |
| `AppChrome`, `AppNavigationState`, `CeilingsScreenScaffold`, `CeilingsPinnedContent` | P7A продовжує керувати chrome, insets і поверненням. Тап сповіщення відкриває чинний `CalendarEditorRoute.Open`. |
| `CalendarSettingsSection`, `WorkZoneField`, `WeekNumbersSetting`, `DaySelection` | Наявний розділ календаря став одним із трьох переходів у налаштуваннях інтеграцій. |
| `CalendarMenu`, `CalendarMenuItem`, `ScopeSelection`, `DiskDateField`, `WorkTimeField` | Компактні селектори календаря, правил, snooze та області редагування. Поля дати і часу використовують чинну обробку введення. |
| `WorkEditor`, `WorkReadOnly`, `CalendarFeedback`, `ContextFeedbackIcon` | Явний Save, підтвердження конфлікту, захист від виходу з чернетки й компактний стан проблем інтеграції. |
| `CalendarWorkRow`, `ProjectCalendarWorks`, `CardSwipeState`, `SwipeActionsSurface` | Індикатор з’являється за проблеми синхронізації в чинному рядку роботи. Режими свайпу й дії картки P7A використовуються далі. |
| `CeilingsTheme`, `CeilingsTypography`, рядки CMP, Material 3 | Наявні кольори поверхонь, форми, типографіка, діалоги, перемикачі й чекбокси. Сіра крапка зайнятості використовує чинний `onSurfaceVariant` і розмір крапки календаря. |
| `CeilingsProjectPicker`, `ContactMessengerLinks`, картки панелі, клієнта й об’єкта | Перевірено як джерела патернів. Контакти в перегляді роботи й далі використовують P7A. Android-дії сповіщення використовують системні Intent для маршруту, набору номера і редактора повідомлення. |

Нові компоненти потрібні для керування дозволами й правилами, системних пунктів експорту та нейтральних інтервалів зайнятості. Вони вбудовані у наявні налаштування, форму, перегляд і календар. Системні permission UI та локальні сповіщення відображає Android.

## Межі платформи та перевірки

- Доставка залежить від дозволу на точні будильники, дозволу й каналу сповіщень та умов Android, зокрема force-stop, Doze і розблокування сховища. Пропущені нагадування об’єднуються для робіт, початок яких ще попереду. Для all-day/date-only початком є локальна північ, а заплановане нагадування на цей день має власний час. [AlarmManager](https://developer.android.com/develop/background-work/services/alarms) · [Дозвіл на сповіщення](https://developer.android.com/develop/ui/compose/notifications/notification-permission)
- Системні календарі відрізняються підтримкою локальних облікових записів, дозволами на запис і збереженням службових полів. Адаптер перевіряє маркер після вставки в одному provider batch і відмовляє в ремонті чи видаленні за непідтвердженої належності. Після зміни календаря або вимкнення синхронізації залишені записи виключаються з керованих змін. Зміна календаря й експорт у нього потребують відповідного доступу. [Calendar Provider](https://developer.android.com/identity/providers/calendar-provider) · [AOSP CalendarProvider2](https://android.googlesource.com/platform/packages/providers/CalendarProvider/+/refs/heads/main/src/com/android/providers/calendar/CalendarProvider2.java)
- Щогодинна фонова синхронізація використовує WorkManager. Точний час запуску визначає Android. Між перевіркою зовнішньої зайнятості й локальним Save провайдер може змінитись. [PeriodicWorkRequest](https://developer.android.com/reference/androidx/work/PeriodicWorkRequest)
- У QUICK додано лише фільтр нового shared тесту до наявної команди. Android JVM тести вже запускаються в QUICK, Android instrumentation та iOS/Windows SQLCipher лишаються у своїх FULL маршрутах. Тести перевіряють правила й DST, належність і відновлення після перерваної вставки, v25→26 із відкатом, зашифроване повторне відкриття, переносне відновлення правил і паузу. Окремий Android тест використовує одноразовий локальний системний календар і зашифровану БД. Ручні FULL передбачено на етапі приймання.
- На merge SHA P7A Android FULL #1394 впав у `FrozenEstimatePdfShapeTest.lShapedRevisionRetainsItsInnerCorner` через `The current thread must have a looper!`. Це окремий результат до P7B. [Android FULL #1394](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46067956751)

## Виправлення після рев’ю

- Android перечитує роботу, контакти й налаштування під спільним бар’єром для комітів та системних дій. Підпис видимого сповіщення враховує приватність і актуальні поля. Зміна оновлює сповіщення без звуку, а невдале перечитування прибирає видимий запис. Закриття сповіщення інвалідовує його дії та зберігає факт доставки.
- Один точний будильник обслуговує всі нагадування на ту саму мілісекунду. Система тримає до 128 найближчих різних моментів і поповнює чергу після спрацювання та у фоні. Якщо Android вичерпав місткість видимих сповіщень, уже належні нагадування чекають звільнення місця, поки робота ще актуальна.
- Глобальне вимкнення призупиняє лише правила, які діяли на момент вимкнення. Новий явний вибір для окремої роботи може діяти незалежно. Залишені події зберігають історію. Перед звіркою незавершені вставки та підтверджені переходи відновлюються за перевіреними ідентифікаторами. Вибір залишити чи видалити також охоплює записи, які на момент вимкнення ще в журналі.
- За рішенням власника, переведення одноразового запису в синхронізацію потребує окремого підтвердження. Підтвердження прив’язане до календаря та системних ID, а перевірений запис змінює режим під тим самим ID. Звичайна синхронізація не перетворює одноразові записи самостійно. [Зауваження рев’ю](https://github.com/aleks-nl5/andrey-ceilings-android/pull/187#pullrequestreview-6093794640)

## Погоджене доопрацювання після повторного рев’ю

- P2.1: пропущені timed нагадування відкидаються після початку відповідного дня роботи. Для all-day/date-only цей день актуальний до його завершення. Нагадування з поточного планування мають обмежений допуск 120 секунд на доставку Android; попередній boot не є доказом актуальної доставки. Без приблизного fallback.
- P2.2: у звичайних умовах окреме сповіщення на роботу; при заповненні системного ліміту — одне зведене сповіщення (кількість, до трьох нейтральних рядків, перехід до календаря). Немає очікування ручного закриття карток; за пакет нових нагадувань застосунок запитує не більше одного звукового сигналу. Зведення не є історією, не містить контактів, зникає при втраті актуальності або закритті. Device-local стан, без зміни БД.
- P2.3: snooze з картки виконує синхронну межу БД та AlarmManager на IO.
- На цьому етапі потрібне підтвердження QUICK і фізична перевірка: перезавантаження після початку timed роботи, штатне 08:00 для date-only, пізніший день багатоденної роботи, переповнення без закриття, зведення й перехід, одночасний snooze та синхронізація. Нові тести покривають політику часу й поділ пакета; не замінюють Android-перевірку.

## Фізичне тестування власника — перший цикл (28.11.2026)

APK після QUICK #311: 22/24 сценаріїв пройдено, видалення синхронізованого запису не пройдено за окремим звітом, відкликання дозволів не перевірено. Редагування в системному календарі з подальшим відновленням даних Libellaro — погоджена одностороння синхронізація. Фізичне відновлення резервної копії та видалення зовнішньої синхронізованої події не підтверджені.

Пакет доопрацювання: окрема Activity контекстних дій, споживання лише використаного сповіщення, заміна картки з dirty guard, збереження тривалості при зміні початку, відмінність реально запланованих пропущених правил від нових минулих, відкритий список успадкованих/власних нагадувань (видалення, типові, довільне, скидання), хронологічні нейтральні картки зайнятості. Пріоритет видалення доведено власних подій, негайний reconcile після коміту, перевірка фактичного видалення; читання зайнятості серіалізоване з експортом та перевіряє identity. Одноразові/залишені записи не вважаються керованими. Причина конкретного невдалого видалення та збігу зайнятості на пристрої ще не доведена; потрібен повторний APK-тест. Не змінено DB v26 або CI.

## Фізичний APK

- [ ] Чиста установка й оновлення з P7A. На старті системних запитів немає. Окремо відмовити, надати й відкликати дозволи на сповіщення, точні будильники, читання й запис календаря. Вимкнути канал сповіщень в Android.
- [ ] Перевірити timed, all-day, date-only, багатоденні роботи, правила за типами та override/add/off. Змінити TZ і час телефона, перевірити DST, перенести роботу та відредагувати «лише цю» і «цю й наступні».
- [ ] Перевірити повторювані сповіщення після перезавантаження, оновлення APK та поповнення горизонту без відкриття застосунку. Для роботи, що ще попереду, пропущені нагадування мають об’єднатись. Після початку роботи пропущені мають бути відкинуті.
- [ ] Перевірити типовий і повний lockscreen, єдиний канал, оновлення сповіщення, точний перехід, snooze 15 хв одним тапом, короткі та власний час у перегляді. Дії відкривають маршрут, dialer або composer. Завершення, скасування, видалення й перенесення прибирають застарілі дії.
- [ ] Вибрати кілька календарів зайнятості з вимкненою синхронізацією. Перевірити сірі крапки, нейтральний розклад, FREE, власні керовані записи, відкликання доступу та явне повторне підтвердження після зміни зайнятості.
- [ ] Експортувати одноразово й у керування за вимкненої глобальної синхронізації. Переконатися, що типові поля обмежені, додаткові поля з’являються за вибором, timed сегменти не займають ніч, а date-only має FREE.
- [ ] Змінити приватність і контакт при видимому сповіщенні. Закрити сповіщення та перевірити, що старі дії відхиляються. Підтвердити перехід одного експорту у синхронізацію й перевірити збереження ID та подальше видалення лише керованого запису.
- [ ] Увімкнути синхронізацію за типом, перевірити 90-денний горизонт, разові записи поза горизонтом, зовнішнє редагування або видалення, повторні спроби та відсутність дублікатів. Перенести призначення з опціями залишити або перенести, вимкнути синхронізацію з опціями залишити або видалити. Перевірити сторонні, завершені й одноразові записи.
- [ ] На disposable даних створити зашифровану копію, змінити правила, відновити копію. Перевірити паузу, відсутність старого snooze, підтвердження дозволів та ідентичності календарів і поновлення без дублікатів. Фізична перевірка резервних копій P7A була відкладена власником.
- [ ] У світлій і темній темах перевірити компактність, збільшений шрифт, клавіатуру, Back, збереження дати й позиції прокрутки та відсутність нового gear в календарі.

## Другий цикл APK (28.11.2026)
30/37 перевірок пройдено, включно з відкликанням і поверненням точних будильників. Xiaomi 12X / HyperOS 1.0.9.0. Підтверджені проблеми: видалення/скасування managed подій, зникнення групи сповіщень, зміщення при resolver, втрата чернетки на uiMode, контраст системних іконок. Вимоги: коротка дія «Подзвонити», DatePicker узгоджений з календарем, стан дозволу, діагностика retry, кеш.
- CalendarContract.Events: item URI без selection; залишено атомарний assert-query ownership + delete item у batch, перевірка tombstone після. Не послаблено ownership.
- Не скасовувати group summary за наявності дочірніх повідомлень; singleton grouping визначає SystemUI. Overflow summary замінюється, а не скасовується за наявності дітей.
- uiMode обробляється без recreation MainActivity; Compose реагує на конфігурацію. Не autosave, не гарантія після process death. Окремий chrome діалогів календаря. Edge-to-edge transient action та запуск зовнішнього Intent з application context; HyperOS потребує фізичного підтвердження.
- Material3 DatePicker state з локаллю fw для Android 13+ за перевіркою WeekFields; обидва знайдені спільні пікери (роботи/реєстри); на старих Android та інших CMP платформах fallback локалі, не обіцяємо override усюди.
- Retry виконує reconcile одразу і ставить durable retry; без PII у повідомленні категорії помилки. Стан exact alarms окремо.
- Кеш: stale PDF staging після 24 год очищається також на startup; debug performance log обмежено 2 MiB. Не чіпаємо БД, WAL, rollback, backup. Точне джерело 329 МБ не підтверджено без статистики пристрою.


## Fourth APK correction package — owner authorization (28.11.2026)

Physical APK #344 / `51bf1786`: third cycle 15/18 passed; resolver jump and exact-alarm settings failed, retry warning skipped; cache reported 2.46 (unit not explicit). Additional 6/15 passed, 1 confirmed failure (missed reminder across boot), 7 skipped/unverified; the initially failed following-series sync was subsequently confirmed after provider delay. No defect asserted for series sync. Keep 90-day horizon. Owner authorized 10 items: upcoming refresh, calendar-shaped primary badge, move/edit flash, resolver shift, exact settings, start-time default, suppress external email reminders, read-only reminder display, boot catch-up. Physical restore remains pending.

First correction batch: compact move and direct recurring edit wait for real data/scope rather than opening an intermediate full-screen dialog; existing viewer remains behind scope selection. Primary dashboard date/time badge uses existing theme and calendar icon. Start-time defaults for first/later timed days, preset and localized label, DST expected alerts updated; explicit customized/off rules are retained. Read-only effective reminder list grouped by work days, no edit controls. Exact settings tries package request, general request, then app details (OEM-dependent), with visible failure if none launch. No schema/CI/security change. Remaining: confirm dashboard boundary problem vs ongoing work, resolver shift, provider email behavior, missed boot reminder; physical verification of all changes. No local Gradle/emulator evidence; QUICK automatic, no manual FULL/Ready/merge.

Second correction batch: dashboard uses a boundary-specific display timer in addition to the existing host clock; ongoing works remain until their end per P7A, no per-second SQL. Android main chrome uses system bars ignoring visibility so HyperOS resolver hiding status/navigation bars does not collapse layout padding (video confirms status bar disappears). Email suppression is best-effort, limited to explicit METHOD_EMAIL rows on verified owned new exports or managed events, with ownership assert and deletion in the same provider batch; does not change ordinary alerts/calendar defaults or old one-shot records. Google server default/email-on-change behavior is outside local provider control. Boot/unlock requests immediate reconcile alongside durable work; recover omitted previously scheduled, still-current alerts through exact read, preserving delivery/grace/permission/restore guards. Device-specific root cause of missed boot delivery is not proven. APK test required. No CI policy, DB schema, security, unrelated PR or series horizon change.
