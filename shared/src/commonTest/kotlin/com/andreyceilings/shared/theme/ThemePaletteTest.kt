package com.andreyceilings.shared.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.*
import kotlin.math.abs
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme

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

    @Test fun allFixedPalettesRetainVisibleCardHierarchy() {
        for (dark in listOf(false, true)) {
            ThemePalette.entries.filter { it != ThemePalette.DYNAMIC }.forEach { palette ->
                assertCardHierarchy(fixedPaletteScheme(palette, dark))
            }
        }
    }

    @Test fun dynamicPalettesUseSameCardHierarchyWithoutChangingAccents() {
        val light = lightColorScheme()
        val dark = darkColorScheme()
        val environment = PaletteEnvironment(ThemePalette.DYNAMIC, dynamicLight = light, dynamicDark = dark)
        assertTrue(environment.dynamicAvailable)
        for (isDark in listOf(false, true)) {
            val native = if (isDark) dark else light
            val adapted = environment.scheme(isDark)
            assertCardHierarchy(adapted)
            assertEquals(native.primary, adapted.primary)
            assertEquals(native.primaryContainer, adapted.primaryContainer)
            assertEquals(native.error, adapted.error)
        }
    }

    private fun assertCardHierarchy(s: androidx.compose.material3.ColorScheme) {
        for (card in listOf(s.surface, s.surfaceContainer, s.surfaceContainerLow)) {
            assertTrue(abs(card.luminance() - s.background.luminance()) > 0.018f,
                "Card blends into screen background: $card / ${s.background}")
            assertTrue(contrast(card, s.onSurface) >= 4.5f)
            assertTrue(contrast(card, s.onSurfaceVariant) >= 4.5f)
        }
    }

    private fun contrast(a: Color, b: Color): Float {
        val x = a.luminance()
        val y = b.luminance()
        return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
    }
}
