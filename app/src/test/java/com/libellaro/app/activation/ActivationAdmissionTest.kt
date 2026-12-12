package com.libellaro.app.activation

import org.junit.Assert.*
import org.junit.Test

class ActivationAdmissionTest {
    @Test fun noInitialPermitAndRevocationCannotReopenOldHandle() {
        val admission = ActivationAdmission()
        assertNull(admission.permit())
        assertFalse(admission.accepts(0))
        admission.record(true)
        val first = checkNotNull(admission.permit())
        assertTrue(admission.accepts(first))
        admission.record(true)
        assertEquals(first, admission.permit())
        admission.record(false)
        assertNull(admission.permit())
        assertFalse(admission.accepts(first))
        val denied = admission.state.value
        admission.record(false)
        assertEquals(denied, admission.state.value)
        admission.record(true)
        val second = checkNotNull(admission.permit())
        assertNotEquals(first, second)
        assertFalse(admission.accepts(first))
        assertTrue(admission.accepts(second))
        admission.record(false)
        assertFalse(admission.accepts(second))
    }

    @Test fun skippedUiEmissionsCannotHideRevokedGeneration() {
        val admission = ActivationAdmission()
        admission.record(true)
        val old = checkNotNull(admission.permit())
        admission.record(false)
        admission.record(true)
        assertTrue(admission.state.value.allowed)
        assertFalse(admission.state.value.accepts(old))
    }
}
