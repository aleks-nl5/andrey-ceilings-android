package com.andreyceilings.shared.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource

/** Same single-tap theme cycle for the app header and Settings. */
@Composable
fun ThemeCycleAction(mode: ThemeMode, onChange: (ThemeMode) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val label = stringResource(when (mode) {
        ThemeMode.SYSTEM -> Res.string.language_system
        ThemeMode.LIGHT -> Res.string.p8a_theme_light
        ThemeMode.DARK -> Res.string.p8a_theme_dark
    })
    IconButton(
        onClick = { onChange(when (mode) {
            ThemeMode.LIGHT -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.SYSTEM
            ThemeMode.SYSTEM -> ThemeMode.LIGHT
        }) },
        enabled = enabled,
        modifier = modifier.semantics { stateDescription = label },
    ) {
        Icon(when (mode) {
            ThemeMode.LIGHT -> Icons.Default.LightMode
            ThemeMode.DARK -> Icons.Default.DarkMode
            ThemeMode.SYSTEM -> Icons.Default.SettingsBrightness
        }, stringResource(Res.string.p8a_theme_cycle, label))
    }
}
