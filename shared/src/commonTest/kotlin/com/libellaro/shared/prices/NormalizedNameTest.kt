package com.libellaro.shared.prices

import kotlin.test.*

class NormalizedNameTest {
    @Test fun exactUnicodeContract() {
        com.libellaro.shared.db.PriceNameUniquenessProof.normalization()
    }
}
