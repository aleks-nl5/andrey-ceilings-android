package com.andreyceilings.app.ui.screens

import com.andreyceilings.app.R
import com.andreyceilings.shared.localization.appLanguageContext
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.app.data.db.CeilingsDatabase
import com.andreyceilings.shared.objects.CardSwipeState
import com.andreyceilings.shared.objects.ContactAction
import com.andreyceilings.shared.objects.messengerLinks
import com.andreyceilings.shared.objects.tryOpenContactLinks
import com.andreyceilings.shared.objects.ObjectsClientsRows
import com.andreyceilings.shared.objects.ObjectsClientsScreen
import com.andreyceilings.shared.objects.ObjectsClientsTab
import com.andreyceilings.shared.objects.ObjectsClientsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withContext

private sealed interface ObjectRowsRead {
    data object Loading : ObjectRowsRead
    data object Failed : ObjectRowsRead
    data class Ready(val rows: ObjectsClientsRows) : ObjectRowsRead
}

/**
 * Thin Android-only boundary: real SQLCipher session + OS intents.
 * Search, edits, confirmation and CRUD rules are shared in commonMain.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ObjectsClientsHost(
    database: CeilingsDatabase?,
    detailsProjectId: Long?,
    onOpenProject: (Long) -> Unit,
    onCloseProject: () -> Unit,
    onProjectHeaderProgress: (Float) -> Unit = {},
    onListTabChanged: (ObjectsClientsTab) -> Unit = {},
    openCreateProject: Boolean,
    headerVisibleFraction: Float,
    onCreateProjectConsumed: () -> Unit,
    onOpenMeasurement: (Long, Long) -> Unit = { _, _ -> },
    measurementEdit: com.andreyceilings.shared.navigation.MeasurementEdit? = null,
    measurementCreate: com.andreyceilings.shared.navigation.MeasurementCreate? = null,
    measurementPrecision: com.andreyceilings.shared.calculation.MeasurementPrecision = com.andreyceilings.shared.calculation.MeasurementPrecision.ONE_CENTIMETER,
    onCreateMeasurement: (Long) -> Unit = {},
    onMeasurementCreated: (Long, Long) -> Unit = { _, _ -> },
    measurementCreateNavigationGuard: com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard? = null,
    swipeState: CardSwipeState? = null,
    onOpenCeilingRegistry: (() -> Unit)? = null,
    initialClients: Boolean = false,
    initialSearch: String = "",
    searchRequest: Int = 0,
    returnToProjectsRequest: Int = 0,
    requestedClientId: Long? = null,
    onClientRequestConsumed: () -> Unit = {},
    onCalendarEdit: ((com.andreyceilings.shared.calendar.CalendarEditorRoute) -> Unit)? = null,
    onProjectCalendar: ((String) -> Unit)? = null,
    foreground: Boolean = true,
    onOpenQuoteRevision: ((String?) -> Unit)? = null,
    bottomChromeReserve: Dp = 84.dp,
    onPaneWidthChange: ((Int?) -> Unit)? = null,
    allowPaneInput: () -> Boolean = { true },
) {
    val context = LocalContext.current
    val store = remember(database) {
        database?.objectsClientsStore
    }
    var retry by remember(store) { mutableIntStateOf(0) }
    val read = key(store, retry) {
        produceState<ObjectRowsRead>(store?.cachedRows?.let { ObjectRowsRead.Ready(it) }
            ?: if (store == null) ObjectRowsRead.Failed else ObjectRowsRead.Loading, foreground) {
            if (!foreground) return@produceState
            if (store == null) value = ObjectRowsRead.Failed
            else try {
                store.observeRowsForUi().collect { result ->
                    value = result?.let { ObjectRowsRead.Ready(it) } ?: ObjectRowsRead.Failed
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                value = ObjectRowsRead.Failed
            }
        }.value
    }
    val loadedRows = (read as? ObjectRowsRead.Ready)?.rows
    val rows = loadedRows ?: ObjectsClientsRows(emptyList(), emptyList())

    fun openIntents(uris: List<String>, dial: Boolean = false) {
        if (!tryOpenContactLinks(uris) { uri ->
                context.startActivity(Intent(if (dial) Intent.ACTION_DIAL else Intent.ACTION_VIEW, Uri.parse(uri)))
            }) Toast.makeText(context, context.appLanguageContext().getString(R.string.open_application_failed),
                Toast.LENGTH_LONG).show()
    }

    fun openIntent(uri: Uri, dial: Boolean = false) = openIntents(listOf(uri.toString()), dial)

    ObjectsClientsScreen(
        foreground = foreground,
        onPaneWidthChange = onPaneWidthChange,
        allowPaneInput = allowPaneInput,
        onOpenQuoteRevision = onOpenQuoteRevision,
        rows = rows,
        rowsReady = loadedRows != null,
        rowsReadFailed = read == ObjectRowsRead.Failed,
        onRetryRows = if (store != null) ({ retry++ }) else null,
        initialTab = if (initialClients) ObjectsClientsTab.CLIENTS else ObjectsClientsTab.PROJECTS,
        initialSearch = initialSearch,
        searchRequest = searchRequest,
        returnToProjectsRequest = returnToProjectsRequest,
        requestedClientId = requestedClientId,
        onClientRequestConsumed = onClientRequestConsumed,
        onCalendarEdit = onCalendarEdit,
        onProjectCalendar = onProjectCalendar,
        onOpenCeilingRegistry = onOpenCeilingRegistry,
        swipeState = swipeState,
        detailsProjectId = detailsProjectId,
        measurementCreate = measurementCreate,
        measurementEdit = measurementEdit,
        measurementPrecision = measurementPrecision,
        onCreateMeasurement = onCreateMeasurement,
        onMeasurementCreated = onMeasurementCreated,
        measurementCreateNavigationGuard = measurementCreateNavigationGuard,
        onOpenMeasurement = onOpenMeasurement,
        detailsStore = store,
        onOpenProject = onOpenProject,
        onCloseProject = onCloseProject,
        onProjectHeaderProgress = onProjectHeaderProgress,
        onListTabChanged = onListTabChanged,
        databaseAvailable = store != null,
        requestCreateProject = openCreateProject,
        headerVisibleFraction = headerVisibleFraction,
        onCreateProjectConsumed = onCreateProjectConsumed,
        horizontalOverlayInset = 16.dp,
        contentPadding = PaddingValues(
            start = 16.dp, end = 16.dp,
            top = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding() + 72.dp,
            bottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding() + bottomChromeReserve
        ),
        editorContentPadding = measurementEditorPadding(),
        onSaveClient = { id, draft ->
            withContext(Dispatchers.IO) {
                checkNotNull(store) { "База даних недоступна." }.saveClient(id, draft)
            }
        },
        onSaveProject = { id, draft ->
            withContext(Dispatchers.IO) {
                checkNotNull(store) { "База даних недоступна." }.saveProject(id, draft)
            }
        },
        onDeleteClient = { id ->
            withContext(Dispatchers.IO) {
                checkNotNull(store) { "База даних недоступна." }.deleteClient(id)
            }
        },
        onDeleteProject = { id ->
            withContext(Dispatchers.IO) {
                checkNotNull(store) { "База даних недоступна." }.deleteProject(id)
            }
        },
        onDial = { phone ->
            if (phone.isNotBlank()) openIntent(Uri.fromParts("tel", phone.trim(), null), dial = true)
        },
        onProjectDial = { phone ->
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone.trim(), null)))
        },
        onExternalAction = { action, raw ->
            val links = when (action) {
                ContactAction.GOOGLE_MAPS ->
                    listOf("https://www.google.com/maps/search/?api=1&query=${Uri.encode(raw)}")
                ContactAction.WAZE ->
                    listOf("https://waze.com/ul?q=${Uri.encode(raw)}&navigate=yes")
                else -> messengerLinks(action, raw)
            }
            if (links.isEmpty()) {
                Toast.makeText(context,
                    context.appLanguageContext().getString(R.string.international_phone_required),
                    Toast.LENGTH_LONG).show()
            } else openIntents(links)
        }
    )
}
