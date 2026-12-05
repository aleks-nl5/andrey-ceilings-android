package com.andreyceilings.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventHandler
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.test.core.app.ApplicationProvider
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.db.MeasurementRepository
import com.andreyceilings.shared.db.ProjectRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.db.createEncryptedPrototypeDriver
import com.andreyceilings.shared.measurement.MeasurementCreateDraft
import com.andreyceilings.shared.measurement.MeasurementCreateIntent
import com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard
import com.andreyceilings.shared.measurement.MeasurementCreateStore
import com.andreyceilings.shared.measurement.MeasurementEditModel
import com.andreyceilings.shared.measurement.MeasurementEditScreen
import com.andreyceilings.shared.measurement.MeasurementEditState
import com.andreyceilings.shared.measurement.MeasurementEditStore
import com.andreyceilings.shared.measurement.MeasurementOutlineDraft
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.navigation.AppRoute
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Characterize the published AndroidX 1.2.0 contract on the real Activity
 * dispatcher. DirectNavigationEventInput is a test input only.
 * The editor case uses an isolated SQLCipher database.
 */
class N0SingleDispatcherContractTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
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

    @Test fun removingOverlayOwnerCancelsItsGestureWithoutTransferringTheLateTerminal() {
        lateinit var dispatcher: NavigationEventDispatcher
        var cancellations = 0
        val fallbackTerminals = mutableListOf<NavigationEventTransitionState>()
        val overlayInput = DirectNavigationEventInput()
        val overlay = object : NavigationEventHandler<Info>(Info, isBackEnabled = true) {
            override fun onBackCancelled() { cancellations++ }
            override fun onBackCompleted() = error("The removed handler cannot complete")
        }
        compose.setContent {
            val owner = checkNotNull(LocalNavigationEventDispatcherOwner.current)
            val state = rememberNavigationEventState(currentInfo = Info)
            SideEffect { dispatcher = owner.navigationEventDispatcher }
            NavigationBackHandler(state, onBackCompleted = { fallbackTerminals += dispatcher.transitionState.value })
        }
        compose.runOnIdle {
            dispatcher.addHandler(overlay, NavigationEventDispatcher.PRIORITY_OVERLAY)
            dispatcher.addInput(overlayInput)
            try {
                overlayInput.backStarted(startEvent())
                overlay.remove()
                assertEquals(1, cancellations)
                overlayInput.backCompleted()
                assertTrue(fallbackTerminals.isEmpty())

                compose.activity.onBackPressedDispatcher.onBackPressed()
                // The input had no start callback. The global state still
                // described the removed overlay's gesture at completion.
                assertTrue(fallbackTerminals.single() is NavigationEventTransitionState.InProgress)
                assertEquals(NavigationEventTransitionState.Idle, dispatcher.transitionState.value)
            } finally {
                overlay.remove()
                dispatcher.removeInput(overlayInput)
            }
        }
    }

    private data class TerminalSample(
        val activityState: NavigationEventTransitionState,
        val handlerState: NavigationEventTransitionState,
        val editorState: MeasurementEditState,
        val canPreview: Boolean,
    )

    @Test fun nestedStartAndOrdinaryBackExposeIdenticalTerminalsToTheGuardedEditor() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "n0-phase2-dispatcher-contract.db"
        context.deleteDatabase(name)
        try {
            createEncryptedPrototypeDriver(context, ByteArray(32) { 0x37 }, name, enableWalForTesting = true).use { driver ->
                val database = PrototypeDatabase(driver)
                val projectId = ProjectRepository(database).createReturningId(null, "Phase 2 contract", createdAt = 1)
                val measurementId = MeasurementCreateStore(database) { 2 }.create(MeasurementCreateDraft(
                    projectId, MeasurementPrecision.ONE_MILLIMETER, "Contract ceiling", "",
                    MeasurementOutlineDraft.Template("rectangle", mapOf("length" to "5", "width" to "4")),
                ))
                val repository = MeasurementRepository(database)
                val original = checkNotNull(repository.find(measurementId))
                val store = MeasurementEditStore(database) { 3 }
                val model = MeasurementEditModel(store, store.load(projectId, measurementId))
                val guard = MeasurementCreateNavigationGuard()
                val route = AppNavigationState().selectTab(AppRoute.OBJECTS)
                    .openProject(projectId).openCeilingWorkspace(projectId, measurementId)
                val samples = mutableListOf<TerminalSample>()
                val showEditor = mutableStateOf(true)
                val outer = DirectNavigationEventInput()
                val inner = DirectNavigationEventInput()
                lateinit var dispatcher: NavigationEventDispatcher
                val overlay = object : NavigationEventHandler<Info>(Info, isBackEnabled = true) {
                    override fun onBackCompleted() {
                        isBackEnabled = false
                        inner.backStarted(startEvent())
                        assertTrue(dispatcher.transitionState.value is NavigationEventTransitionState.InProgress)
                    }
                }
                compose.setContent {
                    val owner = checkNotNull(LocalNavigationEventDispatcherOwner.current)
                    val state = rememberNavigationEventState(currentInfo = Info, backInfo = listOf(Info))
                    SideEffect { dispatcher = owner.navigationEventDispatcher }
                    NavigationBackHandler(state, onBackCompleted = {
                        // Observe the candidate public API without authorizing the ambiguous exit.
                        samples += TerminalSample(dispatcher.transitionState.value, state.transitionState,
                            model.state.value, guard.canPreviewExistingEditorBack(route))
                    })
                    if (showEditor.value) {
                        MeasurementEditScreen(model, onBack = { error("Back must not replay") }, navigationGuard = guard)
                    }
                }
                compose.runOnIdle {
                    check(guard.canPreviewExistingEditorBack(route))
                    dispatcher.addInput(outer)
                    dispatcher.addInput(inner)
                    dispatcher.addHandler(overlay, NavigationEventDispatcher.PRIORITY_OVERLAY)
                    try {
                        outer.backStarted(startEvent())
                        outer.backCompleted()
                        assertTrue(samples.isEmpty())
                        assertEquals(NavigationEventTransitionState.Idle, dispatcher.transitionState.value)

                        // Invalidate a real clean editor while the new gesture is in flight.
                        // There is no progress or Compose frame between these events.
                        model.accept(MeasurementCreateIntent.Notes("Unsaved"))
                        assertFalse(guard.canPreviewExistingEditorBack(route))
                        inner.backCompleted()
                        assertFalse(model.state.value.exitRequested)

                        // Activity hardware/button entry point. Identical callback data, but
                        // this event must be allowed to request ordinary dirty confirmation.
                        compose.activity.onBackPressedDispatcher.onBackPressed()
                        val (stale, ordinary) = samples
                        assertEquals(2, samples.size)
                        assertEquals(stale, ordinary)
                        assertSame(stale.editorState, ordinary.editorState)
                        assertEquals(NavigationEventTransitionState.Idle, stale.activityState)
                        assertEquals(NavigationEventTransitionState.Idle, stale.handlerState)
                        assertTrue(stale.editorState.dirty)
                        assertEquals(route, guard.transition(route, route.back()) { error("Dirty Back popped") })
                        assertTrue(model.state.value.exitRequested)
                        model.continueEditing()
                        model.undo()
                        assertTrue(guard.canPreviewExistingEditorBack(route))

                        inner.backStarted(startEvent())
                        model.accept(MeasurementCreateIntent.Notes("Transient"))
                        assertFalse(guard.canPreviewExistingEditorBack(route))
                        model.undo()
                        assertTrue(guard.canPreviewExistingEditorBack(route))
                        inner.backCancelled()
                        assertEquals(2, samples.size)
                        assertFalse(model.state.value.exitRequested)
                    } finally {
                        showEditor.value = false
                        overlay.remove()
                        dispatcher.removeInput(inner)
                        dispatcher.removeInput(outer)
                    }
                }
                compose.waitForIdle()
                assertEquals(original, repository.find(measurementId))
            }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
