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

/** Capture these at system gesture start, not at commit. */
internal data class Nav3PreviewOrigin(
    val route: AppNavigationState,
    val sessionGeneration: Int,
    val lifecycleGeneration: Int,
    val routeGeneration: Long,
)

/** Sticky cancellation, including an A -> B -> A route replacement. */
internal class Nav3PreviewAttempt(
    private val origin: Nav3PreviewOrigin,
    allowed: Boolean,
    hasParent: (AppNavigationState) -> Boolean = { (nav3ObjectsKeys(it)?.size ?: 0) > 1 },
) {
    private var valid = allowed && hasParent(origin.route)

    fun check(current: Nav3PreviewOrigin, allowed: Boolean): Boolean {
        valid = valid && allowed && current == origin
        return valid
    }

    fun approved(current: Nav3PreviewOrigin, allowed: Boolean, destination: AppNavigationState): Boolean =
        (check(current, allowed) && destination == origin.route.back()).also { cancel() }

    fun cancel() { valid = false }
}

/**
 * A separate root dispatcher, with no system input and no navigation mutation.
 * Only the existing host Back handler may forward events here. The display's
 * handler acknowledges visual events; it does not pop, save, or confirm exit.
 * Call on the UI thread, retain a captured gesture origin, and cancel on pause,
 * invalidation, disposal or a denied/locally consumed Back.
 */
internal data class Nav3VisualCompletion(val origin: AppNavigationState, val edge: Int)

internal class Nav3ObjectsPreviewBridge(private val hasParent: (AppNavigationState) -> Boolean) : NavigationEventDispatcherOwner {
    override val navigationEventDispatcher = NavigationEventDispatcher()
    private val input = DirectNavigationEventInput()
    private var attempt: Nav3PreviewAttempt? = null
    private var started = false
    var disposed = false
        private set
    private var edgeAtStart = NavigationEvent.EDGE_NONE
    var completedTransition by mutableStateOf<Nav3VisualCompletion?>(null)
        private set

    init { navigationEventDispatcher.addInput(input) }

    fun begin(origin: Nav3PreviewOrigin, allowed: Boolean) {
        reset()
        if (!disposed) attempt = Nav3PreviewAttempt(origin, allowed, hasParent)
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
            edgeAtStart = edge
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
        completedTransition = if (commit && started) Nav3VisualCompletion(before.route, edgeAtStart) else null
        if (started) {
            started = false
            if (commit) input.backCompleted() else input.backCancelled()
        }
    }

    fun cancel() {
        attempt?.cancel()
        attempt = null
        if (started) {
            started = false
            input.backCancelled()
        }
    }

    fun clearCompletedUnlessDestination(state: AppNavigationState) {
        if (completedTransition?.origin?.back() != state) completedTransition = null
    }

    fun reset() {
        cancel()
        completedTransition = null
    }

    fun dispose() {
        if (disposed) return
        reset()
        disposed = true
        navigationEventDispatcher.dispose()
    }
}

@Composable
internal fun rememberNav3ObjectsPreviewBridge(
    hasParent: (AppNavigationState) -> Boolean = { (nav3ObjectsKeys(it)?.size ?: 0) > 1 },
): Nav3ObjectsPreviewBridge {
    val bridge = remember { Nav3ObjectsPreviewBridge(hasParent) }
    DisposableEffect(bridge) { onDispose { bridge.dispose() } }
    return bridge
}
