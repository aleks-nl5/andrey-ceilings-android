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

    @Test fun unsupportedRouteIsNotFabricated() {
        val objects = AppNavigationState().selectTab(AppRoute.OBJECTS)
        assertNull(nav3ProbeKeys(objects, setOf(AppRoute.DASHBOARD)))
        assertTrue(keys(AppNavigationState()).size == 1)
    }
}
