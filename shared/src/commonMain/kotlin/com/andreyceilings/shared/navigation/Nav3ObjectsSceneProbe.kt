package com.andreyceilings.shared.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.SceneInfo
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberSceneState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.Dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPredictivePopTransitionSpec
import com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard
import com.andreyceilings.shared.measurement.MeasurementEditScreen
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
    val previewBridge: Nav3ObjectsPreviewBridge,
) {
    val state get() = route.value
    val onGuardedBack get() = back.value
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

internal enum class Nav3ObjectsRole { FOREGROUND, NON_FOREGROUND }

internal fun nav3ObjectsRole(
    keys: List<Nav3ObjectsKey>,
    key: Nav3ObjectsKey
): Nav3ObjectsRole =
    if (keys.lastOrNull() == key) Nav3ObjectsRole.FOREGROUND else Nav3ObjectsRole.NON_FOREGROUND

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
 * Only the explicit N0 Android debug host may provide this context; runtime acceptance remains open.
 */
@Composable
internal fun Nav3ObjectsSceneProbe(
    state: AppNavigationState,
    store: ObjectsClientsStore,
    guard: MeasurementCreateNavigationGuard,
    contentPadding: PaddingValues,
    systemTopInset: Dp,
    onGuardedBack: (AppNavigationState) -> Unit,
    previewBridge: Nav3ObjectsPreviewBridge,
    registryContent: @Composable (Nav3ObjectsRole) -> Unit,
    projectContent: @Composable (Long, Nav3ObjectsRole) -> Unit,
) {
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
    val entryProvider: (Nav3ObjectsKey) -> NavEntry<Nav3ObjectsKey> = remember(store, guard, previewBridge) {
        { key ->
            NavEntry(key) {
                val role = nav3ObjectsRole(latestKeys, key)
                when (key) {
                    Nav3ObjectsKey.Registry -> Nav3ObjectsSurface(role) { latestRegistry(role) }
                    is Nav3ObjectsKey.Project -> Nav3ObjectsSurface(role) { latestProject(key.projectId, role) }
                    is Nav3ObjectsKey.Ceiling -> {
                        // Only the foreground can own a writable editor.
                        Nav3OutgoingEditorVisual(key, role, previewBridge) {
                            MeasurementEditScreen(
                                projectId = key.projectId,
                                measurementId = key.measurementId,
                                store = store.measurementEdit,
                                contentPadding = latestPadding,
                                systemTopInset = latestTopInset,
                                onBack = {
                                    if (nav3ObjectsRole(latestKeys, key) == Nav3ObjectsRole.FOREGROUND)
                                        latestBack(latestState)
                                },
                                navigationGuard = guard,
                                quoteStore = store.measurementDetails.elements,
                            )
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
    val predictiveSpec = remember { defaultPredictivePopTransitionSpec<Nav3ObjectsKey>() }
    LaunchedEffect(state) {
        previewBridge.clearCompletedUnlessDestination(state)
    }
    NavDisplay(
        scene,
        eventState,
        // Existing ordinary navigation was immediate. Do not introduce the
        // default fade merely because the display also handles live gestures.
        transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
        popTransitionSpec = {
            val capture = previewBridge.completedCapture
            if (capture != null && latestState == capture.origin.back()) {
                // Preserve the same transform as the finger-controlled phase
                // even after the NavigationEvent state becomes Idle.
                predictiveSpec(capture.edge)
            } else EnterTransition.None togetherWith ExitTransition.None
        },
        predictivePopTransitionSpec = predictiveSpec,
    )
}

/**
 * N0 visual-only experiment: take one outgoing frame after a real predictive
 * gesture begins. No continuous frame capture during scrolling/ordinary use.
 * The previous project remains a live CMP scene. A quick commit with no ready
 * image falls back to the existing empty outgoing surface; never delay a
 * guarded route commit or retain a second writable editor to get an image.
 */
@Composable
private fun Nav3OutgoingEditorVisual(
    key: Nav3ObjectsKey.Ceiling,
    role: Nav3ObjectsRole,
    bridge: Nav3ObjectsPreviewBridge,
    content: @Composable () -> Unit,
) {
    val layer = rememberGraphicsLayer()
    val identity = MeasurementEdit(key.projectId, key.measurementId)
    val activeToken = bridge.activeCapture?.takeIf { it.origin.measurementEdit == identity }?.token
    val completedToken = bridge.completedCapture?.takeIf { it.origin.measurementEdit == identity }?.token
    var recordedToken by remember(key) { mutableStateOf<Long?>(null) }
    var frozen by remember(key) { mutableStateOf<Pair<Long, ImageBitmap>?>(null) }
    LaunchedEffect(activeToken, completedToken) {
        if (activeToken == null) {
            if (completedToken == null) frozen = null
            return@LaunchedEffect
        }
        frozen = null
        snapshotFlow { recordedToken }.first { it == activeToken }
        val bitmap = try {
            layer.toImageBitmap()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IllegalStateException) {
            return@LaunchedEffect
        } catch (_: UnsupportedOperationException) {
            return@LaunchedEffect
        }
        if (bridge.activeCapture?.token == activeToken) frozen = activeToken to bitmap
    }
    if (role == Nav3ObjectsRole.FOREGROUND) {
        Box(Modifier.fillMaxSize().drawWithContent {
            val token = bridge.activeCapture?.takeIf { it.origin.measurementEdit == identity }?.token
            if (token != null && recordedToken != token &&
                size.width.toLong() * size.height.toLong() <= 8_000_000L) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
                recordedToken = token
            } else drawContent()
        }) { content() }
    } else {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics {}) {
            val image = frozen?.takeIf { it.first == completedToken }?.second
            if (image != null && size.width == image.width.toFloat() &&
                size.height == image.height.toFloat()) drawImage(image)
        }
    }
}
