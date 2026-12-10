package com.andreyceilings.shared.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.theme.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PaletteSettings() {
    val environment = LocalPaletteEnvironment.current
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ThemePalette.entries.forEach { palette ->
            val selected = environment.selected == palette
            Surface(
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).selectable(
                    selected = selected, role = Role.RadioButton, onClick = { environment.select(palette) }),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected, onClick = null)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(when (palette) {
                            ThemePalette.LIBELLARO_BRAND -> Res.string.p8a_palette_libellaro
                            ThemePalette.LIBELLARO -> Res.string.p8a_palette_classic
                            ThemePalette.OCEAN -> Res.string.p8a_palette_ocean
                            ThemePalette.FOREST -> Res.string.p8a_palette_forest
                            ThemePalette.GRAPHITE -> Res.string.p8a_palette_graphite
                            ThemePalette.BRONZE -> Res.string.p8a_palette_bronze
                            ThemePalette.LAVENDER -> Res.string.p8a_palette_lavender
                            ThemePalette.DYNAMIC -> Res.string.p8a_palette_dynamic
                        }), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    }
                    if (palette == ThemePalette.DYNAMIC) {
                        Text(stringResource(if (environment.dynamicAvailable) Res.string.p8a_palette_dynamic_available
                            else Res.string.p8a_palette_dynamic_fallback),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MaterialTheme(colorScheme = environment.scheme(palette = palette),
                        typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
                        PalettePreview()
                    }
                }
            }
        }
    }
}

@Composable
private fun PalettePreview() {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.p8a_palette_preview), style = MaterialTheme.typography.labelMedium)
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.p8a_prices), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium)
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary) {
                        Text(stringResource(Res.string.oc_save), Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium)
                    }
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                        Text("+", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
