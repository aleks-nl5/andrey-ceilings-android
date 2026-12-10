package com.andreyceilings.shared.estimate

import com.andreyceilings.shared.livepricing.QuoteAmounts
import com.andreyceilings.shared.livepricing.QuoteDiscountMode
import com.andreyceilings.shared.livepricing.formatDiscountPercent
import com.andreyceilings.shared.localization.RegionalFormat

/** UI only: pass the entire percent label as a resource argument. CMP resource
 * substitution must not interpret a literal doubled percent as an escape. */
internal fun quotePercentLabel(basisPoints: Int, region: RegionalFormat): String =
    region.decimal(formatDiscountPercent(basisPoints)) + "%"

/** Keep a nonzero configured percent even when a tiny subtotal rounds to zero. */
internal fun quoteDiscountVisible(amounts: QuoteAmounts): Boolean =
    amounts.discountCents > 0 ||
        amounts.discountMode == QuoteDiscountMode.PERCENT && amounts.discountBasisPoints > 0
