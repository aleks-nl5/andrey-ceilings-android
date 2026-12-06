package com.andreyceilings.shared.navigation

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigationSnapshotChainTest {
    private fun keys(state: AppNavigationState) = assertNotNull(navigationSnapshotChain(state))

    @Test fun objectAndWorkspaceChainUsesActualBackPolicy() {
        val root = AppNavigationState()
        val objects = root.selectTab(AppRoute.OBJECTS)
        val project = objects.openProject(7)
        val workspace = project.openCeilingWorkspace(7, 42)
        val chain = keys(workspace)
        assertEquals(listOf(root, objects, project, workspace).map { it.snapshot() },
            chain.map { it.routeIds })
        assertEquals(keys(project), chain.dropLast(1))
        assertEquals(chain.last(), Json.decodeFromString(NavigationSnapshotKey.serializer(),
            Json.encodeToString(NavigationSnapshotKey.serializer(), chain.last())))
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
        // snapshot key. This is intentional for the test snapshot, not runtime identity.
        assertTrue(keys(global).last() != keys(linked).last())
    }

    @Test fun malformedCalendarOriginIsNotSilentlyNormalized() {
        val calendar = AppNavigationState().selectTab(AppRoute.CALENDAR)
        val project = calendar.openCalendarProject(7)
        val link = assertNotNull(project.calendarLinkReturn)
        val invalid = project.copy(calendarLinkReturn = link.copy(origin = link.origin + "UNKNOWN"))
        assertEquals(invalid, AppNavigationState.restore(invalid.snapshot()))
        assertNull(navigationSnapshotChain(invalid))
        assertNull(navigationSnapshotChain(project, AppRoute.entries.toSet() - AppRoute.CALENDAR))
    }

    @Test fun unsupportedRouteIsNotFabricated() {
        val objects = AppNavigationState().selectTab(AppRoute.OBJECTS)
        assertNull(navigationSnapshotChain(objects, setOf(AppRoute.DASHBOARD)))
        assertNull(navigationSnapshotChain(AppNavigationState(), emptySet()))
        assertTrue(keys(AppNavigationState()).size == 1)
    }
}

/**
 * Test-only snapshot tokens exercise the existing route-ID-only contract.
 * No draft, business payload, credentials, or one-shot commands belong in a key.
 * Not a production NavEntry identity or a navigation policy.
 */
@Serializable
internal data class NavigationSnapshotKey(val routeIds: List<String>)

/**
 * Derive a candidate parent chain through the existing Back policy, not a second
 * mutable stack. Refuse non-round-tripping states or cycles, rather than invent
 * a parent. The bound protects the test helper from cycles; it is not a production route cap.
 */
internal fun navigationSnapshotChain(
    state: AppNavigationState,
    available: Set<AppRoute> = AppRoute.entries.toSet()
): List<NavigationSnapshotKey>? {
    if (available.isEmpty()) return null
    var cursor = state.copy(pendingQuickCreate = null)
    val reversed = mutableListOf<NavigationSnapshotKey>()
    val seen = mutableSetOf<NavigationSnapshotKey>()
    repeat(64) {
        if (cursor.current !in available) return null
        // The outer restore preserves a calendar return token verbatim. Validate
        // its embedded origin independently so a malformed origin cannot turn
        // into an unrelated but apparently valid previous entry.
        cursor.calendarLinkReturn?.let { link ->
            val origin = AppNavigationState.restore(link.origin, available)
            if (origin.current !in available || origin.snapshot() != link.origin) return null
        }
        val key = NavigationSnapshotKey(cursor.snapshot())
        if (AppNavigationState.restore(key.routeIds, available) != cursor || !seen.add(key)) return null
        reversed += key
        val parent = cursor.back(available)
        if (parent == cursor) return reversed.asReversed().toList()
        cursor = parent
    }
    return null
}

