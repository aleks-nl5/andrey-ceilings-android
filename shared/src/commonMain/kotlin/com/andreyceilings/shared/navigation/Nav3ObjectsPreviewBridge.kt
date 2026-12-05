package com.andreyceilings.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner

/** N0 only. Capture these at system gesture start, not at commit. */
internal data class Nav3PreviewOrigin(
    val route: AppNavigationState,
    val sessionGeneration: Int,
    val lifecycleGeneration: Int,
    val routeGeneration: Long,
)

/** Sticky cancellation, including an A -> B -> A route replacement. */
internal class Nav3PreviewAttempt(private val origin: Nav3PreviewOrigin, allowed: Boolean) {
    private var valid = allowed && (nav3ObjectsKeys(origin.route)?.size ?: 0) > 1

    fun check(current: Nav3PreviewOrigin, allowed: Boolean): Boolean {
        valid = valid && allowed && current == origin
        return valid
    }

    fun approved(current: Nav3PreviewOrigin, allowed: Boolean, destination: AppNavigationState): Boolean =
        check(current, allowed) && destination == origin.route.back()

    fun cancel() { valid = false }
}

/**
 * A separate root dispatcher, with no system input and no navigation mutation.
 * Only the existing host Back handler may forward events here. The display's
 * handler acknowledges visual events; it does not pop, save, or confirm exit.
 * Call on the UI thread, retain a captured gesture origin, and cancel on pause,
 * invalidation, disposal or a denied/locally consumed Back.
 */
internal data class Nav3VisualCapture(val origin: AppNavigationState, val token: Long, val edge: Int)

internal class Nav3ObjectsPreviewBridge : NavigationEventDispatcherOwner {
    override val navigationEventDispatcher = NavigationEventDispatcher()
    private val input = DirectNavigationEventInput()
    private var attempt: Nav3PreviewAttempt? = null
    private var started = false
    private var disposed = false
    private var captureSequence = 0L
    var activeCapture by mutableStateOf<Nav3VisualCapture?>(null)
        private set
    var completedCapture by mutableStateOf<Nav3VisualCapture?>(null)
        private set

    init { navigationEventDispatcher.addInput(input) }

    fun begin(origin: Nav3PreviewOrigin, allowed: Boolean) {
        reset()
        if (!disposed) attempt = Nav3PreviewAttempt(origin, allowed)
    }

    fun revalidate(current: Nav3PreviewOrigin, allowed: Boolean): Boolean {
        if (disposed || attempt?.check(current, allowed) != true) {
            cancel()
            return false
        }
        return true
    }

    fun progress(current: Nav3PreviewOrigin, allowed: Boolean, progress: Float, fromLeft: Boolean) {
        if (!revalidate(current, allowed)) return
        val edge = if (fromLeft) NavigationEvent.EDGE_LEFT else NavigationEvent.EDGE_RIGHT
        if (!started) {
            started = true
            activeCapture = Nav3VisualCapture(current.route, ++captureSequence, edge)
            input.backStarted(NavigationEvent(swipeEdge = edge, progress = 0f))
        }
        input.backProgressed(NavigationEvent(swipeEdge = edge, progress = progress.coerceIn(0f, 1f)))
    }

    /**
     * Host supplies the actual approved destination, not merely a requested one.
     * A guarded dialog/IME/tool action or pending Save leaves the route unchanged
     * and cancels the visual gesture. Async exit approval is an ordinary pop.
     */
    fun finish(before: Nav3PreviewOrigin, allowed: Boolean, actualDestination: AppNavigationState) {
        val commit = !disposed && attempt?.approved(before, allowed, actualDestination) == true
        attempt = null
        completedCapture = activeCapture.takeIf { commit }
        activeCapture = null
        if (started) {
            started = false
            if (commit) input.backCompleted() else input.backCancelled()
        }
    }

    fun cancel() {
        attempt?.cancel()
        attempt = null
        activeCapture = null
        if (started) {
            started = false
            input.backCancelled()
        }
    }

    fun clearCompletedUnlessDestination(state: AppNavigationState) {
        if (completedCapture?.origin?.back() != state) completedCapture = null
    }

    fun reset() {
        cancel()
        completedCapture = null
    }

    fun dispose() {
        if (disposed) return
        reset()
        disposed = true
        navigationEventDispatcher.dispose()
    }
}

@Composable
internal fun rememberNav3ObjectsPreviewBridge(): Nav3ObjectsPreviewBridge {
    val bridge = remember { Nav3ObjectsPreviewBridge() }
    DisposableEffect(bridge) { onDispose { bridge.dispose() } }
    return bridge
}
