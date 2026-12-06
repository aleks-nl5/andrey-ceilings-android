package com.andreyceilings.shared.dashboard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun DashboardAppearanceSettings(
    preferences: DashboardPreferences,
    onSave: (DashboardPreferences) -> Unit,
    saving: Boolean,
    saveFailed: Boolean,
) {
    DashboardPreferencesEditor(preferences, onChange = onSave, saving = saving, saveFailed = saveFailed)
}

@Composable
fun RegistrySearchAction(enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(Icons.Default.Search, stringResource(Res.string.p6c_global_search))
    }
}
