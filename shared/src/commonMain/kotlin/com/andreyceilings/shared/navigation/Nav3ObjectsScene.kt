package com.andreyceilings.shared.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberSceneState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard
import com.andreyceilings.shared.measurement.ExistingMeasurementEditEntry
import com.andreyceilings.shared.objects.ObjectsClientsStore
import kotlinx.serialization.Serializable

/**
 * Identity of actual screen slots, independent of the history snapshot.
 * Session identity is deliberately external: the host scopes the
 * entire display and saved state to the unlocked database generation.
 */
@Serializable
internal sealed interface Nav3ObjectsKey : NavKey {
    @Serializable
    data object Registry : Nav3ObjectsKey

    @Serializable
    data class Project(val projectId: Long) : Nav3ObjectsKey

    @Serializable
    data class Ceiling(val projectId: Long, val measurementId: Long) : Nav3ObjectsKey
}

/**
 * Restrict this host to the ordinary Objects tab path.
 * Refuse every other return context, pending command, creation/legacy route
 * and noncanonical combination instead of guessing its parent.
 * This is a projection of AppNavigationState, never an independent stack.
 */
internal fun nav3ObjectsKeys(state: AppNavigationState): List<Nav3ObjectsKey>? {
    val registry = AppNavigationState().selectTab(AppRoute.OBJECTS)
    if (state == registry) return listOf(Nav3ObjectsKey.Registry)
    val projectId = state.projectDetails?.projectId ?: return null
    val project = registry.openProject(projectId)
    val projectKeys = listOf(Nav3ObjectsKey.Registry, Nav3ObjectsKey.Project(projectId))
    if (state == project) return projectKeys
    val edit = state.measurementEdit ?: return null
    if (edit.projectId != projectId ||
        state != project.openCeilingWorkspace(projectId, edit.measurementId)) return null
    return projectKeys + Nav3ObjectsKey.Ceiling(projectId, edit.measurementId)
}

/** Verify the host is supplying the exact same narrow route, not a shadow route. */
internal fun nav3ObjectsSceneMatches(
    state: AppNavigationState,
    detailsProjectId: Long?,
    measurementEdit: MeasurementEdit?,
    hasCreate: Boolean,
    hasPendingCommand: Boolean,
): Boolean =
    !hasCreate && !hasPendingCommand &&
        nav3ObjectsKeys(state) != null &&
        state.projectDetails?.projectId == detailsProjectId &&
        state.measurementEdit == measurementEdit

// The Android platform adapter supplies the narrow shared navigation host.
@Stable
internal class Nav3ObjectsHost(
    private val route: State<AppNavigationState>,
    private val back: State<(AppNavigationState) -> Unit>,
    private val currentRoute: State<() -> AppNavigationState?>,
    private val currentGeneration: State<() -> Long>,
    val previewBridge: Nav3ObjectsPreviewBridge,
    val projectOperations: ProjectOperationGate,
    val parentChrome: State<(@Composable (Boolean, Float, Boolean, () -> Boolean) -> Unit)?>,
    val registryBodyModifier: State<Modifier>,
) {
    val state get() = route.value
    val onGuardedBack get() = back.value
    val generation get() = currentGeneration.value()

    fun owns(key: Nav3ObjectsKey, capturedGeneration: Long): Boolean =
        !previewBridge.disposed && nav3OwnsGeneration(currentRoute.value(), generation, key, capturedGeneration)

    fun ownsRoute(capturedRoute: AppNavigationState, capturedGeneration: Long): Boolean =
        !previewBridge.disposed && nav3OwnsRouteGeneration(currentRoute.value(), generation, capturedRoute, capturedGeneration)
}

/** The legacy content path still belongs to the same authoritative route incarnation. */
internal fun nav3OwnsRouteGeneration(
    currentRoute: AppNavigationState?, currentGeneration: Long,
    capturedRoute: AppNavigationState, capturedGeneration: Long,
): Boolean = currentGeneration == capturedGeneration && currentRoute == capturedRoute

/** A registry input callback must be recreated on a route/session incarnation
 * change even when no canonical Nav3 scene is mounted. */
internal data class RegistryInputIncarnation(
    val route: AppNavigationState?,
    val generation: Long?,
    val canonical: Boolean,
)

internal fun nav3OwnsGeneration(
    currentRoute: AppNavigationState?, currentGeneration: Long,
    key: Nav3ObjectsKey, capturedGeneration: Long,
): Boolean = navigationEntryOwnsGeneration(
    currentRoute?.let(::nav3ObjectsKeys), currentGeneration, key, capturedGeneration,
)

/** Main-thread-only admission for guarded project writes. */
class ProjectOperationGate {
    private var active by mutableStateOf<Long?>(null)
    var revision by mutableLongStateOf(0L)
        private set
    val busy: Boolean get() = active != null

    internal fun tryAcquire(): Long? {
        if (busy) return null
        revision++
        active = revision
        return revision
    }

    /** Route admission and operation acquisition are synchronous on the UI thread. */
    internal fun tryAcquireIf(ownsOrigin: () -> Boolean): Long? =
        if (ownsOrigin()) tryAcquire() else null

    /** Hold the already admitted token through suspension, failure and cancellation. */
    internal suspend fun <T> runAdmitted(token: Long, write: suspend () -> T): T {
        check(active == token)
        try {
            return write()
        } finally {
            release(token)
        }
    }

    internal fun release(token: Long?) {
        if (token != null && active == token) active = null
    }
}

internal val LocalNav3ObjectsHost = staticCompositionLocalOf<Nav3ObjectsHost?> { null }

// Keep existing call-site names until the N2 route family migration.
internal typealias Nav3ObjectsRole = NavigationEntryRole

internal fun nav3ObjectsRole(keys: List<Nav3ObjectsKey>, key: Nav3ObjectsKey): Nav3ObjectsRole =
    navigationEntryRole(keys, key)

/**
 * Navigation host for the supported Objects flow. The ceiling
 * workspace is wired, but only the authoritative foreground key may own it.
 *
 * Registry and project slots use the existing shared screen content from
 * one ObjectsClientsScreen owner, not independent ObjectsClientsHost instances.
 * Their non-foreground path must be read-only and must not consume commands,
 * launch dialogs, clear shared sessions, or own duplicate subscriptions.
 * The wrapper consumes pointer events and clears semantics for non-foreground
 * entries; keyboard/focus, popup behavior and in-flight work still need runtime proof.
 *
 * A private visual dispatcher receives forwarded events only; the host
 * remains the sole system Back owner and must validate the gesture origin and
 * invoke the existing exit guard. UI Back requests still go through the host.
 * The Android host supplies this context when the feature is enabled.
 */
@Composable
internal fun Nav3ObjectsScene(
    state: AppNavigationState,
    store: ObjectsClientsStore,
    guard: MeasurementCreateNavigationGuard,
    contentPadding: PaddingValues,
    systemTopInset: Dp,
    onGuardedBack: (AppNavigationState) -> Unit,
    host: Nav3ObjectsHost,
    registryContent: @Composable (Nav3ObjectsRole) -> Unit,
    projectContent: @Composable (Long, Nav3ObjectsRole) -> Unit,
) {
    val previewBridge = host.previewBridge
    val keys = remember(state) { nav3ObjectsKeys(state) } ?: return
    val latestKeys by rememberUpdatedState(keys)
    val latestState by rememberUpdatedState(state)
    val latestBack by rememberUpdatedState(onGuardedBack)
    val latestRegistry by rememberUpdatedState(registryContent)
    val latestProject by rememberUpdatedState(projectContent)
    val latestPadding by rememberUpdatedState(contentPadding)
    val latestTopInset by rememberUpdatedState(systemTopInset)

    val decorator = rememberSaveableStateHolderNavEntryDecorator<Nav3ObjectsKey>()
    val decorators = remember(decorator) { listOf(decorator) }
    val strategies = remember { listOf(SinglePaneSceneStrategy<Nav3ObjectsKey>()) }
    // A changing header/scroll lambda must not rebuild NavEntry identity.
    val entryProvider: (Nav3ObjectsKey) -> NavEntry<Nav3ObjectsKey> = remember(store, guard, host) {
        { key ->
            NavEntry(key) {
                val role = nav3ObjectsRole(latestKeys, key)
                when (key) {
                    Nav3ObjectsKey.Registry -> NavigationEntrySurface(role) { latestRegistry(role) }
                    is Nav3ObjectsKey.Project -> NavigationEntrySurface(role) { latestProject(key.projectId, role) }
                    is Nav3ObjectsKey.Ceiling -> {
                        val active = role == Nav3ObjectsRole.FOREGROUND
                        NavigationEntrySurface(role) {
                            var hasOwnedEntry by remember { mutableStateOf(false) }
                            if (!active && !hasOwnedEntry) return@NavigationEntrySurface
                            var boundGeneration by remember { mutableLongStateOf(host.generation) }
                            var incarnation by rememberSaveable { mutableIntStateOf(0) }
                            val generation = if (active) host.generation else boundGeneration
                            // A rapid pop/reopen can reuse a NavEntry with the same typed key.
                            // The new route must open a new editor, even if Nav3 retained the old visual.
                            val currentIncarnation = if (generation == boundGeneration) incarnation else incarnation + 1
                            if (active) SideEffect {
                                hasOwnedEntry = true
                                boundGeneration = generation
                                incarnation = currentIncarnation
                            }
                            androidx.compose.runtime.key(currentIncarnation) {
                                fun ownsEditor() = host.owns(key, generation)
                                ExistingMeasurementEditEntry(
                                    projectId = key.projectId,
                                    measurementId = key.measurementId,
                                    store = store.measurementEdit,
                                    contentPadding = latestPadding,
                                    systemTopInset = latestTopInset,
                                    onBack = { if (ownsEditor()) latestBack(latestState) },
                                    navigationGuard = guard,
                                    quoteStore = store.measurementDetails.elements,
                                    active = active,
                                    ownsEntry = ::ownsEditor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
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
    CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides previewBridge) {
        NavigationBackHandler(
            eventState,
            isBackEnabled = keys.size > 1,
            onBackCompleted = {},
        )
    }
    val offsetPx = with(LocalDensity.current) { NavigationSharedAxisDistance.roundToPx() }
    val forwardOffset = if (LocalLayoutDirection.current == LayoutDirection.Ltr) offsetPx else -offsetPx
    val predictiveSpec: AnimatedContentTransitionScope<Scene<Nav3ObjectsKey>>.(Int) -> ContentTransform = { _ ->
        // Match ordinary Back: a short logical-axis translation and fade,
        // without scaling. Both gesture edges use the same RTL-aware route
        // direction; NavDisplay still owns seek, cancel and commit.
        navigationSharedAxis(-forwardOffset)
    }
    LaunchedEffect(state) {
        previewBridge.clearCompletedUnlessDestination(state)
    }
    NavDisplay(
        scene,
        eventState,
        transitionSpec = { navigationSharedAxis(forwardOffset) },
        popTransitionSpec = {
            val completion = previewBridge.completedTransition
            if (completion != null && latestState == completion.origin.back()) {
                // Preserve the same transform as the finger-controlled phase
                // even after the NavigationEvent state becomes Idle.
                predictiveSpec(completion.edge)
            } else navigationSharedAxis(-forwardOffset)
        },
        predictivePopTransitionSpec = predictiveSpec,
    )
}
