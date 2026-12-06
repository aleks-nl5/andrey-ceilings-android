package com.andreyceilings.shared.localization

import com.andreyceilings.shared.ui.CeilingsPopupMenu
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.app_language
import com.andreyceilings.shared.resources.language_english
import com.andreyceilings.shared.resources.language_english_short
import com.andreyceilings.shared.resources.language_system
import com.andreyceilings.shared.resources.language_ukrainian
import com.andreyceilings.shared.resources.language_ukrainian_short
import org.jetbrains.compose.resources.stringResource

@Composable
fun AppLanguageSettings(state: AppLanguageState, enabled: Boolean = true) {
    val system = AppLanguagePreference.System
    val ukrainian = AppLanguagePreference.Explicit(AppLanguage.UKRAINIAN)
    val english = AppLanguagePreference.Explicit(AppLanguage.ENGLISH)
    val options = listOf(
        system to stringResource(Res.string.language_system),
        ukrainian to stringResource(Res.string.language_ukrainian),
        english to stringResource(Res.string.language_english)
    )
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        val current = options.first { it.first == state.preference }.second
        IconButton(enabled = enabled,
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp).semantics { stateDescription = current }
        ) {
            Icon(Icons.Default.Language, stringResource(Res.string.app_language))
        }
        CeilingsPopupMenu(expanded = enabled && expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (preference, label) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            when (preference) {
                                ukrainian -> stringResource(Res.string.language_ukrainian_short)
                                english -> stringResource(Res.string.language_english_short)
                                else -> label
                            },
                            modifier = Modifier.semantics { contentDescription = label },
                        )
                    },
                    leadingIcon = { RadioButton(selected = state.preference == preference, onClick = null) },
                    onClick = {
                        if (enabled) state.select(preference)
                        expanded = false
                    }
                )
            }
        }
    }
}
