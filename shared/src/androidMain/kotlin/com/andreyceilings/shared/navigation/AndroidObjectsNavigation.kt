package com.andreyceilings.shared.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavEntry
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.andreyceilings.shared.objects.ObjectsClientsStore

/** Narrow Android navigation host boundary; no independent route stack. */
class AndroidObjectsNavigation internal constructor(private val bridge: Nav3ObjectsPreviewBridge) {
    fun supports(state: AppNavigationState): Boolean = nav3ObjectsFamilyKeys(state) != null

    fun hasObjectsParent(state: AppNavigationState): Boolean =
        (nav3ObjectsFamilyKeys(state)?.size ?: 0) > 1

    fun hasLoadedProject(projectId: Long, store: ObjectsClientsStore?): Boolean =
        store?.cachedProjectDetails(projectId)?.project != null

    fun hasLoadedRegistry(store: ObjectsClientsStore?): Boolean = store?.cachedRows != null

    fun hasLoadedParent(state: AppNavigationState, store: ObjectsClientsStore?): Boolean {
        val projectId = state.projectDetails?.projectId ?: return false
        return store?.cachedProjectDetails(projectId)?.project != null
    }

    fun hasAppParent(state: AppNavigationState): Boolean = nav3AppHasParent(state)

    /** The caller supplies effect-free content for entries without foreground authority. */
    @Composable
    fun AppScene(
        route: AppNavigationState,
        peerTransition: Boolean,
        content: @Composable (AppNavigationState, Boolean) -> Unit,
    ) {
        val entries = remember(route) { nav3AppEntries(route) }
        val keys = remember(entries) { entries.keys.toList() }
        val latestEntries = rememberUpdatedState(entries)
        val latestKeys = rememberUpdatedState(keys)
        val latestContent = rememberUpdatedState(content)
        val provider: (Nav3AppKey) -> NavEntry<Nav3AppKey> = remember {
            { key ->
                NavEntry(key) {
                    val role = navigationEntryRole(latestKeys.value, key)
                    // Retain the identity while stock NavDisplay animates a popped slot.
                    val initial = remember { latestEntries.value[key] }
                    val entry = latestEntries.value[key] ?: initial ?: return@NavEntry
                    NavigationEntrySurface(role) {
                        latestContent.value(entry, role == NavigationEntryRole.FOREGROUND)
                    }
                }
            }
        }
        NavigationSceneDisplay(keys, route, bridge, provider, peerTransition)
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
        foreground: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        val latestRoute = rememberUpdatedState(state)
        val latestBack = rememberUpdatedState(onGuardedBack)
        val latestCurrentRoute = rememberUpdatedState(currentRoute)
        val latestGeneration = rememberUpdatedState(currentGeneration)
        val latestForeground = rememberUpdatedState(foreground)
        val fallbackOperations = remember { ProjectOperationGate() }
        val operations = projectOperations ?: fallbackOperations
        val latestParentChrome = rememberUpdatedState(parentChrome)
        val latestRegistryBodyModifier = rememberUpdatedState(registryBodyModifier)
        val host = remember(bridge, operations) {
            Nav3ObjectsHost(latestRoute, latestBack, latestCurrentRoute, latestGeneration, bridge, operations,
                latestParentChrome, latestRegistryBodyModifier, latestForeground)
        }
        CompositionLocalProvider(
            LocalNav3ObjectsHost provides host,
            content = content,
        )
    }
}

@Composable
fun rememberAndroidObjectsNavigation(): AndroidObjectsNavigation {
    val bridge = rememberNav3ObjectsPreviewBridge { (nav3ObjectsFamilyKeys(it)?.size ?: 0) > 1 }
    return remember(bridge) { AndroidObjectsNavigation(bridge) }
}


@Composable
fun rememberAndroidAppNavigation(): AndroidObjectsNavigation {
    val bridge = rememberNav3ObjectsPreviewBridge(::nav3AppHasParent)
    return remember(bridge) { AndroidObjectsNavigation(bridge) }
}
