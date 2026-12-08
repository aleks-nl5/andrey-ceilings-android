package com.andreyceilings.app.data.backup

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.sync.Mutex

/** Process-local coordination of the two WorkManager triggers and explicit cleanup.
 * The epoch invalidates an already-running producer even after disable/re-enable.
 * Do not hold the publication lock during SQLCipher snapshot or password derivation.
 */
internal class AutomaticBackupPublicationGate {
    private val epoch = AtomicLong()
    val mutex = Mutex()
    fun capture(): Long = epoch.get()
    fun invalidate() { epoch.incrementAndGet() }
    fun isCurrent(captured: Long): Boolean = captured == epoch.get()
    fun canPublish(captured: Long, eligible: () -> Boolean): Boolean = isCurrent(captured) && eligible()
}

internal val automaticBackupPublication = AutomaticBackupPublicationGate()
