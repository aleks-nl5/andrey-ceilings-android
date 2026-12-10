package com.libellaro.shared.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Render identity only. Origins and commands remain in AppNavigationState. */
// Keep the serialized route names stable across Kotlin package moves.
@Serializable
@SerialName("com.andreyceilings.shared.navigation.Nav3AppKey")
internal sealed interface Nav3AppKey : NavKey {
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.Section")
    data class Section(val route: AppRoute) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.Settings")
    data class Settings(val page: SettingsPage) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.LinkedProject")
    data class LinkedProject(val projectId: Long) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.Picker")
    data class Picker(val origin: AppRoute, val quick: Boolean) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.Create")
    data class Create(val origin: AppRoute, val projectId: Long, val quick: Boolean) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.Ceiling")
    data class Ceiling(val origin: AppRoute, val projectId: Long, val measurementId: Long, val quick: Boolean) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.ProjectDocument")
    data class ProjectDocument(val projectId: Long, val revisionId: String?) : Nav3AppKey
    @Serializable
    @SerialName("com.andreyceilings.shared.navigation.Nav3AppKey.Quote")
    data class Quote(val projectId: Long, val seriesId: String, val revisionId: String) : Nav3AppKey
}

internal fun nav3AppKey(state: AppNavigationState, separateObjectsEditor: Boolean = false): Nav3AppKey {
    state.projectQuote?.takeUnless { state.quickMeasurement }?.let {
        return Nav3AppKey.ProjectDocument(it.projectId, it.revisionId)
    }
    if (state.current == AppRoute.OBJECTS && !state.quickMeasurement &&
        state.measurementCreate == null && state.calendarLinkReturn?.measurementId == null &&
        (!separateObjectsEditor || state.measurementEdit == null)
    ) {
        state.calendarLinkReturn?.let { return Nav3AppKey.LinkedProject(it.projectId) }
        return Nav3AppKey.Section(AppRoute.OBJECTS)
    }
    state.measurementEdit?.let { return Nav3AppKey.Ceiling(state.current, it.projectId, it.measurementId, state.quickMeasurement) }
    state.measurementCreate?.let { return Nav3AppKey.Create(state.current, it.projectId, state.quickMeasurement) }
    if (state.measurementProjectPicker) return Nav3AppKey.Picker(state.current, state.quickMeasurement)
    state.projectDetails?.let { return Nav3AppKey.LinkedProject(it.projectId) }
    state.quoteRevision?.let { return Nav3AppKey.Quote(it.projectId, it.seriesId, it.revisionId) }
    return when (state.current) {
        AppRoute.SETTINGS -> Nav3AppKey.Settings(state.settingsPage)
        else -> Nav3AppKey.Section(state.current)
    }
}

/** Walk the real Back chain, retaining the nearest occurrence of each visual slot. */
internal fun nav3AppEntries(state: AppNavigationState, separateObjectsEditor: Boolean = false): Map<Nav3AppKey, AppNavigationState> {
    val entries = linkedMapOf<Nav3AppKey, AppNavigationState>()
    var route = state
    val visited = mutableSetOf<AppNavigationState>()
    while (visited.add(route)) {
        entries.getOrPut(nav3AppKey(route, separateObjectsEditor)) { route }
        route = route.back()
    }
    return entries.entries.reversed().associate { it.key to it.value }
}

internal fun nav3AppHasParent(state: AppNavigationState, separateObjectsEditor: Boolean = false): Boolean {
    val keys = nav3AppEntries(state, separateObjectsEditor).keys.toList()
    return keys.getOrNull(keys.lastIndex - 1) == nav3AppKey(state.back(), separateObjectsEditor)
}

/** One projection for the outer Android scene and its predictive Back admission.
 * The nested Objects host keeps its independent family projection. */
internal object AndroidAppSceneProjection {
    fun entries(state: AppNavigationState) =
        nav3AppEntries(state, separateObjectsEditor = true)

    fun hasParent(state: AppNavigationState): Boolean =
        nav3AppHasParent(state, separateObjectsEditor = true)
}
