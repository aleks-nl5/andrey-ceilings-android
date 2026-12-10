package com.andreyceilings.app.data.backup

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.*
import org.junit.Test

class AutomaticBackupPublicationGateTest {
    @Test fun restrictionsOrReplacementPreventFinalPublicationAndRotation() {
        val gate = AutomaticBackupPublicationGate()
        val prepared = gate.capture()
        var eligible = true
        assertTrue(gate.canPublish(prepared) { eligible })
        eligible = false
        assertFalse(gate.canPublish(prepared) { eligible })
        gate.invalidate()
        eligible = true
        assertFalse(gate.canPublish(prepared) { eligible })
    }

    @Test fun triggerAdmissionIsIndependentAndOldModeCannotRevive() {
        val gate = AutomaticBackupPublicationGate()
        val periodic = AutomaticBackupTrigger.PERIODIC
        val background = AutomaticBackupTrigger.BACKGROUND
        for (p in listOf(false, true)) for (b in listOf(false, true)) {
            assertEquals(p, periodic.enabled(p, b))
            assertEquals(b, background.enabled(p, b))
        }
        val original = gate.capture()
        val p = gate.captureTrigger(periodic)
        val b = gate.captureTrigger(background)
        gate.invalidateTrigger(background)
        assertFalse(gate.isTriggerCurrent(background, b))
        assertTrue(gate.isTriggerCurrent(periodic, p))
        assertTrue(gate.isCurrent(original))
        assertTrue(gate.isTriggerCurrent(background, gate.captureTrigger(background)))
        gate.invalidateTrigger(periodic)
        assertFalse(gate.isTriggerCurrent(periodic, p))
        gate.invalidate()
        assertFalse(gate.isCurrent(original))
    }

    @Test fun oldProducerCannotBecomeCurrentAfterInvalidation() {
        val gate = AutomaticBackupPublicationGate()
        val old = gate.capture()
        assertTrue(gate.isCurrent(old))
        gate.invalidate()
        val next = gate.capture()
        assertFalse(gate.isCurrent(old))
        assertTrue(gate.isCurrent(next))
    }

    @Test fun cleanupWaitsForPublicationAndInvalidatesQueuedProducer(): Unit = runBlocking {
        val gate = AutomaticBackupPublicationGate()
        val old = gate.capture()
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val cleaned = CompletableDeferred<Unit>()
        val producer = launch {
            gate.mutex.withLock {
                entered.complete(Unit)
                finish.await()
                assertFalse(gate.isCurrent(old))
            }
        }
        entered.await()
        gate.invalidate()
        val cleanup = launch(start = CoroutineStart.UNDISPATCHED) { gate.mutex.withLock { cleaned.complete(Unit) } }
        assertFalse(cleaned.isCompleted)
        finish.complete(Unit)
        producer.join()
        cleanup.join()
        assertTrue(cleaned.isCompleted)
        assertFalse(gate.isCurrent(old))
    }
}
