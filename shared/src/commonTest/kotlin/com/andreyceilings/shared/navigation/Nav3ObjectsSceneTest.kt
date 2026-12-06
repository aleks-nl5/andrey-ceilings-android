package com.andreyceilings.shared.navigation

import androidx.navigationevent.NavigationEvent
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Nav3ObjectsSceneTest {
    private val registry = AppNavigationState().selectTab(AppRoute.OBJECTS)
    private val project = registry.openProject(7)
    private val ceiling = project.openCeilingWorkspace(7, 42)

    @Test fun legacyRegistryInputChangesIncarnationEvenWithoutNav3Keys() {
        val calendar = AppNavigationState().selectTab(AppRoute.CALENDAR)
        val legacyRegistry = calendar.navigate(AppRoute.OBJECTS)
        val legacyProject = legacyRegistry.openProject(7)
        assertNull(nav3ObjectsKeys(legacyRegistry))
        assertNull(nav3ObjectsKeys(legacyProject))
        assertEquals(legacyRegistry, legacyProject.back())
        val first = RegistryInputIncarnation(legacyRegistry, 10, false)
        val projectInput = RegistryInputIncarnation(legacyProject, 11, false)
        val returned = RegistryInputIncarnation(legacyRegistry, 12, false)
        assertTrue(first != projectInput)
        assertTrue(first != returned)
        assertTrue(projectInput != returned)
        assertTrue(nav3OwnsRouteGeneration(legacyRegistry, 10, legacyRegistry, 10))
        assertEquals(false, nav3OwnsRouteGeneration(legacyProject, 11, legacyRegistry, 10))
        assertEquals(false, nav3OwnsRouteGeneration(legacyRegistry, 12, legacyRegistry, 10))
        assertTrue(nav3OwnsRouteGeneration(legacyRegistry, 12, legacyRegistry, 12))
        assertEquals(false, nav3OwnsRouteGeneration(null, 12, legacyRegistry, 12))
    }

    @Test fun modalAdmissionHoldsGateThroughSuspensionAndReleasesOnFailure() {
        val gate = ProjectOperationGate()
        val origin = registry
        var route = origin
        var generation = 1L
        fun owns() = nav3OwnsRouteGeneration(route, generation, origin, 1)
        val token = assertNotNull(gate.tryAcquireIf(::owns))
        lateinit var paused: Continuation<Unit>
        var completed: Result<Unit>? = null
        val write: suspend () -> Unit = {
            gate.runAdmitted(token) {
                suspendCoroutine<Unit> { paused = it }
            }
        }
        write.startCoroutine(object : Continuation<Unit> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(result: Result<Unit>) { completed = result }
        })
        assertTrue(gate.busy)
        assertNull(completed)
        assertNull(gate.tryAcquireIf(::owns))
        val failure = IllegalStateException("test write failure")
        paused.resumeWith(Result.failure(failure))
        assertEquals(failure, completed?.exceptionOrNull())
        assertEquals(false, gate.busy)
        route = project
        generation = 2L
        assertNull(gate.tryAcquireIf(::owns))
        route = origin
        generation = 3L
        assertNull(gate.tryAcquireIf(::owns))
        val next = assertNotNull(gate.tryAcquireIf {
            nav3OwnsRouteGeneration(route, generation, origin, 3)
        })
        gate.release(token)
        assertTrue(gate.busy)
        gate.release(next)
        assertEquals(false, gate.busy)
    }

    @Test fun predictiveOffsetScalesWithViewportAndFollowsPhysicalEdge() {
        assertEquals(100, navigationPredictiveOffset(400, NavigationEvent.EDGE_LEFT, -24))
        assertEquals(-100, navigationPredictiveOffset(400, NavigationEvent.EDGE_RIGHT, 24))
        assertEquals(300, navigationPredictiveOffset(1200, NavigationEvent.EDGE_LEFT, 24))
        assertEquals(-300, navigationPredictiveOffset(1200, NavigationEvent.EDGE_RIGHT, -24))
        assertEquals(100, navigationPredictiveOffset(400, NavigationEvent.EDGE_NONE, 24))
        assertEquals(-100, navigationPredictiveOffset(400, NavigationEvent.EDGE_NONE, -24))
        assertEquals(0, navigationPredictiveOffset(0, NavigationEvent.EDGE_LEFT, 24))
    }

    @Test fun crossfadeIsForSectionRootsIncludingSettingsOpenedFromAnotherPeer() {
        val dashboard = AppNavigationState()
        val peers = listOf(AppRoute.DASHBOARD, AppRoute.OBJECTS, AppRoute.CALENDAR,
            AppRoute.CALCULATOR, AppRoute.SETTINGS)
        peers.forEach { route ->
            assertEquals(route, navigationPeerSection(dashboard.selectTab(route)))
        }
        val settings = registry.navigate(AppRoute.SETTINGS)
        assertEquals(AppRoute.SETTINGS, navigationPeerSection(settings))
        assertEquals(registry, settings.back())
        assertNull(navigationPeerSection(settings.openSettingsPage(SettingsPage.APPEARANCE)))
        assertNull(navigationPeerSection(project.navigate(AppRoute.SETTINGS)))
        assertNull(navigationPeerSection(project))
        assertNull(navigationPeerSection(ceiling))
        assertNull(navigationPeerSection(registry.requestQuickCreate(AppQuickCreate.OBJECT)))
        assertNull(navigationPeerSection(dashboard.navigate(AppRoute.PRICES)))
    }

    @Test fun sharedEntryPolicyRejectsAbsentRoutesAndRetainedCallbacks() {
        val root = "root"
        val child = "child"
        val keys = listOf(root, child)
        assertEquals(NavigationEntryRole.PREVIEW, navigationEntryRole(keys, root))
        assertEquals(NavigationEntryRole.FOREGROUND, navigationEntryRole(keys, child))
        assertEquals(NavigationEntryRole.OUTGOING, navigationEntryRole(emptyList<String>(), child))
        assertEquals(NavigationEntryRole.OUTGOING, navigationEntryRole(listOf(root), child))
        assertTrue(navigationEntryOwnsGeneration(keys, 2, child, 2))
        assertEquals(false, navigationEntryOwnsGeneration(keys, 2, root, 2))
        assertEquals(false, navigationEntryOwnsGeneration(keys, 3, child, 2))
        assertEquals(false, navigationEntryOwnsGeneration(null, 2, child, 2))
        assertEquals(false, navigationEntryOwnsGeneration(emptyList<String>(), 2, child, 2))
    }

    @Test fun ordinaryPathMatchesAuthoritativeBackAndKeepsStableParentKeys() {
        val registryKeys = assertNotNull(nav3ObjectsKeys(registry))
        val projectKeys = assertNotNull(nav3ObjectsKeys(project))
        val ceilingKeys = assertNotNull(nav3ObjectsKeys(ceiling))
        assertEquals(listOf(Nav3ObjectsKey.Registry), registryKeys)
        assertEquals(registryKeys, projectKeys.dropLast(1))
        assertEquals(projectKeys, ceilingKeys.dropLast(1))
        assertEquals(projectKeys, nav3ObjectsKeys(ceiling.back()))
        assertEquals(registryKeys, nav3ObjectsKeys(project.back()))
        assertEquals(Nav3ObjectsKey.Ceiling(7, 42), ceilingKeys.last())
        assertEquals(ceilingKeys, nav3ObjectsKeys(AppNavigationState.restore(ceiling.snapshot())))
        val serializer = ListSerializer(Nav3ObjectsKey.serializer())
        assertEquals(ceilingKeys, Json.decodeFromString(serializer,
            Json.encodeToString(serializer, ceilingKeys)))
    }

    @Test fun onlyAuthoritativeLastEntryIsForeground() {
        val keys = assertNotNull(nav3ObjectsKeys(ceiling))
        assertEquals(listOf(Nav3ObjectsRole.PREVIEW, Nav3ObjectsRole.PREVIEW,
            Nav3ObjectsRole.FOREGROUND), keys.map { nav3ObjectsRole(keys, it) })
        val afterBack = assertNotNull(nav3ObjectsKeys(ceiling.back()))
        assertEquals(Nav3ObjectsRole.OUTGOING, nav3ObjectsRole(afterBack, keys.last()))
        assertEquals(Nav3ObjectsRole.FOREGROUND, nav3ObjectsRole(afterBack, keys[1]))
        assertTrue(keys.count { nav3ObjectsRole(keys, it) == Nav3ObjectsRole.FOREGROUND } == 1)
    }

    @Test fun unsupportedContextsNeverBecomeAConvenientButWrongPath() {
        val calendar = AppNavigationState().selectTab(AppRoute.CALENDAR)
        assertNull(nav3ObjectsKeys(calendar.openCalendarProject(7)))
        assertNull(nav3ObjectsKeys(calendar.openCalendarCeiling(7, 42)))
        assertNull(nav3ObjectsKeys(project.navigate(AppRoute.MEASUREMENTS).openCeilingWorkspace(7, 42)))
        assertNull(nav3ObjectsKeys(project.requestQuickCreate(AppQuickCreate.MEASUREMENT, activeProjectId = 7)))
        assertNull(nav3ObjectsKeys(registry.requestQuickCreate(AppQuickCreate.OBJECT)))
        assertNull(nav3ObjectsKeys(project.createMeasurement(7)))
        assertNull(nav3ObjectsKeys(project.openMeasurement(7, 42)))
        assertNull(nav3ObjectsKeys(ceiling.copy(measurementEdit = MeasurementEdit(8, 42))))
        assertNull(nav3ObjectsKeys(project.copy(backStack = emptyList())))
        assertNull(nav3ObjectsKeys(AppNavigationState()))
    }

    @Test fun sharedHostMustMatchTheAuthoritativeSceneExactly() {
        assertTrue(nav3ObjectsSceneMatches(registry, null, null, false, false))
        assertTrue(nav3ObjectsSceneMatches(project, 7, null, false, false))
        assertTrue(nav3ObjectsSceneMatches(ceiling, 7, MeasurementEdit(7, 42), false, false))
        assertEquals(false, nav3ObjectsSceneMatches(ceiling, 8, MeasurementEdit(7, 42), false, false))
        assertEquals(false, nav3ObjectsSceneMatches(ceiling, 7, MeasurementEdit(7, 43), false, false))
        assertEquals(false, nav3ObjectsSceneMatches(project, 7, null, true, false))
        assertEquals(false, nav3ObjectsSceneMatches(project, 7, null, false, true))
        assertEquals(false, nav3ObjectsSceneMatches(AppNavigationState(), null, null, false, false))
    }

    @Test fun projectOperationAdmissionRejectsOverlapAndStaleRelease() {
        val gate = ProjectOperationGate()
        val first = assertNotNull(gate.tryAcquire())
        assertTrue(gate.busy)
        assertNull(gate.tryAcquire())
        assertEquals(first, gate.revision)
        gate.release(first)
        assertEquals(false, gate.busy)
        val second = assertNotNull(gate.tryAcquire())
        assertTrue(second > first)
        gate.release(first)
        assertTrue(gate.busy)
        gate.release(second)
        assertEquals(false, gate.busy)
        assertEquals(second, gate.revision)
    }

    @Test fun retainedCallbacksCannotRegainOwnershipAfterSameKeyReopen() {
        val key = Nav3ObjectsKey.Project(7)
        assertTrue(nav3OwnsGeneration(project, 1, key, 1))
        assertEquals(false, nav3OwnsGeneration(ceiling, 2, key, 1))
        assertEquals(false, nav3OwnsGeneration(project, 3, key, 1))
        assertTrue(nav3OwnsGeneration(project, 3, key, 3))
        assertEquals(false, nav3OwnsGeneration(null, 3, key, 3))
        assertEquals(false, nav3OwnsGeneration(registry, 4, Nav3ObjectsKey.Registry, 0))
        assertTrue(nav3OwnsGeneration(registry, 4, Nav3ObjectsKey.Registry, 4))
    }

    @Test fun differentCeilingOrProjectIsNeverTheSameKey() {
        val a = assertNotNull(nav3ObjectsKeys(ceiling))
        val b = assertNotNull(nav3ObjectsKeys(project.openCeilingWorkspace(7, 43)))
        val c = assertNotNull(nav3ObjectsKeys(registry.openProject(8).openCeilingWorkspace(8, 42)))
        assertEquals(a.dropLast(1), b.dropLast(1))
        assertTrue(a.last() != b.last())
        assertTrue(a.last() != c.last())
        assertTrue(a[1] != c[1])
    }
}
