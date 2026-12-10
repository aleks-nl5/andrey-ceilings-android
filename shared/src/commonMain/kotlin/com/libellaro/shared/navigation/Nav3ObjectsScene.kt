package com.libellaro.shared.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import com.libellaro.shared.measurement.MeasurementCreateNavigationGuard
import com.libellaro.shared.measurement.ExistingMeasurementEditEntry
import com.libellaro.shared.objects.ObjectsClientsStore
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Identity of actual screen slots, independent of the history snapshot.
 * Session identity is deliberately external: the host scopes the
 * entire display and saved state to the unlocked database generation.
 */
@Serializable
@SerialName("com.andreyceilings.shared.navigation.Nav3ObjectsKey")
internal sealed interface Nav3ObjectsKey : NavKey {
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3ObjectsKey.Registry")
    data object Registry : Nav3ObjectsKey

    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3ObjectsKey.Project")
    data class Project(val projectId: Long) : Nav3ObjectsKey

    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3ObjectsKey.Ceiling")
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

/** The Objects screen owns its list and project together even when another
 * section supplied the route. Stop as soon as Back leaves that visual group. */
internal fun nav3ObjectsFamilyKeys(state: AppNavigationState): List<Nav3ObjectsKey>? {
    if (state.current != AppRoute.OBJECTS || state.quickMeasurement ||
        state.measurementCreate != null || state.measurementDetails != null ||
        state.measurementProjectPicker || state.pendingQuickCreate != null || state.projectQuote != null ||
        state.calendarLinkReturn?.measurementId != null) return null
    val details = state.projectDetails ?: return listOf(Nav3ObjectsKey.Registry)
    val project = Nav3ObjectsKey.Project(details.projectId)
    val parent = state.back()
    val key = state.measurementEdit?.takeIf { it.projectId == details.projectId }?.let {
        Nav3ObjectsKey.Ceiling(it.projectId, it.measurementId)
    } ?: return if (state.measurementEdit != null) null
        else if (parent.current == AppRoute.OBJECTS && parent.projectDetails == null && state.calendarLinkReturn == null)
            listOf(Nav3ObjectsKey.Registry, project)
        else listOf(project)
    if (parent.projectDetails != details || nav3AppKey(parent) != nav3AppKey(state)) return null
    return nav3ObjectsFamilyKeys(parent)?.plus(key)
}

/** Only routes with the real registry as their parent may show it alongside
 * a project. Editor/quick-create/linked return paths keep their original viewport. */
internal fun nav3ObjectsSupportsSplit(state: AppNavigationState): Boolean {
    if (state.calendarLinkReturn != null) return false
    val keys = nav3ObjectsFamilyKeys(state) ?: return false
    return keys.firstOrNull() == Nav3ObjectsKey.Registry &&
        (keys.size == 1 || keys.size == 2 && keys.last() is Nav3ObjectsKey.Project)
}

/** The adaptive gate also applies at the root; canonical ownership alone
 * must not bypass a busy writer, modal, or predictive gesture in either pane.
 * Compact keeps its existing canonical ownership contract. */
internal fun adaptiveRegistryOwnsInput(
    canonicalRegistry: Boolean,
    splitVisible: Boolean,
    splitDetail: Boolean,
    paneAllowed: Boolean,
): Boolean = if (splitVisible) paneAllowed && (canonicalRegistry || splitDetail)
else canonicalRegistry

/** Verify the host is supplying the exact same narrow route, not a shadow route. */
internal fun nav3ObjectsSceneMatches(
    state: AppNavigationState,
    detailsProjectId: Long?,
    measurementEdit: MeasurementEdit?,
    hasCreate: Boolean,
    hasPendingCommand: Boolean,
    project: (AppNavigationState) -> List<Nav3ObjectsKey>? = ::nav3ObjectsKeys,
): Boolean =
    !hasCreate && !hasPendingCommand &&
        project(state) != null &&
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
    val foreground: State<Boolean>,
) {
    val state get() = route.value
    val onGuardedBack get() = back.value
    val generation get() = currentGeneration.value()

    fun owns(key: Nav3ObjectsKey, capturedGeneration: Long): Boolean =
        foreground.value && !previewBridge.disposed &&
            nav3OwnsGeneration(currentRoute.value(), generation, key, capturedGeneration, ::nav3ObjectsFamilyKeys)

    fun ownsRoute(capturedRoute: AppNavigationState, capturedGeneration: Long): Boolean =
        foreground.value && !previewBridge.disposed && nav3OwnsRouteGeneration(currentRoute.value(), generation, capturedRoute, capturedGeneration)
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
    project: (AppNavigationState) -> List<Nav3ObjectsKey>? = ::nav3ObjectsKeys,
): Boolean = navigationEntryOwnsGeneration(
    currentRoute?.let(project), currentGeneration, key, capturedGeneration,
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
 * The Android host supplies this context for the Objects route family.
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
    val keys = remember(state) { nav3ObjectsFamilyKeys(state) } ?: return
    val latestKeys by rememberUpdatedState(keys)
    val latestState by rememberUpdatedState(state)
    val latestBack by rememberUpdatedState(onGuardedBack)
    val latestRegistry by rememberUpdatedState(registryContent)
    val latestProject by rememberUpdatedState(projectContent)
    val latestPadding by rememberUpdatedState(contentPadding)
    val latestTopInset by rememberUpdatedState(systemTopInset)

    // A changing header/scroll lambda must not rebuild NavEntry identity.
    val entryProvider: (Nav3ObjectsKey) -> NavEntry<Nav3ObjectsKey> = remember(store, guard, host) {
        { key ->
            NavEntry(key) {
                val role = if (host.foreground.value) nav3ObjectsRole(latestKeys, key) else Nav3ObjectsRole.PREVIEW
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
    NavigationSceneDisplay(keys, state, previewBridge, entryProvider)
}
