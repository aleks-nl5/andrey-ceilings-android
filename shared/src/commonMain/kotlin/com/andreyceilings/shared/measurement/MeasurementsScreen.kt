package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.ui.CeilingsLoadingBar
import com.andreyceilings.shared.ui.CeilingsHeaderBackAction
import com.andreyceilings.shared.ui.CeilingsScreenScaffold
import com.andreyceilings.shared.ui.CeilingsPinnedContent
import com.andreyceilings.shared.ui.CeilingsCreateFabEndInset
import com.andreyceilings.shared.ui.CeilingsCreateFabBottomInset
import com.andreyceilings.shared.ui.CeilingsFabProfile
import com.andreyceilings.shared.objects.ObjectsClientsCreateFab
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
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
    val direction = LocalLayoutDirection.current
    CeilingsScreenScaffold(
        windowInsets = WindowInsets(0, 0, 0, 0),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
            bottom = maxOf(padding.calculateBottomPadding(),
                CeilingsCreateFabBottomInset + CeilingsFabProfile.CREATE.drawSize + 8.dp)
        ),
        bottomGradient = false,
        header = {
            Column {
                Spacer(Modifier.height(padding.calculateTopPadding()))
                CeilingsPinnedContent {
                    Row(Modifier.fillMaxWidth()
                        .padding(start = (padding.calculateStartPadding(direction) - 8.dp).coerceAtLeast(0.dp),
                            end = padding.calculateEndPadding(direction))
                        .heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CeilingsHeaderBackAction(scrolled = scrolled, blocked = busy, onBack = onClose)
                        Text(stringResource(Res.string.p6c_choose_project), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        overlay = {
            ObjectsClientsCreateFab(
                visible = rows != null && store != null && !busy && !editor,
                actionLabel = stringResource(Res.string.p6c_create_project),
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = CeilingsCreateFabEndInset, bottom = CeilingsCreateFabBottomInset),
                onClick = { editor = true }
            )
        }
    ) { listPadding ->
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = listPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                } else {
                    items(result.data.projects, key = { it.id }) { project ->
                        Card(
                            onClick = { onChoose(project.id) },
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
