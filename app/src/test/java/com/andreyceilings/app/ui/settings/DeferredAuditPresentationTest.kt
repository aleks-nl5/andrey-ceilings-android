package com.andreyceilings.app.ui.settings

import com.andreyceilings.app.R
import com.andreyceilings.shared.db.DeferredAuditPhase
import com.andreyceilings.shared.db.DeferredAuditStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DeferredAuditPresentationTest {
    @Test fun manualAuditKeepsOneLabelAcrossSlicesAndStartupCompletion() {
        for (phase in listOf(DeferredAuditPhase.COMPLETE, DeferredAuditPhase.RUNNING, DeferredAuditPhase.PENDING)) {
            assertEquals(R.string.deferred_audit_running, deferredAuditPhaseLabel(DeferredAuditStatus(phase), true))
        }
        assertEquals(R.string.deferred_audit_complete,
            deferredAuditPhaseLabel(DeferredAuditStatus(DeferredAuditPhase.COMPLETE), false))
    }

    @Test fun automaticSlicesShareOneHonestIncompleteLabel() {
        for (phase in listOf(DeferredAuditPhase.PENDING, DeferredAuditPhase.RUNNING)) {
            assertEquals(R.string.deferred_audit_incomplete, deferredAuditPhaseLabel(DeferredAuditStatus(phase), false))
        }
    }

    @Test fun terminalFailureAndPauseAreNeverHiddenByManualProgress() {
        val expected = mapOf(
            DeferredAuditPhase.PAUSED to R.string.deferred_audit_paused,
            DeferredAuditPhase.DAMAGED to R.string.deferred_audit_damaged,
            DeferredAuditPhase.UNRESOLVED to R.string.deferred_audit_unresolved,
            DeferredAuditPhase.UNAVAILABLE to R.string.deferred_audit_unavailable,
        )
        for ((phase, label) in expected) {
            for (manual in listOf(false, true)) {
                assertEquals(label, deferredAuditPhaseLabel(DeferredAuditStatus(phase), manual))
            }
        }
    }
}
