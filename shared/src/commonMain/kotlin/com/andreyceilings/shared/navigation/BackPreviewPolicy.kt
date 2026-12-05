package com.andreyceilings.shared.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntSize

/** A bounded return preview only for static settings chrome and links. */
internal fun AppNavigationState.isBackPreviewSource(): Boolean =
    current == AppRoute.SETTINGS && !quickMeasurement && calendarLinkReturn == null &&
        pendingQuickCreate == null && projectDetails == null && measurementDetails == null &&
        measurementCreate == null && measurementEdit == null && !measurementQuote &&
        !measurementProjectPicker && registrySourceProject == null &&
        settingsPage in setOf(SettingsPage.ROOT, SettingsPage.APPEARANCE)

internal class BackPreviewFrames<T : Any> {
    internal data class Ticket(val source: AppNavigationState, val child: AppNavigationState, val size: IntSize)
    internal data class Frame<T>(val ticket: Ticket, val image: T)
    private var drawn: Pair<AppNavigationState, IntSize>? = null
    private var pending: Ticket? = null
    private var frame by mutableStateOf<Frame<T>?>(null)

    fun record(scene: AppNavigationState?, size: IntSize) {
        // The next draw can reuse the graphics layer. Its prior readback must never publish.
        pending = null
        drawn = scene?.takeIf { it.isBackPreviewSource() }?.let { it to size }
        frame?.ticket?.let { if (it.child != scene || it.size != size) frame = null }
    }

    fun depart(source: AppNavigationState?, child: AppNavigationState): Ticket? {
        pending = null
        frame = null
        val recording = drawn
        drawn = null
        if (source == null || recording == null || source != recording.first || child == source || child.back() != source ||
            child.settingsPage.parent != source.settingsPage) return null
        val size = recording.second
        if (size.width <= 0 || size.height <= 0 || size.width.toLong() * size.height * 4 > 32L * 1024 * 1024) return null
        return Ticket(source, child, size).also { pending = it }
    }

    fun publish(ticket: Ticket, size: IntSize, image: T) {
        if (pending !== ticket) return
        pending = null
        if (ticket.size == size) frame = Frame(ticket, image)
    }

    fun frame(origin: AppNavigationState?, destination: AppNavigationState?): Frame<T>? =
        frame?.takeIf { it.ticket.child == origin && it.ticket.source == destination }

    fun clear() {
        pending = null
        drawn = null
        frame = null
    }
}

/** An interruption is permanent for the current gesture, even if the state changes back. */
class GuardedBackGesture<T>(private val initial: T) {
    private var active = true

    fun check(current: T, allowed: Boolean): Boolean {
        active = active && allowed && initial == current
        return active
    }

    fun finish(current: T, allowed: Boolean): Boolean =
        check(current, allowed).also { cancel() }

    fun cancel() {
        active = false
    }
}
