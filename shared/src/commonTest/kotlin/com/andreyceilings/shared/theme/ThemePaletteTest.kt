package com.andreyceilings.shared.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.*

class ThemePaletteTest {
    @Test fun preferenceAndUnavailableDynamicFallback() {
        assertEquals(ThemePalette.LIBELLARO, ThemePalette.fromPreference(null))
        assertEquals(ThemePalette.LIBELLARO, ThemePalette.fromPreference("unknown"))
        ThemePalette.entries.forEach { assertEquals(it, ThemePalette.fromPreference(it.name)) }
        for (dark in listOf(false, true)) {
            val environment = PaletteEnvironment(ThemePalette.DYNAMIC, dark)
            assertFalse(environment.dynamicAvailable)
            assertEquals(ceilingsColorScheme(dark), environment.scheme())
            assertEquals(ceilingsColorScheme(dark), fixedPaletteScheme(ThemePalette.LIBELLARO, dark))
        }
    }

    @Test fun fixedSchemesUseReadableForegroundsAndDistinctAccents() {
        for (dark in listOf(false, true)) {
            val schemes = ThemePalette.entries.filter { it != ThemePalette.DYNAMIC }.map { fixedPaletteScheme(it, dark) }
            assertEquals(schemes.size, schemes.map { it.primary }.distinct().size)
            for (s in schemes.drop(1)) {
                for ((bg, fg) in listOf(s.primary to s.onPrimary, s.primaryContainer to s.onPrimaryContainer,
                    s.secondary to s.onSecondary, s.tertiary to s.onTertiary,
                    s.background to s.onBackground, s.surface to s.onSurface,
                    s.surfaceVariant to s.onSurfaceVariant)) {
                    assertTrue(contrast(bg, fg) >= 4.5f, "Insufficient contrast: $bg / $fg")
                }
            }
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
}
