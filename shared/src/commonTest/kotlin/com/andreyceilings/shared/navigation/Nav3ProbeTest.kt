package com.andreyceilings.shared.navigation

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Nav3ProbeTest {
    private fun keys(state: AppNavigationState) = assertNotNull(nav3ProbeKeys(state))

    @Test fun objectAndWorkspaceChainUsesActualBackPolicy() {
        val root = AppNavigationState()
        val objects = root.selectTab(AppRoute.OBJECTS)
        val project = objects.openProject(7)
        val workspace = project.openCeilingWorkspace(7, 42)
        val chain = keys(workspace)
        assertEquals(listOf(root, objects, project, workspace).map { it.snapshot() },
            chain.map { it.routeIds })
        assertEquals(keys(project), chain.dropLast(1))
        assertEquals(chain.last(), Json.decodeFromString(Nav3ProbeKey.serializer(),
            Json.encodeToString(Nav3ProbeKey.serializer(), chain.last())))
    }

    @Test fun quickMeasurementReturnsDirectlyToOrigin() {
        val calendar = AppNavigationState().selectTab(AppRoute.CALENDAR)
        val picker = calendar.requestQuickCreate(AppQuickCreate.MEASUREMENT)
        val creation = picker.createMeasurement(7)
        assertEquals(keys(calendar), keys(picker).dropLast(1))
        assertEquals(keys(calendar), keys(creation).dropLast(1))
        val created = creation.measurementCreatedInEditor(7, 42)
        assertEquals(keys(calendar), keys(created).dropLast(1))
    }

    @Test fun settingsAndOneShotCommandKeepExistingIdentity() {
        val settings = AppNavigationState().selectTab(AppRoute.SETTINGS)
        val appearance = settings.openSettingsPage(SettingsPage.APPEARANCE)
        val palette = appearance.openSettingsPage(SettingsPage.PALETTE)
        assertEquals(keys(appearance), keys(palette).dropLast(1))
        val quickObject = AppNavigationState().requestQuickCreate(AppQuickCreate.OBJECT)
        assertEquals(keys(quickObject.consumeQuickCreate(AppQuickCreate.OBJECT)), keys(quickObject))
    }

    @Test fun calendarProjectAndWorkspaceKeepTheRealReturnOrigin() {
        val calendar = AppNavigationState().selectTab(AppRoute.CALENDAR)
        val project = calendar.openCalendarProject(7)
        val workspace = project.openCeilingWorkspace(7, 42)
        assertEquals(keys(calendar), keys(project).dropLast(1))
        assertEquals(keys(project), keys(workspace).dropLast(1))
        val linkedCeiling = calendar.openCalendarCeiling(7, 42)
        assertEquals(keys(calendar), keys(linkedCeiling).dropLast(1))
    }

    @Test fun registrySourceAndGlobalLinkPreserveDifferentBackPaths() {
        val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(7)
        val registry = project.navigate(AppRoute.MEASUREMENTS)
        val linked = registry.openCeilingWorkspace(7, 42)
        assertEquals(keys(project), keys(registry).dropLast(1))
        assertEquals(keys(registry), keys(linked).dropLast(1))
        val estimates = AppNavigationState().selectTab(AppRoute.ESTIMATES)
        val global = estimates.openLinkedCeiling(7, 42)
        assertEquals(keys(estimates), keys(global).dropLast(2))
        // Same ceiling ID with a different return context is not the same
        // snapshot key. This is intentional for the probe, not final identity.
        assertTrue(keys(global).last() != keys(linked).last())
    }

    @Test fun malformedCalendarOriginIsNotSilentlyNormalized() {
        val calendar = AppNavigationState().selectTab(AppRoute.CALENDAR)
        val project = calendar.openCalendarProject(7)
        val link = assertNotNull(project.calendarLinkReturn)
        val invalid = project.copy(calendarLinkReturn = link.copy(origin = link.origin + "UNKNOWN"))
        assertEquals(invalid, AppNavigationState.restore(invalid.snapshot()))
        assertNull(nav3ProbeKeys(invalid))
        assertNull(nav3ProbeKeys(project, AppRoute.entries.toSet() - AppRoute.CALENDAR))
    }

    @Test fun unsupportedRouteIsNotFabricated() {
        val objects = AppNavigationState().selectTab(AppRoute.OBJECTS)
        assertNull(nav3ProbeKeys(objects, setOf(AppRoute.DASHBOARD)))
        assertNull(nav3ProbeKeys(AppNavigationState(), emptySet()))
        assertTrue(keys(AppNavigationState()).size == 1)
    }
}
