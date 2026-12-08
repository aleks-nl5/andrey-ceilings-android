package com.andreyceilings.shared.settings

/** Presentation state and commands supplied by the Android host. */
data class SettingsPlatform(
    val backup: PortableBackupUi,
    val automaticBackup: AutomaticBackupUi,
    val restore: RestoreUi,
    val database: DatabaseSettingsUi,
    val diagnostics: DiagnosticsUi,
    val version: AppVersion?,
)

enum class BackupPhase {
    SNAPSHOT, VERIFYING, PACKAGING, DERIVING_KEY, ENCRYPTING, CHOOSING_DESTINATION, SAVING,
    CHOOSING_SOURCE, READING, DECRYPTING, UNPACKING, MIGRATING, PREPARING_RESTORE,
    ROLLBACK, INSTALLING, REOPENING, FINALIZING, RECOVERING,
}

data class PortableBackupUi(val busy: Boolean, val status: String?, val create: (String) -> Unit,
    val phase: BackupPhase? = null)

enum class BackupPeriod { DAILY, WEEKLY, MONTHLY }

data class AutomaticBackupUi(
    val periodic: Boolean,
    val background: Boolean,
    val period: BackupPeriod,
    val folder: String?,
    val passwordSaved: Boolean,
    val status: String?,
    val confirmingDisable: Boolean,
    val setPeriodic: (Boolean) -> Unit,
    val setBackground: (Boolean) -> Unit,
    val setPeriod: (BackupPeriod) -> Unit,
    val chooseFolder: () -> Unit,
    val savePassword: (String) -> Unit,
    val dismissDisable: () -> Unit,
    val confirmDisable: () -> Unit,
    val busy: Boolean = false,
)

enum class RestoreAction { VERIFY, RESTORE }

data class RestoreUi(
    val busy: Boolean,
    val status: String?,
    val confirming: Boolean,
    val clearsPreV22Estimates: Boolean,
    val chooseBackup: (RestoreAction, String) -> Unit,
    val dismissRestore: () -> Unit,
    val confirmRestore: () -> Unit,
    val blocksNavigation: Boolean = false,
    val phase: BackupPhase? = null,
)

data class DatabaseSettingsUi(
    val available: Boolean,
    val status: String,
    val checkResult: String?,
    val busy: Boolean,
    val copyStatus: () -> Unit,
    val inspect: () -> Unit,
    val checkpoint: () -> Unit,
    val auditStatus: String? = null,
    val runAudit: (() -> Unit)? = null,
)

data class DiagnosticsUi(
    val exportStatus: String?,
    val exportBusy: Boolean,
    val exportDatabase: () -> Unit,
    val performance: PerformanceLogUi?,
    val testExportAvailable: Boolean = false,
)

data class PerformanceLogUi(
    val enabled: Boolean,
    val status: String?,
    val exportBusy: Boolean,
    val setEnabled: (Boolean) -> Unit,
    val export: () -> Unit,
    val clear: () -> Unit,
)

data class AppVersion(val name: String, val build: Long)
