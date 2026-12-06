package com.andreyceilings.app.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.shared.db.PriceRepository
import com.andreyceilings.shared.prices.PriceCatalogRead
import com.andreyceilings.shared.prices.PriceCatalogScreen
import com.andreyceilings.shared.prices.PriceCatalogStore
import com.andreyceilings.shared.prices.PriceCatalogTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

/**
 * Android-only platform boundary (insets, secure driver lifecycle and dispatcher).
 * The same KMP catalog/store is used by Windows; no duplicate Android DAO mapping,
 * price validation, identity logic or CRUD rules remain in this screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PriceListScreen(database: CeilingsDatabase?, darkTheme: Boolean, onBack: () -> Unit,
    databaseOpening: Boolean = false, ownsEntry: () -> Boolean = { true },
    onBusy: (Boolean) -> Unit = {}) {
    val store = remember(database) {
        database?.let {
            PriceCatalogStore(PriceRepository(it.database), nowMillis = System::currentTimeMillis)
        }
    }
    val csvFiles = key(database) { rememberAndroidPriceCsvFiles(database?.priceCsv) }
    var retry by remember(store) { mutableIntStateOf(0) }
    val readFlow = remember(store, retry) { store?.observeRead() ?: flowOf<PriceCatalogRead>(PriceCatalogRead.Failed) }
    val read by key(store, retry) { readFlow.collectAsState(initial = PriceCatalogRead.Loading) }
    val ready = read as? PriceCatalogRead.Ready

    PriceCatalogTheme(darkTheme) {
        PriceCatalogScreen(
            items = ready?.items.orEmpty(),
            groups = ready?.groups.orEmpty(),
            rowsReady = ready != null,
            rowsReadFailed = read == PriceCatalogRead.Failed,
            onRetryRows = if (store != null) ({ retry++ }) else null,
            databaseAvailable = store != null,
            databaseOpening = databaseOpening,
            csvStore = database?.priceCsv,
            csvFiles = csvFiles,
            onBack = onBack,
            ownsEntry = ownsEntry,
            onBusy = onBusy,
            // The catalog owns its header and horizontal spacing, like Settings.
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding(),
                bottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding() + 84.dp
            ),
            onSave = { original, draft ->
                withContext(Dispatchers.IO) {
                    checkNotNull(store) { "SQLCipher price repository unavailable" }
                        .saveConfigured(original, draft)
                }
            },
            onQuickPrice = { original, price ->
                withContext(Dispatchers.IO) { checkNotNull(store).quickPrice(original, price) }
            },
            onSaveGroup = { original, draft ->
                withContext(Dispatchers.IO) { checkNotNull(store).saveGroup(original, draft) }
            },
            onDeleteGroup = { group ->
                withContext(Dispatchers.IO) { checkNotNull(store).deleteGroup(group) }
            },
            onDelete = { item ->
                withContext(Dispatchers.IO) {
                    checkNotNull(store) { "SQLCipher price repository unavailable" }.delete(item)
                }
            }
        )
    }
}
