package com.andreyceilings.shared.calendar

import com.andreyceilings.shared.settings.LocalSettingsPageActive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import com.andreyceilings.shared.input.formFieldFocusModifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.db.newRecordUuid
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun CalendarSettingsSection(store: CalendarStore) {
    val pageActive = LocalSettingsPageActive.current
    val read = calendarOptionsState(store)
    val options = read.data()
    if (options == null) {
        if (read is CalendarRead.Loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        else CalendarFeedback(Res.string.work_unavailable)
        return
    }
    val scope = rememberCoroutineScope()
    var zone by store.settingsDrafts.rememberState("calendar.zone" to options.settings.zone) { options.settings.zone.id }
    var days by store.settingsDrafts.rememberState("calendar.days" to options.settings.workingDays) { options.settings.workingDays }
    var first by store.settingsDrafts.rememberState("calendar.first" to options.settings.firstWeekday) { options.settings.firstWeekday }
    var failure by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var editor by store.settingsDrafts.rememberState<CalendarWorkType?>("calendar.editor") { null }
    val parsedZone = remember(zone) { runCatching { TimeZone.of(zone) }.getOrNull() }
    val changes = parsedZone?.let { CalendarSettings(it, first, days) }?.takeIf { it != options.settings }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WorkZoneField(zone) { zone = it }
        Text(stringResource(Res.string.work_working_days), style = MaterialTheme.typography.labelMedium)
        DaySelection(days) { days = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.work_first_day), Modifier.weight(1f))
            CalendarMenu(stringResource(first?.label() ?: Res.string.work_system)) {
                CalendarMenuItem(text = { Text(stringResource(Res.string.work_system)) }, onClick = { first = null })
                DayOfWeek.entries.forEach { day ->
                    CalendarMenuItem(text = { Text(stringResource(day.label())) }, onClick = { first = day })
                }
            }
        }
        TextButton(modifier = Modifier.align(Alignment.End), enabled = changes != null && !busy, onClick = {
            if (!pageActive) return@TextButton
            busy = true
            scope.launch {
                try { store.saveSettings(checkNotNull(changes)); failure = false }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { failure = true }
                finally { busy = false }
            }
        }) { Text(stringResource(Res.string.oc_save)) }
        if (failure) CalendarFeedback(Res.string.work_save_failed)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.work_manage_types), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = { editor = CalendarWorkType(newRecordUuid(), "", 3763412, "other", 60, false) }) {
                Icon(Icons.Default.Add, stringResource(Res.string.work_add_type))
            }
        }
        options.types.filterNot { it.archived }.forEach { type ->
            Row(Modifier.fillMaxWidth().clickable { editor = type }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(typeIcon(type), null, tint = typeColor(type))
                Text(calendarTypeLabel(type), Modifier.weight(1f).padding(horizontal = 8.dp))
                TextButton(onClick = { editor = type }) {
                    Text(stringResource(Res.string.work_type_duration_label))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(Res.string.work_type_duration_value, type.durationMinutes),
                        Modifier.widthIn(min = 60.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
    if (pageActive) editor?.let { type ->
        CalendarTypeEditor(type, store, onClose = {
            store.settingsDrafts.clearGroup("calendar.type.")
            editor = null
        })
    }
}

@Composable
internal fun WeekNumbersSetting(checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.work_show_week_numbers), Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun CalendarTypeEditor(type: CalendarWorkType, store: CalendarStore, onClose: () -> Unit) {
    var label by store.settingsDrafts.rememberState("calendar.type.label" to type.code) { type.label }
    var color by store.settingsDrafts.rememberState("calendar.type.color" to type.code) { type.color.toString(16).padStart(6, '0') }
    var pickingColor by store.settingsDrafts.rememberState("calendar.type.pickingColor" to type.code) { false }
    var icon by store.settingsDrafts.rememberState("calendar.type.icon" to type.code) { type.icon }
    var duration by store.settingsDrafts.rememberState("calendar.type.duration" to type.code) { type.durationMinutes.toString() }
    var error by store.settingsDrafts.rememberState("calendar.type.error" to type.code) { false }
    var busy by remember(type) { mutableStateOf(false) }
    var confirmingDelete by store.settingsDrafts.rememberState("calendar.type.confirmingDelete" to type.code) { false }
    val canDelete = !type.label.isNullOrBlank()
    var deleteRejected by store.settingsDrafts.rememberState("calendar.type.deleteRejected" to type.code) { false }
    val scope = rememberCoroutineScope()
    val parsedColor = color.toIntOrNull(16)?.takeIf { color.length == 6 && it in 0..16777215 }
    val parsedDuration = duration.toIntOrNull()?.takeIf { it in 1..1439 }
    if (confirmingDelete) {
        AlertDialog(onDismissRequest = { if (!busy) confirmingDelete = false },
            title = { Text(stringResource(Res.string.p8a_delete_type_title)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(calendarTypeLabel(type), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.p8a_delete_type_explanation))
            } },
            dismissButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        try {
                            if (store.deleteType(type.code)) onClose()
                            else {
                                deleteRejected = true
                                confirmingDelete = false
                            }
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { error = true; confirmingDelete = false }
                        finally { busy = false }
                    }
                }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(Res.string.oc_delete))
                }
            },
            confirmButton = { TextButton(enabled = !busy, onClick = { confirmingDelete = false }) {
                Text(stringResource(Res.string.p5d_cancel))
            } })
        return
    }
    AlertDialog(onDismissRequest = { if (!busy) onClose() },
        title = { Text(if (type.label == "") stringResource(Res.string.work_add_type) else calendarTypeLabel(type)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (label != null) {
                    OutlinedTextField(label.orEmpty(), { label = it },
                        modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()),
                        label = { Text(stringResource(Res.string.work_type_label)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next))
                    OutlinedButton(onClick = { pickingColor = true }) {
                        Box(Modifier.size(20.dp).clip(CircleShape).background(Color(0xff000000 or (parsedColor ?: 0).toLong())))
                        Spacer(Modifier.width(8.dp))
                        Text("#" + color.uppercase())
                    }
                    Text(stringResource(Res.string.work_type_icon), style = MaterialTheme.typography.labelMedium)
                    FlowRow {
                        CalendarWorkIcon.entries.forEach { option ->
                            FilledTonalIconToggleButton(icon == option.code, { if (it) icon = option.code },
                                enabled = !busy) {
                                Icon(option.vector(), stringResource(option.label))
                            }
                        }
                    }
                }
                OutlinedTextField(duration, { duration = it },
                    modifier = Modifier.fillMaxWidth().then(formFieldFocusModifier()),
                    label = { Text(stringResource(Res.string.work_type_duration)) }, singleLine = true,
                    isError = parsedDuration == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
                if (error) CalendarFeedback(Res.string.work_save_failed)
                if (deleteRejected) CalendarFeedback(Res.string.p8a_delete_type_rejected)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && label?.isNotBlank() != false && parsedColor != null && parsedDuration != null,
                onClick = {
                    busy = true
                    scope.launch {
                        try {
                            store.saveType(type.copy(label = label, color = checkNotNull(parsedColor),
                                icon = icon, durationMinutes = checkNotNull(parsedDuration)))
                            onClose()
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { error = true }
                        finally { busy = false }
                    }
                }) { Text(stringResource(Res.string.oc_save)) }
        }, dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (canDelete) TextButton(enabled = !busy, onClick = { confirmingDelete = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(Res.string.oc_delete))
                }
                TextButton(onClick = onClose, enabled = !busy) { Text(stringResource(Res.string.p5d_cancel)) }
            }
        })
    if (pickingColor) CalendarColorPicker(color, onClose = { pickingColor = false }) { color = it; pickingColor = false }
}

@Composable
private fun CalendarColorPicker(initial: String, onClose: () -> Unit, onSelect: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    val palette = listOf("B3261E","E53935","E91E63","9C27B0","673AB7","3F51B5","1976D2","039BE5","0097A7","008577",
        "388E3C","689F38","827717","F9A825","EF6C00","BF360C","795548","546E7A","616161","37474F")
    AlertDialog(onDismissRequest = onClose, title = { Text(stringResource(Res.string.work_choose_color)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                palette.chunked(5).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEach { hex ->
                            val description = stringResource(Res.string.work_color_accessible, hex)
                            IconButton(onClick = { value = hex }, modifier = Modifier.size(42.dp).semantics {
                                contentDescription = description
                                selected = value.equals(hex, true)
                            }) {
                                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xff000000 or hex.toLong(16))),
                                    contentAlignment = Alignment.Center) {
                                    if (value.equals(hex, true)) Icon(Icons.Default.Check, null, tint = Color.White)
                                }
                            }
                        }
                    }
                }
                WorkField(value, Res.string.work_type_color, error = value.length != 6 || value.toIntOrNull(16) == null) { value = it }
            }
        },
        confirmButton = { TextButton(onClick = { onSelect(value) },
            enabled = value.length == 6 && value.toIntOrNull(16)?.let { it in 0..16777215 } == true) { Text(stringResource(Res.string.oc_save)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(Res.string.p5d_cancel)) } })
}
