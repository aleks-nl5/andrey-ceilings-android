package com.andreyceilings.shared.prices

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PriceCatalogRulesTest {
    private val catalog = listOf(
        PriceCatalogItem(1, "canvas.pvc_matte", "ПВХ полотно матове", "Полотна", "м²", 290.0),
        PriceCatalogItem(2, "profile.alu", "Алюмінієвий профіль", "Профілі", "м.п.", 130.0),
        PriceCatalogItem(3, "light.spot", "Точковий світильник", "Освітлення", "шт.", 220.0)
    )

    @Test fun salePriceIsTheOnlyRequiredFinancialField() {
        val group = PriceCatalogGroup("canvas", "Полотна", 1, "м²", QuantityMode.CEILING_AREA, PlacementKind.NONE)
        assertNull(ConfiguredPriceDraft("Полотно", group.uuid, "м²", "290,50", QuantityMode.CEILING_AREA)
            .validationProblem(listOf(group)))
        assertEquals(290.5, PriceCatalogRules.parseSalePrice("290,50"))
        assertEquals(290.5, PriceCatalogRules.parseSalePrice("290.50"))
        assertEquals(0.0, PriceCatalogRules.parseSalePrice("0"))
        for (text in listOf(".5", ",5", "0.5", "0,50"))
            assertEquals(0.5, PriceCatalogRules.parseSalePrice(text))
        assertEquals(0.07, PriceCatalogRules.parseSalePrice(".07"))
    }

    @Test fun rejectInvalidSalePriceWithoutSilentRounding() {
        listOf("", " ", ".", ",", "0.", "0,", ".007", ",007", "..5", "1..2", ".,5", "-10", "10,999", "NaN", "Infinity", "1e6",
            "1000000000", "50abc", "1.2.3").forEach { value ->
            assertNull(PriceCatalogRules.parseSalePrice(value), "Invalid price: $value")
        }
    }

    @Test fun requiredTextFieldsHaveTypedValidation() {
        val group = PriceCatalogGroup("canvas", "Полотна", 1, "м²", QuantityMode.CEILING_AREA, PlacementKind.NONE)
        val groups = listOf(group)
        val valid = ConfiguredPriceDraft("Полотно", group.uuid, "м²", "290", QuantityMode.CEILING_AREA)
        assertNull(valid.validationProblem(groups))
        assertEquals(CatalogValidation.ITEM_TITLE, valid.copy(title = "").validationProblem(groups))
        assertEquals(CatalogValidation.GROUP, valid.copy(groupUuid = "").validationProblem(groups))
        assertEquals(CatalogValidation.GROUP_DELETED, valid.validationProblem(emptyList()))
        assertEquals(CatalogValidation.UNIT, valid.copy(unit = "").validationProblem(groups))
        assertEquals(CatalogValidation.AMOUNT, valid.copy(salePriceText = "").validationProblem(groups))
    }

    @Test fun filterByCategoryTitleAndStableCode() {
        assertEquals(3, PriceCatalogRules.filter(catalog, "", null).size)
        assertEquals(listOf(1L), PriceCatalogRules.filter(catalog, "пВх", null).map { it.id })
        assertEquals(listOf(1L), PriceCatalogRules.filter(catalog, "CANVAS.PVC", null).map { it.id })
        assertEquals(listOf(3L), PriceCatalogRules.filter(catalog, "", "Освітлення").map { it.id })
        assertTrue(PriceCatalogRules.filter(catalog, "профіль", "Полотна").isEmpty())
    }

    @Test fun normalizedCategorySelectionMatchesPreservedV5Display() {
        val legacy = catalog.last().copy(category = " ОСВІТЛЕННЯ ")
        val option = PriceCatalogRules.categories(listOf(legacy)).single()
        assertEquals(listOf(legacy), PriceCatalogRules.filter(listOf(legacy), " ТОЧКОВИЙ СВІТИЛЬНИК ", option))
        assertEquals(listOf(legacy), PriceCatalogRules.filter(listOf(legacy), "", "освітлення"))
        assertEquals(" ОСВІТЛЕННЯ ", legacy.category)
    }


    @Test fun legacyCategoryHelperDoesNotRestoreDeletedStandardCategories() {
        val entries = catalog + PriceCatalogItem(
            4, "custom.4", "Тестова послуга", "Особливі роботи", "шт.", 75.0
        )
        val options = PriceCatalogRules.categoryOptions(entries)
        assertEquals(PriceCatalogRules.categories(entries), options)
        assertTrue("Додаткові роботи" !in options)
        assertTrue("Особливі роботи" in options)
        assertEquals(options.size, options.distinct().size)
        // Merely reading the dropdown must not change a category or a price.
        assertEquals("Особливі роботи", entries.last().category)
        assertEquals(75.0, entries.last().price)
    }

    @Test fun unitDropdownIncludesStandardAndPersistedCustomUnits() {
        val units = PriceCatalogRules.unitOptions(catalog + PriceCatalogItem(
            4, "custom.4", "Послуга за годину", "Роботи", "год.", 180.0
        ))
        assertEquals(PriceCatalogRules.standardUnits, units.take(PriceCatalogRules.standardUnits.size))
        assertTrue("год." in units)
        assertEquals(units.size, units.distinct().size)
    }

    @Test fun closingUnchangedEditorNeedsNoConfirmation() {
        val original = catalog.first()
        assertEquals(false, PriceCatalogRules.hasUnsavedEdits(
            original, false, original.title, original.category, original.unit, "290,00"
        ))
        // Format-only edits preserve the same monetary amount.
        assertEquals(false, PriceCatalogRules.hasUnsavedEdits(
            original, true, original.title, original.category, original.unit, "290"
        ))
        // Focus/selection is not a change to the TextFieldValue.text.
        assertEquals(false, PriceCatalogRules.hasUnsavedEdits(
            null, false, "", "Додаткові роботи", "шт.", ""
        ))
    }

    @Test fun editsToPriceNameCategoryOrUnitRequireDiscardConfirmation() {
        val initial = catalog.first()
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            initial, true, initial.title, initial.category, initial.unit, "310,00"
        ))
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            initial, true, initial.title, initial.category, initial.unit, "не число"
        ))
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            initial, false, "Нова назва", initial.category, initial.unit, "290,00"
        ))
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            initial, false, initial.title, "Профілі", initial.unit, "290,00"
        ))
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            initial, false, initial.title, initial.category, "шт.", "290,00"
        ))
        assertEquals(false, PriceCatalogRules.hasUnsavedEdits(
            initial, true, "Нова назва", "Профілі", "шт.", "290,00"
        ))
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            null, false, "", "Полотна", "шт.", ""
        ))
        assertEquals(true, PriceCatalogRules.hasUnsavedEdits(
            null, false, "", "Додаткові роботи", "шт.", "0"
        ))
    }

    @Test fun categoryNamesAndDisplayDoNotChangePrices() {
        assertEquals(listOf("Освітлення", "Полотна", "Профілі"),
            PriceCatalogRules.categories(catalog))
        assertEquals("290,00", PriceCatalogRules.formatSalePrice(catalog.first().price))
        assertEquals("—", PriceCatalogRules.formatSalePrice(Double.NaN))
    }
}
