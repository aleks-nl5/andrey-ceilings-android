package com.andreyceilings.shared.calculator

import app.cash.sqldelight.coroutines.asFlow
import com.andreyceilings.shared.db.PriceGroupRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.livepricing.ActiveCatalogSnapshot
import com.andreyceilings.shared.livepricing.LivePricingReader
import com.andreyceilings.shared.money.EstimateMoneyFormat
import com.andreyceilings.shared.profile.IssuerProfileRepository
import com.andreyceilings.shared.settings.DocumentPreferences
import com.andreyceilings.shared.profile.IssuerProfile
import com.andreyceilings.shared.settings.DocumentPreferencesRepository
import com.andreyceilings.shared.settings.PdfDefaults
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext

internal data class QuickCatalog(val prices: ActiveCatalogSnapshot, val groups: Map<String, String>)

internal sealed interface QuickCatalogState {
    data object Loading : QuickCatalogState
    data object Unavailable : QuickCatalogState
    data class Ready(val catalog: QuickCatalog) : QuickCatalogState
}

/** One in-memory draft per unlocked database session. Catalog reads are SELECT-only. */
class QuickCalculatorStore(private val database: PrototypeDatabase) {
    internal val draft = MutableStateFlow(QuickDraft())
    private val retired = MutableStateFlow(false)
    internal val isRetired: Boolean get() = retired.value

    internal fun edit(change: (QuickDraft) -> QuickDraft) {
        draft.update { if (retired.value) QuickDraft() else change(it) }
    }

    fun retire() {
        retired.value = true
        draft.value = QuickDraft()
    }

    internal suspend fun readCatalog(): QuickCatalog? = withContext(Dispatchers.Default) {
        if (retired.value) return@withContext null
        try {
            database.transactionWithResult {
                QuickCatalog(
                    LivePricingReader(database).readActiveCatalog(),
                    PriceGroupRepository(database).all().associate { it.uuid to it.name },
                )
            }.takeUnless { retired.value }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    /** Read actual settings and price basis in one transaction, never trust UI fallback defaults. */
    private fun verifiedExportPreferences(
        expectedCatalog: ActiveCatalogSnapshot,
        expectedPreferences: QuickCalculatorPreferences,
        expectedMoneyFormat: EstimateMoneyFormat,
    ): DocumentPreferences? {
        if (LivePricingReader(database).readActiveCatalog() != expectedCatalog ||
            QuickCalculatorPreferencesRepository(database).load() != expectedPreferences) return null
        return DocumentPreferencesRepository(database).load().takeIf { it.moneyFormat == expectedMoneyFormat }
    }

    internal suspend fun canExportText(
        expectedCatalog: ActiveCatalogSnapshot,
        expectedPreferences: QuickCalculatorPreferences,
        expectedMoneyFormat: EstimateMoneyFormat,
    ): Boolean = withContext(Dispatchers.Default) {
        if (retired.value) return@withContext false
        try {
            val current = database.transactionWithResult {
                verifiedExportPreferences(expectedCatalog, expectedPreferences, expectedMoneyFormat) != null
            }
            current && !retired.value
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    internal suspend fun preparePdf(
        calculation: QuickCalculation,
        expectedCatalog: ActiveCatalogSnapshot,
        expectedPreferences: QuickCalculatorPreferences,
        expectedMoneyFormat: EstimateMoneyFormat,
    ): QuickPdfSnapshot? = withContext(Dispatchers.Default) {
        if (retired.value) return@withContext null
        try {
            val (preferences, profile) = database.transactionWithResult<Pair<DocumentPreferences, IssuerProfile>?> {
                val verified = verifiedExportPreferences(expectedCatalog, expectedPreferences, expectedMoneyFormat)
                    ?: return@transactionWithResult null
                verified to IssuerProfileRepository(database).current()
            } ?: return@withContext null
            val pdf = preferences.pdf
            val allowed = PdfDefaults(
                language = pdf.language, logo = pdf.logo, person = pdf.person, company = pdf.company, contacts = pdf.contacts,
                logoAlignment = pdf.logoAlignment, logoSize = pdf.logoSize, accentRgb = pdf.accentRgb,
                monochrome = pdf.monochrome, followPalette = pdf.followPalette, branding = pdf.branding,
            )
            QuickPdfSnapshot(calculation.toPdfDocument(profile.quickPdfIssuer(allowed), expectedPreferences.pdfDrawing),
                QuickPdfAppearance(allowed, preferences.moneyFormat)).takeUnless { retired.value }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observeCatalog(): Flow<QuickCatalogState> = retired.flatMapLatest { closed ->
        if (closed) flowOf<QuickCatalogState>(QuickCatalogState.Unavailable)
        else database.livePricingQueries.selectPricingInvalidations().asFlow().transformLatest {
            emit(QuickCatalogState.Loading)
            val catalog = readCatalog()
            if (catalog != null) edit { it.initialize(catalog.prices) }
            emit(if (catalog == null) QuickCatalogState.Unavailable else QuickCatalogState.Ready(catalog))
        }
    }.catch { emit(QuickCatalogState.Unavailable) }.flowOn(Dispatchers.Default)
}
