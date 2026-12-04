package com.andreyceilings.shared.navigation

import androidx.compose.ui.unit.IntSize
import kotlin.test.*

class BackPreviewPolicyTest {
    private val source = AppNavigationState().selectTab(AppRoute.SETTINGS)
    private val child = source.openSettingsPage(SettingsPage.APPEARANCE)
    private val otherChild = source.openSettingsPage(SettingsPage.CALCULATIONS)
    private val viewport = IntSize(900, 1200)

    @Test fun onlyARecordedExactParentCanBeShown() {
        val frames = BackPreviewFrames<String>()
        assertNull(frames.depart(source, child))
        frames.record(source, viewport)
        val ticket = assertNotNull(frames.depart(source, child))
        frames.publish(ticket, viewport, "real frame")
        frames.record(child, viewport)
        assertEquals("real frame", frames.frame(child, child.back())?.image)
        assertNull(frames.frame(otherChild, source))
        assertNull(frames.frame(child, AppNavigationState()))
        frames.record(child, IntSize(1200, 900))
        assertNull(frames.frame(child, source))
    }

    @Test fun redrawTransitionAndSessionResetRejectLateCopies() {
        val frames = BackPreviewFrames<String>()
        fun request(): BackPreviewFrames.Ticket {
            frames.record(source, viewport)
            return assertNotNull(frames.depart(source, child))
        }
        var ticket = request()
        frames.record(child, viewport)
        frames.publish(ticket, viewport, "late draw")
        assertNull(frames.frame(child, source))

        ticket = request()
        frames.depart(child, otherChild)
        frames.publish(ticket, viewport, "late navigation")
        assertNull(frames.frame(child, source))

        ticket = request()
        frames.clear()
        frames.publish(ticket, viewport, "late session")
        assertNull(frames.frame(child, source))
    }

    @Test fun captureIsBoundedAndRecordsNothingForDataRoutes() {
        val frames = BackPreviewFrames<String>()
        val project = AppNavigationState().selectTab(AppRoute.OBJECTS).openProject(7)
        val quote = project.openCeilingWorkspace(7, 42)
        frames.record(project, viewport)
        assertNull(frames.depart(project, quote))
        frames.record(source, IntSize(8192, 8192))
        assertNull(frames.depart(source, child))
        frames.record(source, viewport)
        frames.publish(assertNotNull(frames.depart(source, child)), IntSize(1, 1), "wrong dimensions")
        assertNull(frames.frame(child, source))

        frames.record(source, viewport)
        frames.publish(assertNotNull(frames.depart(source, child)), viewport, "first")
        frames.record(child, viewport)
        val palette = child.openSettingsPage(SettingsPage.PALETTE)
        frames.publish(assertNotNull(frames.depart(child, palette)), viewport, "second")
        assertNull(frames.frame(child, source))
        assertEquals("second", frames.frame(palette, child)?.image)
    }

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
