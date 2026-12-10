package com.andreyceilings.shared.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class AppNavigationStateTest {

    @Test fun wideSettingsCategorySwitchRetainsCanonicalBackAndRejectsNestedTargets() {
        val origin = AppNavigationState().selectTab(AppRoute.OBJECTS)
        val settings = origin.navigate(AppRoute.SETTINGS)
        val child = settings.openSettingsPage(SettingsPage.DATA).openSettingsPage(SettingsPage.RESTORE)
        val appearance = child.selectSettingsCategory(SettingsPage.APPEARANCE)
        assertEquals(SettingsPage.APPEARANCE, appearance.settingsPage)
        assertEquals(settings, appearance.back())
        assertEquals(origin, appearance.back().back())
        assertEquals(child, child.selectSettingsCategory(SettingsPage.RESTORE))
        assertEquals(child, child.selectSettingsCategory(SettingsPage.ROOT))
        assertEquals(origin, origin.selectSettingsCategory(SettingsPage.APPEARANCE))
    }

    @Test
    fun ordinaryBackUsesTheActualParentForDataRoutes() {
        val objects = AppNavigationState().selectTab(AppRoute.OBJECTS)
        val project = objects.openProject(17)
        val ceiling = project.openCeilingWorkspace(17, 91)
        assertEquals(project, ceiling.back())
        assertEquals(objects, project.back())
        assertEquals(project, project.navigate(AppRoute.MEASUREMENTS).back())
        assertEquals(objects, objects.requestQuickCreate(AppQuickCreate.MEASUREMENT).back())
        val anotherCeiling = project.openCeilingWorkspace(17, 92)
        kotlin.test.assertNotEquals(ceiling, anotherCeiling)
    }

    @Test fun primaryTabsGoBackToDashboard() {
        val state = AppNavigationState().selectTab(AppRoute.OBJECTS).selectTab(AppRoute.MEASUREMENTS)
        assertEquals(listOf(AppRoute.DASHBOARD), state.backStack)
        assertEquals(AppNavigationState(), state.back())
        assertEquals(AppNavigationState(), state.back().back())
    }

    @Test fun duplicateSelectionIsIgnored() {
        val state = AppNavigationState().selectTab(AppRoute.OBJECTS)
        assertSame(state, state.selectTab(AppRoute.OBJECTS))
    }

    @Test fun nestedRoutesAndBackStack() {
        val state = AppNavigationState().selectTab(AppRoute.SETTINGS).navigate(AppRoute.PRICES)
        assertEquals(AppRoute.PRICES, state.current)
        assertEquals(AppRoute.SETTINGS, state.back().current)
        assertEquals(SettingsPage.ROOT, state.back().settingsPage)
        assertEquals(state, AppNavigationState.restore(state.snapshot()))
        assertEquals(AppRoute.DASHBOARD, state.back().back().current)
    }

    @Test fun settingsUsesTheSameBackStackAfterRecreation() {
        val origin = AppNavigationState().selectTab(AppRoute.OBJECTS)
        val settings = origin.navigate(AppRoute.SETTINGS)
        val group = settings.openSettingsPage(SettingsPage.DATA)
        val restore = group.openSettingsPage(SettingsPage.RESTORE)
        val recreated = AppNavigationState.restore(restore.snapshot())

        assertEquals(restore, recreated)
        assertEquals(group, recreated.back())
        assertEquals(settings, recreated.back().back())
        assertEquals(origin, recreated.back().back().back())
        assertSame(settings, settings.openSettingsPage(SettingsPage.RESTORE))
        assertSame(origin, origin.openSettingsPage(SettingsPage.DATA))
    }

    @Test fun settingsSnapshotsIgnoreInvalidOrMisplacedChildren() {
        assertEquals(SettingsPage.ROOT, AppNavigationState.restore(listOf("SETTINGS", "SETTINGS_PAGE:unknown")).settingsPage)
        assertEquals(SettingsPage.ROOT, AppNavigationState.restore(listOf("PRICES", "SETTINGS_PAGE:RESTORE")).settingsPage)
        assertEquals(SettingsPage.ROOT, AppNavigationState.restore(
            listOf("SETTINGS", "SETTINGS_PAGE:DATA", "SETTINGS_PAGE:RESTORE")
        ).settingsPage)
        val child = AppNavigationState().navigate(AppRoute.SETTINGS).openSettingsPage(SettingsPage.DATA)
        assertEquals(SettingsPage.ROOT, child.selectTab(AppRoute.OBJECTS).settingsPage)
    }

    @Test fun replaceDoesNotPushHistory() {
        val state = AppNavigationState().selectTab(AppRoute.OBJECTS).replace(AppRoute.ESTIMATES)
        assertEquals(listOf(AppRoute.DASHBOARD), state.backStack)
        assertEquals(AppRoute.DASHBOARD, state.back().current)
    }

    @Test fun unavailableDesktopRoutesAreRejected() {
        val available = setOf(AppRoute.DASHBOARD, AppRoute.PRICES)
        val state = AppNavigationState()
        assertSame(state, state.selectTab(AppRoute.OBJECTS, available))
        assertSame(state, state.navigate(AppRoute.CALENDAR, available))
        assertSame(state, state.requestQuickCreate(AppQuickCreate.OBJECT, available))
        assertEquals(AppRoute.PRICES, state.selectTab(AppRoute.PRICES, available).current)
    }

    @Test fun quickCreateOnActiveTabIsDeliveredAndConsumed() {
        val state = AppNavigationState().selectTab(AppRoute.OBJECTS)
            .requestQuickCreate(AppQuickCreate.OBJECT)
        assertEquals(AppQuickCreate.OBJECT, state.pendingQuickCreate)
        assertEquals(AppRoute.OBJECTS, state.current)
        assertSame(state, state.consumeQuickCreate(AppQuickCreate.MEASUREMENT))
        assertNull(state.consumeQuickCreate(AppQuickCreate.OBJECT).pendingQuickCreate)
    }

    @Test fun stateRestorationNeverReplaysQuickCreate() {
        val state = AppNavigationState().selectTab(AppRoute.OBJECTS)
            .requestQuickCreate(AppQuickCreate.OBJECT)
        assertEquals(listOf("OBJECTS", "DASHBOARD"), state.snapshot())
        val restored = AppNavigationState.restore(state.snapshot())
        assertEquals(AppRoute.OBJECTS, restored.current)
        assertEquals(listOf(AppRoute.DASHBOARD), restored.backStack)
        assertNull(restored.pendingQuickCreate)
    }

    @Test fun corruptedAndUnsupportedRoutesAreFiltered() {
        val available = setOf(AppRoute.DASHBOARD, AppRoute.PRICES)
        assertEquals(AppNavigationState(), AppNavigationState.restore(
            listOf("SETTINGS", "INVALID", "OBJECTS", "DASHBOARD"), available
        ))
        assertEquals(AppNavigationState(), AppNavigationState.restore(emptyList()))
        assertEquals(AppNavigationState(), AppNavigationState.restore(listOf("UNKNOWN")))
    }

    @Test fun routeIdsAreCaseSensitiveAndDoNotUseDesktopAliases() {
        assertEquals(AppRoute.DASHBOARD, AppRoute.fromId("DASHBOARD"))
        assertNull(AppRoute.fromId("dashboard"))
        assertNull(AppRoute.fromId("HOME"))
    }

    @Test fun projectDetailsRestoreAndBackSafely() {
        val list = AppNavigationState().selectTab(AppRoute.OBJECTS)
        val details = list.openProject(42)
        assertEquals(ProjectDetails(42), details.projectDetails)
        assertEquals(details, details.openProject(42))
        assertEquals(ProjectDetails(43), details.openProject(43).projectDetails)
        assertEquals(list, details.back())
        assertEquals(details, AppNavigationState.restore(details.snapshot()))
        assertEquals(list, list.openProject(0))
        assertNull(AppNavigationState.restore(listOf("OBJECTS", "PROJECT_DETAILS:-1")).projectDetails)
        assertNull(AppNavigationState.restore(listOf("OBJECTS", "PROJECT_DETAILS:042")).projectDetails)
        assertNull(AppNavigationState.restore(listOf("DASHBOARD", "PROJECT_DETAILS:42")).projectDetails)
        assertNull(details.selectTab(AppRoute.PRICES).projectDetails)
    }

    @Test fun calendarLinksRetainOriginAndReuseTheExistingProjectParent() {
        val calendar = AppNavigationState().navigate(AppRoute.CALENDAR)
        val project = calendar.navigate(AppRoute.OBJECTS).openProject(42)
        assertEquals(calendar, project.back().back())
        val linked = calendar.openLinkedCeiling(42, 12)
        assertEquals(AppRoute.MEASUREMENTS, linked.current)
        assertEquals(MeasurementEdit(42, 12), linked.measurementEdit)
        assertEquals(calendar, linked.back().back())
        val sameParent = project.openLinkedCeiling(42, 12)
        assertEquals(AppRoute.OBJECTS, sameParent.current)
        assertEquals(project, sameParent.back())
        assertEquals(sameParent, AppNavigationState.restore(sameParent.snapshot()))
        assertSame(calendar, calendar.openLinkedCeiling(42, 12, setOf(AppRoute.DASHBOARD, AppRoute.CALENDAR)))
    }

    @Test fun calendarProjectAndCeilingLinksReturnDirectlyToTheExactOrigin() {
        val calendar = AppNavigationState().navigate(AppRoute.CALENDAR)
        val project = calendar.openCalendarProject(42)
        assertEquals(ProjectDetails(42), project.projectDetails)
        assertEquals(calendar, project.back())
        assertEquals(project, AppNavigationState.restore(project.snapshot()))
        assertEquals(calendar, AppNavigationState.restore(project.snapshot()).back())
        val original = AppNavigationState().navigate(AppRoute.OBJECTS).openProject(7)
        val different = original.openCalendarProject(42)
        assertEquals(original, different.back())
        val linked = original.openCalendarCeiling(42, 12)
        assertEquals(MeasurementEdit(42, 12), linked.measurementEdit)
        assertEquals(original, linked.back())
        assertEquals(original, linked.measurementSaved(42, 12))
        assertEquals(original, AppNavigationState.restore(linked.snapshot()).back())
        val same = original.openCalendarCeiling(7, 12)
        assertEquals(original, same.back())
        assertEquals(original, original.openCalendarProject(7))
        assertNull(linked.selectTab(AppRoute.PRICES).calendarLinkReturn)
        assertEquals(calendar, calendar.openCalendarCeiling(42, 12).back())
        val calculator = calendar.openCalendarCeiling(42, 12).selectTab(AppRoute.CALCULATOR)
        assertNull(calculator.measurementEdit)
        assertNull(calculator.calendarLinkReturn)
        assertEquals(calculator, AppNavigationState.restore(calculator.snapshot()))
        assertEquals(AppNavigationState(), calculator.back())
        val projectRegistry = project.navigate(AppRoute.MEASUREMENTS)
        assertEquals(project, projectRegistry.back())
        assertEquals(calendar, projectRegistry.back().back())
    }

    @Test fun historyCannotGrowWithoutBound() {
        var state = AppNavigationState()
        val routes = listOf(AppRoute.OBJECTS, AppRoute.MEASUREMENTS, AppRoute.PRICES)
        repeat(30) { state = state.navigate(routes[it % routes.size]) }
        assertTrue(state.backStack.size <= 16)
        repeat(20) { state = state.back() }
        assertTrue(state.backStack.size <= 16)
        assertTrue(state.current in AppRoute.entries)
    }
}
