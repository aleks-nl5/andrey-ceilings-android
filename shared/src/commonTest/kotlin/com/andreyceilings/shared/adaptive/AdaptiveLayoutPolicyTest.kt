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
        assertEquals(427, preferences.resetSection(WorkspaceSection.OBJECTS)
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
        assertEquals(400, reset.effectivePaneWidth(WorkspaceSection.CALENDAR, 1200))
        assertEquals(WorkspaceDensity.COMPACT, reset.density)
        assertEquals(reset, reset.withPaneCollapsed(WorkspaceSection.OBJECTS, true))
    }

    @Test
    fun autoDensityPreservesTouchAndLargerTextSpacing() {
        val auto = WorkspaceDensity.AUTO
        assertEquals(WorkspaceSpacing.COMFORTABLE, AdaptiveLayoutPolicy.spacing(auto, 400, 1f, false))
        assertEquals(WorkspaceSpacing.COMFORTABLE, AdaptiveLayoutPolicy.spacing(auto, 1200, 1f, false))
        assertEquals(WorkspaceSpacing.COMFORTABLE, AdaptiveLayoutPolicy.spacing(auto, 839, 1f, true))
        assertEquals(WorkspaceSpacing.COMFORTABLE, AdaptiveLayoutPolicy.spacing(auto, 1200, 1.3f, true))
        assertEquals(WorkspaceSpacing.COMPACT, AdaptiveLayoutPolicy.spacing(auto, 840, 1f, true))
        assertEquals(WorkspaceSpacing.COMPACT, AdaptiveLayoutPolicy.spacing(WorkspaceDensity.COMPACT, 400, 1.3f, false))
        assertEquals(WorkspaceSpacing.COMFORTABLE, AdaptiveLayoutPolicy.spacing(WorkspaceDensity.COMFORTABLE, 1200, 1f, true))
        assertEquals(48, AdaptiveLayoutPolicy.MIN_TOUCH_TARGET_DP)
    }

    @Test
    fun resizeUsesPhysicalDirectionAndClampsBothPanes() {
        val objects = WorkspaceSection.OBJECTS
        val editor = WorkspaceSection.CEILING_EDITOR
        fun resize(section: WorkspaceSection, delta: Int, rtl: Boolean, width: Int = 1000) =
            AdaptiveLayoutPolicy.resizePane(section, width, 320, delta, rtl)
        assertEquals(360, resize(objects, 40, false))
        assertEquals(280, resize(objects, 40, true))
        assertEquals(280, resize(editor, 40, false))
        assertEquals(360, resize(editor, 40, true))
        assertEquals(624, resize(objects, Int.MAX_VALUE, false))
        assertEquals(280, resize(objects, Int.MIN_VALUE, false))
        assertNull(resize(objects, 40, false, 600))
    }

    @Test
    fun editorSidePaneRespectsBoundsAndNeverReplacesFullscreenOrExpandedQuote() {
        assertTrue(AdaptiveLayoutPolicy.editorSidePaneEligible(656, true, false, false))
        assertEquals(false, AdaptiveLayoutPolicy.editorSidePaneEligible(655, true, false, false))
        assertEquals(false, AdaptiveLayoutPolicy.editorSidePaneEligible(1200, false, false, false))
        assertEquals(false, AdaptiveLayoutPolicy.editorSidePaneEligible(1200, true, true, false))
        assertEquals(false, AdaptiveLayoutPolicy.editorSidePaneEligible(1200, true, false, true))
    }

    @Test
    fun requiredEditorOverridesCollapsedPreferenceWithoutLosingWidth() {
        val section = WorkspaceSection.CEILING_EDITOR
        val prefs = WorkspacePreferences.DEFAULT.withPaneWidth(section, 380).withPaneCollapsed(section, true)
        assertEquals(false, AdaptiveLayoutPolicy.editorSidePaneVisible(true, true, false))
        assertTrue(AdaptiveLayoutPolicy.editorSidePaneVisible(true, true, true))
        assertTrue(AdaptiveLayoutPolicy.editorSidePaneVisible(true, false, false))
        assertEquals(false, AdaptiveLayoutPolicy.editorSidePaneVisible(false, true, true))
        assertEquals(380, prefs.withPaneCollapsed(section, false).effectivePaneWidth(section, 1000))
        assertNull(prefs.effectivePaneWidth(section, 1000))
        assertTrue(section in prefs.collapsedPanes)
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
