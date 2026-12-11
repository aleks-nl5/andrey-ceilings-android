## CURRENT — #174: 11/11 рішень щодо прямого розповсюдження погоджено (11.12.2026)

Канонічний план: docs/DIRECT_DISTRIBUTION_ACTIVATION_PLAN.md. Він замінює суперечливі положення попередніх Firebase checkpoint/34 рішень. D01 Б: public GitHub Releases + обов'язковий offline activation gate; D02 В: text/.lic; D03 Б: Android Keystore device pair; D04 В: owner determines device count; D05 В: separate Android Admin + PC CLI, encrypted issuer key backup/history; D06 В: QR/copy/share/paste/import; D07 Б: reissue with history; D08 Б: explicit in-app download, verify APK, system installer with confirmation; D09 Б: verified encrypted temporary backup after download before install, safe barrier/recovery, existing backup failure override/cancel; D10 В: conditional header icon + settings manual check, same dialog; D11 В: strengthened protection, R8, independent review, focused tests and physical acceptance. No server, Google login, auto download, silent installation or remote revocation. No business-data deletion when not activated; ordinary update retains license, business backup independent. Public APK accessible to anyone, local gate not unbreakable. Preserve manual exact-SHA FULL publication gate, monotonic versionCode, signer, offline-first, changelog, optional Crashlytics off by default/no Analytics or Performance Monitoring.

Firebase F0 paused without install success/root-cause proof; PR #222 Draft, no merge or further Firebase testing. New proposed D0–D6 roadmap in canonical plan. Next: owner approval for bounded D0 technical audit/isolated feasibility on new branch from verified main, no obsolete Firebase runtime/workflow merge. This is documentation only; no code, CI, key generation, repo creation/visibility change or public release authorized/performed. Existing Firebase artifacts/project/secrets left unchanged. Earlier CURRENT sections below are historical and superseded where conflicting.

## CURRENT — Зміна напряму розповсюдження Libellaro (#174, 11.12.2026)

Власник погодив спрощений власний механізм перевірки оновлень та персональну активацію ключем замість Firebase App Distribution SDK. Цей напрям має пріоритет над суперечливими рішеннями попереднього Firebase-плану; історію 34 рішень та F0 evidence зберегти. Не вважати F0 успішно завершеним: SDK install v1→v2 не підтверджено; причина збою не доведена. Draft PR #222 залишається відкритим для збереження evidence, без merge/production SDK. Додаткові Firebase APK/ручні CI/фізичні повтори поки не потрібні. Не видаляти Firebase project/secrets або тестові дані без окремого рішення.

Погоджений продуктовий напрям:
- Неблокуюча перевірка новішої стабільної версії; іконка у глобальному хедері тільки за наявності оновлення; натискання відкриває діалог. Зберегти попереднє правило 24h + ручна перевірка, якщо не буде змінено окремо. Без нав'язливих повідомлень, примусових оновлень, блокування запуску або запису під час перевірки; офлайн робота не залежить від мережі.
- Тихе встановлення та автоматичне завантаження відкладено; користувач явно ініціює оновлення. Спосіб ручної доставки (браузер або in-app download + штатний installer) та відповідний backup/recovery контракт ще не погоджені. Не додавати PACKAGE_INSTALL permission, PackageInstaller flow чи write barrier до погодження.
- Початкове коло користувачів визначає власник. Напрям — персональний безстроковий підписаний ключ активації, прив'язаний до пристрою, перевірка офлайн; без Google login, власного сервера, періодичної авторизації та дистанційного відкликання на цьому етапі. Єдиний APK, окремий ключ підписання ліцензій, приватний ключ ніколи не в APK/репозиторії/логах; точні формат, device binding, lifecycle, reissue, UX та адміністрування ще погодити. Локальний захист не є гарантією проти модифікованого APK.
- Публічність APK/релізів ще не погоджена: попереднє рішення про приватний архів не є дозволом на публічні Releases. Публічний GitHub Releases + offline activation — пропозиція для обговорення, не дія публікації. Якщо обрано public APK, доступ до файлу не обмежений; activation контролює штатне використання. Не вбудовувати GitHub credentials. Android Developer Verification / Google Play — окреме майбутнє рішення, не змінювати applicationId або signer.
- Зберегти ручну публікацію, exact-SHA Android/CMP FULL gate, монотонний versionCode, підпис APK, skip-version migrations, захист даних, changelog, Android-first та окремі рішення Crashlytics opt-in default OFF / no Analytics or Performance Monitoring. Переглянути лише залежні від Firebase пункти після погодження нового каналу й UX. Не змінювати production код, workflow, DB schema, keys, repository visibility або релізи в цьому checkpoint.

Наступне: погодити канал APK (публічний GitHub Releases з локальним ключем або закрита доставка), спосіб ручного оновлення, ліцензійний контракт і захист даних; потім новий bounded implementation plan. Документаційне рішення не є дозволом на production implementation чи merge.

## CURRENT — Firebase F0 second physical attempt / diagnostic batch (11.12.2026)

- Owner confirmed no notification or system installer in initial attempt. At 12:08 local after granting unknown-source permission: v1, signed in, cellular, permission true, counter/snapshot 6, target 2, DOWNLOADED 11751593/11751593, IN_FLIGHT, locked. Permission grant did not resume install. Owner then reset only disposable probe data and repeated v1→v2 with permission true. At 12:12–12:13 reported Firebase web success page opening after pressing update; subsequent probe screenshot shows fresh sign-in journal, six writes, release 2, same fully downloaded bytes, IN_FLIGHT, source version still installed, counter 6, locked. Exact timing of web page relative to download and actual process death unknown. Not a confirmed SDK crash, no proven root cause. Missing permission alone insufficient explanation; no repeat of same test.
- Public Firebase #8136 reports malformed FileProvider authority in beta18, fixed in beta19 (May 2026); beta21 release notes do not establish recurrence. Keep beta21 and targetSdk 37 to isolate cause. New diagnostic probe: install permission preflight before locking, Android settings button, process ID/timestamp and ApplicationExitInfo, lifecycle observations for SDK activities, sanitized exception class/method/line only, local diagnostic journal. Preserve fail-closed unknown outcome; no automatic unlock, no new production installer. CI captures resolved SDK InstallActivity bytecode and matching merged manifest component lines for inspection. No production changes.
- New disposable batch v4/v5/v6 from ONE new F0 workflow artifact (fresh debug signer; never mix with v1–v3). Keep old probe installed until new artifact verified and owner instructed; then uninstall ONLY com.libellaro.f0probe if signer differs and installer inactive, install v4 locally, grant permission, sign in, set counter, distribute only v5, test and capture full diagnostic log. Do not publish v6 yet. No production app data, signing key or config changes; no manual FULL. Compilation/device result pending; F0 remains open, PR #222 Draft. Prior checkpoint retained below as historical evidence.

# Libellaro — Firebase App Distribution, оновлення та Crashlytics

## CURRENT — Firebase F0 physical checkpoint: downloaded, installation unresolved (11.12.2026)

- Canonical repo aleks-nl5/libellaro (owner rename completed, repository ID unchanged). Branding #221 merged; main 113922a3. Android FULL #1453 (48743850068), CMP FULL #1191 (48743850256), Objects Contract #16 (48743849988), QUICK #700 (48744579673) and #701 (48747331916) successful. No further manual production CI required for this checkpoint. Name availability/legal clearance remains a pre-publication follow-up.
- F0 #174, 34/34 approved decisions unchanged. Draft PR #222, feat/firebase-f0-probe, tested runtime source 1f5f23188ce12cf8ebb40617b594d53e9e50f6bc. Disposable com.libellaro.f0probe, App Distribution SDK 16.0.0-beta21. Owner created Spark Firebase project displayed as Libellaro, registered app Libellaro Test, configured App Distribution/tester group, added F0_FIREBASE_CONFIG Actions secret and confirmed App Testers API enabled in correct project. Earlier missing serviceusage.services.enable was for a different Cloud project; no billing upgrade needed. Do not expose config or project identifiers not supplied.
- F0 run #1 (48747323808): attempt 1 dummy-config compilation success, no APK. Attempt 2 real-config job 149897607530 success: build and verify three APKs, exact package/version, common disposable debug signer. Artifact https://github.com/aleks-nl5/libellaro/actions/runs/48747323808/artifacts/16509397535 (expires 18 Dec 2026 10:07 UTC); use all v1/v2/v3 from THIS artifact only. Do not rebuild on another runner for current installation because new debug key may differ. No actual production APK/SDK/key/schema changes.
- Physical owner screenshots: 11:50 local, installed code 1, signed in true, cellular, unknown sources allowed false, Counter=6, locked=false. Journal AUTHENTICATION_CANCELED then SIGN_IN_OK, six SYNTHETIC_WRITE, NO_RELEASE. P01 sign-in/cancel/retry and no-release check observed; persistence across relaunch, revocation/offline still not separately proven.
- 11:53 local, after distributing v2, owner reported pressing update, download started and application closed. Reopened screenshot: installed code 1, signed in true, cellular, unknown sources allowed false, counter 6, locked true, target 2, snapshot 6, Progress DOWNLOADED 11751593/11751593, Task IN_FLIGHT, Startup observation SOURCE_VERSION_STILL_INSTALLED. Journal CHECK_RELEASE:2:APK, START_UPDATE:2, PENDING, DOWNLOADING, DOWNLOADED, OBSERVED:SOURCE_VERSION_STILL_INSTALLED. P02 release detection and P03 complete download on cellular observed; installation and upgrade preservation not proven. No terminal SDK callback captured. App closure cause (process death, installer transition, crash, OEM restriction or permission flow) unknown; do not call it a confirmed crash or infer permission is sole root cause. The synthetic journal lock is intentionally conservative and NOT production behavior/backup proof. Current outcome unknown, no permanent production lock acceptable. P04/P05 unresolved; no F0 acceptance.
- NEXT from exact current device state: check notification shade for SDK/installer notification (optional notification permission not confirmed); grant Install unknown apps specifically to Libellaro F0 probe in Android settings, observe on return whether installation resumes or SDK emits terminal status. Record screenshots and actual installed version/counter, any system prompt, device/API and whether app actually exited vs crashed if evidence available. Do not assume manual permission grant resumes SDK. Do NOT clear data, uninstall, manually install over v1, acknowledge unknown result, publish v3, or rerun/rebuild APKs before observing this state. If still stuck, collect evidence, investigate SDK/OEM permission preflight, lifecycle and durable outcome semantics; agree next bounded probe/recovery test with owner. Preserve journal and avoid inventing terminal results. Future real all-writer quiescence, durable encrypted snapshot, migration integrity and safe recovery remain unproven; P06–P10 open. No production F1–F6 or custom installer without decision.
- This is documentation-only checkpoint. Keep draft PR #222 open; do not merge. No manual CI/APK triggered for documentation; automatic QUICK may run. Remaining decisions and historic notes below are superseded only in status, not scope.

## CURRENT — owner clarifications 31–34 (06.12.2026)

**34/34 approved decisions (30 previous + 4 additional).** No runtime or Firebase project authorized by this checkpoint. The following supersede conflicting older details:
31. Crashlytics optional, default OFF, managed in Security & privacy alongside App Lock. Never include client records, drawings, financial data, DB contents or system authentication information in reports/custom keys/logs. Audit data flow and consent, including SDK collection behavior.
32. No Firebase Performance Monitoring or Analytics. Use Android Profiler, Perfetto, Macrobenchmark and Android Vitals if Google Play selected; Crashlytics for crashes/ANR only plus scoped safe nonfatal diagnostics under existing policy.
33. Firebase App Distribution for closed testing and real installer feedback; fix confirmed issues, then separately decide public channels. Google Play not mandatory; evaluate Obtainium + GitHub Releases and other direct/store channels. A separate public APK-only releases repository is an option if source repo becomes private, not an approved publication action.
34. Channel-independent product: same final Application ID (com.libellaro.app after branding), compatible app signing certificate, common monotonic versionCode and update without data loss when switching compatible channels. Firebase SDK only in relevant builds; no custom download/installation mechanism without demonstrated necessity. Verify actual cross-channel signature/Play App Signing compatibility and distribution constraints before committing to a channel.

F0 feasibility still open; use documented standard tester SDK contract (22–30), not bespoke download/install implementation. Branding Application ID transition precedes F1 and Firebase registration. No business-data backend/sync, preserve offline-first. Maintain distinct owner approval for F0 runtime prototype and each implementation stage. No Firebase project, SDK, CI or publishing changes now.

Дата погодження: 26.11.2026. Власник погодив 30 продуктових рішень (21 початкове та 9 уточнень №22–30). [Issue #174](https://github.com/aleks-nl5/andrey-ceilings-android/issues/174).

**Статус:** планування завершено; власник дозволив підготовчий аудит F0 паралельно з #143. Ізольований runtime-прототип, створення Firebase-проєкту і production F1–F6 потребують окремого погодження; production після основних функціональних етапів Android-first roadmap. Не є дозволом на зміну CI. Окреме погодження власника перед кожним bounded implementation PR. Не змінювати P6, поточний процес QUICK/FULL, підписані APK для PR, наявний backup/restore або shared бізнес-логіку в межах цього документа.

## 1. Канонічні рішення власника

Початкові рішення №1–21 збережено як історію. №22–30 нижче мають пріоритет у разі суперечності (зокрема №5–11, 16, 19–20).

| № | Вибір | Контракт |
|---|---|---|
| 1 | А | Публікація тільки ручним запуском GitHub Actions; без автоматичної публікації після merge або тегу. |
| 2 | Б | Неблокуюча фонова перевірка при запуску, не частіше разу на 24 години; ручна перевірка у налаштуваннях не залежить від інтервалу. |
| 3 | В | Одноразове компактне повідомлення для кожної виявленої нової версії; постійний індикатор на іконці налаштувань до встановлення; не переривати роботу майстра. |
| 4 | А | Окремий пункт «Оновлення» в налаштуваннях з індикатором; окремий екран керування. |
| 5 | В | Три режими завантаження: ручний, автоматичний через Wi-Fi, автоматичний через будь-яке інтернет-з'єднання. Інсталяція завжди за явним підтвердженням користувача. |
| 6 | Б | Default: автоматичне завантаження через Wi-Fi. |
| 7 | Б + уточнення | Автоматична тимчасова локальна резервна копія безпосередньо перед встановленням; видаляти тільки після успішного запуску нової версії та перевірки цілісності БД. При помилці зберегти; інші копії не чіпати. |
| 8 | Б | Якщо backup не вдалося створити — попередити й дозволити користувачу явно продовжити без копії або скасувати. |
| 9 | Б | Автоматично відновити перерване завантаження за відповідної мережі, якщо підтримується; інакше почати заново. Врахувати закриття застосунку й перезапуск процесу. |
| 10 | А | Якщо під час завантаження з'явилася новіша версія, завершити вже вибрану і запропонувати її встановити; не переключати активне завантаження. |
| 11 | А | Видаляти завантажений APK після успішної інсталяції; після скасування чи помилки залишити для повторної спроби. |
| 12 | В | Персональні запрошення (default) і багаторазові посилання через Firebase Console; без власної системи реєстрації. |
| 13 | В | Автоматична чернетка короткого user-facing changelog від попереднього випуску, яку можна відредагувати перед публікацією. |
| 14 | Б | Публікація лише після успішних Android FULL і CMP FULL на точному коміті main; повторно FULL перед публікацією не запускати. Фізичне приймання кожного релізу не є окремим обов'язковим publication gate; власник вирішує. |
| 15 | В | versionName вручну; versionCode автоматично, строго монотонно в єдиній системі GitHub/Firebase, включно із сумісністю з тестовими APK. |
| 16 | Б | Архів усіх опублікованих стабільних APK у GitHub Releases приватного репозиторію: версія, коміт, changelog. Не архівувати проміжні/PR APK. |
| 17 | А | Якщо пропущено кілька версій — одразу найновіша стабільна, без проміжних інсталяцій; міграції з усіх раніше опублікованих стабільних версій без втрати даних. Рішення 10 діє для вже активного завантаження. |
| 18 | В | При першому запуску компактно запропонувати підключити оновлення через Google-акаунт; можна відмовитись і підключити пізніше. Авторизація потрібна лише для оновлень. |
| 19 | Б | Firebase для авторизації тестувальника, поширення та перевірки версій; власне завантаження/встановлення за потреби, лише через documented/supported interfaces. Обов'язковий F0 до основної реалізації. |
| 20 | В | Впровадження після завершення всіх основних функціональних етапів; не відволікатися від поточної дорожньої карти. |
| 21 | Б | App Distribution + Crashlytics. Діагностика тільки opt-in, з можливістю вимкнути; жодних персональних даних клієнтів; без Analytics та Performance Monitoring. |

## 1.1. Уточнення власника №22–30 (чинні)

| № | Вибір | Контракт |
|---|---|---|
| 22 | А | Стандартний Firebase App Distribution Android tester SDK; адаптувати UX до documented API. Без Cloudflare, власного сервера, publisher credentials у клієнті або недокументованих API. |
| 23 | А | Неблокуюча автоматична перевірка при запуску не частіше 24 год + ручна; оновлення запускає тільки майстер. Прибрати три режими та автоматичне завантаження (№5–6). Backup перед SDK download, не після нього (уточнення №7). |
| 24 | Б | Через Wi-Fi без додаткового попередження; при мобільному інтернеті підтвердження трафіку перед запуском SDK. Зміна мережі під час SDK flow — перевірити, не обіцяти контроль, якого немає. |
| 25 | А | Блокувати роботу/записи до snapshot і протягом download/install; компактний прогрес. Після підтвердженого завершення без install та здорової БД розблокувати. Бар'єр має охопити всі writer paths та process death, а не лише UI. |
| 26 | Б | Окремий приватний `libellaro-releases` для stable APK; основний репозиторій і CI публічні/незмінні. Це не робить development artifacts чи вихідний код приватними. |
| 27 | А | При підтвердженій помилці/скасуванні — ручна повторна спроба зі свіжим backup; не автоповторювати і не реалізовувати власний resume. SDK керує частковими файлами; перевірити cleanup (уточнення №9–11). |
| 28 | А | Видалити тимчасову копію після підтвердженого скасування/невдачі без install та перевірки здорової старої БД; при невідомому результаті або помилці запуску/БД зберігати. Після success — лише новий startup + migration + integrity. |
| 29 | Б | Нагадування за 15 днів до expiry останнього stable APK; ручна повторна доставка того самого архівного APK без rebuild/version/signature/digest change або повторних FULL. Перевірити чи повторний upload поновлює expiry; якщо ні — повернутися до власника. Нагадування налаштувати після першої публікації. |
| 30 | А | Явне підтвердження до початку; прогрес без кнопки примусового cancel download, якщо SDK не має supported API. Скасування інсталяції — системний Android installer; не вважати Back/timeout/process death доказом скасування. |

№10: не перемикати активний реліз мовчки; довести можливість зв'язати перевірений реліз і SDK install або повернутися до власника. №11: APK lifecycle під контролем SDK; не обіцяти власне видалення/збереження файла. №20: дозволено лише підготовчий аудит F0 зараз, production відкладено. Усі інші рішення чинні.

## 2. Межі та UX

- Безкоштовний Spark, без Play Console, без обов'язкового Obtainium/App Tester, один закритий канал stable-testers; Development APK залишаються в GitHub Actions. Firebase не є production store, sync чи backend для бізнес-даних. Не вмикати платні ресурси без нового погодження.
- Android-only інтеграція, ізольована від спільних KMP бізнес-моделей і Windows/iOS; shared CMP UI/resources для спільних представлень, Android platform adapter для SDK та installer. Збірка для майбутнього Google Play не повинна містити App Distribution tester SDK; перевірити окремий build variant у F0.
- Offline-first: старт, Save, клієнти, об'єкти, стелі, кошториси та PDF не залежать від Firebase, авторизації чи мережі. Фонові помилки не блокують і не створюють нав'язливих діалогів. Ручна перевірка показує результат/помилку. Немає примусових оновлень.
- Екран «Оновлення»: поточна/доступна версія, changelog, ручна перевірка, налаштування автоперевірки, авторизація, прогрес/помилка/ручна повторна спроба, явна дія «Оновити». Компактні повідомлення та індикатори, локалізація, light/dark, a11y; фінальний макет і стани погодити перед кодом.
- Зберігати durable update transaction state при process death, не запускати дублікати. Розрізняти доступність, backup, SDK download, installer, підтверджене скасування, failure, unknown та validated startup. SDK запускає installer тільки після явної дії майстра. Не обіцяти незалежний resume/cancel/ready-to-install. Не зберігати паролі Google.
- Відкликання доступу припиняє отримання нових збірок, не блокує локальний Libellaro. Посилання-запрошення не є публікацією вихідного коду. Поширений APK неможливо гарантовано відкликати з пристрою.

## 3. Release та безпека даних

Manual dispatch обирає точний main SHA; gate перевіряє, що обидва FULL завершені успішно саме на ньому, а не на іншому SHA чи лише на PR. Не запускати нові FULL у publishing workflow. Збирати/публікувати один і той самий підписаний артефакт та архівувати його в приватному Releases; зв'язок з SHA, versionName/versionCode, digest та changelog. Не публікувати draft/неперевірений код. Визначити атомарну/ідемпотентну поведінку повторного запуску, помилки архівації чи Firebase upload у F2. Основний репозиторій public; погоджено окремий приватний `libellaro-releases`. Перед архівацією перевірити його приватність і least-privilege cross-repo access; ніколи не публікувати stable APK у public Releases. Чернетку changelog має бути видно до остаточного запуску публікації.

Зберегти applicationId, підписувальний ключ та сумісність тестових/стабільних APK. Узгодити єдиний allocator versionCode з наявною CI, без колізій, downgrade чи перевищення Android limits. Не видавати нову збірку під старим code; повторна доставка того самого артефакту не є новим релізом. Перевірити підпис, package identity, code та цілісність перед системним installer. Без тихої інсталяції, обходу Android дозволів чи device verification. Не розкривати publisher credentials у APK, repo, логах; мінімальні permissions, бажано GitHub OIDC/Workload Identity Federation після перевірки сумісності та безкоштовності. Не передавати service account тестувальникам.

Тимчасова копія використовує існуючий безпечний backup API, не копіювати відкриту SQLite/WAL вручну; зберегти SQLCipher/ключі, snapshot consistency, окремий lifecycle/retention без витіснення звичайних копій. Створювати після бар'єра записів безпосередньо перед SDK download/install flow; фоновий download прибрано. У F4 погодити протокол бар'єра записів/перевірки після міграції, захист при process death, реальний recovery шлях за невдалого старту та явне підтвердження ризику без backup. Не видаляти копію тільки за installer success або зміною versionCode: потрібен успішний запуск і перевірка БД. Не робити автоматичний destructive restore/downgrade. Після успішної перевірки нової БД або підтвердженої невдачі/скасування без install та перевірки старої БД видаляти лише тимчасову копію відповідного оновлення; unknown/failed startup зберігати; звичайний backup schedule, retention та restore не змінювати.

Crashlytics: default collection disabled до згоди; налаштування дозволяють відкликати згоду. Перевірити можливе локальне накопичення unsent reports, видалення невідправлених даних і фактичний момент відправлення; не відправляти діагностику після відмови. Не додавати ідентифікатори клієнтів, контакти, адреси, креслення, ціни/кошториси, DB keys, токени, персональні дані в logs, keys, exception messages чи reports. Перед релізом перевірити автоматично зібрані технічні дані, redaction, consent UI та privacy disclosure. Не заявляти нульової телеметрії SDK без перевірки.

## 4. F0 — обов'язковий feasibility gate

Не вважати погоджений UX доведено реалізовним. Стандартний tester SDK обрано власником; окреме завантаження/інсталяція, custom delivery backend та автоматичний resume більше не є вимогами. Перевірити documented SDK/API, tester auth, release notes, exact release binding, progress і installer outcome, mobile warning, process death, duplicate flow, revocation, Android/targetSdk, підпис, SDK-managed APK cleanup і безпечний бар'єр записів/backup. Якщо SDK не дозволяє довести безпечний terminal outcome або коректний recovery, зупинити production та повернутися до власника. Не використовувати undocumented endpoints, scraping чи publisher credentials у APK. [Підготовчий аудит і сценарії прототипу](FIREBASE_F0_PREPARATION.md).

Орієнтири, які треба актуалізувати на F0: Spark/безкоштовність App Distribution, ліміти тестувальників і збірок, 150-денне зберігання релізу; expiry обмежує повторне завантаження, а не роботу встановленого застосунку. Окремо перевірити чинні Android developer verification / limited distribution вимоги, країни, дати, ліміти пристроїв і спосіб безкоштовної реєстрації. Firebase не замінює developer verification. Не обіцяти постійну безкоштовність або доставку поза сервісними лімітами. При expiry або відсутності релізу використати погоджений F2 процес повторного поширення архіву, не публікувати старі APK з іншою ідентичністю.

Офіційна документація для повторної перевірки:
- [App Distribution](https://firebase.google.com/docs/app-distribution)
- [Android in-app alerts and updates](https://firebase.google.com/docs/app-distribution/set-up-alerts)
- [Tester guide](https://firebase.google.com/docs/app-distribution/get-set-up-as-a-tester)
- [CLI distribution](https://firebase.google.com/docs/app-distribution/android/distribute-cli)
- [Pricing](https://firebase.google.com/pricing)
- [Crashlytics collection and customization](https://firebase.google.com/docs/crashlytics/customize-crash-reports?platform=android)
- [Android developer verification](https://developer.android.com/developer-verification)

## 5. План виконання

| Етап | Результат |
|---|---|
| F0 | Ізольований технічний прототип та evidence; рішення про supported delivery architecture, Android verification, privacy, витрати й tradeoffs. |
| F1 | Spark project, Android registration, доступи та група, перша ручна доставка підписаного APK на фізичний пристрій. |
| F2 | Manual release workflow, exact-SHA FULL gate, version allocator, редагований changelog, приватний архів, retry/expiry runbook. |
| F3 | Android update adapter, добровільна авторизація, окремий локалізований екран, повідомлення, 24h/manual check, ручне SDK update, mobile warning, progress/manual retry, explicit installer. |
| F4 | Бар'єр записів, тимчасовий backup до SDK download, перевірка міграцій/цілісності, recoverability, безпечне очищення. F3 installer production gate залежить від F4. |
| F5 | Crashlytics opt-in, вимкнення, privacy/redaction proof, без сторонніх Firebase сервісів. |
| F6 | Інтеграційне приймання, review, фізичний Android APK, точні CI SHA, release documentation. |

Тести: зберегти чинну scoped CI policy, focused unit/domain/platform/DB recovery tests, без нового широкого UI suite. Перевірити точний SHA FULL gate (missing/failed/wrong SHA), versionCode collision, ідентичність підпису й APK, release retries; offline/unauthorized, 24h/manual, once-per-version + persistent indicator, mobile warning, interruption/manual retry, новіша версія під час download, process death, SDK installer cancellation/failure/success та cleanup, skip-version migrations з усіх stable schemas, backup failure override/cancel, failed startup retains backup, existing copies unchanged, consent off/on/revoke і відсутність sensitive data. Physical APK acceptance у light/dark, перевірка реального оновлення та збереження даних; незалежний review, owner-only merge. Документація не є evidence пройдених тестів.

## 6. Не входить до scope

Cloud database, синхронізація, власна account system, Analytics, Performance Monitoring, Google Play publication, Windows/iOS distribution, автоматична публікація main, примусові оновлення, зміна звичайного backup/restore, сторонні платні сервіси. Усі потребують окремого рішення.

