package com.andreyceilings.shared.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.*
import kotlin.math.abs
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme

class ThemePaletteTest {
    @Test fun preferenceAndUnavailableDynamicFallback() {
        assertEquals(ThemePalette.LIBELLARO_BRAND, ThemePalette.fromPreference(null))
        assertEquals(ThemePalette.LIBELLARO_BRAND, ThemePalette.fromPreference("unknown"))
        assertEquals(ThemePalette.LIBELLARO, ThemePalette.fromPreference("LIBELLARO"))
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
            for (s in ThemePalette.entries.filter { it != ThemePalette.DYNAMIC && it != ThemePalette.LIBELLARO }
                .map { fixedPaletteScheme(it, dark) }) {
                for ((bg, fg) in listOf(s.primary to s.onPrimary, s.primaryContainer to s.onPrimaryContainer,
                    s.secondary to s.onSecondary, s.tertiary to s.onTertiary,
                    s.background to s.onBackground, s.surface to s.onSurface,
                    s.surfaceVariant to s.onSurfaceVariant)) {
                    assertTrue(contrast(bg, fg) >= 4.5f, "Insufficient contrast: $bg / $fg")
                }
            }
        }
    }

    @Test fun newDefaultPreservesLegacyKeyAndSemanticRoles() {
        for (dark in listOf(false, true)) {
            val brand = fixedPaletteScheme(ThemePalette.LIBELLARO_BRAND, dark)
            val legacy = fixedPaletteScheme(ThemePalette.LIBELLARO, dark)
            assertEquals(brand, PaletteEnvironment(dark = dark).scheme())
            assertEquals(legacy, PaletteEnvironment(ThemePalette.fromPreference("LIBELLARO"), dark).scheme())
            assertNotEquals(legacy.primary, brand.primary)
            assertEquals(legacy.error, brand.error)
            assertEquals(legacy.onError, brand.onError)
            assertEquals(legacy.errorContainer, brand.errorContainer)
            assertEquals(legacy.onErrorContainer, brand.onErrorContainer)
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
        // Match the established CeilingsThemeTest role-specific hierarchy:
        // regular card surfaces need >0.009; emphasized low-container cards >0.018.
        // surfaceContainer follows the regular card role in Libellaro and adapted palettes.
        for ((card, minimumDelta) in listOf(s.surface to 0.009f,
            s.surfaceContainer to 0.009f, s.surfaceContainerLow to 0.018f)) {
            assertTrue(abs(card.luminance() - s.background.luminance()) > minimumDelta,
                "Card blends into screen background: $card / ${s.background}, minimum delta $minimumDelta")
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
