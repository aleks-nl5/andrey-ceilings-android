package com.libellaro.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedFoundationTest {
    @Test
    fun sharedModuleHasExpectedIdentity() {
        assertEquals("com.libellaro.shared", SharedModuleIdentity.packageName)
    }
}
