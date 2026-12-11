# Libellaro Admin — D2A custody TEST

This is the actual separate Admin project scaffold, limited to disposable key
custody acceptance. Do not create/import real issuer keys yet. No license
issuance, registry, persistent issuer session, or production trust anchor.
Android and PC use the same issuer-core Java sources; no dependencies beyond
the platform/JCA. Normal Libellaro APK has no dependency on this project.

## Android acceptance
Install libellaro-admin-custody-test.apk alongside Libellaro and activation TEST.
Select pc-public-fixture.lbissuer, enter the intentionally public fixture
password `Fixture-ключ-2026`, and open. Expected fingerprint:
`Pqs_ulAmth0AfL9BG5DzyI_4nPCoCIy7_D6qyoZ91mM`.
Save the freshly encrypted copy into a new SAF document; reopen with the same
password and compare fingerprint. Wrong password and truncated/tampered file
must fail. Create a disposable new key with a different temporary password,
confirm it, save and reopen the new file; fingerprint must match. Record elapsed
milliseconds shown in UI. Do not send real key material. The fixture uses
public scalar 4, not the D1 acceptance issuer or any production issuer.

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
