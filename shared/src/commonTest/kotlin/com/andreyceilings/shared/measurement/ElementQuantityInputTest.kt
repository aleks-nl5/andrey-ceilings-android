package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.prices.QuantityMode
import kotlin.test.*

class ElementQuantityInputTest {
    @Test fun exactIntegerMilliRoundTripAndBothSeparators() {
        for ((text, expected) in listOf(".5" to 500L, ",5" to 500L, ".007" to 7L, ",007" to 7L, "2.5" to 2500L, "2,5" to 2500L, "0,125" to 125L,
            "6" to 6000L, "9000000000000" to ElementQuantityRules.MAX_MILLI, "0002,500" to 2500L)) {
            assertEquals(expected, parseElementMilli(text, "м.п."))
            assertEquals(expected, parseElementMilli(formatElementMilli(expected), "м.п."))
        }
        for (value in listOf(1L, 125L, 1000L, 2500L, 9_000_000_000_000_000L))
            assertEquals(value, parseElementMilli(formatElementMilli(value), "власна одиниця"))
        assertEquals("2,5", formatElementMilli(2500))
    }
    @Test fun invalidAndIntermediateInputNeverRounds() {
        for (text in listOf("", "0", "-1", "+1", "NaN", "1e3", "1,0001", "1.2,3", "2,", "2.",
            "9000000000000,001", "9223372036854775808", "9999999999999999999999999999", "1 000"))
            assertNull(parseElementMilli(text, "м.п."), text)
        assertNull(parseElementMilli("2,5", "шт."))
        assertNull(parseElementMilli(".5", "шт."))
        assertNull(parseElementMilli(".007", "шт."))
        assertEquals(6000L, parseElementMilli("6,000", "шт."))
        for (text in listOf("2,", "2.")) assertNull(parseElementMilli(text, "м.п."))
        assertNull(parseElementMilli("1", null))
    }

    @Test fun parsedQuantitiesKeepCanonicalUnitAndModeContracts() {
        val quantity = ElementQuantity.Exact(assertNotNull(parseElementMilli("2,5", "м.п.")))
        ElementQuantityRules.validate(quantity, "м.п.", QuantityMode.ENTERED_LENGTH)
        assertFailsWith<MeasurementElementFailure.InvalidQuantity> {
            ElementQuantityRules.validate(quantity, "шт.", QuantityMode.MANUAL)
        }
        for ((low, high) in listOf(4000L to 4000L, 6000L to 4000L, 0L to 6000L)) {
            assertFailsWith<MeasurementElementFailure.InvalidQuantity> {
                ElementQuantityRules.validate(ElementQuantity.Range(low, high), "шт.")
            }
        }
        assertEquals(ElementQuantity.Unknown, QuantityMode.MANUAL.workspaceQuantity())
        assertEquals(ElementQuantity.Unknown, QuantityMode.ENTERED_LENGTH.workspaceQuantity())
        assertEquals(ElementQuantity.CeilingArea, QuantityMode.CEILING_AREA.workspaceQuantity())
        assertEquals(ElementQuantity.CeilingPerimeter, QuantityMode.CEILING_PERIMETER.workspaceQuantity())
        assertFailsWith<MeasurementElementFailure.InvalidQuantity> {
            ElementQuantityRules.validate(QuantityMode.CEILING_AREA.workspaceQuantity(), "шт.", QuantityMode.CEILING_AREA)
        }
    }
}
