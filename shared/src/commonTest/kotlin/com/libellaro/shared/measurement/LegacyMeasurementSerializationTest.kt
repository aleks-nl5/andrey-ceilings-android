package com.libellaro.shared.measurement

import com.libellaro.shared.livepricing.pricingJson
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals

class LegacyMeasurementSerializationTest {
    @Test
    fun areaShapeRetainsTheSavedEditorDiscriminator() {
        val saved = """{"type":"com.andreyceilings.shared.measurement.AreaShape.Circle","center":{"xMm":100,"yMm":200},"radiusMm":300}"""
        val shape: AreaShape = AreaShape.Circle(PointPositionMm(100, 200), 300)

        assertEquals(shape, mountingCodec.decodeFromString<AreaShape>(saved))
        assertEquals(saved, mountingCodec.encodeToString(shape))
    }

    @Test
    fun frozenPricingInputsRetainTheOriginalDiscriminators() {
        val quantity = """{"type":"com.andreyceilings.shared.measurement.ElementQuantity.Exact","milli":6000}"""
        val source = """{"type":"com.andreyceilings.shared.measurement.ElementSource.Wish"}"""

        assertEquals(ElementQuantity.Exact(6000), pricingJson.decodeFromString<ElementQuantity>(quantity))
        assertEquals(quantity, pricingJson.encodeToString<ElementQuantity>(ElementQuantity.Exact(6000)))
        assertEquals(ElementSource.Wish, pricingJson.decodeFromString<ElementSource>(source))
        assertEquals(source, pricingJson.encodeToString<ElementSource>(ElementSource.Wish))
    }
}
