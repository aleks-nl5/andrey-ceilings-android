# D0B library installer feasibility probe

Disposable com.libellaro.d0blibraryprobe, NOT main app, NOT previous D0B package. Uses published com.pavi2410.kmp-app-updater:core-android:0.1.0 public AndroidAssetInstaller directly. No download/network test or real DB; only local APK and synthetic counter. Test same artifact batch, same signer. No persistent write lock, no automatic install/retry. Version unchanged is UNKNOWN, not proof of cancellation.

1. Extract the CI batch, verify receipt, install d0b-library-v1.apk. Counter 0; increment three times.
2. Select v2 local APK. If installation permission false, allow installs for this probe; return. Tap Snapshot / open library installer and cancel in system UI. Reopen/recheck v1, counter/snapshot 3/3. Note exact system dialog and visible outcome; UNKNOWN expected.
3. Select v2 again, tap install, confirm in system UI. Reopen via launcher after update: v2, counter/snapshot 3/3, TARGET_INSTALLED. Record exact device, API, source receipt, result.
4. Select v3; test backgrounding/reopening or process interruption with no confirmation. Record version and data; no auto retry, no permanent lock. Then explicitly install v3, confirm, reopen, check version and counter.
5. Reject current/older APK and APK of other probe; wrong signer case requires separately signed same-package fixture (not included). Report actual tests, not inferred outcomes.

Do not uninstall between v1/v2/v3. Do not use any production APK, keys or data. No late-install safety claim from absence of a terminal result; production backup and write consistency separately gated. R8/real download/production migration/activation out of scope.