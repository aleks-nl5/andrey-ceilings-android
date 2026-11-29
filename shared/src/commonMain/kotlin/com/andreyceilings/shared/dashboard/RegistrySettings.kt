package com.andreyceilings.shared.dashboard

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun DashboardAppearanceSettings(
    preferences: DashboardPreferences,
    onSave: suspend (DashboardPreferences) -> Boolean
) {
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    DashboardPreferencesEditor(preferences, onChange = { next ->
        if (!saving && next != preferences) {
            saving = true
            error = false
            scope.launch {
                try {
                    error = !onSave(next)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    error = true
                } finally {
                    saving = false
                }
            }
        }
    }, saving = saving, saveFailed = error)
}

@Composable
fun RegistrySearchAction(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Default.Search, stringResource(Res.string.p6c_global_search))
    }
}
