package com.andreyceilings.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/** Narrow, Android debug-only N0 host boundary; no independent route stack. */
class AndroidNav3ObjectsProbe internal constructor(private val bridge: Nav3ObjectsPreviewBridge) {
    fun supports(state: AppNavigationState): Boolean = nav3ObjectsKeys(state) != null

    fun revalidate(state: AppNavigationState, session: Int, lifecycle: Int, generation: Long, allowed: Boolean) {
        bridge.revalidate(Nav3PreviewOrigin(state, session, lifecycle, generation), allowed)
    }

    fun begin(state: AppNavigationState, session: Int, lifecycle: Int, generation: Long, allowed: Boolean) {
        bridge.begin(Nav3PreviewOrigin(state, session, lifecycle, generation), allowed)
    }

    fun progress(
        state: AppNavigationState, session: Int, lifecycle: Int, generation: Long,
        allowed: Boolean, progress: Float, fromLeft: Boolean,
    ) {
        bridge.progress(Nav3PreviewOrigin(state, session, lifecycle, generation), allowed, progress, fromLeft)
    }

    fun finish(
        before: AppNavigationState, session: Int, lifecycle: Int, generation: Long,
        allowed: Boolean, actual: AppNavigationState,
    ) {
        bridge.finish(Nav3PreviewOrigin(before, session, lifecycle, generation), allowed, actual)
    }

    fun cancel() = bridge.cancel()
    fun reset() = bridge.reset()

    @Composable
    fun Provide(state: AppNavigationState, onGuardedBack: (AppNavigationState) -> Unit, content: @Composable () -> Unit) {
        val latestRoute = rememberUpdatedState(state)
        val latestBack = rememberUpdatedState(onGuardedBack)
        val experiment = remember(bridge) { Nav3ObjectsExperiment(latestRoute, latestBack, bridge) }
        CompositionLocalProvider(
            LocalNav3ObjectsExperiment provides experiment,
            content = content,
        )
    }
}

@Composable
fun rememberAndroidNav3ObjectsProbe(): AndroidNav3ObjectsProbe {
    val bridge = rememberNav3ObjectsPreviewBridge()
    return remember(bridge) { AndroidNav3ObjectsProbe(bridge) }
}
