package com.andreyceilings.shared.settings

import com.andreyceilings.shared.input.formFieldFocusModifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.ui.ContextFeedbackIcon
import com.andreyceilings.shared.ui.ContextFeedbackKind
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BackupSettings(portable: PortableBackupUi, automatic: AutomaticBackupUi, databaseAvailable: Boolean) {
    SettingsCard {
        var password by remember { mutableStateOf("") }
        SettingsHelpTitle(Res.string.p8a_manual_backup, Res.string.p8a_manual_help)
        PasswordField(password, { password = it }, Res.string.p8a_backup_password, enabled = databaseAvailable && !portable.busy)
        Button(
            onClick = { portable.create(password); password = "" },
            enabled = databaseAvailable && password.length >= 10 && !portable.busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.p8a_create_backup)) }
        if (portable.busy) BackupPhaseProgress(portable.phase)
        if (!databaseAvailable) SettingsStatus(stringResource(Res.string.p8a_db_unavailable))
        portable.status?.let { SettingsStatus(it) }
    }
    SettingsCard {
        var password by remember { mutableStateOf("") }
        SettingsHelpTitle(Res.string.p8a_auto_backup, Res.string.p8a_auto_help)
        val missingFolder = automatic.folder == null
        val missingPassword = !automatic.passwordSaved
        var attempted by remember { mutableStateOf(false) }
        var attempt by remember { mutableIntStateOf(0) }
        val folderView = remember { BringIntoViewRequester() }
        val passwordView = remember { BringIntoViewRequester() }
        val passwordFocus = remember { FocusRequester() }
        val folderError = attempted && missingFolder
        val passwordError = attempted && missingPassword
        LaunchedEffect(missingFolder, missingPassword) {
            if (!missingFolder && !missingPassword) attempted = false
        }
        LaunchedEffect(attempt) {
            if (attempt == 0) return@LaunchedEffect
            withFrameNanos { }
            if (missingFolder) folderView.bringIntoView()
            else if (missingPassword) {
                passwordView.bringIntoView()
                passwordFocus.requestFocus()
            }
        }
        fun changeMode(enabled: Boolean, change: (Boolean) -> Unit) {
            if (enabled && (missingFolder || missingPassword)) {
                attempted = true
                attempt++
            } else change(enabled)
        }
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(folderView)) {
            Text(automatic.folder?.let { stringResource(Res.string.p8a_backup_folder, it) }
                ?: stringResource(Res.string.p8a_no_folder), style = MaterialTheme.typography.bodyMedium,
                color = if (folderError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = automatic.chooseFolder, enabled = !automatic.busy,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, if (folderError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline)) {
                Text(stringResource(Res.string.p8a_choose_folder))
            }
        }
        if (automatic.passwordSaved) SettingsStatus(stringResource(Res.string.p8a_saved_password))
        PasswordField(password, { password = it }, Res.string.p8a_auto_password, enabled = !automatic.busy,
            modifier = Modifier.bringIntoViewRequester(passwordView).focusRequester(passwordFocus),
            errorMessage = if (passwordError) stringResource(Res.string.p11b_backup_password_required) else null)
        Button(
            onClick = { automatic.savePassword(password); password = "" },
            enabled = password.length >= 10 && !automatic.busy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.p8a_save_password)) }
        SettingsToggle(Res.string.p8a_backup_periodic, automatic.periodic,
            { changeMode(it, automatic.setPeriodic) }, enabled = !automatic.busy)
        SettingsChoiceField(
            selected = automatic.period, options = BackupPeriod.entries, title = Res.string.p8a_period,
            enabled = automatic.periodic && !automatic.busy, label = { stringResource(it.label) }, onChange = automatic.setPeriod,
        )
        SettingsToggle(Res.string.p8a_backup_background, automatic.background,
            { changeMode(it, automatic.setBackground) }, enabled = !automatic.busy)
        if (automatic.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        automatic.status?.let { SettingsStatus(it) }
    }
    if (automatic.confirmingDisable) {
        SettingsConfirmation(
            title = Res.string.p8a_disable_title,
            onDismiss = automatic.dismissDisable,
            confirm = Res.string.p8a_disable_confirm,
            onConfirm = automatic.confirmDisable,
            destructive = true,
        ) { Text(stringResource(Res.string.p8a_disable_message)) }
    }
}

private val BackupPeriod.label get() = when (this) {
    BackupPeriod.DAILY -> Res.string.p8a_daily
    BackupPeriod.WEEKLY -> Res.string.p8a_weekly
    BackupPeriod.MONTHLY -> Res.string.p8a_monthly
}

@Composable
internal fun RestoreSettings(restore: RestoreUi, databaseAvailable: Boolean) {
    var action by remember { mutableStateOf<RestoreAction?>(null) }
    SettingsCard {
        SettingsHelpTitle(Res.string.p8a_restore, Res.string.p8a_restore_help)
        if (!databaseAvailable) SettingsStatus(stringResource(Res.string.p8a_restore_db_unavailable))
        if (restore.busy) BackupPhaseProgress(restore.phase)
        restore.status?.let { SettingsStatus(it) }
        OutlinedButton(
            onClick = { action = RestoreAction.VERIFY },
            modifier = Modifier.fillMaxWidth(),
            enabled = !restore.busy && !restore.confirming,
        ) { Text(stringResource(Res.string.p8a_verify_backup)) }
        Button(
            onClick = { action = RestoreAction.RESTORE },
            modifier = Modifier.fillMaxWidth(),
            enabled = !restore.busy && !restore.confirming,
        ) { Text(stringResource(Res.string.p8a_import_backup)) }
    }
    action?.let { selected ->
        var password by remember { mutableStateOf("") }
        SettingsConfirmation(
            title = Res.string.p8a_restore_password,
            onDismiss = { action = null },
            confirm = Res.string.p8a_choose_backup,
            confirmEnabled = password.isNotEmpty(),
            onConfirm = { restore.chooseBackup(selected, password); action = null },
        ) {
            Text(stringResource(Res.string.p8a_restore_password_help))
            PasswordField(password, { password = it }, Res.string.p8a_password)
        }
    }
    if (restore.confirming) {
        SettingsConfirmation(
            title = Res.string.p8a_restore_title,
            onDismiss = restore.dismissRestore,
            confirm = Res.string.p8a_restore_confirm,
            onConfirm = restore.confirmRestore,
            destructive = true,
        ) {
            Text(stringResource(if (databaseAvailable) Res.string.p8a_restore_message else Res.string.p8a_restore_recovery_message))
        }
    }
}

@Composable
internal fun BackupPhaseProgress(phase: BackupPhase?) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        phase?.let {
            Text(stringResource(when (it) {
                BackupPhase.SNAPSHOT -> Res.string.p8a_phase_snapshot
                BackupPhase.VERIFYING -> Res.string.p8a_phase_verifying
                BackupPhase.PACKAGING -> Res.string.p8a_phase_packaging
                BackupPhase.DERIVING_KEY -> Res.string.p8a_phase_deriving_key
                BackupPhase.ENCRYPTING -> Res.string.p8a_phase_encrypting
                BackupPhase.CHOOSING_DESTINATION -> Res.string.p8a_phase_choosing_destination
                BackupPhase.SAVING -> Res.string.p8a_phase_saving
                BackupPhase.CHOOSING_SOURCE -> Res.string.p8a_phase_choosing_source
                BackupPhase.READING -> Res.string.p8a_phase_reading
                BackupPhase.DECRYPTING -> Res.string.p8a_phase_decrypting
                BackupPhase.UNPACKING -> Res.string.p8a_phase_unpacking
                BackupPhase.MIGRATING -> Res.string.p8a_phase_migrating
                BackupPhase.PREPARING_RESTORE -> Res.string.p8a_phase_preparing_restore
                BackupPhase.ROLLBACK -> Res.string.p8a_phase_rollback
                BackupPhase.INSTALLING -> Res.string.p8a_phase_installing
                BackupPhase.REOPENING -> Res.string.p8a_phase_reopening
                BackupPhase.FINALIZING -> Res.string.p8a_phase_finalizing
                BackupPhase.RECOVERING -> Res.string.p8a_phase_recovering
            }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

@Composable
internal fun DatabaseSettings(database: DatabaseSettingsUi) {
    SettingsCard(Res.string.p8a_db_protection) {
        SettingsStatus(database.status)
        if (!database.available) OutlinedButton(onClick = database.copyStatus) {
            Text(stringResource(Res.string.p8a_copy_db_status))
        }
    }
    SettingsCard(Res.string.p8a_db_check) {
        if (database.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        database.checkResult?.let { SettingsStatus(it) }
        OutlinedButton(onClick = database.inspect, enabled = database.available && !database.busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.p8a_check_db))
        }
        OutlinedButton(onClick = database.checkpoint, enabled = database.available && !database.busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.p8a_checkpoint))
        }
    }
    database.auditStatus?.let { report ->
        SettingsCard(Res.string.deferred_audit_title) {
            SettingsStatus(report)
            OutlinedButton(onClick = { database.runAudit?.invoke() }, enabled = database.runAudit != null,
                modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.deferred_audit_check))
            }
        }
    }
}

@Composable
internal fun DiagnosticsSettings(diagnostics: DiagnosticsUi, databaseAvailable: Boolean) {
    if (diagnostics.testExportAvailable) SettingsCard {
        SettingsHelpTitle(Res.string.p8a_dump, Res.string.p8a_dump_help)
        if (!databaseAvailable) SettingsStatus(stringResource(Res.string.p8a_db_unavailable))
        if (diagnostics.exportBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        diagnostics.exportStatus?.let { SettingsStatus(it) }
        OutlinedButton(
            onClick = diagnostics.exportDatabase,
            enabled = databaseAvailable && !diagnostics.exportBusy,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.p8a_dump_action)) }
    }
    if (!diagnostics.testExportAvailable && diagnostics.performance == null) {
        SettingsCard { SettingsStatus(stringResource(Res.string.p8a_debug_only)) }
    }
    diagnostics.performance?.let { log ->
        SettingsCard {
            SettingsToggle(Res.string.p8a_performance, log.enabled, log.setEnabled)
            SettingsStatus(stringResource(if (log.enabled) Res.string.p8a_perf_on else Res.string.p8a_perf_off))
            log.status?.let { SettingsStatus(it) }
            OutlinedButton(onClick = log.export, enabled = !log.exportBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.p8a_perf_export))
            }
            OutlinedButton(onClick = log.clear, enabled = !log.exportBusy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.p8a_perf_clear))
            }
        }
    }
}

@Composable
private fun SettingsHelpTitle(title: StringResource, help: StringResource) {
    val label = stringResource(title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        ContextFeedbackIcon(stringResource(help), label, ContextFeedbackKind.HELP)
    }
}

@Composable
private fun SettingsToggle(title: StringResource, checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(title), Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun SettingsStatus(message: String) {
    Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PasswordField(
    password: String,
    onChange: (String) -> Unit,
    label: StringResource,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
) {
    val pageActive = LocalSettingsPageActive.current
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = password,
        onValueChange = {
            onChange(it)
            if (it.isEmpty()) visible = false
        },
        enabled = enabled,
        label = { Text(stringResource(label)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = if (pageActive && visible && password.isNotEmpty() && enabled) VisualTransformation.None
            else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }, enabled = enabled && password.isNotEmpty()) {
                Icon(
                    if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    stringResource(if (visible) Res.string.p8a_hide_password else Res.string.p8a_show_password),
                )
            }
        },
        singleLine = true,
        isError = errorMessage != null,
        supportingText = if (errorMessage != null) { { Text(errorMessage) } } else null,
        modifier = modifier.fillMaxWidth().then(formFieldFocusModifier()),
    )
    LaunchedEffect(password.isEmpty(), enabled, pageActive) { if (!pageActive || password.isEmpty() || !enabled) visible = false }
}

@Composable
private fun SettingsConfirmation(
    title: StringResource,
    onDismiss: () -> Unit,
    confirm: StringResource,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!LocalSettingsPageActive.current) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        },
        confirmButton = {
            if (destructive) TextButton(onClick = onDismiss) { Text(stringResource(Res.string.p5d_cancel)) }
            else TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text(stringResource(confirm)) }
        },
        dismissButton = {
            if (destructive) TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                Text(stringResource(confirm), color = MaterialTheme.colorScheme.error)
            } else TextButton(onClick = onDismiss) { Text(stringResource(Res.string.p5d_cancel)) }
        },
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 6.dp,
    )
}
