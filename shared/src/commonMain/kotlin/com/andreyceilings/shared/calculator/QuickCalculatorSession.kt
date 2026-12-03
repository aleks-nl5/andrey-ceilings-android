package com.andreyceilings.shared.calculator

import androidx.compose.runtime.*
import com.andreyceilings.shared.calculation.MeasurementPrecision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/** An immutable result with the exact input basis that was verified. */
internal data class QuickComputed(
    val draft: QuickDraft,
    val precision: MeasurementPrecision,
    val catalog: QuickCatalogState,
    val result: QuickResult,
) {
    fun matches(draft: QuickDraft, precision: MeasurementPrecision, catalog: QuickCatalogState): Boolean =
        this.draft == draft && this.precision == precision && this.catalog == catalog &&
            catalog != QuickCatalogState.Loading
}

/**
 * Session-level presentation state, independent of the lifetime of the tab.
 * No disk persistence, no previous-session data, no additional database writes.
 * State objects are read by the calculator, not by the surrounding host.
 */
class QuickCalculatorSession internal constructor(
    internal val store: QuickCalculatorStore,
    internal val precision: MeasurementPrecision,
    internal val draft: State<QuickDraft>,
    internal val catalog: State<QuickCatalogState>,
    internal val calculation: State<QuickComputed?>,
)

/**
 * Call outside route-specific composition so switching tabs does not restart
 * the SQLDelight observer or calculation. Leaving the database session cancels
 * both collectors. Calculation stays off Main and obsolete work is cancelled.
 */
@Composable
fun rememberQuickCalculatorSession(
    store: QuickCalculatorStore?,
    precision: MeasurementPrecision,
): QuickCalculatorSession? {
    if (store == null) return null
    return key(store) {
        val draft = store.draft.collectAsState()
        val catalog = remember(store) { store.observeCatalog() }
            .collectAsState(QuickCatalogState.Loading)
        val calculation = produceState<QuickComputed?>(null, precision) {
            snapshotFlow { draft.value to catalog.value }.collectLatest { (input, prices) ->
                if (prices == QuickCatalogState.Loading) {
                    value = null
                } else {
                    val snapshot = withContext(Dispatchers.Default) {
                        calculateQuick(input, precision, (prices as? QuickCatalogState.Ready)?.catalog?.prices)
                    }
                    value = QuickComputed(input, precision, prices, snapshot)
                }
            }
        }
        remember(store, precision, draft, catalog, calculation) {
            QuickCalculatorSession(store, precision, draft, catalog, calculation)
        }
    }
}
