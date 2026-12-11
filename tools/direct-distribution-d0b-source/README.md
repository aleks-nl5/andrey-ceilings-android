# D0B source installer probe — Java 21 + R8

Owner approved narrow source reuse, not production release. Independent package com.libellaro.d0bsourceprobe. Same local-only synthetic harness as accepted library test. Two byte-identical upstream Kotlin files pinned to 902a04af0c9b065ced2f249f82a58b8ee61f3cd1 (Apache-2.0); full license and attribution packaged in APK assets. No published updater binary. AGP built-in Kotlin, Java21, AndroidX core-ktx 1.19.1 as main, SDK37/min30, minified release with disposable debug signer. CI checks Git blob hashes, bundled attribution/license, R8 mapping, runtime dependency report, no INTERNET permission, APK package/version/signer/hash. No production keys or data.

1. Install d0b-source-v1.apk from this batch (not the older library probe). Increment counter three times.
2. Select v2, permit installs if requested, tap Snapshot / open source installer, cancel. Reopen v1: counter/snapshot 3/3, UNCHANGED / outcome unknown; usable UI.
3. Select v2 again, confirm, reopen v2 with counter/snapshot 3/3, TARGET_INSTALLED.
4. While still on v2 select d0b-source-v3-wrong-signer.apk: expect SELECT_REJECTED ... SIGNER; no install. Select an APK from older library probe: expect PACKAGE. Select v2: expect VERSION.
5. Select actual v3, open installer, Home before confirming, reopen probe: still v2, counter3, no lock. Cancel prior dialog if present; select v3 again, confirm and reopen: v3, counter/snapshot3, TARGET_INSTALLED.

Do not uninstall between versions. Do not install wrong-signer fixture externally. No real encrypted DB, process-death/reboot or late-install safety proven; no production adoption yet. Full resolved license/CVE and production R8/backup audits remain gated.
