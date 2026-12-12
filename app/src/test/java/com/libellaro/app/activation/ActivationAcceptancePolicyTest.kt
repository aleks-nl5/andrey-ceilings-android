package com.libellaro.app.activation

import com.libellaro.app.BuildConfig
import org.junit.Assert.*
import org.junit.Test

class ActivationAcceptancePolicyTest {
    @Test fun ordinaryBuildDoesNotContainAcceptanceTrust() {
        assertFalse(BuildConfig.ACTIVATION_ACCEPTANCE)
        assertEquals("", BuildConfig.ACTIVATION_TEST_ISSUER_SPKI)
        assertFalse(AndroidActivationRuntime.required)
    }
}
