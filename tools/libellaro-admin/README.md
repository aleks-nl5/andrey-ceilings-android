## CURRENT — Admin encrypted local registry candidate (12.12.2026)

Previous signing preparation 94cbea6f targeted 48970067834 and QUICK 48970071169 both SUCCESS. Stable owner-controlled signing remains prepared only; no key or environment configured. New Admin TEST reuses exact client dependency net.zetetic:sqlcipher-android:4.19.1 (not a latest-version claim), verified v4.19.1 SQLiteOpenHelper constructor and non-destructive DatabaseErrorHandler source. SQLCipher replaces framework SQLite only in Admin registry; same SQL schema, transaction/idempotence/backup contracts, private issuer stays LBISSUE1 independently password-encrypted. Random 32-byte database passphrase, Android Keystore AES-256-GCM wrapping key with separate Admin TEST alias, committed wrapped bytes before DB open, validated lengths and ciphertext; no plaintext key persisted. SQLCipher corruption handler throws, does not delete/recreate. Memory temp tables, synchronous FULL, foreign keys. Native dependency and exact upstream BSD-style license/attribution packaged and CI verifies arm64 library and notice. Full native/transitive licenses/CVEs and version comparison remain D6, no blanket clearance.

New encrypted filename admin-registry-encrypted-test.db; explicit refusal if legacy plaintext admin-registry-test.db or its sidecars exist, or existing encrypted file/key state is incomplete. No automatic migration or file deletion. User must export a verified .lbreg from PREVIOUS disposable Admin before installing this candidate, then clean only TEST package and restore. Same old signer upgrades would be blocked by legacy detection; do not install over legacy without external backup. Explicit recovery from portable backup only; crash between first key commit and DB creation or key/file loss fails closed. Backup format and client license unchanged; PC unaffected. Credential-encrypted sandbox and Keystore protection are at-rest/device protection, not defense against root/live process access. No real data. CI compiles and verifies APK contents, not device runtime encryption or successful restore; focused physical test required after green CI. No main/client changes, no manual FULL/merge. Draft #224. Next controlled negative native acceptance and production trust/custody design remain.

## CURRENT — Admin TEST stable signing preparation (12.12.2026)

D1/D2 silent UX retest 5/5 accepted on 20758349. Documentation head 8eb31352 QUICK 48966821654 SUCCESS. Admin signing: reviewed Android app-signing/apksigner and GitHub secure workflow guidance, reused repository's build/sign separation. Current test debug signer was ephemeral; exact earlier mismatch not proven. D2 Admin workflow now produces one unsigned build with versionCode = 1000 + its workflow run_number (same attempt/version; independent of client), signs a disposable copy with a one-run throwaway key for existing acceptance artifact, and publishes separately named unsigned candidate. Old debug-signed APKs remain incompatible with any different certificate. Do not expect the disposable artifact to upgrade persistently.

New manual owner-only main-branch workflow admin-test-sign-release.yml is PREPARED, not active on main yet. It signs exact successful D2 push run/attempt and owner-reviewed SHA, downloads only the named unsigned APK as data (no checkout, candidate code or cache), checks test package, version, label, non-debuggable/no Internet, alignment/unsigned state, signs using separate protected admin-test-signing environment secrets, checks a pinned certificate SHA-256 and one signer before publishing. No production key or public signing private key generated/committed. Do not reuse client APK key or license issuer key. GitHub environment must be restricted to main; owner must provision dedicated TEST PKCS12, passwords and public certificate digest. New workflow cannot be dispatched until reviewed and present on main. Before enabling, review workflow and pin trusted third-party actions/permissions per final security audit; no privileged job run yet. Same-package test key setup only; production Admin package/signing still a separate gate. One transition from old disposable APK may require verified external .lbreg export and uninstall of Admin TEST ONLY; first stable install followed by higher-version stable-signed update must preserve registry and show identical fingerprint. Never use real data in test APK. Owner has no PC yet; actual offline key custody and signing upgrade test deferred unless owner provisions protected environment separately. No secrets in chat/logs/repo. Admin registry privacy still open; PC physical acceptance deferred. No change to client or registry formats. No manual FULL, no merge. Draft #224.

## CURRENT — D2B Android functional acceptance PASS (12.12.2026)

Owner retest of candidate 7e7fee0c: 8/8 PASS. Direct launch into Issue, all three tabs, initial password masking, show/hide, history selection, explicit reissue with a new UUID, both licenses retained, encrypted registry backup. Both prior defects now pass. Earlier owner checklist 6d98e8de: 22/24 with other checks reported OK, including QR, isolated client activation offline and registry restore. Do not combine counts as if one identical APK passed 32 tests; the new focused checklist supersedes the two prior failures. No separate owner rating of the new UI reported. Targeted CI 48901606949 and QUICK 48901613812 SUCCESS; Admin artifact 16584107974. Compile-only fix 7e7fee0c resolves Java lambda parameter shadowing in ed326966.

Owner reported update could not install over previous Admin. Same package, versionCode 2 → 3, current release uses signingConfigs.debug from ephemeral runners; signer mismatch is likely, not confirmed by comparison of actual certificates or device installer diagnostics. Owner advised encrypted .lbreg export before reinstalling ONLY TEST Admin. Do not delete normal app or real data. Dedicated stable Admin signing identity and verified in-place upgrade required before production. Do not use client signing key or issuer private key as Admin APK signer. No real key generation in CI/chat, no secrets exposed. Use protected signing path and owner-approved custody; do not make test debug signer a production signer.

D2B Android functional scope accepted for disposable data; PC physical CLI/Windows atomic replacement and Android↔PC cross-restore deferred until PC available. Production readiness still blocked by Admin signing/upgrade, registry metadata-at-rest decision, full security/dependency/license review, real issuer custody approval and final client activation admission audit. New simplified setup/restore was not separately enumerated in 8-point retest; do not claim new-build restore re-tested independently. Next: D1/D2 integration preparation (audit all client entrypoints and production trust configuration with isolated disposable fixtures, no production gate enablement or real issuer yet), settle Admin signing and privacy before real issuance. D3 signed release metadata, D4 download/verify/install, D5 pre-update backup/recovery, D6 security/licenses/R8/E2E remain. Draft PR #224, main 65067368 unchanged; no merge or manual FULL.

## CURRENT — D2B physical acceptance feedback / simpler Admin (12.12.2026)

Owner physical acceptance of 6d98e8de: all checklist items reported OK except first password visibility and reissue (point 17: generic operation error). Treat 22/24 as owner report, not automated evidence; reissue failure root cause not proven without device diagnostics. QR, offline client activation, local issue/idempotence, backup/restore otherwise reported OK. PC physical deferred.

New Admin UX: first-run setup (import encrypted key/create disposable key/restore backup) performs verified local provision in one operation; existing issuer routes directly to work. Three tabs Issue/History/Backups. One explicitly masked password prompt for each operation, confirmation only when creating key; reissue combines warning and password, captures selected immutable request/customer/ID rather than rewriting input fields; older licenses marked and cannot be reissued; current record still checked transactionally. Specific safe errors for stale record, wrong password/damaged key, customer conflict, request, capacity, occupied store. Existing schema/key/records unchanged, no automatic deletion or overwrite; key export in Backups. No new dependency. Restore only during empty setup; occupied registry gives explanatory message. Test-only, no production key. New CI/physical focused recheck required, no claim of root cause proof. Prior D1 client unchanged. Previous all-success CI 48889831479, QUICK 48889838324. No manual FULL.


### Focused retest — current Admin UI replaces older button instructions
Install new Admin TEST over previous if signatures match. Preserve disposable registry where possible. With existing key, launch goes straight to Видача / Історія / Копії. Видача: customer + request, tap Видати ліцензію, enter password in dialog. Verify masked before first toggle, toggle on/off, cancel then reopen masked. Історія → Показати ліцензії (blank customer for all), password, select newest record, Видати нову ліцензію, enter password in the same warning dialog, OK. Expect new UUID, previous record retained. Older records cannot reissue. Wrong password shows targeted error. Копії: encrypted backup or key export; restore on first launch without local key, existing registry refuses. Only disposable Admin may be reset after verified external backup. No need to repeat all previous client tests unless regression indicated.

# Libellaro Admin — D2B local registry TEST

This is the actual separate Admin project scaffold, limited to disposable key
custody acceptance. Do not create/import real issuer keys yet. Android-only test issuance and local registry; no production trust anchor,
PC registry or persistent unlocked session.
Android and PC use the same issuer-core Java sources; no dependencies beyond
the platform/JCA. Normal Libellaro APK has no dependency on this project.

## Android acceptance — exact steps (UK labels)
Install the custody TEST APK. Use the extracted pc-public-fixture.lbissuer.
1. Tap «Вибрати зашифрований файл» and select that file. Only one password field must appear.
2. Enter WrongPassword2026 in «Пароль файлу» and tap «Відкрити файл». Expect failure, no export.
3. Enter Fixture-ключ-2026 in the same field and tap «Відкрити файл». Expect verified key, elapsed time and fingerprint Pqs_ulAmth0AfL9BG5DzyI_4nPCoCIy7_D6qyoZ91mM.
4. Tap «Зберегти зашифрований файл», choose new filename fixture-copy.lbissuer. Expect readback verified. Select that file and repeat step 3. Fingerprint unchanged.
5. Tap «Створити тестовий ключ». Enter a disposable password (e.g. DisposableTest2026) in «Новий пароль». Tap «Створити ключ». A separate confirmation dialog appears. Enter same password and tap «Створити ключ». Expect verified new key and different fingerprint.
6. Save as disposable.lbissuer. Select that file, enter DisposableTest2026 and tap «Відкрити файл». Fingerprint matches step 5.
7. Check «Показати пароль» toggles visibility; backgrounding clears password. Confirm mismatch or cancellation does not generate a key.
Public fixture scalar 4 is intentionally disposable, never production trust. No need to disclose a real password or key.

## PC CLI (Java 21)
```
java -jar libellaro-admin-cli-test.jar help
java -jar libellaro-admin-cli-test.jar inspect pc-public-fixture.lbissuer
java -jar libellaro-admin-cli-test.jar create-test disposable.lbissuer
java -jar libellaro-admin-cli-test.jar inspect disposable.lbissuer
```
Interactive hidden password only, never arguments or redirected stdin. New-file
publication requires same-directory hard-link support (e.g. ordinary NTFS or
ext4; unsupported filesystems fail without overwrite). Inspect Android export
on PC and compare public fingerprint. No persistent local store yet. Android
SAF export verifies exact readback, not provider crash durability; retain an
independent verified backup. No real key generation before owner approval.

## Android D2B local registry (candidate, disposable data only)
After successfully creating or importing a disposable key, re-enter its password in the custody screen and tap «Зберегти перевірений ключ локально», confirm. Expect «Зашифрований ключ збережено локально. Відкрийте локальний реєстр.» Repeat save: must fail without replacing the key. Close/relaunch, tap «Локальний реєстр TEST». Enter customer Test Customer, canonical test LBR1 request, local key password and tap «Видати / отримати ліцензію». Expect committed UUID/token. Repeat same input: identical UUID/token. Wrong password, malformed request or different customer for same device: failure. Tap «Історія ліцензій» after password, choose record, then «Повторно видати вибрану ліцензію» after password and confirm: new ID; history retains both. Select old record to copy or save .lic and compare exact token. Do not use real names or keys. QR scan, PC registry, encrypted backup and integrated client acceptance remain pending. Registry DB is app-private but not independently encrypted; private key is always LBISSUE1 ciphertext.

## D2B backup and PC registry TEST
Android: in «Локальний реєстр TEST», enter local key password and tap «Зашифрована копія реєстру»; choose a new `test.lbreg` file. Expect readback verified. Restore only into an empty TEST registry: «Вибрати копію реєстру», select `test.lbreg`, enter same password, «Відновити вибрану копію», confirm. Wrong password or occupied registry must fail without replacing data. «Сканувати QR із зображення» reads an image of the request QR; verify the populated LBR1 field before issuing. No live camera yet. Keep independent backup; no provider crash-durability claim.

PC (Java 21, local filesystem):
```
java -jar libellaro-admin-cli-test.jar registry-init local.lbreg disposable.lbissuer
java -jar libellaro-admin-cli-test.jar registry-issue local.lbreg
java -jar libellaro-admin-cli-test.jar registry-history local.lbreg
java -jar libellaro-admin-cli-test.jar registry-reissue local.lbreg <previous-uuid>
java -jar libellaro-admin-cli-test.jar registry-export local.lbreg <uuid> new.lic
java -jar libellaro-admin-cli-test.jar registry-backup local.lbreg backup.lbreg
java -jar libellaro-admin-cli-test.jar registry-restore restored.lbreg backup.lbreg
```
Password interactive only. Portable `.lbreg` includes encrypted key and full registry; same password as issuer. Android/PC cross-restore only into empty/new registry; no simultaneous independent issuance or merge. PC uses encrypted snapshot + file lock and atomic move, not SQLite; Windows physical test pending. Do not remove lock file while running. No production data. 10,000-record cap. Never share real backup or password.

## D2B combined physical acceptance — disposable only
Use `libellaro-admin-custody-test.apk` and `d1-public-acceptance.lbissuer` from the same D2B artifact. Use only isolated `libellaro-activation-test.apk` from D1 artifact 16565531462 (not normal app); if older disposable package has a different debug signer, uninstall ONLY the isolated test package first. Never uninstall normal Libellaro. Do not import real business data.
1. Admin «Вибрати зашифрований файл» → `d1-public-acceptance.lbissuer`. «Пароль файлу»: `WrongPassword2026` → «Відкрити файл»: fails, no export. Same field `Acceptance-Test-2026` → «Відкрити файл»: fingerprint `XNJS-wzokyQ2-vjM0QQJgbie5K1rn-niorfnGqyyfNM`. One password field, «Показати пароль» toggles. Reenter `Acceptance-Test-2026` → «Зберегти перевірений ключ локально» → confirm; expect local save. Repeat save: refuses replacement.
2. Open isolated activation TEST app on second device (or use copy/share on same device), generate public device request. Admin «Локальний реєстр TEST» → «Сканувати QR камерою» → allow camera → scan the client request. Expected valid LBR1 populated, no automatic issuance. Cancel/deny camera: image or paste fallback. Scan non-LBR1 QR: no acceptance. For image scan use a photo of QR or QR image from other device; client FLAG_SECURE may prevent screenshots.
3. «Назва клієнта»: `Test Customer`; «Пароль локального ключа»: `Acceptance-Test-2026`; «Видати / отримати ліцензію». Expect committed ID and LBL1. «Копіювати ліцензію» or «Зберегти файл .lic» and transfer to isolated client; paste/import and activate. Close/relaunch offline: valid. Repeat issuance with same request/customer/password: same ID/token. Different customer or wrong password: fail.
4. Open history after password; select original. Enter password, «Повторно видати вибрану ліцензію» and confirm: new ID, both records in history. Close/relaunch Admin and verify both records. Previous license stays valid; no revocation claim.
5. Enter same password → «Зашифрована копія реєстру» → save `d2b-test.lbreg`: readback verified. Select it via «Вибрати копію реєстру», password, «Відновити вибрану копію», confirm: occupied registry refuses, history unchanged. Copy backup externally and verify file accessible before any reset. Only on disposable Admin TEST clear app data (or use second clean Admin TEST install), restore same file first with wrong password (fail, empty), then correct password (restored, same 2 IDs/tokens). Never clear normal Libellaro. Check no duplicate on repeat issuance.
6. Separately on disposable custody screen «Створити тестовий ключ», new password `DisposableTest2026`, confirm with same password only after creation dialog; mismatch/cancel must not generate. This generated random key cannot activate the D1 acceptance client; do not replace local acceptance issuer. PC CLI interactive and cross-restore deferred until PC available.
