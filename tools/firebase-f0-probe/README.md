# Libellaro F0 — isolated observation harness

## CURRENT — Firebase F0 physical checkpoint: downloaded, installation unresolved (11.12.2026)

- Canonical repo aleks-nl5/libellaro (owner rename completed, repository ID unchanged). Branding #221 merged; main 113922a3. Android FULL #1453 (48743850068), CMP FULL #1191 (48743850256), Objects Contract #16 (48743849988), QUICK #700 (48744579673) and #701 (48747331916) successful. No further manual production CI required for this checkpoint. Name availability/legal clearance remains a pre-publication follow-up.
- F0 #174, 34/34 approved decisions unchanged. Draft PR #222, feat/firebase-f0-probe, tested runtime source 1f5f23188ce12cf8ebb40617b594d53e9e50f6bc. Disposable com.libellaro.f0probe, App Distribution SDK 16.0.0-beta21. Owner created Spark Firebase project displayed as Libellaro, registered app Libellaro Test, configured App Distribution/tester group, added F0_FIREBASE_CONFIG Actions secret and confirmed App Testers API enabled in correct project. Earlier missing serviceusage.services.enable was for a different Cloud project; no billing upgrade needed. Do not expose config or project identifiers not supplied.
- F0 run #1 (48747323808): attempt 1 dummy-config compilation success, no APK. Attempt 2 real-config job 149897607530 success: build and verify three APKs, exact package/version, common disposable debug signer. Artifact https://github.com/aleks-nl5/libellaro/actions/runs/48747323808/artifacts/16509397535 (expires 18 Dec 2026 10:07 UTC); use all v1/v2/v3 from THIS artifact only. Do not rebuild on another runner for current installation because new debug key may differ. No actual production APK/SDK/key/schema changes.
- Physical owner screenshots: 11:50 local, installed code 1, signed in true, cellular, unknown sources allowed false, Counter=6, locked=false. Journal AUTHENTICATION_CANCELED then SIGN_IN_OK, six SYNTHETIC_WRITE, NO_RELEASE. P01 sign-in/cancel/retry and no-release check observed; persistence across relaunch, revocation/offline still not separately proven.
- 11:53 local, after distributing v2, owner reported pressing update, download started and application closed. Reopened screenshot: installed code 1, signed in true, cellular, unknown sources allowed false, counter 6, locked true, target 2, snapshot 6, Progress DOWNLOADED 11751593/11751593, Task IN_FLIGHT, Startup observation SOURCE_VERSION_STILL_INSTALLED. Journal CHECK_RELEASE:2:APK, START_UPDATE:2, PENDING, DOWNLOADING, DOWNLOADED, OBSERVED:SOURCE_VERSION_STILL_INSTALLED. P02 release detection and P03 complete download on cellular observed; installation and upgrade preservation not proven. No terminal SDK callback captured. App closure cause (process death, installer transition, crash, OEM restriction or permission flow) unknown; do not call it a confirmed crash or infer permission is sole root cause. The synthetic journal lock is intentionally conservative and NOT production behavior/backup proof. Current outcome unknown, no permanent production lock acceptable. P04/P05 unresolved; no F0 acceptance.
- NEXT from exact current device state: check notification shade for SDK/installer notification (optional notification permission not confirmed); grant Install unknown apps specifically to Libellaro F0 probe in Android settings, observe on return whether installation resumes or SDK emits terminal status. Record screenshots and actual installed version/counter, any system prompt, device/API and whether app actually exited vs crashed if evidence available. Do not assume manual permission grant resumes SDK. Do NOT clear data, uninstall, manually install over v1, acknowledge unknown result, publish v3, or rerun/rebuild APKs before observing this state. If still stuck, collect evidence, investigate SDK/OEM permission preflight, lifecycle and durable outcome semantics; agree next bounded probe/recovery test with owner. Preserve journal and avoid inventing terminal results. Future real all-writer quiescence, durable encrypted snapshot, migration integrity and safe recovery remain unproven; P06–P10 open. No production F1–F6 or custom installer without decision.
- This is documentation-only checkpoint. Keep draft PR #222 open; do not merge. No manual CI/APK triggered for documentation; automatic QUICK may run. Remaining decisions and historic notes below are superseded only in status, not scope.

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
