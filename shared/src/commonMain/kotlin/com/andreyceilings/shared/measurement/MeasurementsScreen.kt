package com.andreyceilings.shared.measurement

import com.andreyceilings.shared.ui.CeilingsLoadingBar
import com.andreyceilings.shared.ui.CeilingsScreenScaffold
import com.andreyceilings.shared.ui.CeilingsFab
import com.andreyceilings.shared.ui.ceilingsFloatingOutlineAlpha
import com.andreyceilings.shared.ui.CeilingsCreateFabEndInset
import com.andreyceilings.shared.ui.CeilingsCreateFabBottomInset
import com.andreyceilings.shared.ui.CeilingsFabProfile
import com.andreyceilings.shared.objects.CompactObjectsSearchField
import com.andreyceilings.shared.objects.localizedProjectSearchLabels
import com.andreyceilings.shared.domain.ObjectsClientsSearch
import androidx.compose.foundation.layout.*
import com.andreyceilings.shared.input.imeMotionInsets
import com.andreyceilings.shared.input.imeLerp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.andreyceilings.shared.ui.CeilingsPinnedContent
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
    headerVisibleFraction: Float = 1f,
    onPickerHeaderProgress: (Float) -> Unit = {},
    foreground: Boolean = true,
    ownsEntry: (() -> Boolean)? = null,
    onRegistryDeleteBusy: (Boolean) -> Unit = {},
) {
    fun ownsInput() = foreground && ownsEntry?.invoke() != false
    val back = { if (ownsInput()) onNavigate(navigation.back()) }
    val details = store?.measurementDetails
    val editor = store?.measurementEdit
    navigation.measurementCreate?.let { route ->
        MeasurementCreateWorkspace(route.projectId, precision, editor, contentPadding, systemTopInset,
            onBack = back, onSaved = { onNavigate(navigation.measurementCreatedInEditor(route.projectId, it)) },
            navigationGuard = navigationGuard, quoteStore = details?.elements,
            active = foreground, ownsEntry = ownsEntry)
        return
    }
    navigation.measurementEdit?.let { route ->
        ExistingMeasurementEditEntry(route.projectId, route.measurementId, editor, contentPadding, systemTopInset,
            onBack = back, navigationGuard = navigationGuard, quoteStore = details?.elements,
            active = foreground, ownsEntry = ownsEntry)
        return
    }
    if (navigation.measurementProjectPicker) {
        if (!foreground) return
        MeasurementProjectPicker(store, contentPadding, systemTopInset, onPickerHeaderProgress, back, ::ownsInput) { onNavigate(navigation.createMeasurement(it)) }
    } else {
        CeilingRegistryScreen(store, contentPadding, initialSearch, searchRequest, headerVisibleFraction, foreground, ::ownsInput, onRegistryDeleteBusy) { project, ceiling ->
            onNavigate(navigation.openCeilingWorkspace(project, ceiling))
        }
    }
}

@Composable
private fun MeasurementProjectPicker(
    store: ObjectsClientsStore?, padding: PaddingValues, systemTopInset: Dp,
    onHeaderProgress: (Float) -> Unit, onClose: () -> Unit, ownsEntry: () -> Boolean, onChoose: (Long) -> Unit
) {
    var retry by remember { mutableIntStateOf(0) }
    val flow = remember(store) { store?.observeRowsForUi() }
    val result = registryRead(flow, retry)
    val rows = (result as? RegistryRead.Ready)?.data
    val scope = rememberCoroutineScope()
    var editor by rememberSaveable { mutableStateOf(false) }
    val save by store?.pickerProjectSave?.collectAsState(PickerProjectSave.Idle)
        ?: remember { mutableStateOf<PickerProjectSave>(PickerProjectSave.Idle) }
    val busy = save == PickerProjectSave.Saving
    val onChooseLatest by rememberUpdatedState(onChoose)
    val latestOwnsEntry by rememberUpdatedState(ownsEntry)
    LaunchedEffect(store, save) {
        val created = save as? PickerProjectSave.Saved ?: return@LaunchedEffect
        if (!latestOwnsEntry()) return@LaunchedEffect
        editor = false
        store?.clearPickerResult(created)
        onChooseLatest(created.id)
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
    val ime = imeMotionInsets().sample(androidx.compose.ui.platform.LocalDensity.current)
    val keyboardVisible = ime.engaged
    fun dismissKeyboard() { focusManager.clearFocus(); keyboard?.hide() }
    // Keep the unfiltered anchor across search; stable project keys also let
    // LazyColumn retain a visible matching row during incremental filtering.
    var anchorIndex by rememberSaveable { mutableIntStateOf(0) }
    var anchorOffset by rememberSaveable { mutableIntStateOf(0) }
    var anchorProject by rememberSaveable { mutableStateOf<Long?>(null) }
    fun updateQuery(value: String) {
        if (query == value) return
        if (query.isBlank() && value.isNotBlank()) {
            anchorIndex = listState.firstVisibleItemIndex
            anchorOffset = listState.firstVisibleItemScrollOffset
            anchorProject = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == anchorIndex }?.key as? Long
        }
        val restore = query.isNotBlank() && value.isBlank()
        query = value
        if (restore) {
            val all = rows?.projects.orEmpty()
            val index = anchorProject?.let { id ->
                all.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.plus(1)
            } ?: anchorIndex.coerceIn(0, all.size)
            listState.requestScrollToItem(index, anchorOffset)
        }
    }
    fun toggleSearch() {
        if (searchOpen) {
            dismissKeyboard()
            updateQuery("")
        }
        searchOpen = !searchOpen
    }
    val direction = LocalLayoutDirection.current
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val actionRowHeight = 56.dp
    val dockProgress by animateFloatAsState(if (scrolled) 1f else 0f, tween(280))
    val progressCallback by rememberUpdatedState(onHeaderProgress)
    LaunchedEffect(dockProgress) { progressCallback(dockProgress) }
    DisposableEffect(Unit) { onDispose { progressCallback(0f) } }
    // Same at-rest and docked coordinates as ProjectDetailsMovingTitle.
    val actionTop = padding.calculateTopPadding() +
        (systemTopInset + 8.dp - padding.calculateTopPadding()) * dockProgress
    val fabBackground = if (dark) colors.surfaceContainerHigh else Color.White
    val actionTint = lerp(colors.primary, colors.onSurface, dockProgress)
    CeilingsScreenScaffold(
        windowInsets = WindowInsets(0, 0, 0, 0),
        contentPadding = PaddingValues(
            start = padding.calculateStartPadding(direction),
            end = padding.calculateEndPadding(direction),
            bottom = imeLerp(maxOf(padding.calculateBottomPadding(),
                CeilingsCreateFabBottomInset + CeilingsFabProfile.CREATE.drawSize + 8.dp), 8.dp, ime.openFraction)
        ),
        bottomGradient = false,
        // Only actions are pinned. The title remains the first scrolling list item.
        header = { Spacer(Modifier.height(padding.calculateTopPadding())) },
        topGradient = {
            com.andreyceilings.shared.theme.CeilingsEdgeGradient(
                com.andreyceilings.shared.theme.CeilingsEdge.TOP,
                Modifier.fillMaxWidth().height(actionTop + actionRowHeight +
                    com.andreyceilings.shared.theme.CeilingsEdgeDefaults.FadeHeight))
        },
        overlay = {
            if (dockProgress > 0.95f || searchOpen) {
                CeilingsPinnedContent(Modifier.align(Alignment.TopCenter)
                    .padding(top = actionTop)) { Spacer(Modifier.fillMaxWidth().height(actionRowHeight)) }
            }
            Row(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .padding(top = actionTop, start = padding.calculateStartPadding(direction),
                    end = padding.calculateEndPadding(direction))
                .heightIn(min = actionRowHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CeilingsFab(onClick = { dismissKeyboard(); onClose() },
                    actionLabel = stringResource(Res.string.p8a_back),
                    profile = CeilingsFabProfile.COMPACT, progress = dockProgress,
                    enabled = !busy, containerColor = fabBackground,
                    outlineAlpha = ceilingsFloatingOutlineAlpha(dark)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null,
                        tint = actionTint, modifier = Modifier.size(23.dp))
                }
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
                    containerColor = fabBackground,
                    outlineAlpha = ceilingsFloatingOutlineAlpha(dark)) {
                    Icon(if (searchOpen) Icons.Default.Close else Icons.Default.Search, null,
                        tint = colors.onSurface, modifier = Modifier.size(24.dp))
                }
            }
            // Paint the same CREATE geometry from the first frame; readiness
            // affects clickability, not the visibility animation.
            if (store != null && !editor && !keyboardVisible) {
                CeilingsFab(
                    enabled = rows != null && !busy,
                    actionLabel = stringResource(Res.string.p6c_create_project),
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = CeilingsCreateFabEndInset, bottom = CeilingsCreateFabBottomInset),
                    onClick = { dismissKeyboard(); editor = true }
                ) {
                    Icon(Icons.Default.Add, null, tint = colors.onPrimaryContainer)
                }
            }
        }
    ) { listPadding ->
        LazyColumn(Modifier.fillMaxSize().imePadding(), state = listState, contentPadding = listPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item(key = "picker-title") {
                Box(Modifier.fillMaxWidth().heightIn(min = actionRowHeight)
                    .padding(start = 56.dp, end = 56.dp), contentAlignment = Alignment.CenterStart) {
                    if (!searchOpen) Text(stringResource(Res.string.p6c_choose_project),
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
        onSave = { draft ->
            if (ownsEntry()) scope.launch(start = CoroutineStart.UNDISPATCHED) { store.createPickerProject(draft) }
        },
        onCreateClient = { draft ->
            if (!ownsEntry()) throw kotlinx.coroutines.CancellationException("Stale measurement picker callback")
            withContext(Dispatchers.Default) { store.saveClient(null, draft) }
        })
}
