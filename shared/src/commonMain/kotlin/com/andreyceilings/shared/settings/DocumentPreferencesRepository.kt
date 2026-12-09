package com.andreyceilings.shared.settings

import com.andreyceilings.shared.localization.AppLanguage
import kotlinx.serialization.SerialName
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.estimate.frozenEstimateJson
import com.andreyceilings.shared.estimate.validateFrozenValue
import com.andreyceilings.shared.estimate.EstimateDocumentSection
import com.andreyceilings.shared.money.EstimateCurrency
import com.andreyceilings.shared.money.EstimateMoneyFormat
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import androidx.compose.ui.graphics.toArgb
import com.andreyceilings.shared.theme.PaletteEnvironment

@Serializable
internal enum class PdfLogoAlignment { LEFT, CENTER, RIGHT, BETWEEN }

@Serializable
internal enum class PdfLogoSize { SMALL, MEDIUM, LARGE }

internal enum class PdfAccentMode { PALETTE, CUSTOM, MONOCHROME }

@Serializable
internal enum class PdfBrandingMode { OFF, MINIMAL, FIRM }

internal const val PDF_TERM_MAX_LENGTH = 4000

@Serializable
internal data class PdfTermDefaults(val text: String = "", val enabled: Boolean = true)

@Serializable
internal enum class PdfLanguage {
    @SerialName("ui") INTERFACE,
    @SerialName("uk") UKRAINIAN,
    @SerialName("en") ENGLISH;

    fun resolve(appLanguage: AppLanguage): AppLanguage = when (this) {
        INTERFACE -> appLanguage
        UKRAINIAN -> AppLanguage.UKRAINIAN
        ENGLISH -> AppLanguage.ENGLISH
    }
}

@Serializable
internal data class PdfDefaults(
    val language: PdfLanguage = PdfLanguage.UKRAINIAN,
    val logo: Boolean = true,
    val person: Boolean = true,
    val company: Boolean = true,
    val contacts: Boolean = true,
    val legal: Boolean = false,
    val bank: Boolean = false,
    val signature: Boolean = false,
    val logoAlignment: PdfLogoAlignment = PdfLogoAlignment.BETWEEN,
    val logoSize: PdfLogoSize = PdfLogoSize.MEDIUM,
    val accentRgb: Int = 0x23577d,
    val monochrome: Boolean = false,
    val followPalette: Boolean = true,
    val branding: PdfBrandingMode = PdfBrandingMode.FIRM,
    val terms: Map<EstimateDocumentSection, PdfTermDefaults> = emptyMap(),
) {
    val accentMode: PdfAccentMode get() = when {
        monochrome -> PdfAccentMode.MONOCHROME
        followPalette -> PdfAccentMode.PALETTE
        else -> PdfAccentMode.CUSTOM
    }

    fun withAccentMode(mode: PdfAccentMode) = when (mode) {
        PdfAccentMode.PALETTE -> copy(followPalette = true, monochrome = false)
        PdfAccentMode.CUSTOM -> copy(followPalette = false, monochrome = false)
        PdfAccentMode.MONOCHROME -> copy(monochrome = true)
    }

    /** Use the palette's light accent even while the app uses dark mode. */
    fun resolvedPalette(palette: PaletteEnvironment): PdfDefaults =
        if (accentMode == PdfAccentMode.PALETTE) copy(accentRgb = palette.scheme(darkTheme = false).primary.toArgb() and 0xffffff)
        else this

    fun term(section: EstimateDocumentSection): PdfTermDefaults = terms[section] ?: PdfTermDefaults()

    fun withTerm(section: EstimateDocumentSection, value: PdfTermDefaults): PdfDefaults {
        require(section.editable && value.text.length <= PDF_TERM_MAX_LENGTH)
        return copy(terms = if (value == PdfTermDefaults()) terms - section else terms + (section to value))
    }

    fun validate() {
        require(accentRgb in 0..0xffffff)
        require(terms.all { (section, value) -> section.editable && value.text.length <= PDF_TERM_MAX_LENGTH })
    }
}

internal data class DocumentPreferences(
    val currency: String = EstimateCurrency.DEFAULT,
    val currencyVersion: Long = 0,
    val moneyFormat: EstimateMoneyFormat = EstimateMoneyFormat(),
    val pdf: PdfDefaults = PdfDefaults(),
) {
    fun validate() {
        require(EstimateCurrency.supports(currency) && currencyVersion >= 0)
        pdf.validate()
    }
}

internal class DocumentPreferencesRepository(private val database: PrototypeDatabase) {
    private val queries = database.documentSettingsQueries

    fun load(): DocumentPreferences = queries.selectDocumentPreferences().executeAsOneOrNull()?.let {
        validateFrozenValue {
            DocumentPreferences(it.currency, it.currencyVersion, frozenEstimateJson.decodeFromString(it.moneyFormat),
                frozenEstimateJson.decodeFromString(it.pdfDefaults)).also(DocumentPreferences::validate)
        }
    } ?: DocumentPreferences()

    fun currencyBasis(): Pair<String, Long> = queries.selectCurrencyBasis().executeAsOneOrNull()
        ?.let { it.currency to it.currencyVersion } ?: (EstimateCurrency.DEFAULT to 0L)

    fun saveCurrency(expected: DocumentPreferences, currency: String, format: EstimateMoneyFormat): Boolean =
        database.transactionWithResult {
            database.priceGroupsQueries.claimCatalogWrite()
            val current = load()
            if (current.currencyVersion != expected.currencyVersion || current.currency != expected.currency ||
                current.moneyFormat != expected.moneyFormat) return@transactionWithResult false
            val version = if (current.currency == currency) current.currencyVersion else {
                check(current.currencyVersion < Long.MAX_VALUE)
                current.currencyVersion + 1
            }
            persist(current.copy(currency = currency, currencyVersion = version, moneyFormat = format))
            true
        }

    fun savePdf(expected: PdfDefaults, pdf: PdfDefaults): Boolean = database.transactionWithResult {
        database.priceGroupsQueries.claimCatalogWrite()
        val current = load()
        if (current.pdf != expected) return@transactionWithResult false
        persist(current.copy(pdf = pdf))
        true
    }

    private fun persist(settings: DocumentPreferences) {
        settings.validate()
        queries.setDocumentPreferences(settings.currency, settings.currencyVersion,
            frozenEstimateJson.encodeToString(settings.moneyFormat), frozenEstimateJson.encodeToString(settings.pdf))
    }
}
