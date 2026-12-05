package com.andreyceilings.shared.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.Dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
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

internal enum class Nav3ObjectsRole { FOREGROUND, NON_FOREGROUND }

internal fun nav3ObjectsRole(
    keys: List<Nav3ObjectsKey>,
    key: Nav3ObjectsKey
): Nav3ObjectsRole =
    if (keys.lastOrNull() == key) Nav3ObjectsRole.FOREGROUND else Nav3ObjectsRole.NON_FOREGROUND

/**
 * Unmounted compile prototype for the narrow Objects flow. The real ceiling
 * workspace is wired, but only the authoritative foreground key may own it.
 *
 * Registry and project slots must be bound to the existing shared screen
 * content by one host, not to independent ObjectsClientsHost instances.
 * Their non-foreground path must be read-only and must not consume commands,
 * launch dialogs, clear shared sessions, or own duplicate subscriptions.
 * The role is a contract, not an input/semantics shield by itself.
 *
 * The future host must bind one Back owner, revalidate the gesture origin and
 * database generation and invoke its existing exit guard. onBack here only
 * requests Back; it never pops a stack or authorizes a dirty editor exit.
 * No production caller is allowed until those gates are implemented.
 */
@Composable
internal fun Nav3ObjectsSceneProbe(
    state: AppNavigationState,
    store: ObjectsClientsStore,
    guard: MeasurementCreateNavigationGuard,
    contentPadding: PaddingValues,
    systemTopInset: Dp,
    onGuardedBack: (AppNavigationState) -> Unit,
    registryContent: @Composable (Nav3ObjectsRole) -> Unit,
    projectContent: @Composable (Long, Nav3ObjectsRole) -> Unit,
) {
    val keys = nav3ObjectsKeys(state) ?: return
    val latestKeys by rememberUpdatedState(keys)
    val latestState by rememberUpdatedState(state)
    val latestBack by rememberUpdatedState(onGuardedBack)
    val latestRegistry by rememberUpdatedState(registryContent)
    val latestProject by rememberUpdatedState(projectContent)

    NavDisplay(
        backStack = keys,
        onBack = { latestBack(latestState) },
        entryProvider = { key ->
            NavEntry(key) {
                val role = nav3ObjectsRole(latestKeys, key)
                when (key) {
                    Nav3ObjectsKey.Registry -> latestRegistry(role)
                    is Nav3ObjectsKey.Project -> latestProject(key.projectId, role)
                    is Nav3ObjectsKey.Ceiling -> {
                        // Never recreate/retain a writable outgoing editor just
                        // for animation. Outgoing editor visuals are a remaining
                        // N0 gate; this compile probe intentionally omits them.
                        if (role == Nav3ObjectsRole.FOREGROUND) {
                            MeasurementEditScreen(
                                projectId = key.projectId,
                                measurementId = key.measurementId,
                                store = store.measurementEdit,
                                contentPadding = contentPadding,
                                systemTopInset = systemTopInset,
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
        },
    )
}
