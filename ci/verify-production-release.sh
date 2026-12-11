#!/usr/bin/env bash
set -euo pipefail
# Disposable runner only: the previously installed debug test app has a different certificate.
adb uninstall com.libellaro.app.test >/dev/null 2>&1 || true
adb uninstall com.libellaro.app >/dev/null 2>&1 || true
gradle --no-daemon -PproductionReleaseSmoke=true :app:connectedReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.libellaro.app.ProductionDatabaseStartupTest \
  --stacktrace --warning-mode all
