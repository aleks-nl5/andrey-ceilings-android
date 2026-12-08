package com.andreyceilings.performance

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@LargeTest
@RunWith(AndroidJUnit4::class)
class StartupBenchmarks {
    @Before fun seed() = prepareFixture()

    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun coldWithoutProfile() = startup(CompilationMode.None())
    @Test fun coldWithRequiredProfile() = startup(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun startup(mode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        startupMode = StartupMode.COLD,
        iterations = 10,
        setupBlock = { pressHome() }
    ) {
        startActivityAndWait()
        waitForDashboard()
    }

    @Test fun rootsWithoutProfile() = roots(CompilationMode.None())
    @Test fun rootsWithRequiredProfile() = roots(CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require))

    private fun roots(mode: CompilationMode) = rule.measureRepeated(
        packageName = TARGET,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = mode,
        startupMode = null,
        iterations = 10,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            waitForDashboard()
        }
    ) {
        rootJourney()
    }
}
