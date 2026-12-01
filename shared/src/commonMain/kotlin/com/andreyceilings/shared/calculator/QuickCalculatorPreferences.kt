package com.andreyceilings.shared.calculator

import androidx.compose.runtime.staticCompositionLocalOf
import com.andreyceilings.shared.db.PrototypeDatabase

internal data class QuickCalculatorPreferences(
    val screenDrawing: Boolean = true,
    val pdfDrawing: Boolean = true,
    val detailedText: Boolean = true,
)

internal val LocalQuickCalculatorPreferences = staticCompositionLocalOf { QuickCalculatorPreferences() }

internal class QuickCalculatorPreferencesRepository(private val database: PrototypeDatabase) {
    private val queries = database.calculatorPreferencesQueries

    fun load(): QuickCalculatorPreferences = queries.selectCalculatorPreferences().executeAsOneOrNull()?.let {
        QuickCalculatorPreferences(switch(it.screenDrawing), switch(it.pdfDrawing), switch(it.detailedText))
    } ?: QuickCalculatorPreferences()

    fun save(expected: QuickCalculatorPreferences, value: QuickCalculatorPreferences): Boolean = database.transactionWithResult {
        // Acquire a database writer claim before checking the saved settings.
        queries.claimCalculatorPreferencesWrite()
        if (load() != expected) return@transactionWithResult false
        queries.setCalculatorPreferences(value.screenDrawing.flag(), value.pdfDrawing.flag(), value.detailedText.flag())
        true
    }

    private fun switch(value: Long): Boolean {
        check(value == 0L || value == 1L)
        return value == 1L
    }

    private fun Boolean.flag(): Long = if (this) 1L else 0L
}
