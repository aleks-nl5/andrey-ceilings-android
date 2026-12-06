package com.andreyceilings.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.andreyceilings.shared.objects.ObjectsClientsStore

/** Narrow Android navigation host boundary; no independent route stack. */
class AndroidObjectsNavigation internal constructor(private val bridge: Nav3ObjectsPreviewBridge) {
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
        projectOperations: ProjectOperationGate? = null,
        parentChrome: (@Composable (project: Boolean, titleProgress: Float, interactive: Boolean, ownsInput: () -> Boolean) -> Unit)? = null,
        registryBodyModifier: Modifier = Modifier,
        content: @Composable () -> Unit,
    ) {
        val latestRoute = rememberUpdatedState(state)
        val latestBack = rememberUpdatedState(onGuardedBack)
        val latestCurrentRoute = rememberUpdatedState(currentRoute)
        val latestGeneration = rememberUpdatedState(currentGeneration)
        val fallbackOperations = remember { ProjectOperationGate() }
        val operations = projectOperations ?: fallbackOperations
        val latestParentChrome = rememberUpdatedState(parentChrome)
        val latestRegistryBodyModifier = rememberUpdatedState(registryBodyModifier)
        val host = remember(bridge, operations) {
            Nav3ObjectsHost(latestRoute, latestBack, latestCurrentRoute, latestGeneration, bridge, operations,
                latestParentChrome, latestRegistryBodyModifier)
        }
        CompositionLocalProvider(
            LocalNav3ObjectsHost provides host,
            content = content,
        )
    }
}

@Composable
fun rememberAndroidObjectsNavigation(): AndroidObjectsNavigation {
    val bridge = rememberNav3ObjectsPreviewBridge()
    return remember(bridge) { AndroidObjectsNavigation(bridge) }
}
