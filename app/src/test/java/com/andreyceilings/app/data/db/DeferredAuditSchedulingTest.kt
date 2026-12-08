package com.andreyceilings.app.data.db

import com.andreyceilings.shared.db.DeferredAuditPhase
import com.andreyceilings.shared.db.DeferredAuditStatus
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.andreyceilings.app.data.security.requiresRawRestore

class DeferredAuditSchedulingTest {
    @Test fun firstBlockedEmissionAcceleratesAndRestrictedRecoveryStaysExplicit() {
        assertTrue(shouldAccelerateDeferredAudit(true, DeferredAuditStatus()))
        assertFalse(shouldAccelerateDeferredAudit(false, DeferredAuditStatus()))
        assertFalse(shouldAccelerateDeferredAudit(true, DeferredAuditStatus(DeferredAuditPhase.COMPLETE)))
        for (phase in listOf(DeferredAuditPhase.DAMAGED, DeferredAuditPhase.UNRESOLVED, DeferredAuditPhase.UNAVAILABLE)) {
            val restricted = DeferredAuditStatus(phase, restricted = true)
            assertTrue(requiresRawRestore(restricted))
            assertFalse(shouldAccelerateDeferredAudit(true, restricted))
        }
        assertFalse(requiresRawRestore(DeferredAuditStatus()))
        assertFalse(requiresRawRestore(DeferredAuditStatus(DeferredAuditPhase.UNAVAILABLE)))
    }

    @Test fun schedulesOneContinuationAndUsesLastSuccessfulCompletionForCadence() {
        val completed = DeferredAuditStatus(DeferredAuditPhase.COMPLETE, lastSuccess = 20_000)
        assertEquals(7 * 24 * 60 * 60 * 1000L - 1000, deferredAuditContinuation(completed, 21_000))
        assertEquals(0L, deferredAuditContinuation(completed, Long.MAX_VALUE))
        assertEquals(1_000L, deferredAuditContinuation(DeferredAuditStatus(), 21_000))
        assertEquals(30_000L, deferredAuditContinuation(DeferredAuditStatus(DeferredAuditPhase.PAUSED), 21_000))
        assertNull(deferredAuditContinuation(DeferredAuditStatus(DeferredAuditPhase.DAMAGED, restricted = true), 21_000))
        assertEquals(30 * 60 * 1000L, deferredAuditContinuation(DeferredAuditStatus(DeferredAuditPhase.UNAVAILABLE, restricted = true), 21_000))
    }
}
