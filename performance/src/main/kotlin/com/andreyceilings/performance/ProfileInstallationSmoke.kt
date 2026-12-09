package com.andreyceilings.performance

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Installation/compilation proof only; never use one emulator iteration as performance evidence. */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ProfileInstallationSmoke {
    @Before fun seed() = prepareFixture()
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun requiredProfileJourney() = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require),
        startupMode = null,
        iterations = 1,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            waitForDashboard()
        }
    ) {
        rootJourney()
    }
}
