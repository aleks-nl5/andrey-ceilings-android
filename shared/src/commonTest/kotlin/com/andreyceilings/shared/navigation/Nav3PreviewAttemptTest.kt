package com.andreyceilings.shared.navigation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Nav3PreviewAttemptTest {
    private val registry = AppNavigationState().selectTab(AppRoute.OBJECTS)
    private val project = registry.openProject(7)
    private val ceiling = project.openCeilingWorkspace(7, 42)
    private val origin = Nav3PreviewOrigin(ceiling, 1, 2, 3L)

    @Test fun projectedGestureCommitsOnlyOnceAndRejectsSessionReplacement() {
        val settings = project.navigate(AppRoute.SETTINGS)
        val child = settings.openSettingsPage(SettingsPage.DATA).openSettingsPage(SettingsPage.BACKUP)
        val settingsOrigin = origin.copy(route = child)
        val gesture = Nav3PreviewAttempt(settingsOrigin, true, AndroidAppSceneProjection::hasParent)
        assertTrue(gesture.check(settingsOrigin, true))
        assertTrue(gesture.approved(settingsOrigin, true, child.back()))
        assertFalse(gesture.approved(settingsOrigin, true, child.back()))

        val cancelled = Nav3PreviewAttempt(settingsOrigin, true, AndroidAppSceneProjection::hasParent)
        assertTrue(cancelled.check(settingsOrigin, true))
        cancelled.cancel()
        assertFalse(cancelled.approved(settingsOrigin, true, child.back()))

        val busyOrModal = Nav3PreviewAttempt(settingsOrigin, true, AndroidAppSceneProjection::hasParent)
        assertFalse(busyOrModal.check(settingsOrigin, false))
        assertFalse(busyOrModal.approved(settingsOrigin, true, child.back()))

        val reopened = Nav3PreviewAttempt(settingsOrigin, true, AndroidAppSceneProjection::hasParent)
        assertFalse(reopened.check(settingsOrigin.copy(sessionGeneration = 2), true))
        assertFalse(reopened.approved(settingsOrigin, true, child.back()))
    }

    @Test fun outerAndroidEditorGestureUsesTheSameParentAsTheScene() {
        val global = AppNavigationState().selectTab(AppRoute.MEASUREMENTS)
        for (parent in listOf(project, global)) {
            val edit = parent.openCeilingWorkspace(7, 42)
            val actual = origin.copy(route = edit)
            val entries = AndroidAppSceneProjection.entries(edit).values.toList()
            kotlin.test.assertEquals(parent, entries[entries.lastIndex - 1])
            kotlin.test.assertEquals(edit, entries.last())
            val attempt = Nav3PreviewAttempt(actual, true, AndroidAppSceneProjection::hasParent)
            assertTrue(attempt.check(actual, true))
            assertTrue(attempt.approved(actual, true, parent))
            assertFalse(attempt.approved(actual, true, parent))
            assertFalse(Nav3PreviewAttempt(actual, false, AndroidAppSceneProjection::hasParent)
                .check(actual, true))
            val stale = Nav3PreviewAttempt(actual, true, AndroidAppSceneProjection::hasParent)
            assertFalse(stale.check(actual.copy(routeGeneration = 4L), true))
            assertFalse(stale.approved(actual, true, parent))
            val cancelled = Nav3PreviewAttempt(actual, true, AndroidAppSceneProjection::hasParent)
            cancelled.cancel()
            assertFalse(cancelled.approved(actual, true, parent))
            assertFalse(Nav3PreviewAttempt(actual, true, AndroidAppSceneProjection::hasParent)
                .approved(actual, true, edit))
        }
        // The historical grouped projection cannot supply the actual editor parent.
        assertFalse(nav3AppHasParent(ceiling))
    }

    @Test fun onlyActualAuthorizedBackDestinationCanComplete() {
        assertTrue(Nav3PreviewAttempt(origin, true).approved(origin, true, project))
        assertFalse(Nav3PreviewAttempt(origin, true).approved(origin, true, ceiling))
        assertFalse(Nav3PreviewAttempt(origin, true).approved(origin, true, registry))
        assertFalse(Nav3PreviewAttempt(origin, true).approved(origin, false, project))
    }

    @Test fun completionConsumesTheAttemptExactlyOnce() {
        val accepted = Nav3PreviewAttempt(origin, true)
        assertTrue(accepted.approved(origin, true, project))
        assertFalse(accepted.approved(origin, true, project))

        val denied = Nav3PreviewAttempt(origin, true)
        assertFalse(denied.approved(origin, true, registry))
        assertFalse(denied.approved(origin, true, project))
    }

    @Test fun anyDenialOrChangeStaysCancelledEvenIfOriginalReturns() {
        for (changed in listOf(
            origin.copy(route = project),
            origin.copy(sessionGeneration = 2),
            origin.copy(lifecycleGeneration = 3),
            origin.copy(routeGeneration = 4L),
        )) {
            val attempt = Nav3PreviewAttempt(origin, true)
            assertFalse(attempt.check(changed, true))
            assertFalse(attempt.approved(origin, true, project))
        }
        val denied = Nav3PreviewAttempt(origin, true)
        assertFalse(denied.check(origin, false))
        assertFalse(denied.check(origin, true))
        val cancelled = Nav3PreviewAttempt(origin, true)
        cancelled.cancel()
        assertFalse(cancelled.approved(origin, true, project))
    }

    @Test fun initialDenialRootAndUnsupportedContextCannotStart() {
        assertFalse(Nav3PreviewAttempt(origin, false).check(origin, true))
        val root = origin.copy(route = registry)
        assertFalse(Nav3PreviewAttempt(root, true).check(root, true))
        val linked = origin.copy(route = AppNavigationState().selectTab(AppRoute.CALENDAR).openCalendarCeiling(7, 42))
        assertFalse(Nav3PreviewAttempt(linked, true).check(linked, true))
    }
}
