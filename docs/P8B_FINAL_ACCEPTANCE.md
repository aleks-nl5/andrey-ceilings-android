# P8B — фінальне приймання та підготовка до злиття

01.12.2026 · Libellaro 0.6.5 · БД v30 · [PR #195](https://github.com/aleks-nl5/andrey-ceilings-android/pull/195)

## Реалізація

- Профіль виконавця, реквізити, логотип, графічний підпис; незмінні знімки профілю і валюти кожної ревізії. Нумерація з незалежними або спільними річними лічильниками, без резервування в preview; валюта без конвертації, 132 коди з двома десятковими знаками, змішані валюти не сумуються.
- Єдиний PDF для індивідуальних і зведених кошторисів: типові умови, локальні override, креслення, компактна пагінація, незалежний акцент і фірмовий знак. Графічний підпис не є КЕП.
- 15 іконок робіт, нічні роботи, чернетки під час повороту, узгоджені індикатори інтеграцій; переносні наміри та призупинені правила. Дозволи, календарні ID та мапінги залишаються локальними; після restore явне підтвердження, без самовільних записів. Безпечне від'єднання без видалення зовнішніх подій.
- SQLCipher: перевірений перехід до libellaro.db, міграції v27→28→29→30, підтримуваний мінімум встановленої БД та переносних копій v27; відхилення старіших/майбутніх без руйнування live DB, незмінні ключі/формат резервування. Підписки SQLDelight поза Main під час exclusive restore. Початковий прайс 22 позиції/5 груп, одноразовий seed.

## Докази

[QUICK #393](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46713337073) (attempt 2), [Android FULL #1410](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46714218873) (attempt 1), [CMP FULL #1147](https://github.com/aleks-nl5/andrey-ceilings-android/actions/runs/46714258798) (attempt 1) — SUCCESS, all jobs and receipts verified on exact tested SHA `cc5683d772338f07a008235c5273c3ba118172fc`. Android signed production open/recovery passed; CMP Windows, macOS and iOS passed. QUICK first attempt had abandoned/cancelled iOS job, not a test assertion failure. New QUICK also compiles release instrumentation unsigned and runs targeted P8B JVM tests.

Owner acceptance: 68/70 at reported eee3b5e5 (APK unspecified), 35/39 on APK #442 / 3b5df4a6; zero failures in those final checklists, H4/H7 and F1–F4 skipped, not physically verified. Owner separately confirmed rollback-preparation animation freezes gone after b23d5104 (retest APK unspecified). Subsequent commits were tests/CI only; do not claim device testing of final SHA.

| Приймання | Пройдено | Помилки | Пропуски |
|---|---:|---:|---:|
| Основне | 68/70 | 0 | 2 |
| Точкове APK #442 | 35/39 | 0 | 4 |

Пропуски: H4 фізична міграція старої копії, H7 чистий старт; F1–F2 другий телефон, F3 старі копії, F4 чистий старт. Не сумувати повторювані сценарії як незалежні докази. Автоматичні міграційні, provider, seed та recovery перевірки не замінюють фізичний доказ. Немає нового виміру RAM/швидкості або публічного release-аудиту. Контрольне рев'ю: чотири попередні зауваження виправлено, після цього виправлено UI stall і тестові/CI регресії; усі три CI зелені. FULL #1407–1409 послідовно виявили stale v27 fixture, PDF/restore/JUnit fixtures і release test friend paths; виправлено без вимкнення FULL. Деталі: [follow-up](P8B_ACCEPTANCE_FOLLOWUP.md).

## Інтеграція

Owner explicitly authorized final documentation/task/PR preparation and proceeding without waiting for new FULL runs. Documentation-only follow-up on the tested tree; retain exact tested SHA evidence, do not claim the new documentation SHA has passed FULL. Ready transition may trigger QUICK; do not manually dispatch FULL or alter gates. Owner merges PR #195. Automatic main FULL remains enabled; record actual merge SHA and results after merge, investigate failures, no need to wait before next separately authorized planning. Issues #177/#114/#137 close on owner merge; #143A/#145 already closed. No unrelated scope closure.

Пов'язані задачі: #177 P8B, #114 профіль, #137 umbrella Settings (P8A+P8B). #143 — історичне ядро, #145 — P8A, вже закриті. #138/#139/#171/#174/#191/#193 залишаються відкритими; не вважати Android-first публічний випуск завершеним.
