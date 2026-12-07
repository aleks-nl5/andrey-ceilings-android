package com.andreyceilings.shared.navigation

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
