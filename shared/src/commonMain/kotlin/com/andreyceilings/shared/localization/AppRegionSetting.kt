package com.andreyceilings.shared.localization

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.ui.CeilingsPopupMenu
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

@Composable
private fun regionLabel(region: AppRegion): String = stringResource(when (region) {
    AppRegion.SYSTEM -> Res.string.language_system
    AppRegion.UA -> Res.string.region_ua
    AppRegion.UK -> Res.string.region_uk
    AppRegion.US -> Res.string.region_us
    AppRegion.SE -> Res.string.region_se
    AppRegion.PL -> Res.string.region_pl
    AppRegion.DE -> Res.string.region_de
})

@Composable
private fun RegionExample(format: RegionalFormat) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Text(format.date(LocalDate(2026, 12, 4)), style = style, color = color)
    Text(format.time(LocalTime(16, 5)) + " · " + format.decimal("12.50"), style = style, color = color)
}

@Composable
fun AppRegionSetting(enabled: Boolean = true) {
    val state = LocalAppRegionState.current ?: return
    val current = LocalRegionalFormat.current
    val system = LocalSystemRegionalFormat.current
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(Res.string.region_format), style = MaterialTheme.typography.bodyMedium)
            RegionExample(current)
        }
        Box(Modifier.weight(1.1f)) {
            OutlinedButton(enabled = enabled, onClick = { open = true }, modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
                Text(regionLabel(state.preference), Modifier.weight(1f))
                Icon(Icons.Default.ArrowDropDown, null)
            }
            CeilingsPopupMenu(expanded = enabled && open, onDismissRequest = { open = false },
                modifier = Modifier.widthIn(min = 260.dp, max = 340.dp)) {
                AppRegion.entries.forEach { region ->
                    val format = region.tag?.let(RegionalFormat::forTag) ?: system
                    DropdownMenuItem(text = {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(regionLabel(region), Modifier.weight(1f))
                            Column { RegionExample(format) }
                        }
                    }, onClick = { open = false; if (enabled) state.select(region) })
                }
            }
        }
    }
}
