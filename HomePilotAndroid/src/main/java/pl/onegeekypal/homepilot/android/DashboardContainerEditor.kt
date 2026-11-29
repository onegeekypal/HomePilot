package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardCardSize
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardEntityCandidate
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderActionType
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderItemKind
import pl.onegeekypal.homepilot.dashboard.DashboardHeadingSize
import pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateContainerSheet(
    allowedTypes: List<DashboardBlockType> = DashboardBlockType.entries,
    onCreate: (DashboardBlockType) -> Unit,
    onDismiss: () -> Unit,
    onCreateDynamic: () -> Unit = {},
    onCreateOverview: ((pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind) -> Unit)? = null,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Add to Dashboard", style = MaterialTheme.typography.titleLarge)
            Text("Choose what you want to add.", color = MaterialTheme.colorScheme.secondary)
            onCreateOverview?.let { create ->
                pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.entries.forEach { kind ->
                    OutlinedButton(onClick = { create(kind) }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            when (kind) {
                                DashboardOverviewKind.HomeAtAGlance -> "Home at a glance"
                                DashboardOverviewKind.NeedsAttention -> "Needs attention"
                                DashboardOverviewKind.Favourites -> "Favourites"
                            },
                        )
                    }
                }
            }
            Card(onClick = onCreateDynamic, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Predefined block", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Keep matching devices current automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            allowedTypes.forEach { type ->
                Card(
                    onClick = {
                        onCreate(type)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(type.displayName(), style = MaterialTheme.typography.titleMedium)
                        Text(
                            type.description(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ContainerEditorSheet(
    container: DashboardContainerUiState,
    allContainers: List<DashboardContainerUiState>,
    candidates: List<DashboardEntityCandidate>,
    viewModel: DashboardViewModel,
    onOpenChild: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAddCards: (String) -> Unit,
    onOpenCard: (DashboardCard) -> Unit,
    onDismiss: () -> Unit,
    embedded: Boolean = false,
    modifier: Modifier = Modifier,
    windowClass: DashboardWindowClass = DashboardWindowClass.Narrow,
) {
    container.dynamicBlock?.let { dynamic ->
        DynamicBlockEditorSheet(
            container,
            dynamic,
            viewModel,
            onDismiss,
            onDuplicate,
            onDelete,
            embedded,
            modifier,
            windowClass,
        )
        return
    }
    val scope = rememberCoroutineScope()
    var title by remember(container.id) { mutableStateOf(container.title.orEmpty()) }
    var subtitle by remember(container.id) { mutableStateOf(container.subtitle.orEmpty()) }
    var rows by remember(container.id) { mutableIntStateOf(container.gridRows) }
    var columns by remember(container.id) { mutableIntStateOf(container.gridColumns) }
    var gridCapacity by remember(container.id) { mutableIntStateOf(container.gridCapacity) }
    var visibleRows by remember(container.id) { mutableIntStateOf(container.visibleRows) }
    var flow by remember(container.id) { mutableStateOf(container.collectionFlow) }
    var cardSize by remember(container.id) { mutableStateOf(container.cardSize) }
    var headingSize by remember(container.id) { mutableStateOf(container.headingSize) }
    var sectionAxis by remember(container.id) { mutableStateOf(container.sectionAxis) }
    var sectionHorizontalMode by remember(container.id) { mutableStateOf(container.sectionHorizontalMode) }
    var sectionFixedBlockCount by remember(container.id) { mutableIntStateOf(container.sectionFixedBlockCount) }
    var sectionNarrowLayout by remember(container.id) { mutableStateOf(container.sectionNarrowLayout) }
    val gridOverflowCount =
        if (container.blockType == DashboardBlockType.CardGrid) {
            (container.cards.size - gridCapacity).coerceAtLeast(0)
        } else {
            0
        }
    var headerItemKind by remember(container.id) { mutableStateOf<DashboardHeaderItemKind?>(null) }
    var headerItemEntity by remember(container.id) { mutableStateOf("") }
    var headerItemAction by remember(container.id) { mutableStateOf(DashboardHeaderActionType.Toggle) }
    var editingHeaderItemId by remember(container.id) { mutableStateOf<String?>(null) }
    var entityMenu by remember { mutableStateOf(false) }
    var actionMenu by remember { mutableStateOf(false) }
    var headerItemTypeMenu by remember { mutableStateOf(false) }
    var headerMutationInFlight by remember(container.id) { mutableStateOf(false) }
    var headerMutationError by remember(container.id) { mutableStateOf<String?>(null) }
    var cardPendingDeletion by remember { mutableStateOf<DashboardCard?>(null) }
    var draggingCardId by remember { mutableStateOf<String?>(null) }
    var showPreview by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val parent = allContainers.firstOrNull { ancestor -> ancestor.children.any { it.id == container.id } }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val moveThresholdPx = with(density) { 36.dp.toPx() }
    val listState = rememberLazyListState()
    val dashboardState by viewModel.uiState.collectAsState()

    fun submitHeaderMutation(
        onSuccess: () -> Unit = {},
        action: suspend () -> Unit,
    ) {
        if (headerMutationInFlight || dashboardState.isSaving) return
        headerMutationInFlight = true
        headerMutationError = null
        scope.launch {
            try {
                action()
                onSuccess()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                headerMutationError = "Header controls could not be updated. " +
                    (exception.message?.takeIf { it.isNotBlank() } ?: "Try again.")
            } finally {
                headerMutationInFlight = false
            }
        }
    }

    LaunchedEffect(
        container.id,
        container.title,
        container.subtitle,
        container.gridRows,
        container.gridColumns,
        container.gridCapacity,
        container.responsiveLayout,
        container.collectionFlow,
        container.cardSize,
        container.visibleRows,
        container.headingSize,
        container.sectionAxis,
        container.sectionHorizontalMode,
        container.sectionFixedBlockCount,
        container.sectionNarrowLayout,
    ) {
        title = container.title.orEmpty()
        subtitle = container.subtitle.orEmpty()
        rows = container.gridRows
        columns = container.gridColumns
        gridCapacity = container.gridCapacity
        flow = container.collectionFlow
        cardSize = container.cardSize
        visibleRows = container.visibleRows
        headingSize = container.headingSize
        sectionAxis = container.sectionAxis
        sectionHorizontalMode = container.sectionHorizontalMode
        sectionFixedBlockCount = container.sectionFixedBlockCount
        sectionNarrowLayout = container.sectionNarrowLayout
    }

    fun moveCardEarlier(card: DashboardCard): Boolean {
        if (container.cards.firstOrNull()?.itemId == card.itemId) return false
        scope.launch { viewModel.moveItemEarlier(card.itemId) }
        return true
    }

    fun moveCardLater(card: DashboardCard): Boolean {
        if (container.cards.lastOrNull()?.itemId == card.itemId) return false
        scope.launch { viewModel.moveItemLater(card.itemId) }
        return true
    }

    fun commit() {
        scope.launch {
            val didUpdate =
                viewModel.updateBlockSettings(
                    blockId = container.id,
                    title = title.ifBlank { null },
                    subtitle = subtitle.ifBlank { null },
                    rows = rows,
                    columns = columns,
                    flow = flow,
                    cardSize = cardSize,
                    visibleRows = visibleRows,
                    headingSize = headingSize,
                )
            if (!didUpdate) {
                title = container.title.orEmpty()
                subtitle = container.subtitle.orEmpty()
                rows = container.gridRows
                columns = container.gridColumns
                flow = container.collectionFlow
                cardSize = container.cardSize
                visibleRows = container.visibleRows
                headingSize = container.headingSize
            }
        }
    }

    LaunchedEffect(container.id, title, subtitle) {
        if (title != container.title.orEmpty() || subtitle != container.subtitle.orEmpty()) {
            delay(350)
            commit()
        }
    }

    fun commitSectionLayout() {
        scope.launch {
            val didUpdate =
                viewModel.updateSectionLayout(
                    blockId = container.id,
                    axis = sectionAxis,
                    horizontalMode = sectionHorizontalMode,
                    fixedBlockCount = sectionFixedBlockCount,
                    narrowLayout = sectionNarrowLayout,
                )
            if (!didUpdate) {
                sectionAxis = container.sectionAxis
                sectionHorizontalMode = container.sectionHorizontalMode
                sectionFixedBlockCount = container.sectionFixedBlockCount
                sectionNarrowLayout = container.sectionNarrowLayout
            }
        }
    }
    val inspectorContent: @Composable () -> Unit = {
        LazyColumn(
            state = listState,
            modifier = modifier.padding(16.dp).semantics { contentDescription = "dashboardStudioInspector" },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth().semantics { contentDescription = "dashboardInspectorHeader" }) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            container.blockType.displayName(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            container.title ?: container.blockType.displayName(),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            container.inspectorExplanation(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        container.cardCapacity?.let { capacity ->
                            Text(
                                "${container.cards.size} / $capacity cards",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            if (container.overviewKind != null) {
                item { DashboardOverviewEditor(container, viewModel) }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (parent != null) {
                        TextButton(
                            onClick = { onOpenChild(parent.id) },
                        ) { Text("‹ ${parent.title ?: parent.blockType.displayName()}") }
                    } else {
                        Text(
                            "Dashboard",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            item { Text("Header", style = MaterialTheme.typography.titleSmall) }
            item {
                OutlinedTextField(
                    title,
                    { title = it },
                    label = {
                        Text(
                            "Optional title",
                        )
                    },
                    isError = container.isCollapsible && title.isBlank(),
                    supportingText =
                        if (container.isCollapsible && title.isBlank()) {
                            { Text("Section title is required") }
                        } else {
                            null
                        },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (container.blockType == DashboardBlockType.Heading) {
                item {
                    OutlinedTextField(subtitle, {
                        subtitle = it
                    }, label = { Text("Optional subtitle") }, modifier = Modifier.fillMaxWidth())
                }
            }
            if (container.blockType == DashboardBlockType.Heading) {
                item {
                    DashboardChoicePicker("Heading size", headingSize, DashboardHeadingSize.entries) {
                        headingSize = it
                        commit()
                    }
                }
            }
            if (container.blockType != DashboardBlockType.Heading) {
                item {
                    OutlinedTextField(subtitle, {
                        subtitle = it
                    }, label = { Text("Optional subtitle") }, modifier = Modifier.fillMaxWidth())
                }
            }
            run {
                item {
                    Text(
                        "Header controls (${container.headerItems.size}/5)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                itemsIndexed(container.headerItems, key = { _, item -> item.id }) { index, item ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.label ?: candidates.firstOrNull { it.entityId == item.entityId }?.title
                                    ?: item.entityId,
                            )
                            Text(
                                if (item.kind ==
                                    DashboardHeaderItemKind.Status
                                ) {
                                    "Compact status"
                                } else {
                                    item.action?.displayName.orEmpty()
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        IconButton(enabled = !headerMutationInFlight && !dashboardState.isSaving, onClick = {
                            editingHeaderItemId = item.id
                            headerItemKind = item.kind
                            headerItemEntity = item.entityId
                            headerItemAction = item.action ?: DashboardHeaderActionType.Toggle
                        }) { Icon(Icons.Default.Edit, "Edit header item") }
                        IconButton(
                            onClick = { submitHeaderMutation { viewModel.moveHeaderItem(container.id, item.id, -1) } },
                            enabled =
                                index > 0 && !headerMutationInFlight && !dashboardState.isSaving,
                        ) { Icon(Icons.Default.ArrowUpward, "Move header item earlier") }
                        IconButton(
                            onClick = { submitHeaderMutation { viewModel.moveHeaderItem(container.id, item.id, 1) } },
                            enabled =
                                index < container.headerItems.lastIndex &&
                                    !headerMutationInFlight &&
                                    !dashboardState.isSaving,
                        ) { Icon(Icons.Default.ArrowDownward, "Move header item later") }
                        IconButton(
                            enabled = !headerMutationInFlight && !dashboardState.isSaving,
                            onClick = { submitHeaderMutation { viewModel.removeHeaderItem(container.id, item.id) } },
                        ) { Icon(Icons.Default.Delete, "Delete header item") }
                    }
                }
                if (container.headerItems.size < 5) {
                    item {
                        Box {
                            TextButton(
                                enabled = !headerMutationInFlight && !dashboardState.isSaving,
                                onClick = { headerItemTypeMenu = true },
                            ) {
                                Icon(Icons.Default.Add, null)
                                Text("Add item")
                            }
                            DropdownMenu(
                                expanded = headerItemTypeMenu,
                                onDismissRequest = { headerItemTypeMenu = false },
                            ) {
                                DropdownMenuItem(enabled = !headerMutationInFlight && !dashboardState.isSaving, text = {
                                    Text("Compact status")
                                }, onClick = {
                                    headerItemKind =
                                        DashboardHeaderItemKind.Status
                                    ; headerItemEntity = ""
                                    editingHeaderItemId = null
                                    headerItemTypeMenu =
                                        false
                                })
                                DropdownMenuItem(enabled = !headerMutationInFlight && !dashboardState.isSaving, text = {
                                    Text(
                                        "Action",
                                    )
                                }, onClick = {
                                    headerItemKind =
                                        DashboardHeaderItemKind.Action
                                    ; headerItemEntity = ""
                                    editingHeaderItemId = null
                                    headerItemTypeMenu =
                                        false
                                })
                            }
                        }
                    }
                }
                if (headerItemKind != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (editingHeaderItemId ==
                                    null
                                ) {
                                    if (headerItemKind == DashboardHeaderItemKind.Status) {
                                        "New status item"
                                    } else {
                                        "New action item"
                                    }
                                } else {
                                    "Edit header item"
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Box {
                                OutlinedButton(
                                    enabled = !headerMutationInFlight && !dashboardState.isSaving,
                                    onClick = {
                                        entityMenu =
                                            true
                                    },
                                ) {
                                    Text(
                                        candidates.firstOrNull { it.entityId == headerItemEntity }?.title
                                            ?: "Choose entity",
                                    )
                                }
                                DropdownMenu(expanded = entityMenu, onDismissRequest = { entityMenu = false }) {
                                    candidates
                                        .filter {
                                            headerItemKind == DashboardHeaderItemKind.Status ||
                                                it.domain in
                                                setOf("light", "switch", "input_boolean", "fan", "cover", "lock")
                                        }.forEach { entity ->
                                            DropdownMenuItem(text = { Text(entity.title) }, onClick = {
                                                headerItemEntity = entity.entityId
                                                validHeaderActions(entity.domain).firstOrNull()?.let {
                                                    headerItemAction =
                                                        it
                                                }
                                                entityMenu = false
                                            })
                                        }
                                }
                            }
                            if (headerItemKind == DashboardHeaderItemKind.Action) {
                                Box {
                                    OutlinedButton(
                                        enabled = !headerMutationInFlight && !dashboardState.isSaving,
                                        onClick = { actionMenu = true },
                                    ) { Text(headerItemAction.displayName) }
                                    DropdownMenu(expanded = actionMenu, onDismissRequest = { actionMenu = false }) {
                                        validHeaderActions(headerItemEntity.substringBefore('.')).forEach { action ->
                                            DropdownMenuItem(text = { Text(action.displayName) }, onClick = {
                                                headerItemAction =
                                                    action
                                                ; actionMenu = false
                                            })
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled =
                                        headerItemEntity.isNotBlank() &&
                                            !headerMutationInFlight &&
                                            !dashboardState.isSaving &&
                                            (
                                                headerItemKind != DashboardHeaderItemKind.Action ||
                                                    validHeaderActions(
                                                        headerItemEntity.substringBefore('.'),
                                                    ).contains(headerItemAction)
                                            ),
                                    onClick = {
                                        submitHeaderMutation(onSuccess = {
                                            headerItemKind = null
                                        }) {
                                            val action =
                                                headerItemAction.takeIf {
                                                    headerItemKind ==
                                                        DashboardHeaderItemKind.Action
                                                }
                                            if (editingHeaderItemId ==
                                                null
                                            ) {
                                                viewModel.addHeaderItem(
                                                    container.id,
                                                    headerItemEntity,
                                                    requireNotNull(headerItemKind),
                                                    action,
                                                )
                                            } else {
                                                viewModel.updateHeaderItem(
                                                    container.id,
                                                    requireNotNull(editingHeaderItemId),
                                                    headerItemEntity,
                                                    requireNotNull(headerItemKind),
                                                    action,
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    Text(
                                        if (headerMutationInFlight) {
                                            "Saving…"
                                        } else if (editingHeaderItemId ==
                                            null
                                        ) {
                                            "Add"
                                        } else {
                                            "Save"
                                        },
                                    )
                                }
                                TextButton(
                                    enabled = !headerMutationInFlight && !dashboardState.isSaving,
                                    onClick = { headerItemKind = null },
                                ) { Text("Cancel") }
                            }
                        }
                    }
                }
            }
            headerMutationError?.let { error ->
                item {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                Text(
                    "Two controls stay inline beside the title. Up to five remain available in the dashboard header.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (container.blockType != DashboardBlockType.Heading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Collapse this block")
                            if (title.isBlank()) {
                                Text(
                                    "Add a title to enable collapse",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                        Switch(
                            checked = container.isCollapsible,
                            enabled = title.isNotBlank(),
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    viewModel.updateBlockCollapsible(container.id, enabled)
                                }
                            },
                        )
                    }
                }
            }
            if (container.overviewKind == null &&
                container.blockType in
                setOf(DashboardBlockType.CardGrid, DashboardBlockType.CardCollection, DashboardBlockType.FeatureCard)
            ) {
                val canReorderCards = container.blockType != DashboardBlockType.FeatureCard
                item { Text("Cards & Controls", style = MaterialTheme.typography.titleSmall) }
                item {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().semantics {
                                contentDescription =
                                    "dashboardInspectorContentSummary"
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(container.contentSummary(), style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (canReorderCards) {
                                    "Drag the handle to arrange cards"
                                } else {
                                    "One card maximum. Select it to edit or remove it."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        if (container.isCardCapacityReached) {
                            Text(
                                "Full",
                                color = MaterialTheme.colorScheme.secondary,
                                modifier =
                                    Modifier.semantics {
                                        contentDescription =
                                            "dashboardBlockCapacity_${container.id}"
                                    },
                            )
                        } else {
                            TextButton(
                                onClick = { onAddCards(container.id) },
                                modifier = Modifier.semantics { contentDescription = "dashboardInspectorAddCards" },
                            ) {
                                Icon(Icons.Default.Add, null)
                                Text("Add cards", modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                }
                if (container.cards.isEmpty()) {
                    item {
                        Text(
                            "No cards yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                items(container.cards, key = DashboardCard::itemId) { card ->
                    val dismissState = rememberSwipeToDismissBoxState()
                    val isDragging = draggingCardId == card.itemId
                    LaunchedEffect(dismissState.currentValue) {
                        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                            cardPendingDeletion = card
                            dismissState.reset()
                        }
                    }
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) { Icon(Icons.Default.Delete, "Delete ${card.title}") }
                        },
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        translationY =
                                            if (isDragging) {
                                                dragOffset.coerceIn(
                                                    -moveThresholdPx,
                                                    moveThresholdPx,
                                                )
                                            } else {
                                                0f
                                            }
                                    }.clickable { onOpenCard(card) }
                                    .semantics {
                                        contentDescription = "dashboardInspectorCard_${card.itemId}"
                                        customActions =
                                            if (canReorderCards) {
                                                listOf(
                                                    CustomAccessibilityAction("Move earlier") { moveCardEarlier(card) },
                                                    CustomAccessibilityAction("Move later") { moveCardLater(card) },
                                                )
                                            } else {
                                                emptyList()
                                            }
                                    },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (canReorderCards) {
                                Icon(
                                    Icons.Default.DragHandle,
                                    "Reorder ${card.title}",
                                    modifier =
                                        Modifier
                                            .padding(12.dp)
                                            .pointerInput(card.itemId, container.cards.map { it.itemId }) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        draggingCardId = card.itemId
                                                        dragOffset = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDragCancel = {
                                                        draggingCardId = null
                                                        dragOffset = 0f
                                                    },
                                                    onDragEnd = {
                                                        draggingCardId = null
                                                        dragOffset = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    },
                                                    onDrag = { change, amount ->
                                                        change.consume()
                                                        dragOffset += amount.y
                                                        if (dragOffset > moveThresholdPx && moveCardLater(card)) {
                                                            dragOffset = 0f
                                                            haptic.performHapticFeedback(
                                                                HapticFeedbackType.TextHandleMove,
                                                            )
                                                        } else if (dragOffset < -moveThresholdPx &&
                                                            moveCardEarlier(card)
                                                        ) {
                                                            dragOffset = 0f
                                                            haptic.performHapticFeedback(
                                                                HapticFeedbackType.TextHandleMove,
                                                            )
                                                        }
                                                    },
                                                )
                                            },
                                )
                            }
                            Text(card.title, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.Edit, "Edit ${card.title}")
                        }
                    }
                }
            }
            if (container.blockType in
                setOf(DashboardBlockType.CardGrid, DashboardBlockType.CardCollection, DashboardBlockType.FeatureCard)
            ) {
                item {
                    Text("Appearance", style = MaterialTheme.typography.titleSmall)
                }
            }
            if (container.blockType == DashboardBlockType.CardGrid) {
                item {
                    DashboardNumberPicker("Card capacity", gridCapacity, options = 1..9) { capacity ->
                        gridCapacity = capacity
                        scope.launch {
                            if (!viewModel.updateGridCapacity(container.id, capacity)) {
                                gridCapacity =
                                    container.gridCapacity
                            }
                        }
                    }
                }
            }
            if (container.blockType == DashboardBlockType.CardGrid) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Card height: Small (fixed)")
                        Text(
                            "Capacity stays fixed at every screen size. ${maxOf(
                                0,
                                gridCapacity - container.cards.size,
                            )} empty slots.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
            if (gridOverflowCount > 0) {
                item {
                    Text(
                        "$gridOverflowCount ${if (gridOverflowCount == 1) "card" else "cards"} " +
                            "will not fit in this grid. Remove or move cards, or increase capacity before saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { contentDescription = "dashboardGridOverflowWarning" },
                    )
                }
            }
            if (container.blockType in setOf(DashboardBlockType.CardGrid, DashboardBlockType.CardCollection)) {
                item {
                    DashboardResponsiveLayoutControls(container, viewModel)
                }
            }
            if (container.blockType == DashboardBlockType.CardCollection) {
                item {
                    DashboardNumberPicker("Visible rows", visibleRows) {
                        visibleRows = it
                        commit()
                    }
                }
                item {
                    DashboardChoicePicker("Card height", cardSize, DashboardCardSize.entries) {
                        cardSize = it
                        commit()
                    }
                }
                item {
                    Text(
                        cardHeightMatchingHelp(cardSize),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (container.blockType == DashboardBlockType.FeatureCard) {
                item {
                    DashboardChoicePicker("Card height", cardSize, DashboardCardSize.entries) {
                        cardSize = it
                        commit()
                    }
                }
            }
            if (container.blockType == DashboardBlockType.FeatureCard) {
                item {
                    Text(
                        cardHeightMatchingHelp(cardSize),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (container.blockType.isSection) {
                item { Text("Child block arrangement", style = MaterialTheme.typography.titleSmall) }
                item { DashboardResponsiveLayoutControls(container, viewModel) }
            }
            item {
                Text(
                    "Changes update dashboard draft immediately.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            item { Text("More", style = MaterialTheme.typography.titleSmall) }
            item {
                TextButton(onClick = { showPreview = true }) { Text("Preview Block") }
            }
            if (parent == null) {
                item {
                    TextButton(onClick = { onDuplicate(container.id) }) { Text("Duplicate layout") }
                }
            }
            if (parent == null) {
                item {
                    TextButton(onClick = {
                        onDelete(container.id)
                    }) {
                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            "Remove from Dashboard",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 4.dp),
                        )
                    }
                }
            }
        }
    }
    if (showPreview) {
        ModalBottomSheet(onDismissRequest = { showPreview = false }) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Preview Block", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showPreview = false }) { Text("Done") }
                }
                Box {
                    DashboardContainerSection(
                        container = container,
                        windowClass = windowClass,
                        editing = false,
                        scopeMismatchIds = emptySet(),
                        allContainers = allContainers,
                        viewModel = viewModel,
                        onAddCard = {},
                        showEditingControls = false,
                    )
                    Box(
                        Modifier.fillMaxSize().clickable(onClick = {}).semantics {
                            contentDescription = "dashboardBlockPreview"
                        },
                    )
                }
            }
        }
    }
    if (embedded) {
        inspectorContent()
    } else {
        ModalBottomSheet(onDismissRequest = onDismiss) { inspectorContent() }
    }
    cardPendingDeletion?.let { card ->
        AlertDialog(
            onDismissRequest = { cardPendingDeletion = null },
            title = { Text("Remove ${card.title}?") },
            text = { Text("This removes the card from the unsaved dashboard draft.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { viewModel.removeItem(card.itemId) }
                    cardPendingDeletion = null
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { cardPendingDeletion = null }) { Text("Cancel") } },
        )
    }
}
