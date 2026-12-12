package com.libellaro.app.activation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cheap in-process fence, NOT a verifier. Only a fresh trusted service result
 * may publish admission. Denial permanently revokes the previous generation.
 * This avoids Keystore work at every SQL statement.
 */
internal class ActivationAdmission {
    data class Snapshot(val generation: Long = 0, val allowed: Boolean = false) {
        fun accepts(permit: Long): Boolean = allowed && generation == permit
    }

    private val current = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> = current.asStateFlow()

    @Synchronized
    fun record(allowed: Boolean) {
        val prior = current.value
        current.value = Snapshot(
            generation = if (prior.allowed && !allowed) prior.generation + 1 else prior.generation,
            allowed = allowed,
        )
    }

    fun permit(): Long? = current.value.let { if (it.allowed) it.generation else null }
    fun accepts(permit: Long): Boolean = current.value.accepts(permit)
}
