package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.ui.CeilingsLoadingBar
import com.andreyceilings.shared.ui.CeilingsHeaderBackAction
import com.andreyceilings.shared.ui.CeilingsScreenScaffold
import com.andreyceilings.shared.ui.CeilingsFab
import com.andreyceilings.shared.ui.ceilingsFloatingOutlineAlpha
import com.andreyceilings.shared.ui.CeilingsCreateFabEndInset
import com.andreyceilings.shared.ui.CeilingsCreateFabBottomInset
import com.andreyceilings.shared.ui.CeilingsFabProfile
import com.andreyceilings.shared.objects.ObjectsClientsCreateFab
import com.andreyceilings.shared.objects.CompactObjectsSearchField
import com.andreyceilings.shared.objects.localizedProjectSearchLabels
import com.andreyceilings.shared.domain.ObjectsClientsSearch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.calculation.MeasurementPrecision
import com.andreyceilings.shared.navigation.AppNavigationState
import com.andreyceilings.shared.objects.ObjectsClientsStore
import com.andreyceilings.shared.objects.ProjectEditor
import com.andreyceilings.shared.objects.PickerProjectSave
import com.andreyceilings.shared.registry.CeilingRegistryScreen
import com.andreyceilings.shared.registry.RegistryRead
import com.andreyceilings.shared.registry.registryRead
import com.andreyceilings.shared.resources.*
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** Shared ceiling registry and the existing workspace, also hosted over quick-create sources. */
@Composable
fun MeasurementsScreen(
    store: ObjectsClientsStore?,
    navigation: AppNavigationState, precision: MeasurementPrecision,
    contentPadding: PaddingValues, systemTopInset: Dp,
    navigationGuard: MeasurementCreateNavigationGuard,
    onNavigate: (AppNavigationState) -> Unit,
    initialSearch: String = "",
    searchRequest: Int = 0,
    headerVisibleFraction: Float = 1f
) {
    val back = { onNavigate(navigation.back()) }
    val details = store?.measurementDetails
    val editor = store?.measurementEdit
    navigation.measurementCreate?.let { route ->
        MeasurementCreateWorkspace(route.projectId, precision, editor, contentPadding, systemTopInset,
            onBack = back, onSaved = { onNavigate(navigation.measurementCreatedInEditor(route.projectId, it)) },
            navigationGuard = navigationGuard, quoteStore = details?.elements)
        return
    }
    navigation.measurementEdit?.let { route ->
        MeasurementEditScreen(route.projectId, route.measurementId, editor, contentPadding, systemTopInset,
            onBack = back, navigationGuard = navigationGuard, quoteStore = details?.elements)
        return
    }
    if (navigation.measurementProjectPicker) {
        MeasurementProjectPicker(store, contentPadding, back) { onNavigate(navigation.createMeasurement(it)) }
    } else {
        CeilingRegistryScreen(store, contentPadding, initialSearch, searchRequest, headerVisibleFraction) { project, ceiling ->
            onNavigate(navigation.openCeilingWorkspace(project, ceiling))
        }
    }
}

@Composable
private fun MeasurementProjectPicker(
    store: ObjectsClientsStore?, padding: PaddingValues, onClose: () -> Unit, onChoose: (Long) -> Unit
) {
    var retry by remember { mutableIntStateOf(0) }
    val flow = remember(store) { store?.rows?.flowOn(Dispatchers.Default) }
    val result = registryRead(flow, retry)
    val rows = (result as? RegistryRead.Ready)?.data
    val scope = rememberCoroutineScope()
    var editor by rememberSaveable { mutableStateOf(false) }
    val save by store?.pickerProjectSave?.collectAsState(PickerProjectSave.Idle)
        ?: remember { mutableStateOf<PickerProjectSave>(PickerProjectSave.Idle) }
    val busy = save == PickerProjectSave.Saving
    val onChooseLatest by rememberUpdatedState(onChoose)
    LaunchedEffect(store, save) {
        val created = save as? PickerProjectSave.Saved ?: return@LaunchedEffect
        editor = false
        onChooseLatest(created.id)
        store?.clearPickerResult(created)
    }
    val failed = stringResource(Res.string.p6c_unavailable)
    val listState = rememberLazyListState()
    val scrolled by remember { derivedStateOf {
        listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
    } }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val searchLabels = localizedProjectSearchLabels()
    val projects = remember(rows?.projects, query, searchLabels) {
        ObjectsClientsSearch.projects(rows?.projects.orEmpty(), query, labels = searchLabels)
    }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val keyboardVisible = WindowInsets.ime.asPaddingValues().calculateBottomPadding() > 0.dp
    fun dismissKeyboard() { focusManager.clearFocus(); keyboard?.hide() }
    fun updateQuery(value: String) {
        if (query == value) return
        query = value
        scope.launch { listState.scrollToItem(0) }
    }
    fun toggleSearch() {
        if (searchOpen) {
            dismissKeyboard()
            updateQuery("")
        }
        searchOpen = !searchOpen
        scope.launch { listState.scrollToItem(0) }
    }
    val direction = LocalLayoutDirection.current
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val actionRowHeight = 56.dp
    CeilingsScreenScaffold(
        windowInsets = WindowInsets(0, 0, 0, 0),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
            bottom = if (keyboardVisible) 8.dp else maxOf(padding.calculateBottomPadding(),
                CeilingsCreateFabBottomInset + CeilingsFabProfile.CREATE.drawSize + 8.dp)
        ),
        bottomGradient = false,
        // Only actions are pinned. The title remains the first scrolling list item.
        header = {
            Spacer(Modifier.height(padding.calculateTopPadding() +
                if (searchOpen) actionRowHeight else 0.dp))
        },
        overlay = {
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .padding(top = padding.calculateTopPadding(),
                    start = (padding.calculateStartPadding(direction) - 8.dp).coerceAtLeast(0.dp),
                    end = (padding.calculateEndPadding(direction) - 8.dp).coerceAtLeast(0.dp))
                .heightIn(min = actionRowHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CeilingsHeaderBackAction(scrolled = scrolled, blocked = busy,
                    onBack = { dismissKeyboard(); onClose() })
                if (searchOpen) {
                    CompactObjectsSearchField(
                        value = query,
                        onChange = ::updateQuery,
                        onClear = { updateQuery("") },
                        onFocusChange = {},
                        placeholder = stringResource(Res.string.work_search_projects),
                        modifier = Modifier.weight(1f),
                        inputModifier = Modifier.focusRequester(focusRequester)
                    )
                    LaunchedEffect(Unit) {
                        focusRequester.requestFocus()
                        keyboard?.show()
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                CeilingsFab(onClick = ::toggleSearch,
                    actionLabel = stringResource(if (searchOpen) Res.string.p5d_cancel else Res.string.p6c_search),
                    profile = CeilingsFabProfile.COMPACT,
                    enabled = !busy && rows != null,
                    containerColor = if (dark) colors.surfaceContainerHigh else Color.White,
                    outlineAlpha = ceilingsFloatingOutlineAlpha(dark)) {
                    Icon(if (searchOpen) Icons.Default.Close else Icons.Default.Search, null,
                        tint = colors.onSurface, modifier = Modifier.size(24.dp))
                }
            }
            ObjectsClientsCreateFab(
                visible = rows != null && store != null && !busy && !editor && !keyboardVisible,
                actionLabel = stringResource(Res.string.p6c_create_project),
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = CeilingsCreateFabEndInset, bottom = CeilingsCreateFabBottomInset),
                onClick = { dismissKeyboard(); editor = true }
            )
        }
    ) { listPadding ->
        LazyColumn(Modifier.fillMaxSize().imePadding(), state = listState, contentPadding = listPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!searchOpen) item(key = "picker-title") {
                Box(Modifier.fillMaxWidth().heightIn(min = actionRowHeight)
                    .padding(start = 48.dp, end = 56.dp), contentAlignment = Alignment.CenterStart) {
                    Text(stringResource(Res.string.p6c_choose_project),
                        style = MaterialTheme.typography.titleLarge, color = colors.onSurface)
                }
            }
            when (result) {
                RegistryRead.Loading -> item { CeilingsLoadingBar() }
                RegistryRead.Unavailable -> item {
                    Text(failed, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { retry++ }) { Text(stringResource(Res.string.p6c_retry)) }
                }
                is RegistryRead.Ready -> if (result.data.projects.isEmpty()) {
                    item {
                        Text(stringResource(Res.string.p6c_need_project), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else if (projects.isEmpty()) {
                    item(key = "picker-no-matches") {
                        Text(stringResource(Res.string.p6c_no_matches), color = colors.onSurfaceVariant)
                    }
                } else {
                    items(projects, key = { it.id }) { project ->
                        Card(
                            onClick = { dismissKeyboard(); onChoose(project.id) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(21.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(project.address.ifBlank { project.title },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    if (project.clientName.isNotBlank()) {
                                        Text(project.clientName, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    if (editor && rows != null && store != null) ProjectEditor(null, rows.clients, busy,
        failed.takeIf { save == PickerProjectSave.Failed },
        onDismiss = { if (!busy) { editor = false; store.clearPickerResult(save) } },
        onSave = { draft -> scope.launch(start = CoroutineStart.UNDISPATCHED) { store.createPickerProject(draft) } },
        onCreateClient = { draft -> withContext(Dispatchers.Default) { store.saveClient(null, draft) } })
}
