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
    fun wideLayoutUsesUsefulCardWidthsWithoutReordering() {
        val preferences = DashboardPreferences.default
        val rows = preferences.rows(1000)
        assertEquals(4, rows.size)
        assertEquals(listOf(DashboardBlock.WORK), rows.first())
        assertEquals(listOf(DashboardBlock.FINANCE, DashboardBlock.AREA), rows[1])
        assertEquals(listOf(DashboardBlock.CEILINGS, DashboardBlock.QUOTES, DashboardBlock.OBJECTS, DashboardBlock.CLIENTS), rows[2])
        assertEquals(listOf(DashboardBlock.RATES), rows.last())
        assertEquals(preferences.order, rows.flatten())
        assertEquals(3, preferences.rows(700).maxOf { it.size })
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
            assertTrue(rows.all { it.size == 1 || it.none { block ->
                block == DashboardBlock.WORK || block == DashboardBlock.RATES
            } })
        }
    }
}
