package com.andreyceilings.shared.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPredictivePopTransitionSpec
import com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard
import com.andreyceilings.shared.measurement.ExistingMeasurementEditEntry
import com.andreyceilings.shared.objects.ObjectsClientsStore
import kotlinx.serialization.Serializable

/**
 * N0 only: identity of actual screen slots, independent of the history snapshot.
 * Session identity is deliberately external: the eventual host must scope the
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
 * Restrict the first real-screen spike to the ordinary Objects tab path.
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

// Android debug N0 can opt in via its narrow platform adapter; ordinary hosts do not.
@Stable
internal class Nav3ObjectsExperiment(
    private val route: State<AppNavigationState>,
    private val back: State<(AppNavigationState) -> Unit>,
    private val currentRoute: State<() -> AppNavigationState?>,
    private val currentGeneration: State<() -> Long>,
    val previewBridge: Nav3ObjectsPreviewBridge,
    val projectOperations: N0ProjectOperationGate,
    val parentChrome: State<(@Composable (Boolean, Float, Boolean, () -> Boolean) -> Unit)?>,
) {
    val state get() = route.value
    val onGuardedBack get() = back.value
    val generation get() = currentGeneration.value()

    fun owns(key: Nav3ObjectsKey, capturedGeneration: Long): Boolean =
        nav3OwnsGeneration(currentRoute.value(), generation, key, capturedGeneration)
}

internal fun nav3OwnsGeneration(
    currentRoute: AppNavigationState?, currentGeneration: Long,
    key: Nav3ObjectsKey, capturedGeneration: Long,
): Boolean = currentGeneration == capturedGeneration &&
    currentRoute?.let(::nav3ObjectsKeys)?.lastOrNull() == key

/** Main-thread-only admission for the narrow N0 project writes. */
class N0ProjectOperationGate {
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

    internal fun release(token: Long?) {
        if (token != null && active == token) active = null
    }
}

internal val LocalNav3ObjectsExperiment = staticCompositionLocalOf<Nav3ObjectsExperiment?> { null }

@Composable
private fun Nav3ObjectsSurface(role: Nav3ObjectsRole, content: @Composable () -> Unit) {
    val modifier = if (role == Nav3ObjectsRole.FOREGROUND) Modifier else Modifier
        .clearAndSetSemantics { }
        .focusProperties { canFocus = false }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
    Box(Modifier.fillMaxSize().then(modifier)) { content() }
}

internal enum class Nav3ObjectsRole { FOREGROUND, PREVIEW, OUTGOING }

internal fun nav3ObjectsRole(
    keys: List<Nav3ObjectsKey>,
    key: Nav3ObjectsKey
): Nav3ObjectsRole =
    when {
        keys.lastOrNull() == key -> Nav3ObjectsRole.FOREGROUND
        key in keys -> Nav3ObjectsRole.PREVIEW
        else -> Nav3ObjectsRole.OUTGOING
    }

/**
 * Debug-gated prototype for the narrow Objects flow. The real ceiling
 * workspace is wired, but only the authoritative foreground key may own it.
 *
 * Registry and project slots use the existing shared screen content from
 * one ObjectsClientsScreen owner, not independent ObjectsClientsHost instances.
 * Their non-foreground path must be read-only and must not consume commands,
 * launch dialogs, clear shared sessions, or own duplicate subscriptions.
 * The wrapper consumes pointer events and clears semantics for non-foreground
 * entries; keyboard/focus, popup behavior and in-flight work still need runtime proof.
 *
 * A private visual dispatcher receives forwarded events only; the future host
 * remains the sole system Back owner and must validate the gesture origin and
 * invoke the existing exit guard. UI Back requests still go through the host.
 * Only the explicit N0 Android test variants provide this context.
 */
@Composable
internal fun Nav3ObjectsSceneProbe(
    state: AppNavigationState,
    store: ObjectsClientsStore,
    guard: MeasurementCreateNavigationGuard,
    contentPadding: PaddingValues,
    systemTopInset: Dp,
    onGuardedBack: (AppNavigationState) -> Unit,
    experiment: Nav3ObjectsExperiment,
    registryContent: @Composable (Nav3ObjectsRole) -> Unit,
    projectContent: @Composable (Long, Nav3ObjectsRole) -> Unit,
) {
    val previewBridge = experiment.previewBridge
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
    val entryProvider: (Nav3ObjectsKey) -> NavEntry<Nav3ObjectsKey> = remember(store, guard, experiment) {
        { key ->
            NavEntry(key) {
                val role = nav3ObjectsRole(latestKeys, key)
                when (key) {
                    Nav3ObjectsKey.Registry -> Nav3ObjectsSurface(role) { latestRegistry(role) }
                    is Nav3ObjectsKey.Project -> Nav3ObjectsSurface(role) { latestProject(key.projectId, role) }
                    is Nav3ObjectsKey.Ceiling -> {
                        val active = role == Nav3ObjectsRole.FOREGROUND
                        Nav3ObjectsSurface(role) {
                            var hasOwnedEntry by remember { mutableStateOf(false) }
                            if (!active && !hasOwnedEntry) return@Nav3ObjectsSurface
                            var boundGeneration by remember { mutableLongStateOf(experiment.generation) }
                            var incarnation by rememberSaveable { mutableIntStateOf(0) }
                            val generation = if (active) experiment.generation else boundGeneration
                            // A rapid pop/reopen can reuse a NavEntry with the same typed key.
                            // The new route must open a new editor, even if Nav3 retained the old visual.
                            val currentIncarnation = if (generation == boundGeneration) incarnation else incarnation + 1
                            if (active) SideEffect {
                                hasOwnedEntry = true
                                boundGeneration = generation
                                incarnation = currentIncarnation
                            }
                            androidx.compose.runtime.key(currentIncarnation) {
                                fun ownsEditor() = experiment.owns(key, generation)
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
    val offsetPx = with(LocalDensity.current) { 24.dp.roundToPx() }
    val forwardOffset = if (LocalLayoutDirection.current == LayoutDirection.Ltr) offsetPx else -offsetPx
    val stockPredictiveSpec = remember { defaultPredictivePopTransitionSpec<Nav3ObjectsKey>() }
    val predictiveSpec: AnimatedContentTransitionScope<Scene<Nav3ObjectsKey>>.(Int) -> ContentTransform = { edge ->
        val motion = stockPredictiveSpec(edge)
        // Android's stock scaleOut ends at 70% with full opacity. Keep its
        // geometry and fade the same live scene during seeking and settling.
        motion.targetContentEnter togetherWith (motion.initialContentExit + fadeOut())
    }
    LaunchedEffect(state) {
        previewBridge.clearCompletedUnlessDestination(state)
    }
    NavDisplay(
        scene,
        eventState,
        transitionSpec = { objectsSharedAxis(forwardOffset) },
        popTransitionSpec = {
            val completion = previewBridge.completedTransition
            if (completion != null && latestState == completion.origin.back()) {
                // Preserve the same transform as the finger-controlled phase
                // even after the NavigationEvent state becomes Idle.
                predictiveSpec(completion.edge)
            } else objectsSharedAxis(-forwardOffset)
        },
        predictivePopTransitionSpec = predictiveSpec,
    )
}

private fun objectsSharedAxis(offset: Int) =
    (fadeIn(tween(225)) + slideInHorizontally(tween(225)) { offset }) togetherWith
        (fadeOut(tween(225)) + slideOutHorizontally(tween(225)) { -offset })
