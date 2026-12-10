package com.andreyceilings.app.data.backup

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex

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
    val mutex = Mutex()
    fun capture(): Long = epoch.get()
    fun invalidate() { epoch.incrementAndGet() }
    fun isCurrent(captured: Long): Boolean = captured == epoch.get()
    fun canPublish(captured: Long, eligible: () -> Boolean): Boolean = isCurrent(captured) && eligible()
}

internal val automaticBackupPublication = AutomaticBackupPublicationGate()
