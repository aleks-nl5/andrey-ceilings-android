package com.andreyceilings.shared.settings

import com.andreyceilings.shared.localization.LocalRegionalFormat
import com.andreyceilings.shared.input.formFieldFocusModifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.money.*
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CurrencySettings(store: DocumentSettingsStore?, onEdit: (Boolean, Boolean) -> Unit) {
    LoadDocumentEditor(store, { checkNotNull(store).preferences.load() }) { initial ->
        CurrencyForm(checkNotNull(store), initial, onEdit)
    }
}

@Composable
private fun CurrencyForm(store: DocumentSettingsStore, initial: DocumentPreferences, onEdit: (Boolean, Boolean) -> Unit) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf(initial) }
    var choosing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    SideEffect { onEdit(false, busy) }
    DisposableEffect(Unit) { onDispose { onEdit(false, false) } }

    fun save(currency: String, format: EstimateMoneyFormat) {
        busy = true
        failed = false
        scope.launch {
            try {
                runEditorAction({
                    check(store.write { store.preferences.saveCurrency(current, currency, format) })
                    current = store.read(store.preferences::load)
                }) { failed = true }
            } finally { busy = false }
        }
    }
    SettingsCard {
        OutlinedButton(onClick = { choosing = true }, enabled = !busy) {
            Text(currencyLabel(current.currency, stringResource(currencyNames.getValue(current.currency))))
        }
        EditorToggle(Res.string.p8b_currency_code, current.moneyFormat.useCode, !busy) {
            save(current.currency, current.moneyFormat.copy(useCode = it))
        }
        EditorToggle(Res.string.p8b_currency_fixed, current.moneyFormat.fixedFraction, !busy) {
            save(current.currency, current.moneyFormat.copy(fixedFraction = it))
        }
        SettingsChoiceField(current.moneyFormat.placement, CurrencyPlacement.entries, Res.string.p8b_currency_placement,
            label = { stringResource(when (it) {
                CurrencyPlacement.AUTO -> Res.string.p8b_auto
                CurrencyPlacement.BEFORE -> Res.string.p8b_before
                CurrencyPlacement.AFTER -> Res.string.p8b_after
            }) }, enabled = !busy) {
            save(current.currency, current.moneyFormat.copy(placement = it))
        }
        Text(current.moneyFormat.copy(region = LocalRegionalFormat.current).format(12500, current.currency), style = MaterialTheme.typography.titleMedium)
        if (failed) SettingsStatus(stringResource(Res.string.p8b_save_failed))
    }
    val pageActive = LocalSettingsPageActive.current
    if (pageActive && choosing) CurrencyPicker(onClose = { choosing = false }) {
        choosing = false
        if (it != current.currency) pending = it
    }
    if (pageActive) pending?.let { code ->
        AlertDialog(onDismissRequest = { pending = null },
            title = { Text(stringResource(Res.string.p8b_currency_change, code)) },
            text = { Text(stringResource(Res.string.p8b_currency_warning)) },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(Res.string.p5d_cancel)) } },
            confirmButton = { TextButton(onClick = { pending = null; save(code, current.moneyFormat) }) {
                Text(stringResource(Res.string.oc_save))
            } })
    }
}

private fun currencyLabel(code: String, name: String): String {
    val symbol = EstimateCurrency.symbol(code)
    return if (symbol == code) "$name · $code" else "$name · $code · $symbol"
}

@Composable
private fun CurrencyPicker(onClose: () -> Unit, onSelect: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val names by produceState(emptyMap()) {
        value = EstimateCurrency.supported.associateWith { code -> getString(currencyNames.getValue(code)) }
    }
    AlertDialog(onDismissRequest = onClose, title = { Text(stringResource(Res.string.p8b_currency)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().then(formFieldFocusModifier()), singleLine = true,
                    label = { Text(stringResource(Res.string.p8b_currency_search)) })
                LazyColumn(Modifier.heightIn(max = 350.dp)) {
                    items(EstimateCurrency.supported.filter {
                        currencyLabel(it, names[it].orEmpty()).contains(query.trim(), ignoreCase = true)
                    }, key = { it }) { code ->
                        ListItem(headlineContent = { Text(currencyLabel(code, names[code].orEmpty())) },
                            modifier = Modifier.clickable { onSelect(code) })
                    }
                }
            }
        }, confirmButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.p5d_cancel)) } })
}
