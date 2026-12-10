package com.andreyceilings.app.data.backup

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Process-local coordination of the two WorkManager triggers and explicit cleanup.
 * The epoch invalidates an already-running producer even after disable/re-enable.
 * Do not hold the publication lock during SQLCipher snapshot or password derivation.
 */
internal enum class AutomaticBackupTrigger {
    PERIODIC, BACKGROUND;

    fun enabled(periodic: Boolean, background: Boolean): Boolean = when (this) {
        PERIODIC -> periodic
        BACKGROUND -> background
    }
}

internal class AutomaticBackupPublicationGate {
    private val epoch = AtomicLong()
    private val triggerEpochs = AutomaticBackupTrigger.entries.associateWith { AtomicLong() }
    fun captureTrigger(trigger: AutomaticBackupTrigger): Long = triggerEpochs.getValue(trigger).get()
    fun invalidateTrigger(trigger: AutomaticBackupTrigger) { triggerEpochs.getValue(trigger).incrementAndGet() }
    fun isTriggerCurrent(trigger: AutomaticBackupTrigger, captured: Long): Boolean =
        captured == triggerEpochs.getValue(trigger).get()
    // Capture before resolving legacy WorkManager membership, which can suspend progress on IO.
    fun captureTriggers(): Map<AutomaticBackupTrigger, Long> =
        AutomaticBackupTrigger.entries.associateWith(::captureTrigger)
    val mutex = Mutex()

    /** Invalidate pending producers immediately, then serialize the actual mode change
     * with the last SAF rename. A rename already in progress may finish before disable
     * completes; committed backups are retained when only one mode is disabled. */
    suspend fun <T> serializeTriggerDisable(trigger: AutomaticBackupTrigger, disable: suspend () -> T): T {
        invalidateTrigger(trigger)
        return mutex.withLock { disable() }
    }
    fun capture(): Long = epoch.get()
    fun invalidate() { epoch.incrementAndGet() }
    fun isCurrent(captured: Long): Boolean = captured == epoch.get()
    fun canPublish(captured: Long, eligible: () -> Boolean): Boolean = isCurrent(captured) && eligible()
}

internal val automaticBackupPublication = AutomaticBackupPublicationGate()
