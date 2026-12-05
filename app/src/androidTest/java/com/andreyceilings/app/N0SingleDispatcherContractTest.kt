package com.andreyceilings.app

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

/**
 * Characterize the published AndroidX 1.2.0 contract on the real Activity
 * dispatcher. DirectNavigationEventInput is a test input only.
 * No application routes, editor or database are changed by these tests.
 */
class N0SingleDispatcherContractTest {
    @get:Rule val compose = createComposeRule()
    private object Info : NavigationEventInfo()

    private fun startEvent() = NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0f)
    private fun progressEvent() = NavigationEvent(swipeEdge = NavigationEvent.EDGE_LEFT, progress = 0.6f)

    @Test fun callbackReplacementDuringGestureIsNotAnImmutableLease() {
        val epoch = mutableIntStateOf(1)
        val accepted = mutableListOf<Int>()
        lateinit var dispatcher: NavigationEventDispatcher
        val input = DirectNavigationEventInput()
        compose.setContent {
            val owner = checkNotNull(LocalNavigationEventDispatcherOwner.current)
            val state = rememberNavigationEventState(currentInfo = Info, backInfo = listOf(Info))
            val current = epoch.intValue
            SideEffect { dispatcher = owner.navigationEventDispatcher }
            NavigationBackHandler(state, isBackEnabled = true, onBackCompleted = { accepted += current })
        }
        compose.runOnIdle {
            dispatcher.addInput(input)
            input.backStarted(startEvent())
            input.backProgressed(progressEvent())
            assertTrue(dispatcher.transitionState.value is NavigationEventTransitionState.InProgress)
            epoch.intValue = 2
        }
        compose.waitForIdle()
        compose.runOnIdle {
            try {
                input.backCompleted()
                // If this changes in a future library release, revisit the lease design.
                // A completion delivered to the new lambda alone does not identify its origin.
                assertEquals(listOf(2), accepted)
            } finally { dispatcher.removeInput(input) }
        }
    }

    /**
     * Test-only model of one persistent handler and an immutable pre-issued lease.
     * Synchronous authoritative invalidations must precede the relevant mutation.
     * This is NOT a proof that every actual app mutation can be intercepted.
     */
    private class LeaseGate(private val inProgress: () -> Boolean) {
        private var epoch = 0
        private var eligible = true
        private var lease: Int? = 0
        private var poisoned = false
        var commits = 0
            private set

        fun change(next: Int, allowed: Boolean) {
            epoch = next
            eligible = allowed
            if (inProgress() || poisoned) {
                poisoned = true
                lease = null
            } else {
                lease = epoch.takeIf { eligible }
            }
        }

        fun terminal(completed: Boolean) {
            if (completed && !poisoned && eligible && lease == epoch) commits++
            poisoned = false
            lease = epoch.takeIf { eligible }
        }
    }

    @Test fun stableHandlerAndSynchronousLeaseInvalidationRejectAbaAndGuardRecovery() {
        lateinit var dispatcher: NavigationEventDispatcher
        val gate = LeaseGate { dispatcher.transitionState.value is NavigationEventTransitionState.InProgress }
        val input = DirectNavigationEventInput()
        compose.setContent {
            val owner = checkNotNull(LocalNavigationEventDispatcherOwner.current)
            val state = rememberNavigationEventState(currentInfo = Info, backInfo = listOf(Info))
            SideEffect { dispatcher = owner.navigationEventDispatcher }
            NavigationBackHandler(state, isBackEnabled = true,
                onBackCompleted = { gate.terminal(true) }, onBackCancelled = { gate.terminal(false) })
        }
        compose.runOnIdle {
            dispatcher.addInput(input)
            try {
                // All steps in the same main-thread turn: no Compose/effect observation required.
                input.backStarted(startEvent())
                assertTrue(dispatcher.transitionState.value is NavigationEventTransitionState.InProgress)
                gate.change(1, true) // route A -> B
                gate.change(2, true) // route B -> A, different incarnation
                input.backCompleted()
                assertEquals(0, gate.commits)

                input.backStarted(startEvent())
                input.backProgressed(progressEvent())
                gate.change(3, false) // dirty / blocked
                gate.change(4, true)  // clean again is not the old lease
                input.backCompleted()
                assertEquals(0, gate.commits)

                input.backStarted(startEvent())
                input.backCancelled()
                assertEquals(0, gate.commits)

                input.backStarted(startEvent())
                input.backCompleted() // very short gesture
                assertEquals(1, gate.commits)

                gate.change(5, false)
                input.backCompleted() // ordinary button Back: blocked in this toy model
                assertEquals(1, gate.commits)
                gate.change(6, true)
                input.backCompleted()
                assertEquals(2, gate.commits)
                assertFalse(dispatcher.transitionState.value is NavigationEventTransitionState.InProgress)
            } finally { dispatcher.removeInput(input) }
        }
    }

    @Test fun lateInputAfterRemovalCannotDispatchAnotherCompletion() {
        val input = DirectNavigationEventInput()
        lateinit var dispatcher: NavigationEventDispatcher
        var completed = 0
        compose.setContent {
            val owner = checkNotNull(LocalNavigationEventDispatcherOwner.current)
            val state = rememberNavigationEventState(currentInfo = Info, backInfo = listOf(Info))
            SideEffect { dispatcher = owner.navigationEventDispatcher }
            NavigationBackHandler(state, isBackEnabled = true, onBackCompleted = { completed++ })
        }
        compose.runOnIdle {
            dispatcher.addInput(input)
            input.backCompleted()
            assertEquals(1, completed)
            dispatcher.removeInput(input)
            input.backProgressed(progressEvent())
            input.backCompleted()
            assertEquals(1, completed)
        }
    }
}
