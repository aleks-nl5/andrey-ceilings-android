package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.livepricing.QuoteAmounts
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.localization.RegionalFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QuotePresentationTest {
    @Test fun percentLabelHasExactlyOneSignAndRegionalDecimal() {
        for (region in listOf(RegionalFormat.forTag("uk-UA"), RegionalFormat.forTag("en-US"))) {
            assertEquals("0%", quotePercentLabel(0, region))
            assertEquals("10%", quotePercentLabel(1000, region))
            assertEquals("6${region.decimalSeparator}6%", quotePercentLabel(660, region))
            assertEquals("6${region.decimalSeparator}67%", quotePercentLabel(667, region))
            assertEquals("100%", quotePercentLabel(10000, region))
        }
    }

    @Test fun savedDiscountVisibilityDistinguishesZeroAndNonzeroModes() {
        assertFalse(quoteDiscountVisible(QuoteAmounts(100, 0, 0, 100)))
        assertFalse(quoteDiscountVisible(QuoteAmounts(100, 0, 0, 100, QuoteDiscountMode.FIXED)))
        assertTrue(quoteDiscountVisible(QuoteAmounts(100, 0, 1, 99, QuoteDiscountMode.FIXED)))
        assertTrue(quoteDiscountVisible(QuoteAmounts(100, 100, 1, 99)))
        assertTrue(quoteDiscountVisible(QuoteAmounts(1, 1, 0, 1)))
    }
}
