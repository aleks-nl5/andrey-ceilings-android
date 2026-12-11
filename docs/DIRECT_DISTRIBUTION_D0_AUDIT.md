# D0 — стартовий аудит direct distribution / offline activation
11.12.2026 · #174 · base 113922a3cf907be87c9e7188e60a7b94e3f433e4
Статичний початковий аудит, не завершення D0 і не runtime evidence.

## 1. Зовнішні практики: що переносимо, а що ні
Повторно звірено першоджерела 11.12.2026; це архітектурні орієнтири, не повний аудит стороннього коду.
| Проєкт | Документована практика | Рішення для Libellaro |
|---|---|---|
| Signal website build | Власний endpoint JSON (versionCode, URL, digest у спостережуваних UpdateDescriptor), окремий website distribution build. [Gradle](https://github.com/signalapp/Signal-Android/blob/main/app/build.gradle.kts), [APK](https://signal.org/android/apk/), [issue 14312](https://github.com/signalapp/signal-android/issues/14312), [issue 14553](https://github.com/signalapp/signal-android/issues/14553). | Версійований release descriptor з точним immutable asset, numeric versionCode, digest, size; відхилити mismatch і очищати пошкоджений файл. Не переносити auto-download. У майбутній Play build не включати direct installer. |
| Obtainium | [App tracking](https://wiki.obtainium.imranr.dev/app_tracking/): source визначає version і відповідний APK URL; background update/health окремі. | Один довірений GitHub repo, exact release/asset matching, stable-only, кеш 24h/manual, не перемикати активний target, один активний download. Не реалізовувати універсальний scraper, auto-install чи сторонній updater як залежність. |
| F-Droid | [1.19 announcement](https://f-droid.org/en/2024/02/01/twif.html): Session Installer для Android APK, включно з unattended updates на API31+. | Дослідити штатний PackageInstaller session API із явною дією користувача, durable session ID та результатами; не переносити unattended mode або OEM workarounds. |
| Accrescent | [Офіційний сайт](https://accrescent.app/): pinning APK signing key, signed repository metadata, no account; сам магазин ще alpha. | Незалежна довіра до APK signer, оцінити підписані метадані й rotation. Не інтегрувати магазин/SDK, не вводити split delivery. |
| Telegram / NewPipe | Попереднє дослідження: standalone APK distribution та окремі канали. [Telegram source](https://github.com/DrKLO/Telegram), [NewPipe release guide](https://teamnewpipe.github.io/documentation/06_releasing/). | Зберегти штатний Android installer і сумісність signing identity; ці приклади не повторно аудовані в цьому checkpoint. |

Нормативні джерела: [Android PackageInstaller](https://developer.android.com/reference/android/content/pm/PackageInstaller), [SessionParams](https://developer.android.com/reference/android/content/pm/PackageInstaller.SessionParams), [GitHub Releases API](https://docs.github.com/en/rest/releases/releases). GitHub public release metadata доступні без токена. Verify exact artifact rather than trusting tag/version label; підпис метаданих і immutable releases — технічні кандидати, не окремо погоджені обов'язкові механізми. Не копіювати сторонній код без license compatibility audit; використовуємо принципи, не залежності. Власний updater не забезпечує контроль зовнішнього ручного встановлення.

## 2. Перші факти з main
- app/build.gradle.kts: applicationId/namespace com.libellaro.app, minSdk30, compile/targetSdk37, release isMinifyEnabled=false, окремі perf/benchmark package suffixes, release signing env. CI versionCode derives from GITHUB_RUN_ID/1000; monotonic allocation/collision analysis needed before publication. R8 у D6, а не випадкове включення в D0.
- app/src/main/AndroidManifest.xml: INTERNET уже є; REQUEST_INSTALL_PACKAGES відсутній. allowBackup=false. MainActivity exported launcher, CalendarReminderActionActivity non-exported, CalendarReminderReceiver non-exported отримує BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET/TIMEZONE_CHANGED, USER_UNLOCKED і permission state changes; два non-exported FileProvider для PDF/CSV. D1 audit must include reminder actions/receivers and merged manifest/WorkManager jobs; no business side effects while unlicensed. Не блокувати recovery/activation primitives, не видаляти дані. Не вважати manifest inventory повним переліком writer paths.
- Existing docs cite PortableBackupManager.createVerifiedSnapshot; code-level verification pending. Не створювати новий backup subsystem без аудиту.
- Main snapshot physical history and FULL evidence retained in handover; no new tests run here.

## 3. D0A — наступний bounded пакет
1. Інвентаризація actual MainActivity/bootstrap/App Lock/DI, workers/receivers/actions, DB/restore paths; gate boundary before business access and background writes; audit merged manifest. Verify existing install activation without migration/data loss.
2. Обрати стандартний interoperable asymmetric signature та canonical license payload (strict version/domain/product/device public key fingerprint/issuer key ID); Android minSdk30/PC support. Verify device key proof-of-possession and lifecycle, no custom crypto. Ізольовані test keys and synthetic vectors only.
3. Тестовий Android/PC verification roundtrip, invalid/foreign/tampered/oversized payload, missing Keystore key, reissue; no production signing secrets or license enforcement until D1. Owner physical test for update/reinstall if needed. Admin key backup design must allow secure portability, distinct from nonexportable installation key.

## 4. D0B — окремий bounded пакет
- Isolated package with same signer across disposable versions, synthetic counter, explicit install; permission preflight, session callbacks (including pending user action), persistence/reconciliation after process death/cancel/reboot, actual installed version/fixture. Test both owner devices. Do not equate missing session or timeout with terminal result. No silent mode, no Firebase, no production key, no new public release.
- Verify staging/commit order, race between late system install and resumed business writes, bounded recovery without permanent lock; stop if not proven. Later D4/D5 use verified backup only after download and before install, not during network transfer.

## 5. Межі
D0 стартував документацією та першим статичним оглядом. Повний source inventory, crypto selection, test vectors, isolated runtime, physical acceptance and dependency/license audit pending. No production code, CI workflows, signing keys, application ID, repository visibility or APK publication changed. No manual CI. Firebase F0 evidence archived at 564cdf089269bdd58efd79d1bd476c44dfaba9b9; PR #222 Draft, no merge. 
