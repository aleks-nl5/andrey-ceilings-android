package com.andreyceilings.shared.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEvent
import kotlin.math.roundToInt

// Owner-approved navigation motion. Keep the system-driven predictive seek
// in NavDisplay; this duration describes the matching transition transforms.
const val NAVIGATION_TRANSITION_MILLIS = 300
internal val NavigationSharedAxisDistance = 24.dp

/** Project only section roots. History remains authoritative for Back. */
fun navigationPeerSection(state: AppNavigationState): AppRoute? = when (state.current) {
    AppRoute.DASHBOARD, AppRoute.OBJECTS, AppRoute.CALENDAR, AppRoute.CALCULATOR, AppRoute.SETTINGS ->
        state.current.takeIf {
            state.copy(backStack = emptyList()) == AppNavigationState(current = it)
        }
    else -> null
}

/** Signed logical-axis pixel offset, supplied by the host for RTL and pop. */
internal fun navigationSharedAxis(offset: Int): ContentTransform =
    (fadeIn(tween(NAVIGATION_TRANSITION_MILLIS)) +
        slideInHorizontally(tween(NAVIGATION_TRANSITION_MILLIS)) { offset }) togetherWith
        (fadeOut(tween(NAVIGATION_TRANSITION_MILLIS)) +
            slideOutHorizontally(tween(NAVIGATION_TRANSITION_MILLIS)) { -offset })

/** Predictive motion follows the physical swipe edge rather than a fixed dp offset.
 * For a non-edge event retain the ordinary logical pop direction. */
internal fun navigationPredictiveOffset(width: Int, edge: Int, fallbackDirection: Int): Int {
    val direction = when (edge) {
        NavigationEvent.EDGE_LEFT -> 1
        NavigationEvent.EDGE_RIGHT -> -1
        else -> if (fallbackDirection < 0) -1 else 1
    }
    return (width * 0.25f).roundToInt() * direction
}

/** Stock seekable NavDisplay transform. Keep the actual parent visible behind
 * the moving foreground; fade late so the final committed pop has no jump. */
internal fun navigationPredictivePop(edge: Int, fallbackDirection: Int): ContentTransform =
    EnterTransition.None togetherWith (
        slideOutHorizontally(tween(NAVIGATION_TRANSITION_MILLIS, easing = LinearEasing)) { width ->
            navigationPredictiveOffset(width, edge, fallbackDirection)
        } + scaleOut(tween(NAVIGATION_TRANSITION_MILLIS, easing = LinearEasing), targetScale = 0.965f) +
            fadeOut(tween(durationMillis = 100, delayMillis = NAVIGATION_TRANSITION_MILLIS - 100, easing = LinearEasing))
    )
