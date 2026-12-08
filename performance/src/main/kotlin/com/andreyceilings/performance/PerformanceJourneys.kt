package com.andreyceilings.performance

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

internal const val TARGET = "com.andreyceilings.app.benchmark"
private const val TIMEOUT_MS = 15_000L

internal fun MacrobenchmarkScope.waitForDashboard() {
    checkNotNull(device.wait(Until.findObject(By.res("navigation-DASHBOARD").selected(true)), TIMEOUT_MS)) {
        "Dashboard not selected in isolated benchmark package"
    }
}

internal fun MacrobenchmarkScope.selectRoot(id: String) {
    val selector = By.res("navigation-$id")
    val item = checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MS)) {
        "Root navigation unavailable: $id"
    }
    item.click()
    checkNotNull(device.wait(Until.findObject(By.res("navigation-$id").selected(true)), TIMEOUT_MS)) {
        "Root navigation not accepted: $id"
    }
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.rootJourney() {
    waitForDashboard()
    selectRoot("OBJECTS")
    selectRoot("CALENDAR")
    selectRoot("CALCULATOR")
    selectRoot("DASHBOARD")
}
