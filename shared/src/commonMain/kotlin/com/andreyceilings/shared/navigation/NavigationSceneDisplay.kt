package com.andreyceilings.shared.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberSceneState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation3.ui.NavDisplay
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey

// Stock NavDisplay owns the complete peer transition, including retirement.
private fun peerCrossfade() = fadeIn(tween(NAVIGATION_TRANSITION_MILLIS)) togetherWith
    fadeOut(tween(NAVIGATION_TRANSITION_MILLIS))

/** Stock single-pane rendering, isolated from the platform's guarded Back owner. */
@Composable
internal fun <K : NavKey> NavigationSceneDisplay(
    keys: List<K>,
    route: AppNavigationState,
    bridge: Nav3ObjectsPreviewBridge,
    entryProvider: (K) -> NavEntry<K>,
    peerTransition: Boolean = false,
) {
    val latestRoute by rememberUpdatedState(route)
    val latestPeer by rememberUpdatedState(peerTransition)
    val decorator = rememberSaveableStateHolderNavEntryDecorator<K>()
    val decorators = remember(decorator) { listOf(decorator) }
    val strategies = remember { listOf(SinglePaneSceneStrategy<K>()) }
    val entries = rememberDecoratedNavEntries(keys, decorators, entryProvider)
    // Both installed UI variants provide entry lifecycle owners through SceneState.
    // A previous entry can still be in the back stack, so lifecycle is not write authority.
    val scene = rememberSceneState(entries, strategies, onBack = {})
    val eventState = rememberNavigationEventState(
        currentInfo = SceneInfo(scene.currentScene),
        backInfo = scene.previousScenes.map { SceneInfo(it) },
    )
    // Only the visual handler sees the isolated dispatcher. Entry content keeps
    // its original platform owner for actual dialogs, IME and editor handlers.
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides bridge) {
        NavigationBackHandler(
            eventState,
            isBackEnabled = keys.size > 1,
            onBackCompleted = {},
        )
    }
    val offsetPx = with(LocalDensity.current) { NavigationSharedAxisDistance.roundToPx() }
    val forwardOffset = if (LocalLayoutDirection.current == LayoutDirection.Ltr) offsetPx else -offsetPx
    val predictiveSpec: AnimatedContentTransitionScope<Scene<K>>.(Int) -> ContentTransform = { edge ->
        // Predictive is deliberately more visible than ordinary Back.
        // NavDisplay still owns seek, cancellation and commit; no second animation clock.
        navigationPredictivePop(edge, forwardOffset)
    }
    LaunchedEffect(route) {
        bridge.clearCompletedUnlessDestination(route)
    }
    NavDisplay(
        scene,
        eventState,
        transitionSpec = { if (latestPeer) peerCrossfade() else navigationSharedAxis(forwardOffset) },
        popTransitionSpec = {
            val completion = bridge.completedTransition
            if (completion != null && latestRoute == completion.origin.back()) {
                // Preserve the same transform as the finger-controlled phase
                // even after the NavigationEvent state becomes Idle.
                predictiveSpec(completion.edge)
            } else if (latestPeer) peerCrossfade() else navigationSharedAxis(-forwardOffset)
        },
        predictivePopTransitionSpec = predictiveSpec,
    )
}
