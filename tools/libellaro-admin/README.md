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
