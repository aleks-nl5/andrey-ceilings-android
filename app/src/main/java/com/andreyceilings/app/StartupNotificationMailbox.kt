package com.andreyceilings.app

import androidx.compose.runtime.mutableStateOf

/** Main-thread mailbox. A result is usable only for its originating DB session
 * and request; an initial unbound request survives startup, not replacement. */
internal class StartupNotificationMailbox<S : Any, I : Any, R : Any>(
    private val sameIntent: (I, I) -> Boolean,
) {
    class Delivery<S : Any, R : Any>(val session: S, val result: R)

    private var session: S? = null
    val pending = mutableStateOf<I?>(null)
    val delivery = mutableStateOf<Delivery<S, R>?>(null)

    fun bind(next: S?, replacement: Boolean = false) {
        if (session === next && !replacement) return
        if (session != null || replacement) {
            pending.value = null
            delivery.value = null
        }
        session = next
    }

    fun enqueue(intent: I) {
        if (pending.value?.let { sameIntent(it, intent) } == true) return
        pending.value = intent
        delivery.value = null
    }

    fun owns(expected: S, intent: I): Boolean = session === expected && pending.value === intent

    fun complete(expected: S, intent: I, result: R?) {
        if (!owns(expected, intent)) return
        pending.value = null
        delivery.value = result?.let { Delivery(expected, it) }
    }

    fun consume(value: Delivery<S, R>?) {
        if (value != null && delivery.value === value) delivery.value = null
    }
}
