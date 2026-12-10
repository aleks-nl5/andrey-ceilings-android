package com.andreyceilings.shared.prices

import com.andreyceilings.shared.localization.displayUnitLabel
import com.andreyceilings.shared.adaptive.AdaptiveLayoutPolicy
import com.andreyceilings.shared.adaptive.AdaptivePaneResizeHandle
import com.andreyceilings.shared.adaptive.LocalWorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceSpacing
import com.andreyceilings.shared.adaptive.WorkspaceSection
import com.andreyceilings.shared.adaptive.rememberAdaptivePaneSizing
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Refresh
import com.andreyceilings.shared.ui.CeilingsLoadingBar
import com.andreyceilings.shared.ui.CeilingsCreateFabEndInset
import com.andreyceilings.shared.ui.CeilingsCreateFabBottomInset
import com.andreyceilings.shared.ui.CeilingsFabProfile
import com.andreyceilings.shared.ui.CeilingsPopupMenu
import com.andreyceilings.shared.ui.CeilingsScreenScaffold
import com.andreyceilings.shared.objects.CardSwipeState
import com.andreyceilings.shared.ui.mouseContextMenu
import com.andreyceilings.shared.objects.CompactObjectsSearchField
import com.andreyceilings.shared.objects.ObjectsClientsCreateFab
import com.andreyceilings.shared.objects.SwipeActionsSurface
import com.andreyceilings.shared.objects.SwipeTrayAction
import com.andreyceilings.shared.objects.dismissCardSwipeOnInteraction
import com.andreyceilings.shared.ui.CeilingsHeaderBackAction
import com.andreyceilings.shared.ui.CeilingsPinnedContent
import com.andreyceilings.shared.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.runtime.saveable.rememberSaveable
import com.andreyceilings.shared.navigation.rememberRegistryScroll

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class PriceEditorMode { FULL, QUICK }

/**
 * Real CMP price-list UI. Does not own a database, Android Context, or a platform-specific
 * file API; Android and desktop hosts supply a SQLDelight-backed list and suspend actions.
 */
@Composable
fun PriceCatalogScreen(
    items: List<PriceCatalogItem>,
    groups: List<PriceCatalogGroup>,
    databaseAvailable: Boolean,
    onSave: suspend (original: PriceCatalogItem?, draft: ConfiguredPriceDraft) -> Unit,
    onQuickPrice: suspend (original: PriceCatalogItem, salePriceText: String) -> Unit,
    onSaveGroup: suspend (original: PriceCatalogGroup?, draft: PriceGroupDraft) -> String,
    onDeleteGroup: suspend (group: PriceCatalogGroup) -> Unit,
    onDelete: suspend (item: PriceCatalogItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    rowsReady: Boolean = true,
    csvStore: PriceCsvStore? = null,
    csvFiles: PriceCsvFiles? = null,
    databaseOpening: Boolean = false,
    rowsReadFailed: Boolean = false,
    onRetryRows: (() -> Unit)? = null,
    ownsEntry: () -> Boolean = { true },
    onBusy: (Boolean) -> Unit = {},
    onPaneWidthChange: ((Int?) -> Unit)? = null,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val csvNotices = remember(csvStore) { SnackbarHostState() }
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val swipeState = remember { CardSwipeState() }
    var openSwipe by swipeState.opened
    var searchFocused by remember { mutableStateOf(false) }
    var filterMenu by remember { mutableStateOf(false) }
    fun dismissSearch() { focus.clearFocus(); keyboard?.hide() }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var itemEditor by remember { mutableStateOf<PriceItemEditor?>(null) }
    var managingGroups by remember { mutableStateOf(false) }
    var groupEditor by remember { mutableStateOf<PriceGroupEditor?>(null) }
    var deletingGroup by remember { mutableStateOf<PriceCatalogGroup?>(null) }
    var deleting by remember { mutableStateOf<PriceCatalogItem?>(null) }
    var pending by remember { mutableStateOf(false) }
    var editorError by remember { mutableStateOf<org.jetbrains.compose.resources.StringResource?>(null) }
    val canWrite = databaseAvailable && rowsReady && !rowsReadFailed && !databaseOpening
    val categories = groups
    LaunchedEffect(groups, rowsReady) {
        if (rowsReady) selectedCategory = activePriceFilter(selectedCategory, groups)
    }
    val unitOptions = remember(items) { PriceCatalogRules.unitOptions(items) }
    val visible = remember(items, groups, search, selectedCategory) {
        visiblePriceItems(items, groups, search, activePriceFilter(selectedCategory, groups))
    }

    fun openEditor(item: PriceCatalogItem?, mode: PriceEditorMode) {
        if (!pending && canWrite && ownsEntry()) {
            swipeState.dismiss()
            dismissSearch()
            itemEditor = PriceItemEditor.open(item, mode == PriceEditorMode.QUICK)
            editorError = null
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().dismissCardSwipeOnInteraction(swipeState)) {
        val direction = LocalLayoutDirection.current
        val available = (maxWidth - contentPadding.calculateStartPadding(direction) -
            contentPadding.calculateEndPadding(direction)).value.toInt()
        val sizing = rememberAdaptivePaneSizing(
            WorkspaceSection.PRICE, available,
            allowed = onPaneWidthChange != null,
        )
        val paneWidth = sizing.widthDp
        val split = paneWidth != null
        val listWidth = if (paneWidth != null) available - paneWidth - AdaptiveLayoutPolicy.PANE_DIVIDER_DP
            else maxWidth.value.toInt()
        val desktopLayout = listWidth >= 760 && LocalDensity.current.fontScale <= 1.3f
        val compactCategories = csvStore != null && csvFiles != null &&
            maxWidth < 350.dp * LocalDensity.current.fontScale
        val rowKeys = remember(databaseAvailable, rowsReady, items, visible, desktopLayout, selectedCategory, search) {
            if (!databaseAvailable || !rowsReady) null else buildList<String> {
                if (desktopLayout && visible.isNotEmpty()) add("columns")
                when {
                    selectedCategory != null && visible.isEmpty() && search.isBlank() -> add("category-empty")
                    items.isEmpty() -> add("empty")
                    visible.isEmpty() -> add("filtered-empty")
                    else -> visible.forEach { add("price-${it.id}") }
                }
            }
        }
        val listState = rememberRegistryScroll(rowKeys, resetKey = search)
        val listIsScrolled by remember(listState) {
            derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 }
        }
        val compactFilters = listIsScrolled && !split
        val top = contentPadding.calculateTopPadding()
        val bottom = contentPadding.calculateBottomPadding()
        val canAdd = canWrite && !pending && !searchFocused && itemEditor == null &&
            !managingGroups && groupEditor == null && deleting == null && deletingGroup == null
        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
                if (scrolling) swipeState.dismiss()
            }
        }
        LaunchedEffect(listState) {
            listState.interactionSource.interactions.collect { interaction ->
                if (interaction is DragInteraction.Start) dismissSearch()
            }
        }
        LaunchedEffect(compactFilters, split) { if (!compactFilters || split) filterMenu = false }
        val allLabel = stringResource(Res.string.p8a_price_all)
        val editLabel = stringResource(Res.string.p8a_price_edit)
        val deleteLabel = stringResource(Res.string.p6a_delete_swipe)
        val deleteMenuLabel = stringResource(Res.string.oc_delete)
        val manageLabel = stringResource(Res.string.p8a_price_manage_categories)
        CeilingsScreenScaffold(
            windowInsets = WindowInsets(0, 0, 0, 0),
            contentPadding = PaddingValues(
                start = contentPadding.calculateStartPadding(direction),
                end = contentPadding.calculateEndPadding(direction),
                bottom = maxOf(bottom + 88.dp, CeilingsCreateFabBottomInset + CeilingsFabProfile.CREATE.drawSize + 8.dp)
            ),
            bottomGradient = false,
            header = {
                Column {
                    Spacer(Modifier.height(top))
                    CeilingsPinnedContent {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(start = (contentPadding.calculateStartPadding(direction) - 8.dp).coerceAtLeast(0.dp),
                                    end = contentPadding.calculateEndPadding(direction))
                                .heightIn(min = 56.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CeilingsHeaderBackAction(
                                scrolled = listIsScrolled,
                                blocked = pending,
                                onBack = { swipeState.dismiss(); dismissSearch(); onBack() },
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 4.dp, vertical = 8.dp)) {
                                Text(stringResource(Res.string.p8a_price_title), style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                Text(stringResource(Res.string.p8a_price_subtitle), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            val manage: () -> Unit = {
                                if (ownsEntry()) {
                                    swipeState.dismiss(); dismissSearch(); editorError = null; managingGroups = true
                                }
                            }
                            if (compactCategories) {
                                IconButton(enabled = canWrite && !pending, onClick = manage) {
                                    Icon(Icons.Default.Category, contentDescription = manageLabel)
                                }
                            } else {
                                Button(enabled = canWrite && !pending, onClick = manage,
                                    modifier = Modifier.semantics { contentDescription = manageLabel }
                                ) { Text(stringResource(Res.string.p8a_price_categories)) }
                            }
                            if (csvStore != null && csvFiles != null) key(csvStore, csvFiles) {
                                PriceCsvActions(csvStore, csvFiles, categories,
                                    enabled = canWrite && !pending && !managingGroups &&
                                        itemEditor == null && groupEditor == null && deleting == null && deletingGroup == null,
                                    onOpenMenu = {
                                        swipeState.dismiss()
                                        dismissSearch()
                                        filterMenu = false
                                    },
                                    notice = { message -> scope.launch { csvNotices.showSnackbar(message) } },
                                    ownsEntry = ownsEntry,
                                    onCommitBusy = onBusy,
                                )
                            }
                        }
                    }
                }
            },
            pinned = {
                Column(
                    Modifier.fillMaxWidth().padding(
                        start = contentPadding.calculateStartPadding(direction),
                        end = contentPadding.calculateEndPadding(direction),
                        bottom = 5.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (databaseAvailable) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CompactObjectsSearchField(
                                value = search,
                                onChange = { search = it; swipeState.dismiss() },
                                onClear = { search = ""; swipeState.dismiss() },
                                onFocusChange = { searchFocused = it; if (it) swipeState.dismiss() },
                                placeholder = stringResource(Res.string.p6c_search),
                                modifier = Modifier.weight(1f)
                            )
                            if (!split) AnimatedVisibility(visible = compactFilters,
                                enter = expandHorizontally() + fadeIn(), exit = shrinkHorizontally() + fadeOut()) {
                                Box {
                                    IconButton(onClick = { dismissSearch(); swipeState.dismiss(); filterMenu = true }) {
                                        Icon(Icons.Default.Tune, stringResource(Res.string.p6c_filters),
                                            tint = if (selectedCategory != null) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    CeilingsPopupMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                                        DropdownMenuItem(text = { Text(allLabel) },
                                            trailingIcon = { if (selectedCategory == null) Icon(Icons.Default.Check, null) },
                                            onClick = { selectedCategory = null; filterMenu = false })
                                        categories.forEach { category ->
                                            DropdownMenuItem(text = { Text(category.name) },
                                                trailingIcon = { if (selectedCategory == category.uuid) Icon(Icons.Default.Check, null) },
                                                onClick = { selectedCategory = category.uuid; filterMenu = false })
                                        }
                                    }
                                }
                            }
                        }
                        if (!split) AnimatedVisibility(visible = !compactFilters,
                            enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item(key = "all") {
                                    FilterChip(selected = selectedCategory == null,
                                        onClick = { selectedCategory = null; swipeState.dismiss(); dismissSearch() },
                                        label = { Text(allLabel) })
                                }
                                items(categories, key = { "cat-${it.uuid}" }) { category ->
                                    FilterChip(selected = selectedCategory == category.uuid,
                                        onClick = { selectedCategory = category.uuid; swipeState.dismiss(); dismissSearch() },
                                        label = { Text(category.name) })
                                }
                            }
                        }
                    }
                }
            },
            overlay = {
                SnackbarHost(csvNotices, Modifier.align(Alignment.BottomCenter).padding(bottom = maxOf(bottom, CeilingsCreateFabBottomInset) + CeilingsFabProfile.CREATE.drawSize))
                ObjectsClientsCreateFab(
                    visible = canAdd,
                    actionLabel = stringResource(Res.string.p8a_price_add),
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = CeilingsCreateFabEndInset, bottom = CeilingsCreateFabBottomInset),
                    onClick = { openEditor(null, PriceEditorMode.FULL) }
                )
            }
        ) { listPadding ->
        Row(
            Modifier.fillMaxSize().imePadding().then(if (split) Modifier.padding(
                start = listPadding.calculateStartPadding(direction),
                end = listPadding.calculateEndPadding(direction),
            ) else Modifier),
            horizontalArrangement = Arrangement.Start,
        ) {
            val verticalPadding = if (split) PaddingValues(
                top = listPadding.calculateTopPadding(), bottom = listPadding.calculateBottomPadding(),
            ) else listPadding
            if (paneWidth != null) {
                val widthChange = checkNotNull(onPaneWidthChange)
                val canFilter = databaseAvailable && rowsReady && !pending && ownsEntry()
                LazyColumn(
                    Modifier.width(paneWidth.dp).fillMaxHeight(),
                    contentPadding = verticalPadding,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    item(key = "category-header") {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.p8a_price_categories), Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium)
                            IconButton(onClick = { if (ownsEntry()) widthChange(null) },
                                enabled = canFilter, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Refresh, stringResource(Res.string.adaptive_pane_reset))
                            }
                        }
                    }
                    item(key = "category-all") {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { if (ownsEntry()) { selectedCategory = null; swipeState.dismiss(); dismissSearch() } },
                            label = { Text(allLabel) }, enabled = canFilter,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        )
                    }
                    items(categories, key = { "category-${it.uuid}" }) { category ->
                        FilterChip(
                            selected = selectedCategory == category.uuid,
                            onClick = { if (ownsEntry()) { selectedCategory = category.uuid; swipeState.dismiss(); dismissSearch() } },
                            label = { Text(category.name) }, enabled = canFilter,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        )
                    }
                }
                AdaptivePaneResizeHandle(WorkspaceSection.PRICE, sizing.contentWidthDp, paneWidth, sizing.preview,
                    { if (ownsEntry()) widthChange(it) }, { if (ownsEntry()) widthChange(null) },
                    modifier = Modifier.align(Alignment.CenterVertically), enabled = canFilter)
            }
            key("price-list-body") {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                state = listState,
                contentPadding = verticalPadding,
                verticalArrangement = Arrangement.spacedBy(
                    if (LocalWorkspaceSpacing.current == WorkspaceSpacing.COMPACT) 4.dp else if (desktopLayout) 6.dp else 7.dp,
                ),
            ) {
            if (databaseOpening) {
                item(key = "loading") {
                    CeilingsLoadingBar()
                }
            } else if (!databaseAvailable || rowsReadFailed) {
                item(key = "unavailable") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(if (rowsReadFailed && databaseAvailable) Res.string.price_csv_read_failed
                            else Res.string.price_csv_database_unavailable), color = MaterialTheme.colorScheme.error)
                        onRetryRows?.let { retry -> TextButton(onClick = { if (ownsEntry()) retry() }) {
                            Text(stringResource(Res.string.price_csv_retry_read))
                        } }
                    }
                }
            } else if (!rowsReady) {
                item(key = "loading") { CeilingsLoadingBar() }
            } else {
                if (desktopLayout && visible.isNotEmpty()) {
                    item(key = "columns") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(Res.string.price_name), modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(stringResource(Res.string.price_unit_short), modifier = Modifier.width(76.dp), fontWeight = FontWeight.SemiBold)
                            Text(stringResource(Res.string.price_amount), modifier = Modifier.width(126.dp),
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(156.dp))
                        }
                    }
                }
                when {
                    selectedCategory != null && visible.isEmpty() && search.isBlank() -> item(key = "category-empty") {
                        Text(stringResource(Res.string.price_empty_group), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    items.isEmpty() -> item(key = "empty") {
                        Text(stringResource(Res.string.price_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    visible.isEmpty() -> item(key = "filtered-empty") {
                        Text(stringResource(Res.string.price_empty_search),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    else -> items(visible, key = { "price-${it.id}" }) { item ->
                        val swipeId = "price-${item.id}"
                        val rowWasOpen = openSwipe?.id == swipeId
                        var actionsExpanded by remember(item.id) { mutableStateOf(false) }
                        fun openActions() {
                            if (ownsEntry() && canWrite && !pending) {
                                swipeState.dismiss(); dismissSearch(); actionsExpanded = true
                            }
                        }
                        val requestEdit: () -> Unit = { if (ownsEntry()) openEditor(item, PriceEditorMode.FULL) }
                        val requestDelete: () -> Unit = {
                            swipeState.dismiss()
                            dismissSearch()
                            if (ownsEntry() && canWrite && !pending) { editorError = null; deleting = item }
                        }
                        val cardContent: @Composable () -> Unit = {
                        Card(
                            modifier = Modifier.fillMaxWidth().mouseContextMenu(::openActions),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            if (desktopLayout) {
                                Row(Modifier.fillMaxWidth().padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).clickable {
                                        openEditor(item, PriceEditorMode.FULL)
                                    }) {
                                        Text(item.title, fontWeight = FontWeight.Medium)
                                        Text(item.category, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(displayUnitLabel(item.unit), modifier = Modifier.width(76.dp))
                                    TextButton(
                                        onClick = { openEditor(item, PriceEditorMode.QUICK) },
                                        modifier = Modifier.width(126.dp)
                                    ) { Text(com.andreyceilings.shared.money.displayCatalogPrice(item.price)) }
                                    TextButton(onClick = { openEditor(item, PriceEditorMode.FULL) }) {
                                        Text(stringResource(Res.string.p8a_price_change))
                                    }
                                    TextButton(onClick = requestDelete, enabled = canWrite && !pending) { Text(stringResource(Res.string.oc_delete)) }
                                    Box {
                                        CeilingsPopupMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                                            DropdownMenuItem(text = { Text(editLabel) }, onClick = {
                                                actionsExpanded = false; requestEdit()
                                            })
                                            DropdownMenuItem(text = { Text(deleteMenuLabel) }, onClick = {
                                                actionsExpanded = false; requestDelete()
                                            })
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Column(
                                        Modifier.weight(1f).clickable { if (rowWasOpen) swipeState.dismiss() else requestEdit() },
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${item.category} · ${displayUnitLabel(item.unit)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    TextButton(onClick = { if (rowWasOpen) swipeState.dismiss() else openEditor(item, PriceEditorMode.QUICK) }) {
                                        Text(com.andreyceilings.shared.money.displayCatalogPrice(item.price))
                                    }
                                    val actionsLabel = stringResource(Res.string.p8a_price_actions, item.title)
                                    androidx.compose.foundation.layout.Box {
                                        IconButton(
                                            onClick = { if (rowWasOpen) swipeState.dismiss() else openActions() },
                                            modifier = Modifier.semantics {
                                                contentDescription = actionsLabel
                                            }
                                        ) {
                                            Text("⋮", style = MaterialTheme.typography.titleMedium)
                                        }
                                        CeilingsPopupMenu(
                                            expanded = actionsExpanded,
                                            onDismissRequest = { actionsExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(editLabel) },
                                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                                onClick = {
                                                    actionsExpanded = false
                                                    requestEdit()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(deleteMenuLabel) },
                                                leadingIcon = { Icon(Icons.Default.Delete, null) },
                                                onClick = {
                                                    actionsExpanded = false
                                                    requestDelete()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                        if (desktopLayout) cardContent() else {
                            SwipeActionsSurface(
                                id = swipeId, actions = emptyList(), openSwipe = openSwipe,
                                onSwipeOpen = { openSwipe = it; dismissSearch() },
                                onSwipeClose = { swipeState.dismiss() },
                                onDelete = requestDelete, onAction = {},
                                trayActions = listOf(SwipeTrayAction(editLabel, Icons.Default.Edit,
                                    enabled = canWrite && !pending, onClick = requestEdit)),
                                modifier = Modifier.clipToBounds().semantics {
                                    customActions = listOf(
                                        CustomAccessibilityAction(editLabel) { requestEdit(); true },
                                        CustomAccessibilityAction(deleteLabel) { requestDelete(); true }
                                    )
                                },
                                deleteTrayHeight = 60.dp,
                                content = cardContent
                            )
                        }
                    }
                }
            }
        }
            }
        }
        }
    }

    fun runAction(action: suspend () -> Unit) {
        if (!pending && canWrite && ownsEntry()) {
            pending = true
            onBusy(true)
            editorError = null
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                try { action() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { editorError = catalogErrorResource(error) }
                finally {
                    pending = false
                    onBusy(false)
                }
            }
        }
    }

    // Exactly one interactive window, including child create and confirmations.
    val child = groupEditor
    val groupToDelete = deletingGroup
    val editor = itemEditor
    // An outgoing NavDisplay entry is drawable, but must not own a modal window.
    if (ownsEntry()) when {
        child != null -> PriceGroupEditorDialog(
            editor = child, enabled = canWrite && !pending, pending = pending,
            error = editorError,
            onChange = { groupEditor = it; editorError = null },
            onDismiss = { groupEditor = null; editorError = null },
            onSubmit = {
                runAction {
                    val uuid = onSaveGroup(child.original, child.draft)
                    if (child.fromItem) {
                        val created = PriceCatalogGroup(uuid, child.draft.name.trim(), 0,
                            child.draft.defaultUnit.trim().takeIf { it.isNotEmpty() },
                            child.draft.defaultQuantityMode, child.draft.defaultPlacementKind)
                        itemEditor = itemEditor?.categoryCreated(created)
                    }
                    groupEditor = null
                }
            }
        )
        groupToDelete != null -> AlertDialog(
            onDismissRequest = { if (!pending) { deletingGroup = null; editorError = null } },
            title = { Text(stringResource(Res.string.price_delete_group_title)) },
            text = { Column {
                Text(groupToDelete.name)
                Text(stringResource(Res.string.price_delete_group_hint))
                editorError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
            } },
            dismissButton = { TextButton(enabled = canWrite && !pending, onClick = {
                runAction { onDeleteGroup(groupToDelete); deletingGroup = null }
            }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(Res.string.oc_delete))
            } },
            confirmButton = { TextButton(enabled = !pending, onClick = {
                deletingGroup = null; editorError = null
            }) { Text(stringResource(Res.string.p5d_cancel)) } }
        )
        managingGroups -> PriceGroupsDialog(
            groups, enabled = canWrite && !pending,
            onDismiss = { managingGroups = false; editorError = null },
            onCreate = { editorError = null; groupEditor = PriceGroupEditor() },
            onEdit = { editorError = null; groupEditor = PriceGroupEditor(it) },
            onDelete = { editorError = null; deletingGroup = it }
        )
        editor != null -> key(editor.original?.id, editor.quick) {
            PriceEditorDialog(
                editor, groups, unitOptions, pending, canWrite, editorError,
                onChange = { itemEditor = it; editorError = null },
                onDismiss = { itemEditor = null; editorError = null },
                onNewCategory = { editorError = null; groupEditor = PriceGroupEditor(fromItem = true) },
                onSubmit = {
                    runAction {
                        if (editor.quick) onQuickPrice(checkNotNull(editor.original), editor.draft.salePriceText)
                        else onSave(editor.original, editor.draft)
                        itemEditor = null
                    }
                }
            )
        }
        deleting != null -> {
            val item = checkNotNull(deleting)
            AlertDialog(
                onDismissRequest = { if (!pending) deleting = null },
                title = { Text(stringResource(Res.string.price_delete_item_title)) },
                text = { Column {
                    Text(item.title)
                    Text(stringResource(Res.string.price_preserve_history), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    editorError?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                } },
                dismissButton = { TextButton(enabled = canWrite && !pending, onClick = {
                    runAction { onDelete(item); deleting = null }
                }, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(Res.string.oc_delete))
                } },
                confirmButton = { TextButton(enabled = !pending, onClick = { deleting = null }) {
                    Text(stringResource(Res.string.p5d_cancel))
                } }
            )
        }
    }
}

internal fun catalogErrorResource(error: Exception) = when (error) {
    is CatalogValidationFailure -> catalogValidationResource(error.problem)
    is DuplicateGroupName -> Res.string.price_duplicate_group
    is DuplicateItemTitle -> Res.string.price_duplicate_title
    is PriceCatalogConflict -> Res.string.price_conflict
    is PriceGroupNotEmpty -> Res.string.price_group_not_empty
    else -> Res.string.price_save_failed
}
