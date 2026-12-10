package com.andreyceilings.shared.objects

import com.andreyceilings.shared.ui.CeilingsLoadingBar
import com.andreyceilings.shared.ui.mouseContextMenu
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import com.andreyceilings.shared.ui.HoverActionTooltip
import com.andreyceilings.shared.navigation.adaptiveRegistryOwnsInput
import com.andreyceilings.shared.adaptive.AdaptiveLayoutPolicy
import com.andreyceilings.shared.adaptive.AdaptivePaneResizeHandle
import com.andreyceilings.shared.adaptive.WorkspaceSection
import com.andreyceilings.shared.adaptive.LocalWorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceSpacing
import com.andreyceilings.shared.adaptive.rememberAdaptivePaneSizing
import com.andreyceilings.shared.navigation.nav3ObjectsSupportsSplit
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.key
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import com.andreyceilings.shared.ui.CeilingsPopupMenu
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import com.andreyceilings.shared.navigation.rememberRegistryScroll
import com.andreyceilings.shared.navigation.LocalNav3ObjectsHost
import com.andreyceilings.shared.navigation.Nav3ObjectsScene
import com.andreyceilings.shared.navigation.Nav3ObjectsHost
import com.andreyceilings.shared.navigation.Nav3ObjectsKey
import com.andreyceilings.shared.navigation.Nav3ObjectsRole
import com.andreyceilings.shared.navigation.RegistryInputIncarnation
import com.andreyceilings.shared.navigation.nav3ObjectsFamilyKeys
import com.andreyceilings.shared.navigation.nav3ObjectsSceneMatches
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import com.andreyceilings.shared.theme.CeilingsEdge
import com.andreyceilings.shared.theme.CeilingsEdgeGradient
import com.andreyceilings.shared.theme.CeilingsEdgeDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.andreyceilings.shared.ui.CeilingsScreenScaffold
import com.andreyceilings.shared.ui.CeilingsCreateFabEndInset
import com.andreyceilings.shared.ui.CeilingsCreateFabBottomInset
import com.andreyceilings.shared.ui.CeilingsFab
import androidx.compose.foundation.layout.WindowInsets
import com.andreyceilings.shared.theme.ceilingsStatusColors
import com.andreyceilings.shared.navigation.AppHeaderHeight
import com.andreyceilings.shared.domain.ClientListEntry
import com.andreyceilings.shared.domain.GlobalSearchResults
import com.andreyceilings.shared.calendar.*
import com.andreyceilings.shared.domain.ObjectsClientsSearch
import com.andreyceilings.shared.domain.ProjectListEntry
import com.andreyceilings.shared.domain.ProjectPaymentStatus
import com.andreyceilings.shared.domain.ProjectStatusRules
import com.andreyceilings.shared.domain.ProjectWorkStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource
import com.andreyceilings.shared.resources.client_project_count
import com.andreyceilings.shared.resources.p6a_delete_swipe
import org.jetbrains.compose.resources.pluralStringResource

enum class ObjectsClientsTab { PROJECTS, CLIENTS }
enum class ContactAction { GOOGLE_MAPS, WAZE, WHATSAPP, TELEGRAM, VIBER }

private val ObjectsCreateFabExtent = 76.dp

internal enum class SwipeSide { LEFT, RIGHT }
internal data class OpenSwipe(val id: String, val side: SwipeSide)
internal data class SwipeTrayAction(val label: String, val icon: ImageVector, val enabled: Boolean = true,
    val destructive: Boolean = false, val onClick: () -> Unit)

private sealed interface EditorTarget {
    data class Client(val item: ClientListEntry?) : EditorTarget
    data class Project(val item: ProjectListEntry?) : EditorTarget
}
private sealed interface DeletionTarget {
    data class Client(val item: ClientListEntry) : DeletionTarget
    data class Project(val item: ProjectListEntry) : DeletionTarget
}

/**
 * Shared Compose Multiplatform content. Host owns only decrypted SQLDelight session,
 * blocking IO dispatcher, insets and external URL/dialer platform adapters.
 * No fake data, Android APIs, implicit calls or destructive swipe-to-delete.
 */
@Composable
fun ObjectsClientsScreen(
    rows: ObjectsClientsRows,
    detailsProjectId: Long?,
    detailsStore: ObjectsClientsStore?,
    onOpenProject: (Long) -> Unit,
    onCloseProject: () -> Unit,
    databaseAvailable: Boolean,
    onSaveClient: suspend (Long?, ClientDraft) -> Long,
    onSaveProject: suspend (Long?, ProjectDraft) -> Unit,
    onDeleteClient: suspend (Long) -> Unit,
    onDeleteProject: suspend (Long) -> Unit,
    onDial: (String) -> Unit,
    onExternalAction: (ContactAction, String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    horizontalOverlayInset: Dp = 0.dp,
    requestCreateProject: Boolean = false,
    headerVisibleFraction: Float = 1f,
    onCreateProjectConsumed: () -> Unit = {},
    onProjectHeaderProgress: (Float) -> Unit = {},
    onListTabChanged: (ObjectsClientsTab) -> Unit = {},
    onOpenMeasurement: (Long, Long) -> Unit = { _, _ -> },
    onCloseMeasurement: () -> Unit = onCloseProject,
    measurementEdit: com.andreyceilings.shared.navigation.MeasurementEdit? = null,
    measurementCreate: com.andreyceilings.shared.navigation.MeasurementCreate? = null,
    measurementPrecision: com.andreyceilings.shared.calculation.MeasurementPrecision = com.andreyceilings.shared.calculation.MeasurementPrecision.ONE_CENTIMETER,
    onCreateMeasurement: (Long) -> Unit = {},
    onMeasurementCreated: (Long, Long) -> Unit = { _, _ -> },
    measurementCreateNavigationGuard: com.andreyceilings.shared.measurement.MeasurementCreateNavigationGuard? = null,
    onProjectDial: (String) -> Unit = onDial,
    swipeState: CardSwipeState? = null,
    rowsReady: Boolean = true,
    initialTab: ObjectsClientsTab = ObjectsClientsTab.PROJECTS,
    initialSearch: String = "",
    searchRequest: Int = 0,
    onOpenCeilingRegistry: (() -> Unit)? = null,
    returnToProjectsRequest: Int = 0,
    requestedClientId: Long? = null,
    onClientRequestConsumed: () -> Unit = {},
    onCalendarEdit: ((CalendarEditorRoute) -> Unit)? = null,
    onProjectCalendar: ((String) -> Unit)? = null,
    rowsReadFailed: Boolean = false,
    onRetryRows: (() -> Unit)? = null,
    editorContentPadding: PaddingValues = contentPadding,
    foreground: Boolean = true,
    onOpenQuoteRevision: ((String?) -> Unit)? = null,
    onPaneWidthChange: ((Int?) -> Unit)? = null,
    allowPaneInput: () -> Boolean = { true },
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
    // Only a platform host with Objects navigation enabled supplies this context.
    val host = LocalNav3ObjectsHost.current
    val navigationHost = host?.takeIf {
        nav3ObjectsSceneMatches(
            it.state, detailsProjectId, measurementEdit, measurementCreate != null,
            requestCreateProject || requestedClientId != null, ::nav3ObjectsFamilyKeys,
        ) && detailsStore != null && measurementCreateNavigationGuard != null
    }
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    val paneSizing = rememberAdaptivePaneSizing(
        WorkspaceSection.OBJECTS, maxWidth.value.toInt(),
        allowed = onPaneWidthChange != null &&
            navigationHost?.state?.let(::nav3ObjectsSupportsSplit) == true,
    )
    val paneWidth = paneSizing.widthDp
    val splitDetail = paneWidth != null && detailsProjectId != null
    val latestSplitDetail by rememberUpdatedState(splitDetail)
    val latestPaneVisible by rememberUpdatedState(paneWidth != null)
    val registryInteractive = foreground && (navigationHost == null || detailsProjectId == null)
    val registryBrowseInteractive = registryInteractive || (foreground && splitDetail)
    val origin = host?.state
    val originGeneration = host?.generation
    fun ownsOrigin() = foreground &&
        (host == null || host.ownsRoute(checkNotNull(origin), checkNotNull(originGeneration)))
    val registryInputIncarnation = RegistryInputIncarnation(origin, originGeneration, navigationHost != null)
    fun canonicalRegistryOwnsInput() = registryInteractive && if (navigationHost == null) ownsOrigin()
        else navigationHost.owns(Nav3ObjectsKey.Registry, checkNotNull(originGeneration))
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchFocused by remember { mutableStateOf(false) }
    fun dismissSearchFocus() {
        if (searchFocused) {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            searchFocused = false
        }
    }
    var search by rememberSaveable { mutableStateOf(initialSearch) }
    var selectedWork by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPayment by rememberSaveable { mutableStateOf<String?>(null) }
    var editor by remember(detailsStore) { mutableStateOf<EditorTarget?>(null) }
    var viewedClientId by remember(detailsStore, detailsProjectId) { mutableStateOf<Long?>(null) }
    val inlineClient = paneWidth != null && selectedTab == ObjectsClientsTab.CLIENTS && detailsProjectId == null
    var deleting by remember { mutableStateOf<DeletionTarget?>(null) }
    var deletionError by remember { mutableStateOf<org.jetbrains.compose.resources.StringResource?>(null) }
    var busy by remember { mutableStateOf(false) }
    val operations = host?.projectOperations
    // Both visible panes belong to the same route incarnation and write gate.
    // Modal editors are exclusive; a stale/inactive callback cannot start work.
    fun paneOwnsInput() = ownsOrigin() && allowPaneInput() && operations?.busy != true &&
        !busy && editor == null && deleting == null && (viewedClientId == null || inlineClient)
    fun registryOwnsInput() = adaptiveRegistryOwnsInput(
        canonicalRegistry = canonicalRegistryOwnsInput(),
        splitVisible = latestPaneVisible,
        splitDetail = latestSplitDetail,
        paneAllowed = !latestPaneVisible || paneOwnsInput(),
    )
    fun registryBrowseOwnsInput() = registryOwnsInput()
    // Claim the route and operation before launching. The token remains held
    // until the admitted call returns, even if its dialog is being disposed.
    fun startModalWrite(afterRelease: () -> Unit = {}, write: suspend () -> Unit) {
        if (busy || !ownsOrigin()) return
        val token = operations?.tryAcquireIf(::ownsOrigin)
        if (operations != null && token == null) return
        busy = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                if (operations == null) write()
                else operations.runAdmitted(checkNotNull(token), write)
            } finally {
                busy = false
            }
            if (ownsOrigin()) afterRelease()
        }
    }
    var message by remember { mutableStateOf<org.jetbrains.compose.resources.StringResource?>(null) }
    var fabVisible by remember { mutableStateOf(true) }
    val localSwipeState = remember { CardSwipeState() }
    val cardSwipes = swipeState ?: localSwipeState
    var openSwipe by cardSwipes.opened
    LaunchedEffect(cardSwipes, detailsProjectId, detailsStore, databaseAvailable, editor, deleting, viewedClientId) {
        cardSwipes.dismiss()
    }

    // The list has a tab-keyed scroll state, but the host TopAppBar's scroll
    // state lives outside this screen. Reset both when switching tabs.
    fun switchListTab(next: ObjectsClientsTab) {
        if (selectedTab != next) {
            onListTabChanged(next)
            selectedTab = next
            viewedClientId = null
            fabVisible = true
        }
        openSwipe = null
    }

    var appliedReturn by rememberSaveable { mutableIntStateOf(returnToProjectsRequest) }
    LaunchedEffect(returnToProjectsRequest, originGeneration) {
        if (returnToProjectsRequest != appliedReturn && ownsOrigin()) {
            appliedReturn = returnToProjectsRequest
            dismissSearchFocus()
            switchListTab(ObjectsClientsTab.PROJECTS)
        }
    }

    val searchLabels = localizedProjectSearchLabels()
    val results = remember(rows, search, searchLabels) {
        ObjectsClientsSearch.suggestions(rows.projects, rows.clients, search, labels = searchLabels)
    }
    val projects = remember(rows.projects, search, selectedWork, selectedPayment, searchLabels) {
        ObjectsClientsSearch.projects(rows.projects, search, selectedWork, selectedPayment, searchLabels)
    }
    val clients = remember(rows.clients, search) {
        ObjectsClientsSearch.clients(rows.clients, search)
    }
    val rowKeys = remember(databaseAvailable, rowsReady, selectedTab, projects, clients, message) {
        if (!rowsReady || !databaseAvailable) null else buildList<String> {
            if (selectedTab == ObjectsClientsTab.PROJECTS) {
                add("filters")
                if (projects.isEmpty()) add("empty-projects") else projects.forEach { add("p-${it.id}") }
            } else {
                if (clients.isEmpty()) add("empty-clients") else clients.forEach { add("c-${it.id}") }
            }
            if (message != null) add("message")
        }
    }
    val listState = rememberRegistryScroll(rowKeys, selectedTab.name, detailsProjectId == null || splitDetail, resetKey = search)
    LaunchedEffect(deleting) { deletionError = null }

    // Keep the on-scroll focus action fresh inside the remembered connection.
    val dismissSearchOnScroll = rememberUpdatedState(newValue = { dismissSearchFocus() })
    // Conflated events do not invalidate Compose on every pointer delta.
    // A single collector owns the reveal; fling and list-idle callbacks must
    // never compete to flip fabVisible back and forth.
    val fabScrollEvents = remember(host, detailsStore, registryInputIncarnation, splitDetail) { Channel<Unit>(Channel.CONFLATED) }
    val fabGestureConnection = remember(fabScrollEvents) {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (registryBrowseOwnsInput() && source == NestedScrollSource.UserInput &&
                    kotlin.math.abs(available.y) > 0.5f) {
                    fabVisible = false
                    fabScrollEvents.trySend(Unit)
                    dismissSearchOnScroll.value()
                }
                return Offset.Zero // Never consume list / app bar gestures.
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (registryOwnsInput() && kotlin.math.abs(consumed.y + available.y) > 0.5f) {
                    // Include fling/parent-header movement, not only touch input.
                    fabVisible = false
                    fabScrollEvents.trySend(Unit)
                    if (source == NestedScrollSource.UserInput) dismissSearchOnScroll.value()
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity
            ): Velocity {
                // Queue a reveal only for the originating registry incarnation.
                if (registryOwnsInput()) fabScrollEvents.trySend(Unit)
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(fabScrollEvents, listState, registryBrowseInteractive) {
        if (!registryBrowseInteractive) return@LaunchedEffect
        fabScrollEvents.receiveAsFlow().collectLatest {
            delay(120L) // Wait for a quiet moment after the final scroll delta.
            snapshotFlow { listState.isScrollInProgress }.first { !it }
            if (registryOwnsInput()) fabVisible = true
        }
    }
    LaunchedEffect(listState, registryBrowseInteractive, fabScrollEvents) {
        if (!registryBrowseInteractive) return@LaunchedEffect
        // An invalidated fling cannot deliver a reveal into the new incarnation.
        if (registryOwnsInput() && !listState.isScrollInProgress) fabVisible = true
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling && registryOwnsInput()) {
                fabVisible = false
                fabScrollEvents.trySend(Unit)
                openSwipe = null
            }
        }
    }
    var appliedSearch by rememberSaveable { mutableIntStateOf(searchRequest) }
    LaunchedEffect(searchRequest, originGeneration) {
        if (searchRequest > appliedSearch && ownsOrigin()) {
            appliedSearch = searchRequest
            switchListTab(initialTab)
            search = initialSearch
        }
    }
    LaunchedEffect(requestCreateProject, databaseAvailable, originGeneration) {
        if (requestCreateProject && databaseAvailable && ownsOrigin()) {
            dismissSearchFocus()
            switchListTab(ObjectsClientsTab.PROJECTS)
            editor = EditorTarget.Project(null)
            onCreateProjectConsumed()
        }
    }


    // Tabs and search stay mounted and sticky below the status bar at all scroll
    // positions. Only the app's main header slides out; the pinned controls
    // shift up to meet the system bar as it collapses.
    val headerSpace = (contentPadding.calculateTopPadding() - AppHeaderHeight).coerceAtLeast(0.dp) +
        AppHeaderHeight * headerVisibleFraction.coerceIn(0f, 1f)
    val listIsScrolled by remember(listState) {
        androidx.compose.runtime.derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val pinnedControlsProgress by animateFloatAsState(
        targetValue = maxOf(
            (1f - headerVisibleFraction).coerceIn(0f, 1f),
            if (listIsScrolled) 1f else 0f
        ),
        animationSpec = tween(durationMillis = 180),
        label = "Objects and clients sticky search backdrop"
    )
    val systemTopInset = (contentPadding.calculateTopPadding() - AppHeaderHeight - 16.dp)
        .coerceAtLeast(0.dp)
    val atRestFadeHeight = systemTopInset + (AppHeaderHeight + CeilingsEdgeDefaults.FadeHeight) *
        headerVisibleFraction.coerceIn(0f, 1f)
    val layoutDirection = LocalLayoutDirection.current
    val baseListPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDirection),
        end = if (paneWidth != null) 4.dp else contentPadding.calculateEndPadding(layoutDirection),
        bottom = maxOf(contentPadding.calculateBottomPadding(), CeilingsCreateFabBottomInset + ObjectsCreateFabExtent + 8.dp)
    )

    val registryContent: @Composable () -> Unit = {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        // The list fills the full viewport, including behind the status bar
        // and sticky controls. Its top padding preserves the initial card
        // positions while allowing scrolled content to remain translucent
        // all the way to the top edge of the display.
        CeilingsScreenScaffold(
            windowInsets = WindowInsets(0, 0, 0, 0),
            contentPadding = baseListPadding,
            topGradient = { measuredHeight ->
                // Keep the accepted at-rest extent and 180ms expansion, but
                // draw a single 50% fade across host and screen content.
                CeilingsEdgeGradient(CeilingsEdge.TOP,
                    Modifier.fillMaxWidth().height(atRestFadeHeight +
                        (measuredHeight - atRestFadeHeight) * pinnedControlsProgress),
                    color = lerp(MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface, pinnedControlsProgress))
            },
            bottomGradient = false, // Host owns navigation and its single fade.
            header = { Spacer(Modifier.height(if (splitDetail) systemTopInset + 16.dp else headerSpace)) },
            pinned = {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = horizontalOverlayInset, end = if (paneWidth != null) 4.dp else horizontalOverlayInset)
                        .padding(bottom = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (paneWidth != null) {
                        val changeWidth = checkNotNull(onPaneWidthChange)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.p6c_objects), Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { if (paneOwnsInput()) changeWidth(null) },
                                enabled = paneOwnsInput(), modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Refresh, stringResource(Res.string.adaptive_pane_reset))
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        ObjectsTabButton(stringResource(Res.string.p6c_objects), selectedTab == ObjectsClientsTab.PROJECTS,
                            Modifier.weight(1f)) {
                            if (registryOwnsInput()) { dismissSearchFocus(); switchListTab(ObjectsClientsTab.PROJECTS) }
                        }
                        ObjectsTabButton(stringResource(Res.string.p6c_clients), selectedTab == ObjectsClientsTab.CLIENTS,
                            Modifier.weight(1f)) {
                            if (registryOwnsInput()) {
                                dismissSearchFocus()
                                switchListTab(ObjectsClientsTab.CLIENTS)
                                if (splitDetail) onCloseProject()
                            }
                        }
                    }
                    CompactObjectsSearchField(
                        value = search,
                        onChange = { if (registryBrowseOwnsInput()) { search = it; openSwipe = null } },
                        onClear = { if (registryBrowseOwnsInput()) { search = ""; openSwipe = null } },
                        onFocusChange = {
                            // Focus loss must clear the UI flag even when a modal
                            // or predictive transition has disabled admission.
                            if (!it || registryBrowseOwnsInput()) {
                                searchFocused = it
                                if (it) cardSwipes.dismiss()
                            }
                        },
                        enabled = registryBrowseInteractive,
                    )
                }
            },
            overlay = { measuredPadding ->
                // Results overlay is attached to the *pinned* search bar, not to the
                // LazyColumn. It remains immediately below the field no matter how far
                // the projects/clients list was scrolled. Keyboard resize limits height.
                if (registryBrowseInteractive && databaseAvailable && searchFocused && search.isNotBlank() &&
                    editor == null && deleting == null && (viewedClientId == null || inlineClient)) {
                    ObjectsSearchSuggestions(
                        results = results,
                        activeTab = selectedTab,
                        maxPanelHeight = (viewportHeight - measuredPadding.calculateTopPadding())
                            .coerceAtLeast(0.dp).coerceAtMost(320.dp),
                        onProject = { project ->
                            if (registryBrowseOwnsInput()) {
                                dismissSearchFocus()
                                openSwipe = null
                                onOpenProject(project.id)
                            }
                        },
                        onClient = { client ->
                            if (registryOwnsInput()) {
                                dismissSearchFocus()
                                switchListTab(ObjectsClientsTab.CLIENTS)
                                message = null
                                viewedClientId = client.id
                            }
                        },
                        onDismiss = { if (registryBrowseOwnsInput()) dismissSearchFocus() },
                        modifier = Modifier.align(Alignment.TopCenter)
                            .padding(start = horizontalOverlayInset, end = if (paneWidth != null) 4.dp else horizontalOverlayInset)
                            .offset(y = measuredPadding.calculateTopPadding())
                            .zIndex(3f)
                    )
                }
                val showFab = registryBrowseInteractive && databaseAvailable && rowsReady && !rowsReadFailed && !busy && fabVisible && editor == null && deleting == null && (viewedClientId == null || inlineClient) && !searchFocused
                ObjectsClientsCreateFab(
                    visible = showFab,
                    actionLabel = if (selectedTab == ObjectsClientsTab.PROJECTS)
                        stringResource(Res.string.p6c_create_project) else stringResource(Res.string.oc_create_client),
                    // The list inset is independent of the full-screen FAB anchor.
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = CeilingsCreateFabEndInset, bottom = CeilingsCreateFabBottomInset),
                    onClick = {
                        if (registryOwnsInput()) {
                        dismissSearchFocus()
                        message = null
                        openSwipe = null
                        editor = if (selectedTab == ObjectsClientsTab.PROJECTS)
                            EditorTarget.Project(null) else EditorTarget.Client(null)
                        }
                    }
                )
            }
        ) { listPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(fabGestureConnection)
                    .pointerInput(fabScrollEvents) {
                        // A tap on unused list space dismisses the keyboard;
                        // children with their own clickable actions do likewise.
                        detectTapGestures(onTap = { if (registryBrowseOwnsInput()) dismissSearchFocus() })
                    },
                state = listState,
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(
                    if (LocalWorkspaceSpacing.current == WorkspaceSpacing.COMPACT) 4.dp else 7.dp,
                )
            ) {
            if (rowsReadFailed || !databaseAvailable) {
                item(key = "rows-unavailable") {
                    Text(stringResource(Res.string.p6c_unavailable), color = MaterialTheme.colorScheme.error)
                    onRetryRows?.let { retry -> TextButton(onClick = { if (registryOwnsInput()) retry() }) { Text(stringResource(Res.string.p6c_retry)) } }
                }
            } else if (!rowsReady) {
                item(key = "rows-loading") { CeilingsLoadingBar() }
            } else {
                if (selectedTab == ObjectsClientsTab.PROJECTS) {
                    item(key = "filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item {
                                    CompactObjectsChip(stringResource(Res.string.p6c_all), selectedWork == null) {
                                        if (registryBrowseOwnsInput()) { dismissSearchFocus(); selectedWork = null; openSwipe = null }
                                    }
                                }
                                items(ProjectWorkStage.entries, key = { it.wireId }) { stage ->
                                    CompactObjectsChip(localizedWorkStage(stage.wireId), selectedWork == stage.wireId) {
                                        if (registryBrowseOwnsInput()) { dismissSearchFocus(); selectedWork = stage.wireId.takeIf { selectedWork != it }; openSwipe = null }
                                    }
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(ProjectPaymentStatus.entries, key = { it.wireId }) { payment ->
                                    CompactObjectsChip(localizedPayment(payment.wireId), selectedPayment == payment.wireId) {
                                        if (registryBrowseOwnsInput()) { dismissSearchFocus(); selectedPayment = payment.wireId.takeIf { selectedPayment != it }; openSwipe = null }
                                    }
                                }
                            }
                        }
                    }
                    if (projects.isEmpty()) {
                        item(key = "empty-projects") {
                            Text(if (rows.projects.isEmpty()) stringResource(Res.string.oc_no_projects)
                                 else stringResource(Res.string.oc_no_project_matches),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else items(projects, key = { "p-${it.id}" }) { row ->
                        ProjectCard(row,
                            selected = splitDetail && row.id == detailsProjectId,
                            canInteract = ::registryOwnsInput,
                            onOpen = { if (registryOwnsInput()) { dismissSearchFocus(); openSwipe = null; onOpenProject(row.id) } },
                            onDelete = { if (registryOwnsInput()) { dismissSearchFocus(); openSwipe = null; deleting = DeletionTarget.Project(row) } },
                            onExternalAction = { action, value ->
                                if (registryOwnsInput()) { dismissSearchFocus(); onExternalAction(action, value) }
                            },
                            openSwipe = openSwipe,
                            onSwipeOpen = { if (registryOwnsInput()) { dismissSearchFocus(); openSwipe = it } },
                            onSwipeClose = { if (registryOwnsInput()) openSwipe = null },
                            onAnyInteraction = { if (registryOwnsInput()) { dismissSearchFocus(); cardSwipes.dismiss() } })
                    }
                } else {
                    if (clients.isEmpty()) {
                        item(key = "empty-clients") {
                            Text(if (rows.clients.isEmpty()) stringResource(Res.string.oc_no_clients)
                                 else stringResource(Res.string.oc_no_client_matches),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else items(clients, key = { "c-${it.id}" }) { row ->
                        ClientCard(row,
                            canInteract = ::registryOwnsInput,
                            onOpen = { if (registryOwnsInput()) { dismissSearchFocus(); openSwipe = null; message = null; viewedClientId = row.id } },
                            onDelete = { if (registryOwnsInput()) { dismissSearchFocus(); openSwipe = null; deleting = DeletionTarget.Client(row) } },
                            onDial = { phone -> if (registryOwnsInput()) { dismissSearchFocus(); onDial(phone) } },
                            onExternalAction = { action, value ->
                                if (registryOwnsInput()) { dismissSearchFocus(); onExternalAction(action, value) }
                            },
                            openSwipe = openSwipe,
                            onSwipeOpen = { if (registryOwnsInput()) { dismissSearchFocus(); openSwipe = it } },
                            onSwipeClose = { if (registryOwnsInput()) openSwipe = null },
                            onAnyInteraction = { if (registryOwnsInput()) { dismissSearchFocus(); cardSwipes.dismiss() } })
                    }
                }
                if (message != null) item(key = "message") {
                    message?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            }
            }
        }
    }
    }

    val currentViewedClient = rows.clients.firstOrNull { it.id == viewedClientId }
    val projectContent: @Composable (Long, Boolean, Nav3ObjectsHost?) -> Unit = { projectId, active, scene ->
        val generation = scene?.generation
        val ownsInteraction: (() -> Boolean)? = scene?.let {
            { active && it.owns(Nav3ObjectsKey.Project(projectId), checkNotNull(generation)) }
        }
        fun projectOwnsInput() = ownsInteraction?.invoke() != false
        val projectSwipe = if (scene != null) remember { CardSwipeState() } else cardSwipes
        ProjectDetailsScreen(
            projectId = projectId, store = detailsStore, clients = rows.clients,
            contentPadding = PaddingValues(
                start = if (splitDetail) 4.dp else contentPadding.calculateStartPadding(layoutDirection),
                end = contentPadding.calculateEndPadding(layoutDirection),
                top = (contentPadding.calculateTopPadding() - 24.dp).coerceAtLeast(0.dp),
                bottom = contentPadding.calculateBottomPadding()
            ),
            systemTopInset = systemTopInset,
            onHeaderProgress = { if (projectOwnsInput()) onProjectHeaderProgress(it) },
            active = active,
            nav3Ownership = ownsInteraction,
            projectOperations = scene?.projectOperations,
            onOpenQuoteRevision = onOpenQuoteRevision?.let { open ->
                { revision -> if (projectOwnsInput()) open(revision) }
            },
            chrome = { titleProgress ->
                // The project shares chrome with the registry. When a ceiling owns
                // the route, only its own project scene may carry that chrome.
                if (scene != null && (active || scene.state.projectDetails?.projectId == projectId)) {
                    scene.parentChrome.value?.invoke(true, titleProgress, active, ::projectOwnsInput)
                }
            },
            swipeState = projectSwipe,
            onOpenMeasurement = { if (projectOwnsInput()) onOpenMeasurement(projectId, it) },
            onCreateMeasurement = { if (projectOwnsInput()) onCreateMeasurement(projectId) },
            onOpenCeilingRegistry = onOpenCeilingRegistry?.let { action -> { if (projectOwnsInput()) action() } },
            onCalendarEdit = onCalendarEdit?.let { action -> { route: CalendarEditorRoute -> if (projectOwnsInput()) action(route) } },
            onProjectCalendar = onProjectCalendar?.let { action -> { uuid: String -> if (projectOwnsInput()) action(uuid) } },
            onDial = { if (projectOwnsInput()) onProjectDial(it) },
            onOpenClient = { client -> if (projectOwnsInput()) { message = null; viewedClientId = client.id } },
            onBack = { if (projectOwnsInput()) onCloseProject() },
            onEdit = { project -> if (projectOwnsInput()) { message = null; editor = EditorTarget.Project(project) } }
        )
    }

    Box(Modifier.fillMaxSize().then(if (swipeState == null) Modifier.dismissCardSwipeOnInteraction(cardSwipes) else Modifier)) {
    if (navigationHost != null) {
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Start,
        ) {
            if (paneWidth != null) {
                Box(Modifier.width(paneWidth.dp).fillMaxHeight().clipToBounds()) {
                    registryContent()
                }
                val changeWidth = checkNotNull(onPaneWidthChange)
                AdaptivePaneResizeHandle(WorkspaceSection.OBJECTS, paneSizing.contentWidthDp, paneWidth,
                    paneSizing.preview, { if (paneOwnsInput()) changeWidth(it) },
                    { if (paneOwnsInput()) changeWidth(null) },
                    modifier = Modifier.align(Alignment.CenterVertically), enabled = paneOwnsInput())
            }
            // Keep the existing decorated Nav3 display in the same keyed slot
            // when the pane appears/disappears. Its route remains authoritative.
            key("objects-scene") {
            Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) {
            androidx.compose.runtime.key(detailsStore, measurementCreateNavigationGuard) {
            Nav3ObjectsScene(
            state = navigationHost.state,
            store = checkNotNull(detailsStore),
            guard = checkNotNull(measurementCreateNavigationGuard),
            contentPadding = editorContentPadding,
            systemTopInset = editorContentPadding.calculateTopPadding(),
            onGuardedBack = navigationHost.onGuardedBack,
            host = navigationHost,
            registryContent = { role ->
                if (paneWidth != null) {
                    // Registry already has exactly one visual slot in the start
                    // pane. Its Nav3 entry remains the canonical Back target.
                    if (selectedTab == ObjectsClientsTab.CLIENTS) {
                        if (inlineClient && currentViewedClient != null) {
                            ClientReadCard(item = currentViewedClient,
                                onDismiss = { if (paneOwnsInput()) { viewedClientId = null; message = null } },
                                onEdit = { if (paneOwnsInput()) { message = null; editor = EditorTarget.Client(currentViewedClient) } },
                                onDelete = { if (paneOwnsInput()) deleting = DeletionTarget.Client(currentViewedClient) },
                                onDial = { if (paneOwnsInput()) onProjectDial(it) },
                                onExternalAction = { action, raw -> if (paneOwnsInput()) onExternalAction(action, raw) },
                                inlinePresentation = true, modifier = Modifier.fillMaxSize().padding(top = headerSpace, end = 16.dp,
                                    bottom = contentPadding.calculateBottomPadding()))
                        } else Box(Modifier.fillMaxSize())
                    } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(Res.string.adaptive_select_project),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Box(Modifier.fillMaxSize()) { registryContent() }
                    if (role == Nav3ObjectsRole.FOREGROUND) {
                        navigationHost.parentChrome.value?.invoke(false, 0f, true, ::registryOwnsInput)
                    }
                }
            },
            projectContent = { id, role ->
                projectContent(id, role == Nav3ObjectsRole.FOREGROUND, navigationHost)
            },
        )
            }
            }
            }
        }
    } else {
    // Shared rendering for non-scene routes and other platforms.
    if (detailsProjectId == null) registryContent()
    if (detailsProjectId != null) {
        val edit = measurementEdit?.takeIf { it.projectId == detailsProjectId }
        val create = measurementCreate?.takeIf { it.projectId == detailsProjectId }
        // Retain the real Project Details composition/list state. An unplaced
        // subtree has no drawing, pointer targets or accessibility nodes.
        Box(Modifier.fillMaxSize().layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                if (create == null && edit == null) placeable.place(0, 0)
            }
        }) {
        projectContent(detailsProjectId, create == null && edit == null, null)
        }
        if (edit != null) com.andreyceilings.shared.measurement.MeasurementEditScreen(
            projectId = edit.projectId, measurementId = edit.measurementId, store = detailsStore?.measurementEdit,
            contentPadding = editorContentPadding, systemTopInset = editorContentPadding.calculateTopPadding(),
            onBack = onCloseMeasurement,
            navigationGuard = measurementCreateNavigationGuard, quoteStore = detailsStore?.measurementDetails?.elements
        )
        if (create != null) com.andreyceilings.shared.measurement.MeasurementCreateWorkspace(
            projectId = create.projectId, precision = measurementPrecision, store = detailsStore?.measurementEdit,
            contentPadding = editorContentPadding, systemTopInset = editorContentPadding.calculateTopPadding(),
            onBack = onCloseMeasurement, onSaved = { onMeasurementCreated(create.projectId, it) },
            navigationGuard = measurementCreateNavigationGuard, quoteStore = detailsStore?.measurementDetails?.elements
        )
    }
    }
    }

    LaunchedEffect(requestedClientId, rowsReady, databaseAvailable, originGeneration) {
        if (requestedClientId != null && rowsReady && databaseAvailable && ownsOrigin()) {
            dismissSearchFocus()
            cardSwipes.dismiss()
            viewedClientId = rows.clients.firstOrNull { it.id == requestedClientId }?.id
            onClientRequestConsumed()
        }
    }
    if (foreground && !inlineClient && editor == null && deleting == null && currentViewedClient != null) {
        ClientReadCard(
            item = currentViewedClient,
            onDismiss = { viewedClientId = null; message = null },
            onEdit = { message = null; editor = EditorTarget.Client(currentViewedClient) },
            onDelete = { deleting = DeletionTarget.Client(currentViewedClient) },
            onDial = onProjectDial,
            onExternalAction = onExternalAction
        )
    }
    LaunchedEffect(viewedClientId, currentViewedClient, databaseAvailable) {
        if (viewedClientId != null && (!databaseAvailable || currentViewedClient == null)) viewedClientId = null
    }
    if (foreground) when (val target = editor) {
        is EditorTarget.Client -> ClientEditor(
            initial = target.item, busy = busy,
            protectDraft = true,
            onDismiss = { if (!busy) editor = null },
            onSave = { draft ->
                if (editor === target) {
                    startModalWrite {
                        try {
                            onSaveClient(target.item?.id, draft)
                            editor = null
                            message = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            message = Res.string.oc_client_save_failed
                        }
                    }
                }
            },
            error = message?.let { stringResource(it) }
        )
        is EditorTarget.Project -> ProjectEditor(
            initial = target.item, clients = rows.clients, busy = busy,
            protectDraft = true,
            onCreateClient = { draft ->
                if (editor !== target || !ownsOrigin()) throw CancellationException("Stale client creation callback")
                val token = operations?.tryAcquireIf(::ownsOrigin)
                if (operations == null) onSaveClient(null, draft)
                else operations.runAdmitted(token ?: throw CancellationException("Project operation already active or route invalidated")) {
                    onSaveClient(null, draft)
                }
            },
            onDismiss = { if (!busy) editor = null },
            onSave = { draft ->
                if (editor === target) {
                    startModalWrite {
                        try {
                            onSaveProject(target.item?.id, draft)
                            editor = null
                            message = null
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (failure: Exception) {
                            message = Res.string.oc_project_save_failed
                        }
                    }
                }
            },
            error = message?.let { stringResource(it) }
        )
        null -> Unit
    }
    if (foreground) deleting?.let { target ->
        var calendarImpact by remember(target) { mutableStateOf<CalendarDeletionImpact?>(null) }
        val isClient = target is DeletionTarget.Client
        val name = when (target) {
            is DeletionTarget.Client -> target.item.name
            is DeletionTarget.Project -> target.item.title
        }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onDismissRequest = { if (!busy) deleting = null },
            title = { Text(stringResource(if (isClient) Res.string.oc_delete_client_title else Res.string.oc_delete_project_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(if (isClient) Res.string.oc_delete_client_confirm
                        else Res.string.oc_delete_project_confirm, name))
                    // A failed delete must be visible here; a list-bottom
                    // message could be far offscreen after a long scroll.
                    if (calendarImpact != null) Text(stringResource(if (isClient) Res.string.work_deletion_client
                        else Res.string.work_deletion_project))
                    deletionError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val cancelAction: @Composable () -> Unit = {
                        TextButton(onClick = { deleting = null }, enabled = !busy) {
                            Text(stringResource(Res.string.p5d_cancel))
                        }
                    }
                    val deleteAction: @Composable () -> Unit = {
                        TextButton(enabled = !busy, onClick = {
                            if (deleting !== target) return@TextButton
                            var deletedSelectedProject = false
                            startModalWrite(afterRelease = {
                                if (deletedSelectedProject) onCloseProject()
                            }) {
                                try {
                                    when (target) {
                                        is DeletionTarget.Client -> {
                                            val confirmation = calendarImpact
                                            if (confirmation == null) onDeleteClient(target.item.id)
                                            else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                                checkNotNull(detailsStore).deleteClient(target.item.id, confirmation)
                                            }
                                        }
                                        is DeletionTarget.Project -> {
                                            val confirmation = calendarImpact
                                            if (confirmation == null) onDeleteProject(target.item.id)
                                            else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                                checkNotNull(detailsStore).deleteProject(target.item.id, confirmation)
                                            }
                                        }
                                    }
                                    message = null
                                    deletionError = null
                                    if (target is DeletionTarget.Client && viewedClientId == target.item.id) viewedClientId = null
                                    deletedSelectedProject = target is DeletionTarget.Project &&
                                        target.item.id == detailsProjectId
                                    deleting = null
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (confirmation: CalendarDeletionConfirmationRequired) {
                                    calendarImpact = confirmation.impact
                                } catch (failure: Exception) {
                                    deletionError = Res.string.oc_delete_failed
                                    // Keep the dialog open so the user sees the reason.
                                }
                            }
                        }) { Text(stringResource(Res.string.oc_delete), color = MaterialTheme.colorScheme.error) }
                    }
                    deleteAction()
                    Spacer(Modifier.weight(1f))
                    cancelAction()
                }
            }
        )
    }
    }
}

/**
 * Stable CMP FAB. Its 76dp draw area contains a 56dp tappable circle plus
 * 10dp transparent space for a soft, fully-contained shadow. Native
 * Modifier.shadow/elevation is deliberately avoided: animating its outline
 * revealed polygonal tessellation artifacts on some Android light themes.
 *
 * Only colors fade, with no graphicsLayer, offscreen buffer, changing shadow
 * elevation, parent clipping, resizing, or translation.
 */
@Composable
internal fun ObjectsClientsCreateFab(
    visible: Boolean,
    actionLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val progress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 190),
        label = "Create FAB fade"
    )
    val colors = MaterialTheme.colorScheme
    CeilingsFab(
        onClick = onClick,
        actionLabel = actionLabel,
        modifier = modifier,
        progress = progress,
        enabled = visible
    ) {
        Icon(Icons.Default.Add, contentDescription = actionLabel,
            tint = colors.onPrimaryContainer.copy(alpha = progress))
    }
}

@Composable
private fun ObjectsTabButton(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Box(
        modifier.height(38.dp)
            .background(if (selected) colors.primary else colors.surfaceVariant, shape)
            .border(1.dp, if (selected) colors.primary else colors.outlineVariant, shape)
            .clip(shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(title, style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant)
    }
}

@Composable
internal fun CompactObjectsSearchField(
    value: String,
    onChange: (String) -> Unit,
    onClear: () -> Unit,
    onFocusChange: (Boolean) -> Unit,
    placeholder: String = stringResource(Res.string.p6c_objects_clients_search),
    clearLabel: String = stringResource(Res.string.p6c_clear_search),
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(15.dp)
    Row(
        modifier.fillMaxWidth().height(47.dp)
            .background(colors.surface, shape)
            .border(1.dp, colors.outline.copy(alpha = 0.7f), shape)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null,
            tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            enabled = enabled,
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
            modifier = Modifier.weight(1f).then(inputModifier)
                .onFocusChanged { onFocusChange(it.isFocused) },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) {
                        Text(placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            }
        )
        if (value.isNotEmpty()) {
            IconButton(onClick = onClear, enabled = enabled, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.Close, contentDescription = clearLabel,
                    tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * Compact, scrollable cross-entity suggestions. The host places this in the
 * content overlay below the pinned search field. It is not a list item and
 * must not push the project/status list or drift when that list is scrolled.
 */
@Composable
private fun ObjectsSearchSuggestions(
    results: GlobalSearchResults,
    activeTab: ObjectsClientsTab,
    maxPanelHeight: Dp,
    onProject: (ProjectListEntry) -> Unit,
    onClient: (ClientListEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth()
            .padding(top = 3.dp)
            .heightIn(max = maxPanelHeight),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, colors.outlineVariant
        )
    ) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (results.isEmpty) {
                Text(
                    stringResource(Res.string.p6c_no_matches),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            } else {
                if (activeTab == ObjectsClientsTab.CLIENTS) {
                    ClientSuggestionsGroup(results.clients, onClient)
                    if (results.clients.isNotEmpty() && results.projects.isNotEmpty()) {
                        SuggestionsDivider()
                    }
                    ProjectSuggestionsGroup(results.projects, onProject)
                } else {
                    ProjectSuggestionsGroup(results.projects, onProject)
                    if (results.projects.isNotEmpty() && results.clients.isNotEmpty()) {
                        SuggestionsDivider()
                    }
                    ClientSuggestionsGroup(results.clients, onClient)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(stringResource(Res.string.oc_show_list), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ProjectSuggestionsGroup(
    projects: List<ProjectListEntry>,
    onProject: (ProjectListEntry) -> Unit
) {
    if (projects.isEmpty()) return
    Text(
        stringResource(Res.string.p6c_objects),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 9.dp, top = 4.dp, bottom = 2.dp)
    )
    projects.forEach { project ->
        SearchResultRow(
            icon = Icons.Default.Business,
            title = displayProjectAddress(project),
            detail = project.clientName.takeIf { it.isNotBlank() },
            onClick = { onProject(project) }
        )
    }
}

@Composable
private fun ClientSuggestionsGroup(
    clients: List<ClientListEntry>,
    onClient: (ClientListEntry) -> Unit
) {
    if (clients.isEmpty()) return
    Text(
        stringResource(Res.string.p6c_clients),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 9.dp, top = 4.dp, bottom = 2.dp)
    )
    clients.forEach { client ->
        SearchResultRow(
            icon = Icons.Default.Person,
            title = client.name,
            detail = client.phone.takeIf { it.isNotBlank() },
            onClick = { onClient(client) }
        )
    }
}

@Composable
private fun SuggestionsDivider() {
    androidx.compose.material3.HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        modifier = Modifier.padding(vertical = 3.dp, horizontal = 8.dp)
    )
}

@Composable
internal fun SearchResultRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    detail: String?,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium
            )
            if (detail != null) {
                Text(
                    detail, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            Icons.Default.ChevronRight, contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Real 32dp chips, independent of Material3's 48dp minimum touch layout. */
@Composable
private fun CompactObjectsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.height(32.dp)
            .background(
                if (selected) scheme.primaryContainer else scheme.surfaceVariant.copy(alpha = 0.22f),
                CircleShape
            )
            .border(
                1.dp,
                if (selected) scheme.primary.copy(alpha = 0.48f)
                else scheme.outlineVariant,
                CircleShape
            )
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant)
    }
}

private val ProjectCardShape = RoundedCornerShape(21.dp)

@Composable
internal fun WorkStatusMark(status: String) {
    val symbol = when (status) {
        "measurement" -> Icons.Default.Straighten
        "calculation" -> Icons.Default.Calculate
        "completed" -> Icons.Default.TaskAlt
        else -> Icons.Default.HelpOutline
    }
    val color = when (status) {
        "completed" -> Color(0xFF29876B)
        "cancelled" -> MaterialTheme.colorScheme.error
        "rework" -> Color(0xFFBD8A43)
        "in_progress" -> MaterialTheme.colorScheme.primary
        "paused" -> Color(0xFFAB7C30)
        "approved" -> if (MaterialTheme.colorScheme.background.luminance() > 0.5f)
            Color(0xFF82B862) else Color(0xFFB3D78C)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    if (status in setOf("in_progress", "paused", "approved", "cancelled", "rework")) {
        RequestedWorkArtwork(status, color)
    } else {
        Icon(symbol,
            contentDescription = localizedWorkStage(status),
            modifier = Modifier.size(24.dp),
            tint = color)
    }
}

/** The exact same semantic payment tint is used in object cards and details menus. */
@Composable
internal fun paymentStateTint(status: String): Color {
    val colors = MaterialTheme.colorScheme
    val statusColors = ceilingsStatusColors(colors.background.luminance() < 0.5f)
    return when (status) {
        "paid" -> statusColors.success
        "partial" -> statusColors.warning
        "unpaid" -> colors.error
        else -> colors.onSurfaceVariant
    }
}

@Composable
internal fun PaymentStateTag(status: String, prefix: String = "") {
    val fullLabel = localizedPayment(status)
    val shortLabel = localizedPayment(status, compact = true)
    val tint = paymentStateTint(status)
    val shape = CircleShape
    Box(
        Modifier.background(tint.copy(alpha = 0.11f), shape)
            .border(1.dp, tint.copy(alpha = 0.36f), shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(prefix + shortLabel, color = tint, style = MaterialTheme.typography.labelSmall,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ClientExperienceMark(count: Int) {
    val symbol = when {
        count <= 1 -> Icons.Default.Person
        count <= 5 -> Icons.Default.Group
        else -> Icons.Default.Groups
    }
    val label = when {
        count <= 1 -> stringResource(Res.string.p6a_client)
        count <= 5 -> stringResource(Res.string.oc_returning_client)
        else -> stringResource(Res.string.oc_many_projects_client)
    }
    Icon(symbol, contentDescription = label, modifier = Modifier.size(24.dp),
        tint = MaterialTheme.colorScheme.primary)
}

/** Display only the address. Historical objects without an address fall back
 * to their old title until their address is provided in the editor.
 */
@Composable
private fun displayProjectAddress(item: ProjectListEntry): String =
    item.address.ifBlank { item.title.ifBlank { stringResource(Res.string.oc_address_missing) } }

@Composable
private fun ProjectCard(
    item: ProjectListEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onExternalAction: (ContactAction, String) -> Unit,
    openSwipe: OpenSwipe?,
    onSwipeOpen: (OpenSwipe) -> Unit,
    onSwipeClose: () -> Unit,
    onAnyInteraction: () -> Unit,
    selected: Boolean = false,
    canInteract: () -> Boolean = { true },
) {
    val clipboard = LocalClipboardManager.current
    val id = "p-" + item.id
    var menuOpen by remember(item.id) { mutableStateOf(false) }
    fun openMenu() {
        if (canInteract()) { onAnyInteraction(); menuOpen = true }
    }
    val actions = if (item.address.isBlank()) emptyList() else listOf(
        "Maps" to ContactAction.GOOGLE_MAPS, "Waze" to ContactAction.WAZE
    )
    SwipeActionsSurface(id, actions, openSwipe, onSwipeOpen, onSwipeClose,
        onDelete = onDelete,
        onAction = { action -> onSwipeClose(); onExternalAction(action, item.address) }
    ) {
        Card(
            modifier = Modifier.fillMaxWidth()
                .clip(ProjectCardShape)
                .then(if (selected) Modifier.semantics { this.selected = true } else Modifier)
                .mouseContextMenu(::openMenu)
                .clickable {
                    if (canInteract()) {
                        if (openSwipe?.id == id) onSwipeClose() else onOpen()
                    }
                },
            shape = ProjectCardShape,
            colors = CardDefaults.cardColors(containerColor = if (selected)
                MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .padding(start = 12.dp, end = 3.dp, top = 9.dp, bottom = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // The workflow icon and address share the header; address
                // may wrap to two lines. The action menu stays at the top right.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    WorkStatusMark(item.workStatus)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        displayProjectAddress(item),
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OverflowActions(
                        expanded = menuOpen,
                        onExpandedChange = { if (it) openMenu() else menuOpen = false },
                        canInteract = canInteract,
                        onCopy = { if (canInteract()) clipboard.setText(AnnotatedString(listOf(item.title, item.address, item.clientName, item.notes).filter { it.isNotBlank() }.distinct().joinToString("\n"))) },
                        onDelete = { onSwipeClose(); onDelete() },
                        actions = actions,
                        onAction = { action ->
                            onSwipeClose()
                            onExternalAction(action, item.address)
                        }
                    )
                }
                // Keep the client's name at the left edge, and the separate
                // payment indicator on the lower right regardless of name.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 9.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (item.clientName.isNotBlank()) {
                        Text(
                            item.clientName,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    PaymentStateTag(item.paymentStatus)
                }
            }
        }
    }
}

@Composable
private fun ClientCard(
    item: ClientListEntry,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onDial: (String) -> Unit,
    onExternalAction: (ContactAction, String) -> Unit,
    openSwipe: OpenSwipe?,
    onSwipeOpen: (OpenSwipe) -> Unit,
    onSwipeClose: () -> Unit,
    onAnyInteraction: () -> Unit,
    canInteract: () -> Boolean = { true },
) {
    val clipboard = LocalClipboardManager.current
    val id = "c-" + item.id
    var menuOpen by remember(item.id) { mutableStateOf(false) }
    fun openMenu() {
        if (canInteract()) { onAnyInteraction(); menuOpen = true }
    }
    val actions = if (item.phone.isBlank()) emptyList() else listOf(
        "WhatsApp" to ContactAction.WHATSAPP,
        "Telegram" to ContactAction.TELEGRAM,
        "Viber" to ContactAction.VIBER
    )
    SwipeActionsSurface(id, actions, openSwipe, onSwipeOpen, onSwipeClose,
        onDelete = onDelete,
        onAction = { action -> onSwipeClose(); onExternalAction(action, item.phone) }
    ) {
        Card(
            modifier = Modifier.fillMaxWidth()
                .clip(ProjectCardShape)
                .mouseContextMenu(::openMenu)
                .clickable {
                    if (canInteract()) {
                        if (openSwipe?.id == id) onSwipeClose() else onOpen()
                    }
                },
            shape = ProjectCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(start = 12.dp, end = 3.dp, top = 9.dp, bottom = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ClientExperienceMark(item.activeProjectCount)
                    Spacer(Modifier.width(5.dp))
                    Text(item.name, modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold, maxLines = 2,
                        overflow = TextOverflow.Ellipsis)
                    OverflowActions(
                        expanded = menuOpen,
                        onExpandedChange = { if (it) openMenu() else menuOpen = false },
                        canInteract = canInteract,
                        onCopy = { if (canInteract()) clipboard.setText(AnnotatedString(listOf(item.name, item.phone, item.email, item.notes).filter { it.isNotBlank() }.joinToString("\n"))) },
                        onDelete = { onSwipeClose(); onDelete() },
                        actions = actions,
                        onAction = { action ->
                            onSwipeClose()
                            onExternalAction(action, item.phone)
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(end = 9.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (item.phone.isNotBlank()) {
                        Row(
                            Modifier.weight(1f)
                                .clickable(role = Role.Button) { if (canInteract()) { onSwipeClose(); onDial(item.phone) } },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = stringResource(Res.string.p6a_call_client),
                                modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(item.phone, color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    Box(
                        Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.36f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(pluralStringResource(
                            Res.plurals.client_project_count, item.activeProjectCount, item.activeProjectCount
                        ), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * Hold a row at a fixed, partially revealed offset after release.
 * Swipe left exposes external actions, swipe right exposes ONLY a delete button;
 * delete still requires the separate confirmation dialog.
 * Another row's swipe, list scrolling or any other action clears the opened row.
 */
@Composable
internal fun SwipeActionsSurface(
    id: String,
    actions: List<Pair<String, ContactAction>>,
    openSwipe: OpenSwipe?,
    onSwipeOpen: (OpenSwipe) -> Unit,
    onSwipeClose: () -> Unit,
    onDelete: () -> Unit,
    onAction: (ContactAction) -> Unit,
    modifier: Modifier = Modifier,
    deleteTrayHeight: Dp = 80.dp,
    trayActions: List<SwipeTrayAction> = emptyList(),
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val leftWidth = if (trayActions.isNotEmpty()) (trayActions.size * 48 + (trayActions.size - 1) * 4 + 8).dp
        else (actions.size * 58 + (actions.size - 1).coerceAtLeast(0) * 6 + 8).dp
    val leftPx = if (actions.isEmpty() && trayActions.isEmpty()) 0f else with(density) { leftWidth.toPx() }
    val rightPx = with(density) { 76.dp.toPx() }
    val reversalTolerancePx = with(density) { 14.dp.toPx() }
    val target = when {
        openSwipe?.id != id -> 0f
        openSwipe?.side == SwipeSide.LEFT -> -leftPx
        else -> rightPx
    }
    var dragging by remember(id) { mutableStateOf(false) }
    var displayed by remember(id) { mutableFloatStateOf(0f) }
    var settleEpoch by remember(id) { mutableIntStateOf(0) }
    val currentOpenId by rememberUpdatedState(openSwipe?.id)
    val currentOnSwipeOpen by rememberUpdatedState(onSwipeOpen)
    val currentOnSwipeClose by rememberUpdatedState(onSwipeClose)

    // One animation owner; the gesture writes the exact displayed position.
    // Settling starts at the last finger position, even when the anchor is unchanged.
    val settleSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )
    LaunchedEffect(id, target, dragging, settleEpoch) {
        if (!dragging) {
            val epoch = settleEpoch
            animate(initialValue = displayed, targetValue = target, animationSpec = settleSpec) { value, _ ->
                if (!dragging && settleEpoch == epoch) displayed = value
            }
        }
    }

    Box(modifier.fillMaxWidth()) {
        // Keep action buttons mounted behind the card while the tray is opening.
        // Slight spacing and compact themed pictograms distinguish each destination.
        if (trayActions.isNotEmpty() && (displayed < 0f || target < 0f)) {
            val colors = MaterialTheme.colorScheme
            Row(Modifier.align(Alignment.CenterEnd).width(leftWidth).height(deleteTrayHeight)
                .clip(RoundedCornerShape(18.dp)).background(colors.primaryContainer).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                trayActions.forEach { action ->
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (action.destructive) colors.errorContainer else colors.surface)
                        .clickable(enabled = action.enabled, onClickLabel = action.label) { onSwipeClose(); action.onClick() },
                        contentAlignment = Alignment.Center) {
                        val tint = if (action.destructive) colors.onErrorContainer else colors.onSurfaceVariant
                        Icon(action.icon, action.label, tint = if (action.enabled) tint else tint.copy(alpha = .38f))
                    }
                }
            }
        } else if (actions.isNotEmpty() && (displayed < 0f || target < 0f)) {
            Row(
                Modifier.align(Alignment.CenterEnd)
                    .width(leftWidth)
                    .height(86.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(18.dp))
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                actions.forEach { (label, action) ->
                    SwipeExternalButton(label, action) { onAction(action) }
                }
            }
        }
        if (displayed > 0f || target > 0f) {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .width(76.dp).height(deleteTrayHeight)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .clickable { onSwipeClose(); onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Delete, contentDescription = org.jetbrains.compose.resources.stringResource(Res.string.p6a_delete_swipe),
                    tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        Box(
            Modifier.fillMaxWidth()
                .offset { IntOffset(displayed.roundToInt(), 0) }
                .pointerInput(id, leftPx, rightPx, reversalTolerancePx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (down.type == PointerType.Mouse && !currentEvent.buttons.isPrimaryPressed)
                            return@awaitEachGesture
                        val direction = CardSwipeDirectionLock(viewConfiguration.touchSlop)
                        var admitted = false
                        var startOfDrag = 0f
                        var farthestPoint = 0f

                        fun applyDelta(delta: Float) {
                            displayed = (displayed + delta).coerceIn(-leftPx, rightPx)
                            if (kotlin.math.abs(displayed) > kotlin.math.abs(farthestPoint)) {
                                farthestPoint = displayed
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                // A second pointer or another owner cancels this gesture.
                                if (event.changes.any { it.id != down.id && it.pressed } || change.isConsumed) break

                                if (!change.pressed) {
                                    if (admitted && change.previousPressed) {
                                        val pulledBack =
                                            kotlin.math.abs(farthestPoint) - kotlin.math.abs(displayed) >=
                                                reversalTolerancePx
                                        val closingExisting = when {
                                            startOfDrag < 0f ->
                                                displayed > startOfDrag + leftPx * 0.30f
                                            startOfDrag > 0f ->
                                                displayed < startOfDrag - rightPx * 0.30f
                                            else -> false
                                        }
                                        when {
                                            pulledBack || closingExisting -> currentOnSwipeClose()
                                            leftPx > 0f && displayed <= -leftPx * 0.56f ->
                                                currentOnSwipeOpen(OpenSwipe(id, SwipeSide.LEFT))
                                            displayed >= rightPx * 0.56f ->
                                                currentOnSwipeOpen(OpenSwipe(id, SwipeSide.RIGHT))
                                            else -> currentOnSwipeClose()
                                        }
                                    }
                                    break
                                }

                                val delta = change.position - change.previousPosition
                                if (admitted) {
                                    if (delta != Offset.Zero) {
                                        change.consume()
                                        applyDelta(delta.x)
                                    }
                                    continue
                                }

                                when (direction.addDelta(delta.x, delta.y)) {
                                    CardSwipeDirection.VERTICAL -> break
                                    CardSwipeDirection.HORIZONTAL -> {
                                        change.consume()
                                        admitted = true
                                        dragging = true
                                        if (currentOpenId != id) currentOnSwipeClose()
                                        startOfDrag = displayed
                                        farthestPoint = displayed
                                        applyDelta(direction.horizontalOverSlop)
                                    }
                                    CardSwipeDirection.PENDING -> {
                                        // An ancestor may have started scrolling later in Main.
                                        // Never steal that gesture on a subsequent event.
                                        val final = awaitPointerEvent(PointerEventPass.Final)
                                        if (final.changes.firstOrNull { it.id == down.id }?.isConsumed != false) break
                                    }
                                }
                            }
                        } finally {
                            if (admitted) {
                                // Cancellation settles to the authoritative existing anchor,
                                // never creates a new tray or invokes an action.
                                dragging = false
                                settleEpoch++
                            }
                        }
                    }
                }
        ) { content() }
    }
}

@Composable
private fun SwipeExternalButton(
    label: String,
    action: ContactAction,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // Recognizable brand artwork is the label visually; the full app name
    // remains available to accessibility services and click semantics.
    Box(
        modifier = Modifier.size(58.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(15.dp))
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(39.dp).background(colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            ExternalBrandArtwork(action, modifier = Modifier.size(30.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverflowActions(
    onDelete: () -> Unit,
    actions: List<Pair<String, ContactAction>>,
    onAction: (ContactAction) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onCopy: (() -> Unit)? = null,
    canInteract: () -> Boolean = { true },
) {
    Box {
        val label = stringResource(Res.string.oc_record_actions)
        HoverActionTooltip(label, enabled = canInteract()) {
            IconButton(onClick = { if (canInteract()) onExpandedChange(true) }) {
                Icon(Icons.Default.MoreVert, contentDescription = label)
            }
        }
        CeilingsPopupMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            actions.forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = {
                        ExternalBrandArtwork(
                            action = action,
                            modifier = Modifier.size(22.dp),
                            monochromeTint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = { onExpandedChange(false); if (canInteract()) onAction(action) }
                )
            }
            if (onCopy != null) DropdownMenuItem(text = { Text(stringResource(Res.string.work_copy_info)) },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = { onExpandedChange(false); if (canInteract()) onCopy() })
            DropdownMenuItem(text = { Text(stringResource(Res.string.oc_delete)) }, leadingIcon = {
                Icon(Icons.Default.Delete, null)
            }, onClick = { onExpandedChange(false); if (canInteract()) onDelete() })
        }
    }
}

