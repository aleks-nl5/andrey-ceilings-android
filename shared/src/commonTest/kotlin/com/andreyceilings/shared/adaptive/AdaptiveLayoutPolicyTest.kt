package com.andreyceilings.shared.adaptive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AdaptiveLayoutPolicyTest {
    @Test
    fun navigationUsesUsableBoundsAndKeepsShortWindowsCompact() {
        assertEquals(AdaptiveNavigation.BOTTOM, AdaptiveLayoutPolicy.navigation(599, 900))
        assertEquals(AdaptiveNavigation.RAIL, AdaptiveLayoutPolicy.navigation(600, 480))
        assertEquals(AdaptiveNavigation.RAIL, AdaptiveLayoutPolicy.navigation(839, 900))
        assertEquals(AdaptiveNavigation.EXPANDED, AdaptiveLayoutPolicy.navigation(840, 480))
        assertEquals(AdaptiveNavigation.RAIL, AdaptiveLayoutPolicy.navigation(1200, 900, expandedPreferred = false))
        assertEquals(AdaptiveNavigation.BOTTOM, AdaptiveLayoutPolicy.navigation(1200, 479))
        assertEquals(AdaptiveNavigation.BOTTOM, AdaptiveLayoutPolicy.navigation(0, 0))
    }

    @Test
    fun everySplitRespectsBothPaneMinimumsAndDivider() {
        for (section in WorkspaceSection.entries) {
            val threshold = section.minimumPaneDp + section.minimumOtherDp + AdaptiveLayoutPolicy.PANE_DIVIDER_DP
            assertNull(AdaptiveLayoutPolicy.paneWidth(section, threshold - 1))
            assertNull(AdaptiveLayoutPolicy.paneWidth(section, Int.MIN_VALUE))
            assertEquals(section.minimumPaneDp, AdaptiveLayoutPolicy.paneWidth(section, threshold, Int.MAX_VALUE))
            val width = 1200
            val maximum = width - section.minimumOtherDp - AdaptiveLayoutPolicy.PANE_DIVIDER_DP
            assertEquals(maximum, AdaptiveLayoutPolicy.paneWidth(section, width, Int.MAX_VALUE))
            assertEquals(section.minimumPaneDp, AdaptiveLayoutPolicy.paneWidth(section, width, Int.MIN_VALUE))
            assertTrue(section.defaultPaneDp >= section.minimumPaneDp)
        }
        assertEquals(PaneSide.START, WorkspaceSection.CALCULATOR.controlledSide)
        assertEquals(PaneSide.END, WorkspaceSection.CEILING_EDITOR.controlledSide)
    }

    @Test
    fun shrinkingWindowDoesNotOverwriteUserPreference() {
        val preferences = WorkspacePreferences.DEFAULT.withPaneWidth(WorkspaceSection.OBJECTS, 480)
        assertEquals(480, preferences.effectivePaneWidth(WorkspaceSection.OBJECTS, 1000))
        assertEquals(324, preferences.effectivePaneWidth(WorkspaceSection.OBJECTS, 700))
        assertNull(preferences.effectivePaneWidth(WorkspaceSection.OBJECTS, 550))
        assertEquals(480, preferences.effectivePaneWidth(WorkspaceSection.OBJECTS, 1000))
        assertEquals(320, preferences.resetSection(WorkspaceSection.OBJECTS)
            .effectivePaneWidth(WorkspaceSection.OBJECTS, 1000))
    }

    @Test
    fun preferencesRoundTripAndResetIndependently() {
        val preferences = WorkspacePreferences.DEFAULT
            .withDensity(WorkspaceDensity.COMPACT)
            .withExpandedNavigation(false)
            .withPaneWidth(WorkspaceSection.OBJECTS, 440)
            .withPaneWidth(WorkspaceSection.CALENDAR, 370)
            .withPaneCollapsed(WorkspaceSection.CALENDAR, true)
        val restored = WorkspacePreferences.decode(preferences.encode())
        assertEquals(preferences, restored)
        assertNull(restored.effectivePaneWidth(WorkspaceSection.CALENDAR, 1200))
        assertEquals(370, restored.withPaneCollapsed(WorkspaceSection.CALENDAR, false)
            .effectivePaneWidth(WorkspaceSection.CALENDAR, 1200))
        val reset = restored.resetSection(WorkspaceSection.CALENDAR)
        assertEquals(440, reset.paneWidthsDp[WorkspaceSection.OBJECTS])
        assertEquals(320, reset.effectivePaneWidth(WorkspaceSection.CALENDAR, 1200))
        assertEquals(WorkspaceDensity.COMPACT, reset.density)
        assertEquals(reset, reset.withPaneCollapsed(WorkspaceSection.OBJECTS, true))
    }

    @Test
    fun invalidLocalPreferencesFallBackWithoutInventingState() {
        assertEquals(WorkspacePreferences.DEFAULT, WorkspacePreferences.decode(null))
        assertEquals(WorkspacePreferences.DEFAULT, WorkspacePreferences.decode("2;density=COMPACT"))
        assertEquals(WorkspacePreferences.DEFAULT, WorkspacePreferences.decode("1;" + "x".repeat(1024)))
        val restored = WorkspacePreferences.decode(
            "1;density=UNKNOWN;expanded=maybe;w.OBJECTS=-1;w.CALENDAR=999999;" +
                "w.SETTINGS=300;w.SETTINGS=400;c.OBJECTS=1;c.CEILING_EDITOR=1;w.UNKNOWN=350",
        )
        assertEquals(WorkspaceDensity.AUTO, restored.density)
        assertTrue(restored.expandedNavigation)
        assertEquals(mapOf(WorkspaceSection.SETTINGS to 300), restored.paneWidthsDp)
        assertEquals(setOf(WorkspaceSection.CEILING_EDITOR), restored.collapsedPanes)
    }
}
