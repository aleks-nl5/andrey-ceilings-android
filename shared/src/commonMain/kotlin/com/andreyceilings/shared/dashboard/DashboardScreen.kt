package com.andreyceilings.shared.dashboard

import com.andreyceilings.shared.localization.LocalRegionalFormat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import com.andreyceilings.shared.adaptive.LocalWorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceSpacing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.objects.compactQuoteAmount
import com.andreyceilings.shared.calendar.*
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import com.andreyceilings.shared.registry.RegistryRead
import com.andreyceilings.shared.registry.registryRead
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource

/** The host owns scrolling, system insets and public rates transport. */
@Composable
fun DashboardScreen(
    store: DashboardStore?,
    preferences: DashboardPreferences,
    onCeilings: (() -> Unit)?,
    onObjects: (() -> Unit)?,
    onClients: (() -> Unit)?,
    onEstimates: (() -> Unit)?,
    onCalendar: (() -> Unit)?,
    todayLabel: String,
    nowMillis: Long,
    upcomingEvents: List<UpcomingWorkEvent> = emptyList(),
    onOpenProject: ((String) -> Unit)? = null,
    currencyRates: CurrencyRatesUiState? = null,
    onCurrencyRefresh: (() -> Unit)? = null,
    onCurrencyMessageDismiss: ((Long) -> Unit)? = null,
    onMonobank: (() -> Unit)? = null,
    formatCurrencyDate: ((Long) -> String)? = null,
    modifier: Modifier = Modifier,
    calendar: CalendarStore? = null,
    onCalendarEdit: ((CalendarEditorRoute) -> Unit)? = null,
    calendarActivation: Int = 0,
    databaseOpening: Boolean = false,
    foreground: Boolean = true,
) {
    // Calendar time belongs to the dashboard, not to the currency rate refresh state.
    var liveCalendarMillis by remember(calendar, calendarActivation) { mutableLongStateOf(dashboardClockMillis()) }
    val calendarMillis = if (calendar == null) nowMillis else liveCalendarMillis
    val now = Instant.fromEpochMilliseconds(calendarMillis)
    LaunchedEffect(calendar, calendarActivation, foreground) { if (foreground) calendar?.refreshUpcoming() }
    val optionsRead = calendarOptionsState(calendar)
    val calendarOptions = optionsRead.data()
    val zone = calendarOptions?.settings?.zone ?: TimeZone.currentSystemDefault()
    val today = now.toLocalDateTime(zone).date
    val workRead = if (calendar != null && calendarOptions == null && optionsRead is CalendarRead.Loading)
        calendar.cachedUpcoming(today, limit = 12, includeOngoing = true)?.let { CalendarRead.Ready(it) } ?: CalendarRead.Loading
    else upcomingCalendarState(calendar, today, null, 12, now, includeOngoing = true, refresh = foreground)
    val nextBoundary = workRead.data().orEmpty().mapNotNull { it.nextDashboardBoundary(now) }.minOrNull()
    LaunchedEffect(calendar, calendarActivation, nextBoundary, foreground) {
        if (calendar == null || !foreground) return@LaunchedEffect
        while (true) {
            val actual = dashboardClockMillis()
            if (actual < liveCalendarMillis) calendar.refreshUpcoming()
            liveCalendarMillis = actual
            val minuteDelay = 60_000L - actual.mod(60_000L)
            val boundaryDelay = nextBoundary?.toEpochMilliseconds()?.minus(actual)?.takeIf { it > 0 }
            delay(minOf(minuteDelay, boundaryDelay ?: minuteDelay))
        }
    }
    val scheduled = workRead.data().orEmpty().filter { it.upcoming(now) }.mapNotNull { work ->
        val eventZone = work.draft.schedule.zone
        val next = work.days.firstOrNull { day ->
            day.interval?.let { it.endExclusive > now } ?: (day.date >= now.toLocalDateTime(eventZone).date)
        } ?: return@mapNotNull null
        val start = next.interval?.start ?: next.date.atStartOfDayIn(eventZone)
        val end = next.interval?.endExclusive ?: next.date.shift(1).atStartOfDayIn(eventZone)
        UpcomingWorkEvent("${work.key.rootUuid}/${work.key.originalDate}", start.toEpochMilliseconds(),
            dashboardWorkDate(next.date), if (work.draft.schedule.mode == WorkTimeMode.TIMED)
                start.toLocalDateTime(eventZone).time.displayTime() else stringResource(work.draft.schedule.mode.label()),
            work.draft.title, work.projectLabel ?: work.contact.address.orEmpty(), work.contact.name,
            endsAtMillis = end.toEpochMilliseconds(), key = work.key)
    }
    val summary = registryRead(store?.rows)
    val stats = (summary as? RegistryRead.Ready)?.data
    val count = registryRead(store?.quoteCount)
    val financeVisible = preferences.isVisible(DashboardBlock.FINANCE)
    val financeFlow = remember(store, financeVisible) { if (financeVisible) store?.approvedFinance() else null }
    val finance = registryRead(financeFlow)
    val countText = (count as? RegistryRead.Ready)?.data?.toString()
    val region = LocalRegionalFormat.current
    val areaUnit = stringResource(Res.string.unit_square_meter)
    val area = stats?.let { dashboardAreaLabel(it.area, region, areaUnit) }
    val spacing = LocalWorkspaceSpacing.current
    val fontScale = LocalDensity.current.fontScale
    val ratesAvailable = currencyRates != null && formatCurrencyDate != null
    val workContent: @Composable (Modifier) -> Unit = { cardModifier ->
        UpcomingEventsCard(
            if (calendar == null) upcomingEvents else scheduled,
            if (calendar == null) todayLabel else dashboardWorkDate(today), calendarMillis,
            store != null && (calendar == null || workRead !is CalendarRead.Unavailable), onCalendar, onOpenProject,
            modifier = cardModifier,
            onOpenWork = onCalendarEdit?.let { open -> { open(CalendarEditorRoute.Open(it)) } },
            onAddWork = onCalendarEdit?.takeIf { calendar != null }?.let { open -> { open(CalendarEditorRoute.Create()) } },
            loading = databaseOpening || workRead is CalendarRead.Loading,
        )
    }
    val ratesContent: @Composable (Modifier) -> Unit = { cardModifier ->
        if (currencyRates != null && formatCurrencyDate != null) {
            CurrencyRatesCard(state = currencyRates, onRefresh = onCurrencyRefresh,
                onMonobank = onMonobank, onMessageTimeout = onCurrencyMessageDismiss,
                formatDate = formatCurrencyDate, modifier = cardModifier)
        }
    }
    val currentWork by rememberUpdatedState(workContent)
    val currentRates by rememberUpdatedState(ratesContent)
    // Keep card-local effects (e.g. transient currency message timeout) alive
    // when an existing card moves between rows on a resize.
    val workCard = remember { movableContentOf<Modifier> { currentWork(it) } }
    val ratesCard = remember { movableContentOf<Modifier> { currentRates(it) } }
    // Data observers and clock/rates ownership remain above presentation layout.
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val contentWidth = minOf(maxWidth, 1120.dp)
        Column(
            Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(if (spacing == WorkspaceSpacing.COMPACT) 8.dp else 10.dp),
        ) {
            preferences.rows(contentWidth.value.toInt(), fontScale, ratesAvailable).forEach { blocks ->
                key(blocks.first()) {
                    if (blocks.first().columns == 0) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            blocks.forEach { block ->
                                val weight = if (block == DashboardBlock.WORK) 3f else 2f
                                val cardModifier = Modifier.weight(weight)
                                if (block == DashboardBlock.WORK) workCard(cardModifier)
                                else ratesCard(cardModifier)
                            }
                        }
                    } else Row(
                        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        blocks.forEach { block ->
                        val value = when (block) {
                            DashboardBlock.FINANCE -> (finance as? RegistryRead.Ready)?.data?.let { com.andreyceilings.shared.money.approvedMoney(it) }
                                ?: if (store == null || finance is RegistryRead.Loading) "" else stringResource(Res.string.p6a_finance_unavailable)
                            DashboardBlock.AREA -> area
                            DashboardBlock.CEILINGS -> stats?.ceilingCount?.toString()
                            DashboardBlock.QUOTES -> countText
                            DashboardBlock.OBJECTS -> stats?.projectCount?.toString()
                            DashboardBlock.CLIENTS -> stats?.clientCount?.toString()
                            else -> null
                        } ?: when (if (block == DashboardBlock.QUOTES) count else summary) {
                            RegistryRead.Loading -> ""
                            else -> if (store == null) "" else stringResource(Res.string.p6c_unavailable)
                        }
                        val action = when (block) {
                            DashboardBlock.CEILINGS -> onCeilings
                            DashboardBlock.QUOTES -> onEstimates
                            DashboardBlock.OBJECTS -> onObjects
                            DashboardBlock.CLIENTS -> onClients
                            else -> null
                        }
                        key(block) {
                            DashboardTile(block, value, Modifier.weight(1f).fillMaxHeight(),
                                action.takeUnless { databaseOpening })
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTile(block: DashboardBlock, value: String, modifier: Modifier, action: (() -> Unit)?) {
    val isRegistry = block.columns == 2
    val shape = RoundedCornerShape(16.dp)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    val content: @Composable ColumnScope.() -> Unit = {
        Column(
            Modifier.fillMaxSize().heightIn(min = if (isRegistry) 100.dp else 78.dp)
                .padding(if (LocalWorkspaceSpacing.current == WorkspaceSpacing.COMPACT) 6.dp else 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
        ) {
            Icon(block.icon(), null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(if (isRegistry) 32.dp else 20.dp))
            Text(stringResource(block.label()), style = if (isRegistry) MaterialTheme.typography.titleMedium
                else MaterialTheme.typography.titleSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            // Keep the text line reserved; cached values stay visible, uncached reads stay blank.
            Text(value, minLines = 1, style = if (isRegistry) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    if (action == null) Card(modifier, shape = shape, colors = colors, content = content)
    else Card(action, modifier, shape = shape, colors = colors, content = content)
}

private fun DashboardBlock.icon(): ImageVector = when (this) {
    DashboardBlock.WORK -> Icons.Default.CalendarMonth
    DashboardBlock.FINANCE -> Icons.Default.Payments
    DashboardBlock.AREA -> Icons.Default.SquareFoot
    DashboardBlock.CEILINGS -> Icons.Default.CropSquare
    DashboardBlock.QUOTES -> Icons.Default.ReceiptLong
    DashboardBlock.OBJECTS -> Icons.Default.Business
    DashboardBlock.CLIENTS -> Icons.Default.People
    DashboardBlock.RATES -> Icons.Default.CurrencyExchange
}

internal fun DashboardBlock.label() = when (this) {
    DashboardBlock.WORK -> Res.string.p6c_upcoming
    DashboardBlock.FINANCE -> Res.string.p6c_approved_value
    DashboardBlock.AREA -> Res.string.p6c_total_area
    DashboardBlock.CEILINGS -> Res.string.p6c_ceilings
    DashboardBlock.QUOTES -> Res.string.p6c_quotes
    DashboardBlock.OBJECTS -> Res.string.p6c_objects
    DashboardBlock.CLIENTS -> Res.string.p6c_clients
    DashboardBlock.RATES -> Res.string.p6c_rates
}

@Composable
private fun dashboardWorkDate(date: kotlinx.datetime.LocalDate): String =
    stringResource(date.dayOfWeek.label()) + " " + LocalRegionalFormat.current.dayMonth(date)
