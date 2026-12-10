package com.andreyceilings.shared.dashboard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DashboardAdaptiveRowsTest {
    @Test
    fun compactRetainsExistingDefaultRows() {
        assertEquals(
            listOf(
                listOf(DashboardBlock.WORK),
                listOf(DashboardBlock.FINANCE, DashboardBlock.AREA),
                listOf(DashboardBlock.CEILINGS, DashboardBlock.QUOTES),
                listOf(DashboardBlock.OBJECTS, DashboardBlock.CLIENTS),
                listOf(DashboardBlock.RATES),
            ),
            DashboardPreferences.default.rows(),
        )
    }

    @Test
    fun defaultWideLayoutPairsWorkAndRatesWithoutChangingStoredOrder() {
        val preferences = DashboardPreferences.default
        val stored = preferences.encode()
        val rows = preferences.rows(1000)
        assertEquals(3, rows.size)
        assertEquals(listOf(DashboardBlock.WORK, DashboardBlock.RATES), rows.first())
        assertEquals(listOf(DashboardBlock.FINANCE, DashboardBlock.AREA), rows[1])
        assertEquals(listOf(DashboardBlock.CEILINGS, DashboardBlock.QUOTES, DashboardBlock.OBJECTS, DashboardBlock.CLIENTS), rows[2])
        assertEquals(stored, preferences.encode())
        assertEquals(listOf(DashboardBlock.WORK), preferences.rows(899).first())
        assertEquals(listOf(DashboardBlock.WORK, DashboardBlock.RATES), preferences.rows(900).first())
        assertEquals(listOf(DashboardBlock.WORK), preferences.rows(1000, 1.2f).first())
        assertEquals(3, preferences.rows(700).maxOf { it.size })
    }

    @Test
    fun absentRatesDoNotReserveAnEmptyCard() {
        val rows = DashboardPreferences.default.rows(1000, ratesAvailable = false)
        assertEquals(listOf(DashboardBlock.WORK), rows.first())
        assertTrue(DashboardBlock.RATES !in rows.flatten())
    }

    @Test
    fun customizedAdjacentCardsCanPairWithoutChangingOrder() {
        val preferences = DashboardPreferences.default.move(DashboardBlock.RATES, -6)
        assertEquals(listOf(DashboardBlock.WORK, DashboardBlock.RATES), preferences.rows(900).first())
        assertEquals(preferences.order, preferences.rows(900).flatten())
        val reversed = preferences.move(DashboardBlock.RATES, -1)
        assertEquals(listOf(DashboardBlock.RATES, DashboardBlock.WORK), reversed.rows(900).first())
        assertEquals(reversed.order, reversed.rows(900).flatten())
    }

    @Test
    fun narrowAndLargeTextUseSingleCards() {
        val preferences = DashboardPreferences.default
        assertTrue(preferences.rows(319).all { it.size == 1 })
        assertTrue(preferences.rows(1000, 1.5f).all { it.size == 1 })
        assertTrue(preferences.rows(1000, 1.3f).all { it.size <= 3 })
    }

    @Test
    fun allWidthsHonorVisibilityAndCustomOrder() {
        val preferences = DashboardPreferences.default
            .toggle(DashboardBlock.AREA)
            .toggle(DashboardBlock.CLIENTS)
            .move(DashboardBlock.RATES, -5)
            .move(DashboardBlock.WORK, 2)
        val visible = preferences.order.filter(preferences::isVisible)
        for (width in listOf(280, 400, 660, 900, 1120)) {
            val rows = preferences.rows(width)
            assertEquals(visible, rows.flatten())
            assertTrue(rows.all { row -> row.size == 1 ||
                row.all { it.columns == row.first().columns } })
            assertTrue(rows.all { row -> row.first().columns != 0 || row.size <= 2 })
        }
    }
}
