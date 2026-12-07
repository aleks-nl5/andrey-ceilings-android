package com.andreyceilings.shared.navigation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GuardedBackGestureTest {
    private val source = AppNavigationState().selectTab(AppRoute.SETTINGS)
    private val child = source.openSettingsPage(SettingsPage.APPEARANCE)
    private val otherChild = source.openSettingsPage(SettingsPage.CALCULATIONS)

    @Test fun guardOrRouteChangeLatchesAndCommitIsOneShot() {
        val guarded = GuardedBackGesture(child to source)
        assertTrue(guarded.check(child to source, true))
        assertFalse(guarded.check(child to source, false))
        assertFalse(guarded.finish(child to source, true))
        val moved = GuardedBackGesture(child to source)
        assertFalse(moved.check(otherChild to source, true))
        assertFalse(moved.finish(child to source, true))
        val complete = GuardedBackGesture(child to source)
        assertTrue(complete.finish(child to source, true))
        assertFalse(complete.finish(child to source, true))
    }

    @Test fun cancellingAGestureCannotCommitAndDoesNotAffectTheNextGesture() {
        var commits = 0
        val route = child to source
        val cancelled = GuardedBackGesture(route)
        assertTrue(cancelled.check(route, true))
        cancelled.cancel()
        if (cancelled.finish(route, true)) commits++
        assertEquals(0, commits)
        if (GuardedBackGesture(route).finish(route, true)) commits++
        assertEquals(1, commits)
    }
}
