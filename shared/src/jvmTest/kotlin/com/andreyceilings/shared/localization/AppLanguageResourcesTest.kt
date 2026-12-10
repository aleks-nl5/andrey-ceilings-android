package com.andreyceilings.shared.localization

import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.measurement.MeasurementEditProblem
import com.andreyceilings.shared.measurement.quoteSaveFailureResource
import com.andreyceilings.shared.measurement.quoteSaveProblemResource
import com.andreyceilings.shared.livepricing.QuoteSaveProblem
import com.andreyceilings.shared.estimate.IndividualEstimateSaveFailure.Reason
import com.andreyceilings.shared.measurement.ElementQuantity
import com.andreyceilings.shared.measurement.quantityDescriptionResource
import com.andreyceilings.shared.measurement.measurementWallRelationResource
import com.andreyceilings.shared.settings.precisionLabelResource
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.app_name
import com.andreyceilings.shared.resources.client_project_count
import com.andreyceilings.shared.resources.navigate_action
import com.andreyceilings.shared.resources.price_csv_import
import com.andreyceilings.shared.resources.price_csv_count
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.DensityQualifier
import org.jetbrains.compose.resources.InternalResourceApi
import org.jetbrains.compose.resources.LanguageQualifier
import org.jetbrains.compose.resources.RegionQualifier
import org.jetbrains.compose.resources.ResourceEnvironment
import org.jetbrains.compose.resources.ScriptQualifier
import org.jetbrains.compose.resources.ThemeQualifier
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import java.util.Locale
import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals

class AppLanguageResourcesTest {
    @OptIn(InternalResourceApi::class)
    @Test
    fun quoteSaveFailureDetailsFollowSelectedLanguage() = runBlocking {
        val uk = appLanguageResourceEnvironment(AppLanguage.UKRAINIAN, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val en = appLanguageResourceEnvironment(AppLanguage.ENGLISH, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val cases = listOf(
            Triple(Reason.STALE_SOURCE, "Замір або прайс змінився. Перевірте оновлений розрахунок.",
                "The measurement or price list has changed. Check the updated calculation."),
            Triple(Reason.STALE_CATALOG, "Замір або прайс змінився. Перевірте оновлений розрахунок.",
                "The measurement or price list has changed. Check the updated calculation."),
            Triple(Reason.STALE_REVISION, "Версію або статус уже змінено. Відкрийте новий розрахунок із поточної версії.",
                "The revision or status has changed. Open a new calculation from the current revision."),
            Triple(Reason.STALE_STATUS, "Версію або статус уже змінено. Відкрийте новий розрахунок із поточної версії.",
                "The revision or status has changed. Open a new calculation from the current revision."),
            Triple(Reason.VERSION_EXHAUSTED, "Ліміт версій вичерпано.", "The revision limit has been reached."),
            Triple(Reason.NUMBER_POLICY, "Не вдалося застосувати формат номера кошторису.",
                "Could not apply the estimate numbering format."),
            Triple(Reason.NUMBER_COLLISION, "Не вдалося зарезервувати унікальний номер кошторису.",
                "Could not reserve a unique estimate number."),
            Triple(Reason.SEQUENCE_EXHAUSTED, "Вичерпано річний лічильник номерів кошторисів.",
                "The annual estimate number counter is exhausted.")
        )
        for ((reason, ukrainian, english) in cases) {
            val label = requireNotNull(quoteSaveFailureResource(reason))
            assertEquals(ukrainian, getString(uk, label))
            assertEquals(english, getString(en, label))
        }
        assertEquals(null, quoteSaveFailureResource(null))
        val unavailable = quoteSaveProblemResource(QuoteSaveProblem.Rejected(Reason.UNAVAILABLE))
        val uncertain = quoteSaveProblemResource(QuoteSaveProblem.Uncertain)
        assertEquals("Дані кошторису або захищена база недоступні. Перевірте актуальну версію й повторіть.", getString(uk, unavailable))
        assertEquals("The estimate data or protected database is unavailable. Check the current revision and try again.", getString(en, unavailable))
        assertEquals("Не вдалося підтвердити збереження. Повторіть ту саму дію або перевірте список кошторисів.", getString(uk, uncertain))
        assertEquals("Could not confirm the save. Retry the same action or check the estimate list.", getString(en, uncertain))
    }

    @OptIn(InternalResourceApi::class)
    @Test
    fun generatedAccessorsLoadDefaultAndUseUkrainianPluralRules() = runBlocking {
        val processLocale = Locale.getDefault()
        val env = appLanguageResourceEnvironment(
            AppLanguagePreference.System.effectiveLanguage("ja-JP"),
            ThemeQualifier.LIGHT,
            DensityQualifier.MDPI
        )
        assertEquals("Libellaro", getString(env, Res.string.app_name))
        assertEquals("Перейти: Об’єкти", getString(env, Res.string.navigate_action, "Об’єкти"))
        for ((quantity, expected) in mapOf(
            0 to "0 об’єктів", 1 to "1 об’єкт", 2 to "2 об’єкти", 4 to "4 об’єкти",
            5 to "5 об’єктів", 11 to "11 об’єктів", 14 to "14 об’єктів",
            21 to "21 об’єкт", 22 to "22 об’єкти", 25 to "25 об’єктів"
        )) {
            assertEquals(expected, getPluralString(env, Res.plurals.client_project_count, quantity, quantity))
        }
        assertEquals(processLocale, Locale.getDefault())
    }

    @Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
    @OptIn(InternalResourceApi::class)
    @Test
    fun priceCsvResourcesLoadBothLanguageVariants() = runBlocking {
        val uk = appLanguageResourceEnvironment(AppLanguage.UKRAINIAN, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val en = ResourceEnvironment(LanguageQualifier("en"), ScriptQualifier(""), RegionQualifier(""),
            ThemeQualifier.DARK, DensityQualifier.MDPI)
        assertEquals("Імпортувати CSV", getString(uk, Res.string.price_csv_import))
        assertEquals("Import CSV", getString(en, Res.string.price_csv_import))
        assertEquals("Updated · 5", getString(en, Res.string.price_csv_count, "Updated", 5))
    }

    @OptIn(InternalResourceApi::class)
    @Test
    fun measurementFeedbackPrecisionAndFormulaResourcesFollowLanguage() = runBlocking {
        val uk = appLanguageResourceEnvironment(AppLanguage.UKRAINIAN, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val en = appLanguageResourceEnvironment(AppLanguage.ENGLISH, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val ukPrecision = listOf("10 см", "1 см", "5 мм", "1 мм")
        val enPrecision = listOf("10 cm", "1 cm", "5 mm", "1 mm")
        for ((index, precision) in MeasurementPrecision.entries.withIndex()) {
            assertEquals(ukPrecision[index], getString(uk, precisionLabelResource(precision)))
            assertEquals(enPrecision[index], getString(en, precisionLabelResource(precision)))
        }
        for ((side, formula) in mapOf(2 to "CD = A − C.", 3 to "DE = B − D.", 5 to "FA = B.")) {
            val resource = requireNotNull(measurementWallRelationResource(side))
            assertEquals(true, getString(uk, resource).startsWith(formula + " Змініть"))
            assertEquals(true, getString(en, resource).startsWith(formula + " Change"))
        }
        assertEquals(null, measurementWallRelationResource(0))
        assertEquals("The record is unavailable. Your draft is still open.",
            getString(en, MeasurementEditProblem.RELOAD_UNAVAILABLE.label))
    }

    @OptIn(InternalResourceApi::class)
    @Test
    fun workspaceQuantityDescriptionsUseTheSelectedLanguage() = runBlocking {
        val uk = appLanguageResourceEnvironment(AppLanguage.UKRAINIAN, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val en = appLanguageResourceEnvironment(AppLanguage.ENGLISH, ThemeQualifier.LIGHT, DensityQualifier.MDPI)
        val cases = listOf(
            Triple(ElementQuantity.Unknown, "Потрібно уточнити", "Needs clarification"),
            Triple(ElementQuantity.CeilingArea, "За площею стелі", "By ceiling area"),
            Triple(ElementQuantity.CeilingPerimeter, "За периметром стелі", "By ceiling perimeter")
        )
        for ((quantity, ukrainian, english) in cases) {
            val label = requireNotNull(quantityDescriptionResource(quantity))
            assertEquals(ukrainian, getString(uk, label))
            assertEquals(english, getString(en, label))
        }
        assertEquals(null, quantityDescriptionResource(ElementQuantity.Exact(1250)))
        assertEquals(null, quantityDescriptionResource(ElementQuantity.Range(1000, 2000)))
    }

    @Test
    fun desktopPreferencesRoundTripAndKeepUnrelatedKeys() {
        val node = Preferences.userRoot().node("stelapro-localization-test-${UUID.randomUUID()}")
        try {
            node.put("theme_mode", "DARK")
            val explicit = AppLanguagePreference.Explicit(AppLanguage.UKRAINIAN)
            AppLanguageState(DesktopAppLanguageStorage(node)).select(explicit)
            node.flush()
            val reopened = Preferences.userRoot().node(node.absolutePath())
            assertEquals(explicit, AppLanguageState(DesktopAppLanguageStorage(reopened)).preference)
            assertEquals("DARK", reopened.get("theme_mode", null))
        } finally {
            node.removeNode()
        }
    }
}
