package com.andreyceilings.performance

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

internal const val TARGET = "com.andreyceilings.app.benchmark"
private const val TIMEOUT_MS = 30_000L
private const val PROJECT = "PERF Project 01"
private const val CEILING = "PERF Ceiling 01"

internal fun prepareFixture() {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    val launch = device.executeShellCommand(
        "am start -W -n $TARGET/com.andreyceilings.app.BenchmarkFixtureActivity"
    )
    check(!launch.contains("Error") && !launch.contains("Exception")) { "Fixture activity launch failed" }
    checkNotNull(device.wait(Until.findObject(By.res(TARGET, "benchmark_fixture_ready")), TIMEOUT_MS)) {
        "Synthetic fixture not verified; refusing to measure"
    }
    device.executeShellCommand("am force-stop $TARGET")
}

private fun UiDevice.visibleText(value: String): UiObject2 {
    val selector = By.textContains(value)
    wait(Until.findObject(selector), 3_000L)?.let { return it }
    repeat(5) {
        swipe(displayWidth / 2, displayHeight * 3 / 4, displayWidth / 2, displayHeight / 3, 20)
        wait(Until.findObject(selector), 2_000L)?.let { return it }
    }
    error("Fixture item not visible: $value")
}

internal fun MacrobenchmarkScope.waitForDashboard() {
    checkNotNull(device.wait(Until.findObject(By.res("benchmark-db-ready")), TIMEOUT_MS)) {
        "Database admission/audit completion not observed"
    }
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
    device.visibleText(PROJECT).click()
    device.visibleText(CEILING).click()
    checkNotNull(device.wait(Until.findObject(By.res("measurement-edit-back")), TIMEOUT_MS)) {
        "Saved ceiling editor did not open"
    }
    checkNotNull(device.wait(Until.findObject(By.res("measurement-live-geometry")), TIMEOUT_MS)) {
        "Saved ceiling geometry did not render"
    }
    device.waitForIdle()
    device.pressBack()
    device.visibleText(CEILING)
    device.pressBack()
    device.visibleText(PROJECT)
    selectRoot("CALENDAR")
    selectRoot("CALCULATOR")
    selectRoot("DASHBOARD")
}
