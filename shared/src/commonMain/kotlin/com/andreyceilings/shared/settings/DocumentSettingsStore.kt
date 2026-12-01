package com.andreyceilings.shared.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import app.cash.sqldelight.coroutines.asFlow
import com.andreyceilings.shared.calculator.LocalQuickCalculatorPreferences
import com.andreyceilings.shared.calculator.QuickCalculatorPreferencesState
import com.andreyceilings.shared.calculator.QuickCalculatorPreferencesRepository
import com.andreyceilings.shared.db.PrototypeDatabase
import com.andreyceilings.shared.estimate.NumberingEditorRepository
import com.andreyceilings.shared.money.LocalBaseEstimateCurrency
import com.andreyceilings.shared.money.LocalEstimateMoneyFormat
import com.andreyceilings.shared.profile.IssuerProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Bound to one unlocked SQLDelight session and the host's guarded physical driver. */
class DocumentSettingsStore(private val database: PrototypeDatabase) {
    internal val drafts = SettingsDraftMemory()
    fun discardDrafts() = drafts.clear()
    internal val calculator = QuickCalculatorPreferencesRepository(database)
    internal val preferences = DocumentPreferencesRepository(database)
    internal val profiles = IssuerProfileRepository(database)
    internal val numbering = NumberingEditorRepository(database)

    internal suspend fun <T> read(operation: () -> T): T =
        withContext(Dispatchers.Default) { database.transactionWithResult { operation() } }

    internal suspend fun <T> write(operation: () -> T): T =
        withContext(Dispatchers.Default) { operation() }

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun calculatorChanges(): Flow<QuickCalculatorPreferencesState> =
        database.calculatorPreferencesQueries.selectCalculatorPreferences().asFlow()
            .transformLatest {
                emit(QuickCalculatorPreferencesState.Loading)
                emit(QuickCalculatorPreferencesState.Ready(read(calculator::load)))
            }.catch { emit(QuickCalculatorPreferencesState.Unavailable) }.flowOn(Dispatchers.Default)

    internal fun preferenceChanges() = database.documentSettingsQueries.selectDocumentPreferences().asFlow()
        .map { read(preferences::load) }.catch { emit(DocumentPreferences()) }
        // Keep listener registration and cancellation off Main as well as SQL reads.
        .flowOn(Dispatchers.Default)
}

@Composable
fun ProvideDocumentMoneySettings(store: DocumentSettingsStore?, content: @Composable () -> Unit) {
    val flow = remember(store) { store?.preferenceChanges() ?: flowOf(DocumentPreferences()) }
    val settings by flow.collectAsState(DocumentPreferences())
    val calculator = key(store) {
        val flow = remember { store?.calculatorChanges() ?: flowOf(QuickCalculatorPreferencesState.Unavailable) }
        flow.collectAsState(QuickCalculatorPreferencesState.Loading).value
    }
    CompositionLocalProvider(LocalQuickCalculatorPreferences provides calculator,
        LocalBaseEstimateCurrency provides settings.currency,
        LocalEstimateMoneyFormat provides settings.moneyFormat, LocalPdfDefaults provides settings.pdf, content = content)
}
