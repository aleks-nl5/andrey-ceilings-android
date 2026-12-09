package com.andreyceilings.shared.settings

import androidx.compose.foundation.layout.*
import com.andreyceilings.shared.input.imeMotionInsets
import com.andreyceilings.shared.adaptive.LocalWorkspacePreferences
import com.andreyceilings.shared.adaptive.LocalWorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceDensity
import com.andreyceilings.shared.adaptive.AdaptiveLayoutPolicy
import com.andreyceilings.shared.adaptive.AdaptivePaneResizeHandle
import com.andreyceilings.shared.adaptive.AdaptivePaneSizing
import com.andreyceilings.shared.adaptive.WorkspaceSection
import com.andreyceilings.shared.adaptive.rememberAdaptivePaneSizing
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.calendar.CalendarAndNotificationSettings
import com.andreyceilings.shared.calendar.LocalCalendarIntegrationWarnings
import com.andreyceilings.shared.ui.IntegrationWarningDot
import com.andreyceilings.shared.calendar.CalendarSettingsSection
import com.andreyceilings.shared.calendar.CalendarStore
import com.andreyceilings.shared.calendar.WeekNumbersSetting
import com.andreyceilings.shared.dashboard.DashboardAppearanceSettings
import com.andreyceilings.shared.dashboard.DashboardPreferences
import com.andreyceilings.shared.localization.AppLanguageSettings
import com.andreyceilings.shared.localization.AppRegionSetting
import com.andreyceilings.shared.localization.AppLanguageState
import com.andreyceilings.shared.navigation.SettingsPage
import com.andreyceilings.shared.resources.*
import com.andreyceilings.shared.theme.ThemeMode
import com.andreyceilings.shared.theme.ThemeCycleAction
import com.andreyceilings.shared.ui.CeilingsPinnedContent
import com.andreyceilings.shared.ui.CeilingsScreenScaffold
import com.andreyceilings.shared.ui.CeilingsHeaderBackAction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalLayoutDirection
import com.andreyceilings.shared.input.LocalMeasurementInputFocus
import com.andreyceilings.shared.input.MeasurementInputFocus
import com.andreyceilings.shared.ui.ContextFeedbackIcon
import com.andreyceilings.shared.ui.ContextFeedbackKind
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun SettingsScreen(
    page: SettingsPage,
    onOpen: (SettingsPage) -> Unit,
    onBack: () -> Unit,
    onPriceList: () -> Unit,
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    appLanguage: AppLanguageState,
    calendarStore: CalendarStore?,
    showWeekNumbers: Boolean,
    onShowWeekNumbersChange: (Boolean) -> Unit,
    precision: MeasurementPrecision,
    onPrecisionChange: (MeasurementPrecision) -> Unit,
    dashboardPreferences: DashboardPreferences,
    onDashboardPreferences: (DashboardPreferences) -> Unit,
    dashboardSaving: Boolean,
    dashboardSaveFailed: Boolean,
    platform: SettingsPlatform,
    bottomBarPadding: PaddingValues,
    modifier: Modifier = Modifier,
    documentSettings: DocumentSettingsStore? = null,
    issuerImagePicker: com.andreyceilings.shared.profile.IssuerImagePicker? = null,
    onDocumentEdit: (dirty: Boolean, busy: Boolean) -> Unit = { _, _ -> },
    foreground: Boolean = true,
    onWorkspaceDensityChange: ((WorkspaceDensity) -> Unit)? = null,
    onResetWorkspace: (() -> Unit)? = null,
    onSelectCategory: ((SettingsPage) -> Unit)? = null,
    onPaneWidthChange: ((Int?) -> Unit)? = null,
) {
    val pages = rememberSaveableStateHolder()
    // Share a single page-owned scroll state between the content and the actual
    // header. Root remains saveable; detail pages reset on re-entry.
    val rootScroll = rememberScrollState()
    val detailScroll = remember(page) { ScrollState(0) }
    val scroll = if (page == SettingsPage.ROOT) rootScroll else detailScroll
    val imeMotion = imeMotionInsets()
    val imeDensity = androidx.compose.ui.platform.LocalDensity.current
    val direction = LocalLayoutDirection.current
    BoxWithConstraints(modifier.fillMaxSize()) {
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val available = (maxWidth - 32.dp - safe.calculateStartPadding(direction) - safe.calculateEndPadding(direction)).value.toInt()
    val sizing = rememberAdaptivePaneSizing(WorkspaceSection.SETTINGS, available,
        allowed = onSelectCategory != null && onPaneWidthChange != null)
    val paneWidth = sizing.widthDp
    val split = paneWidth != null
    CeilingsScreenScaffold(
        modifier = Modifier.fillMaxSize(),
        contentPadding = bottomBarPadding,
        bottomGradient = false,
        header = {
            CeilingsPinnedContent {
                Row(
                    Modifier.fillMaxWidth().padding(start = if (paneWidth != null && page != SettingsPage.ROOT)
                        paneWidth.dp + AdaptiveLayoutPolicy.PANE_DIVIDER_DP.dp + 16.dp else 8.dp, end = 8.dp).heightIn(min = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (page == SettingsPage.ROOT) {
                        IconButton(onClick = onBack, enabled = foreground, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.p8a_back))
                        }
                    } else {
                        val scrolled by remember(scroll) { derivedStateOf { scroll.value > 0 } }
                        CeilingsHeaderBackAction(
                            scrolled = scrolled,
                            blocked = !foreground || platform.restore.blocksNavigation,
                            onBack = onBack,
                            actionModifier = Modifier.testTag(if (scrolled) "settings-back-fab" else "settings-back-arrow"),
                        )
                    }
                    Text(
                        settingsPageTitle(page),
                        Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (page == SettingsPage.ROOT) {
                        ThemeCycleAction(themeMode, onThemeChange, Modifier.size(48.dp), enabled = foreground)
                        AppLanguageSettings(appLanguage, enabled = foreground)
                    }
                }
            }
        },
        overlay = { padding ->
            if (page == SettingsPage.ROOT) platform.version?.let { version ->
                Text(version.name, Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = padding.calculateBottomPadding() + 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
    ) { padding ->
        pages.SaveableStateProvider(page.name) {
            CompositionLocalProvider(
                LocalMeasurementInputFocus provides MeasurementInputFocus(null),
                LocalSettingsPageActive provides foreground,
            ) {
                val bottomInset = padding.calculateBottomPadding() * imeMotion.sample(imeDensity).openFraction
                val itemPadding = PaddingValues(start = padding.calculateStartPadding(direction),
                    top = padding.calculateTopPadding(), end = padding.calculateEndPadding(direction),
                    bottom = padding.calculateBottomPadding() - bottomInset)
                BoxWithConstraints(Modifier.fillMaxSize().padding(bottom = bottomInset)) {
                    val startPadding = itemPadding.calculateStartPadding(direction) + 16.dp
                    val endPadding = itemPadding.calculateEndPadding(direction) + 16.dp
                    val bodyPadding = if (split) PaddingValues(
                        top = itemPadding.calculateTopPadding() + 12.dp,
                        bottom = itemPadding.calculateBottomPadding() + 12.dp,
                    ) else itemPadding
                    val enabled = foreground && !platform.restore.blocksNavigation
                    Row(
                        Modifier.fillMaxSize().then(if (split) Modifier.padding(
                            start = startPadding, end = endPadding,
                        ) else Modifier),
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        if (paneWidth != null) {
                            Column(
                                Modifier.width(paneWidth.dp).fillMaxHeight()
                                    .verticalScroll(rootScroll).padding(bodyPadding),
                                verticalArrangement = Arrangement.spacedBy(LocalWorkspaceSpacing.current.gapDp.dp),
                            ) {
                                SettingsPaneHeader(sizing, enabled, checkNotNull(onPaneWidthChange))
                                SettingsRootLinks(
                                    onOpen = checkNotNull(onSelectCategory),
                                    onPriceList = onPriceList,
                                    enabled = enabled,
                                    selectedPage = page.rootCategory(),
                                )
                            }
                            val changeWidth = checkNotNull(onPaneWidthChange)
                            AdaptivePaneResizeHandle(WorkspaceSection.SETTINGS, sizing.contentWidthDp, paneWidth,
                                sizing.preview, { if (enabled) changeWidth(it) }, { if (enabled) changeWidth(null) },
                                modifier = Modifier.align(Alignment.CenterVertically), enabled = enabled)
                        }
                        // One detail body, with the same saveable state and scroll
                        // owner, irrespective of the presence of the category pane.
                        if (!split || page != SettingsPage.ROOT) key("settings-page-body") {
                        Column(
                            Modifier.weight(1f)
                                .fillMaxHeight().testTag("settings-scroll").verticalScroll(scroll)
                                .padding(bodyPadding)
                                .then(if (!split) Modifier.padding(horizontal = 16.dp, vertical = 12.dp) else Modifier)
                                .padding(bottom = if (page == SettingsPage.ROOT && platform.version != null) 24.dp else 0.dp),
                            verticalArrangement = Arrangement.spacedBy(LocalWorkspaceSpacing.current.gapDp.dp),
                        ) {
                    when (page) {
                        SettingsPage.ROOT -> {
                            SettingsRootLinks(onOpen, onPriceList, enabled, selectedPage = null)
                        }
                        SettingsPage.CALENDAR -> {
                            SettingsCard { WeekNumbersSetting(showWeekNumbers, onShowWeekNumbersChange) }
                            if (calendarStore == null) {
                                SettingsStatus(stringResource(Res.string.p8a_calendar_unavailable))
                            } else {
                                SettingsLink(SettingsPage.CALENDAR_WORK, Res.string.p8a_work_description, Icons.Default.CalendarMonth, onOpen)
                                SettingsLink(SettingsPage.CALENDAR_REMINDERS, Res.string.p8a_reminders_description, Icons.Default.Notifications, onOpen)
                                SettingsLink(SettingsPage.CALENDAR_SYSTEM, Res.string.p8a_calendar_sync_description, Icons.Default.Sync, onOpen)
                            }
                        }
                        SettingsPage.CALENDAR_WORK, SettingsPage.CALENDAR_SYSTEM -> {
                            SettingsCard {
                                if (calendarStore == null) SettingsStatus(stringResource(Res.string.p8a_calendar_unavailable))
                                else if (page == SettingsPage.CALENDAR_WORK) CalendarSettingsSection(calendarStore)
                                else CalendarAndNotificationSettings(calendarStore, reminders = false)
                            }
                        }
                        SettingsPage.CALENDAR_REMINDERS -> {
                            if (calendarStore == null) SettingsCard {
                                SettingsStatus(stringResource(Res.string.p8a_calendar_unavailable))
                            } else CalendarAndNotificationSettings(calendarStore, reminders = true)
                        }
                        SettingsPage.CALCULATIONS -> {
                            SettingsLink(SettingsPage.PRECISION, Res.string.p8a_precision_help, Icons.Default.Calculate, onOpen)
                            SettingsLink(SettingsPage.CURRENCY, Res.string.p8b_currency_description, Icons.Default.CurrencyExchange, onOpen)
                            SettingsLink(SettingsPage.NUMBERING, Res.string.p8b_numbering_description, Icons.Default.Tag, onOpen)
                            SettingsLink(SettingsPage.PDF, Res.string.p8b_pdf_description, Icons.Default.PictureAsPdf, onOpen)
                        }
                        SettingsPage.CALCULATOR -> QuickCalculatorSettings(documentSettings, onDocumentEdit)
                        SettingsPage.PRECISION -> SettingsCard { PrecisionSetting(precision, onPrecisionChange) }
                        SettingsPage.PROFILE -> ProfileSettings(documentSettings, issuerImagePicker, onDocumentEdit)
                        SettingsPage.CURRENCY -> CurrencySettings(documentSettings, onDocumentEdit)
                        SettingsPage.NUMBERING -> NumberingSettings(documentSettings, onDocumentEdit)
                        SettingsPage.PDF -> PdfSettings(documentSettings, onDocumentEdit)
                        SettingsPage.APPEARANCE -> {
                            SettingsCard { AppRegionSetting(enabled = foreground) }
                            if (onWorkspaceDensityChange != null && onResetWorkspace != null) {
                                SettingsCard(Res.string.adaptive_workspace) {
                                    SettingsChoiceField(
                                        selected = LocalWorkspacePreferences.current.density,
                                        options = WorkspaceDensity.entries,
                                        title = Res.string.adaptive_density,
                                        label = { density -> stringResource(when (density) {
                                            WorkspaceDensity.AUTO -> Res.string.adaptive_density_auto
                                            WorkspaceDensity.COMFORTABLE -> Res.string.adaptive_density_comfortable
                                            WorkspaceDensity.COMPACT -> Res.string.adaptive_density_compact
                                        }) },
                                        enabled = foreground,
                                        onChange = onWorkspaceDensityChange,
                                    )
                                    TextButton(onClick = onResetWorkspace, enabled = foreground,
                                        modifier = Modifier.heightIn(min = 48.dp)) {
                                        Text(stringResource(Res.string.adaptive_workspace_reset))
                                    }
                                }
                            }
                            SettingsLink(SettingsPage.PALETTE, Res.string.p8a_palette_description, Icons.Default.Palette, onOpen)
                            SettingsLink(SettingsPage.DASHBOARD, Res.string.p8a_appearance_description, Icons.Default.Dashboard, onOpen)
                        }
                        SettingsPage.PALETTE -> PaletteSettings()
                        SettingsPage.DASHBOARD -> SettingsCard {
                            DashboardAppearanceSettings(dashboardPreferences, onDashboardPreferences, dashboardSaving, dashboardSaveFailed)
                        }
                        SettingsPage.DATA -> {
                            SettingsLink(SettingsPage.BACKUP, Res.string.p8a_backup_description, Icons.Default.Backup, onOpen)
                            SettingsLink(SettingsPage.RESTORE, Res.string.p8a_restore_description, Icons.Default.Restore, onOpen)
                        }
                        SettingsPage.SYSTEM -> {
                            SettingsLink(SettingsPage.DATABASE, Res.string.p8a_database_description, Icons.Default.Lock, onOpen)
                            if (platform.diagnostics.testExportAvailable || platform.diagnostics.performance != null) {
                                SettingsLink(SettingsPage.DIAGNOSTICS, Res.string.p8a_diagnostics_description, Icons.Default.Build, onOpen)
                            }
                            SettingsLink(SettingsPage.ABOUT, Res.string.p8a_about_description, Icons.Default.Info, onOpen)
                        }
                        SettingsPage.BACKUP -> BackupSettings(platform.backup, platform.automaticBackup, platform.database.available)
                        SettingsPage.RESTORE -> RestoreSettings(platform.restore, platform.database.available)
                        SettingsPage.DATABASE -> DatabaseSettings(platform.database)
                        SettingsPage.DIAGNOSTICS -> DiagnosticsSettings(platform.diagnostics, platform.database.available)
                        SettingsPage.ABOUT -> AboutSettings(platform.version)
                    }
                        }
                        }
                        if (split && page == SettingsPage.ROOT) {
                            Box(Modifier.weight(1f).fillMaxHeight().padding(bodyPadding),
                                contentAlignment = Alignment.Center) {
                                Text(stringResource(Res.string.adaptive_select_settings_category),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    }
    if (foreground && platform.restore.blocksNavigation) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(Res.string.p8a_restore_in_progress)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.p8a_restore_wait))
                BackupPhaseProgress(platform.restore.phase)
            } },
            confirmButton = {},
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = false, dismissOnClickOutside = false,
            ),
        )
    }
}


private fun SettingsPage.rootCategory(): SettingsPage? {
    if (this == SettingsPage.ROOT) return null
    var category = this
    while (category.parent != null && category.parent != SettingsPage.ROOT) {
        category = checkNotNull(category.parent)
    }
    return category
}

@Composable
private fun SettingsPaneHeader(
    sizing: AdaptivePaneSizing,
    enabled: Boolean,
    onWidthChange: (Int?) -> Unit,
) {
    val width = sizing.widthDp ?: return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(Res.string.settings_action), Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = { onWidthChange(null) }, enabled = enabled, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Refresh, stringResource(Res.string.adaptive_pane_reset))
        }
    }
}

@Composable
private fun SettingsRootLinks(
    onOpen: (SettingsPage) -> Unit,
    onPriceList: () -> Unit,
    enabled: Boolean,
    selectedPage: SettingsPage?,
) {
    SettingsLink(Res.string.p8a_prices, Res.string.p8a_prices_description, Icons.Default.PriceChange,
        warning = false, enabled = enabled, onClick = onPriceList)
    SettingsLink(SettingsPage.PROFILE, Res.string.p8b_profile_description, Icons.Default.Person,
        onOpen, enabled, selectedPage == SettingsPage.PROFILE)
    SettingsLink(SettingsPage.CALENDAR, Res.string.p8a_calendar_description, Icons.Default.CalendarMonth,
        onOpen, enabled, selectedPage == SettingsPage.CALENDAR)
    SettingsLink(SettingsPage.CALCULATOR, Res.string.quick_settings_description, Icons.Default.Calculate,
        onOpen, enabled, selectedPage == SettingsPage.CALCULATOR)
    SettingsLink(SettingsPage.CALCULATIONS, Res.string.p8a_calculations_description, Icons.Default.Calculate,
        onOpen, enabled, selectedPage == SettingsPage.CALCULATIONS)
    SettingsLink(SettingsPage.APPEARANCE, Res.string.p8a_appearance_description, Icons.Default.Palette,
        onOpen, enabled, selectedPage == SettingsPage.APPEARANCE)
    SettingsLink(SettingsPage.DATA, Res.string.p8a_data_description, Icons.Default.Backup,
        onOpen, enabled, selectedPage == SettingsPage.DATA)
    SettingsLink(SettingsPage.SYSTEM, Res.string.p8a_system_description, Icons.Default.Build,
        onOpen, enabled, selectedPage == SettingsPage.SYSTEM)
}

@Composable
fun settingsPageTitle(page: SettingsPage): String = stringResource(page.title)

private val SettingsPage.title: StringResource get() = when (this) {
    SettingsPage.ROOT -> Res.string.settings_action
    SettingsPage.CALENDAR -> Res.string.p7b_settings
    SettingsPage.CALENDAR_WORK -> Res.string.p7b_calendar
    SettingsPage.CALENDAR_REMINDERS -> Res.string.p7b_reminders
    SettingsPage.CALENDAR_SYSTEM -> Res.string.p7b_system
    SettingsPage.CALCULATIONS -> Res.string.p8a_calculations
    SettingsPage.CALCULATOR -> Res.string.quick_calculator
    SettingsPage.PROFILE -> Res.string.p8b_profile
    SettingsPage.PRECISION -> Res.string.p8b_precision
    SettingsPage.CURRENCY -> Res.string.p8b_currency
    SettingsPage.NUMBERING -> Res.string.p8b_numbering
    SettingsPage.PDF -> Res.string.p8b_pdf
    SettingsPage.APPEARANCE -> Res.string.p6c_appearance
    SettingsPage.DASHBOARD -> Res.string.p6c_dashboard
    SettingsPage.PALETTE -> Res.string.p8a_palette
    SettingsPage.DATA -> Res.string.p8a_data
    SettingsPage.BACKUP -> Res.string.p8a_backup
    SettingsPage.RESTORE -> Res.string.p8a_restore
    SettingsPage.SYSTEM -> Res.string.p8a_system
    SettingsPage.DATABASE -> Res.string.p8a_database
    SettingsPage.DIAGNOSTICS -> Res.string.p8a_diagnostics
    SettingsPage.ABOUT -> Res.string.p8a_about
}

@Composable
private fun SettingsLink(
    page: SettingsPage, description: StringResource, icon: ImageVector,
    onOpen: (SettingsPage) -> Unit, enabled: Boolean = true, selected: Boolean = false,
) {
    val warnings = LocalCalendarIntegrationWarnings.current
    val warning = when (page) {
        SettingsPage.CALENDAR -> warnings.any
        SettingsPage.CALENDAR_SYSTEM -> warnings.system
        SettingsPage.CALENDAR_REMINDERS -> warnings.reminders
        else -> false
    }
    SettingsLink(page.title, description, icon, warning = warning, enabled = enabled, selected = selected) { onOpen(page) }
}

@Composable
private fun SettingsLink(title: StringResource, description: StringResource, icon: ImageVector, onClick: () -> Unit) =
    SettingsLink(title, description, icon, warning = false, onClick = onClick)

@Composable
private fun SettingsLink(
    title: StringResource, description: StringResource, icon: ImageVector,
    warning: Boolean, enabled: Boolean = true, selected: Boolean = false, onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().then(if (selected) Modifier.semantics { this.selected = true } else Modifier),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = LocalWorkspaceSpacing.current.cardPaddingDp.dp,
                vertical = LocalWorkspaceSpacing.current.rowVerticalPaddingDp.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (warning) IntegrationWarningDot()
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun SettingsCard(title: StringResource? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(Modifier.padding(LocalWorkspaceSpacing.current.cardPaddingDp.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

internal fun precisionLabelResource(precision: MeasurementPrecision): StringResource = when (precision) {
    MeasurementPrecision.TEN_CENTIMETERS -> Res.string.precision_ten_centimeters
    MeasurementPrecision.ONE_CENTIMETER -> Res.string.precision_one_centimeter
    MeasurementPrecision.FIVE_MILLIMETERS -> Res.string.precision_five_millimeters
    MeasurementPrecision.ONE_MILLIMETER -> Res.string.precision_one_millimeter
}

@Composable
private fun PrecisionSetting(precision: MeasurementPrecision, onChange: (MeasurementPrecision) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val title = stringResource(Res.string.p8a_precision)
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        ContextFeedbackIcon(stringResource(Res.string.p8a_precision_help), title, ContextFeedbackKind.HELP)
    }
    SettingsChoiceField(
        selected = precision,
        options = MeasurementPrecision.entries,
        title = Res.string.p8a_precision_step,
        label = { stringResource(precisionLabelResource(it)) },
        onChange = onChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SettingsChoiceField(
    selected: T,
    options: List<T>,
    title: StringResource,
    label: @Composable (T) -> String,
    enabled: Boolean = true,
    onChange: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val pageActive = LocalSettingsPageActive.current
    val expanded = open && enabled && pageActive
    LaunchedEffect(pageActive) { if (!pageActive) open = false }
    ExposedDropdownMenuBox(expanded, onExpandedChange = { open = it && enabled && pageActive }) {
        OutlinedTextField(
            value = label(selected),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(stringResource(title)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled).fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { open = false },
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
        ) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(label(option)) }, onClick = { open = false; if (pageActive) onChange(option) })
            }
        }
    }
}
