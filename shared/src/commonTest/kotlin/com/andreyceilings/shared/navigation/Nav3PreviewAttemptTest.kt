package com.andreyceilings.shared.navigation

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Nav3PreviewAttemptTest {
    private val registry = AppNavigationState().selectTab(AppRoute.OBJECTS)
    private val project = registry.openProject(7)
    private val ceiling = project.openCeilingWorkspace(7, 42)
    private val origin = Nav3PreviewOrigin(ceiling, 1, 2, 3L)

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
