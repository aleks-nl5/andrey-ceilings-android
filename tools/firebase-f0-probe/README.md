# Libellaro F0 — isolated observation harness

Disposable Android-only project for #174, separate from the production Gradle root and CI. Package `com.libellaro.f0probe`, no real business data or production signing key. This is a first P01–P05 instrument, NOT the production update design. Firebase project/config, build and device execution still pending.

## Setup (owner)

1. In https://console.firebase.google.com/ create a separate no-billing Spark project for F0, without Analytics. Register Android package `com.libellaro.f0probe` and enable App Distribution. Enable Firebase App Testers API in the Google Cloud console (https://firebase.google.com/docs/app-distribution/set-up-alerts?platform=android). Add the owner's tester email through the console, not in this repo.
2. Place the Android app's `google-services.json` in `tools/firebase-f0-probe/app/` on the build machine. It is gitignored. Never commit publisher credentials, service-account JSON or keystores. No production Firebase project is needed for this probe.
3. Build two **debug** APKs using the same disposable debug signing key, JDK 21, Gradle 9.7.0 and Android SDK 37 (versions aligned with the repository). From repo root:
   ```sh
   gradle -p tools/firebase-f0-probe :app:assembleDebug -PprobeVersion=1
   cp tools/firebase-f0-probe/app/build/outputs/apk/debug/app-debug.apk /tmp/f0-v1.apk
   gradle -p tools/firebase-f0-probe :app:assembleDebug -PprobeVersion=2
   cp tools/firebase-f0-probe/app/build/outputs/apk/debug/app-debug.apk /tmp/f0-v2.apk
   ```
   Verify both APK package, version and signing certificate with Android build tools. Keep the same key for the complete experiment; do not use the Libellaro release key. Owner may choose a separate isolated manual build workflow later; no production workflow changed here.
4. Distribute v1 to the closed tester, accept the invite and install v1. Distribute v2 only after v1 installed. Use synthetic data exclusively. Do not clear or uninstall the actual Libellaro app.

## GitHub Actions route (no PC needed)

Canonical repository: https://github.com/aleks-nl5/libellaro. The branch-only F0 isolated Firebase probe workflow compiles with a dummy config if no real config is available; it publishes no APK in this mode. After registering the disposable app, copy only its google-services.json content into the repository Actions secret F0_FIREBASE_CONFIG (https://github.com/aleks-nl5/libellaro/settings/secrets/actions). Do not use a service-account JSON, production app config, password or signing key. Keep just the single disposable Android app in the project. This config contains public client identifiers that will be embedded in APKs; the repository secret avoids committing the file, not a promise of private artifacts.

Rerun the isolated F0 job after setting the secret. It builds versions 1, 2 and 3 together and verifies the common debug signer. Download the single artifact from that run, use all three APKs from the same artifact only. Do not mix with other attempts; a different runner key will prevent updating. APK artifacts are accessible under the public repository's Actions policy and expire in seven days. No real data, no production credentials, no automated distribution. Upload v1 then v2 then optionally v3 manually in Firebase Console. SDK compilation and device tests are separate gates.

## First observations (repeat on owner devices)

- P01: sign-in, sign-out, offline, invite/revocation; no implicit sign-in prompt on startup.
- P02: check v2, record selected version, distribute v3 while the selection is cached (v3 optional using same key); observe actual installed code. Do not call another check during update.
- P03: increment counter, confirm update, observe status/byte progress and Wi-Fi/mobile behavior. Try optional notifications permission separately. User controls system installer.
- P04: cancel installer, deny unknown-source permission, interrupt network, observe task and progress independently. No retry until terminal observation acknowledged. No raw exception messages or personal data collected.
- P05: rotate, background, force-stop/relaunch or reboot mid-download/installer, then record journal and actual installed version; synthetic counter locked throughout unknown outcomes. If source version still installed, that alone is not evidence that installation cannot still complete. Unknown outcomes deliberately have no unlock button. Capture evidence and, only after installer manually verified inactive, reset the disposable probe via OS clear data to start another test if necessary. Never apply this to production.
- Healthy upgrade: expected code and unchanged synthetic counter observed on startup. Test-only acknowledgement permits another observation; it is not proof of a safe production write barrier.

Record device/API, SDK/version/source/target, network, permission state, ordered status/task outcomes, counter and actual version after relaunch. No real encrypted backup or database migration simulated beyond an atomic counter snapshot. P06/P07 all-writer barrier/backup/recovery, P08 file cleanup, P09 expiry and P10 consent remain open; this harness cannot prove them. Do not merge production code or claim F0 pass until the evidence supports the safety contract.

## Official sources checked 11.12.2026

- https://firebase.google.com/support/release-notes/android — current App Distribution SDK 16.0.0-beta21 (beta risk).
- https://firebase.google.com/docs/app-distribution/set-up-alerts?platform=android — advanced explicit check/update, keep full SDK out of Play builds.
- https://firebase.google.com/docs/reference/android/com/google/firebase/appdistribution/FirebaseAppDistribution — cached release, no documented durable transaction query.
- https://firebase.google.com/docs/reference/android/com/google/firebase/appdistribution/UpdateStatus — progress/terminal signals; DOWNLOADED is not installation.
- https://firebase.google.com/docs/app-distribution/troubleshooting — 150 days/1000 releases; same-APK expiry renewal not established.
- https://firebase.google.com/docs/app-distribution/add-remove-testers — 500 testers/project.
- https://firebase.google.com/pricing — no-cost App Distribution and Crashlytics subject to quotas.
- https://developer.android.com/blog/posts/android-developer-verification-2027 — 19 Nov 2026 announcement raises limited-distribution account limit to 50 authorized devices; confirm actual console/region.

No production SDK, Firebase Auth, Analytics, Crashlytics, upload or publishing automation. No external account has been created by this commit.
