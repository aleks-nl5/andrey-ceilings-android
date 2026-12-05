package com.andreyceilings.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.andreyceilings.shared.objects.ObjectsClientsStore

/** Narrow, Android debug-only N0 host boundary; no independent route stack. */
class AndroidNav3ObjectsProbe internal constructor(private val bridge: Nav3ObjectsPreviewBridge) {
    fun supports(state: AppNavigationState): Boolean = nav3ObjectsKeys(state) != null

    fun hasLoadedParent(state: AppNavigationState, store: ObjectsClientsStore?): Boolean {
        val projectId = state.projectDetails?.projectId ?: return false
        return store?.cachedProjectDetails(projectId)?.project != null
    }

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
    fun Provide(
        state: AppNavigationState,
        currentRoute: () -> AppNavigationState?,
        currentGeneration: () -> Long,
        onGuardedBack: (AppNavigationState) -> Unit,
        projectOperations: N0ProjectOperationGate? = null,
        parentChrome: (@Composable (project: Boolean, titleProgress: Float, interactive: Boolean, ownsInput: () -> Boolean) -> Unit)? = null,
        content: @Composable () -> Unit,
    ) {
        val latestRoute = rememberUpdatedState(state)
        val latestBack = rememberUpdatedState(onGuardedBack)
        val latestCurrentRoute = rememberUpdatedState(currentRoute)
        val latestGeneration = rememberUpdatedState(currentGeneration)
        val fallbackOperations = remember { N0ProjectOperationGate() }
        val operations = projectOperations ?: fallbackOperations
        val latestParentChrome = rememberUpdatedState(parentChrome)
        val experiment = remember(bridge, operations) {
            Nav3ObjectsExperiment(latestRoute, latestBack, latestCurrentRoute, latestGeneration, bridge, operations, latestParentChrome)
        }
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
