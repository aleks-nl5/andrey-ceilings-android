package com.andreyceilings.performance

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@LargeTest
@RunWith(AndroidJUnit4::class)
class GenerateProfiles {
    @Before fun seed() = prepareFixture()

    @get:Rule val rule = BaselineProfileRule()

    @Test fun startup() = rule.collect(
        packageName = TARGET,
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        waitForDashboard()
    }

    @Test fun rootNavigation() = rule.collect(
        packageName = TARGET,
        includeInStartupProfile = false,
    ) {
        pressHome()
        startActivityAndWait()
        rootJourney()
    }
}
