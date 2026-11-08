package pl.onegeekypal.homepilot.android

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.ContainerFlow
import pl.onegeekypal.homepilot.dashboard.ContainerLayoutPreset
import pl.onegeekypal.homepilot.dashboard.ContainerLayoutSpec
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardBlockUiState
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardCardContentType
import pl.onegeekypal.homepilot.dashboard.DashboardCardPresentationPolicy
import pl.onegeekypal.homepilot.dashboard.DashboardCardSize
import pl.onegeekypal.homepilot.dashboard.DashboardCollectionFlow
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicSourceKind
import pl.onegeekypal.homepilot.dashboard.DashboardEntityCandidate
import pl.onegeekypal.homepilot.dashboard.DashboardFragmentType
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderAction
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderActionType
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderItemKind
import pl.onegeekypal.homepilot.dashboard.DashboardHeadingSize
import pl.onegeekypal.homepilot.dashboard.DashboardLayoutFlow
import pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind
import pl.onegeekypal.homepilot.dashboard.DashboardRoomDesign
import pl.onegeekypal.homepilot.dashboard.DashboardSummary
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass
import pl.onegeekypal.homepilot.dashboard.dashboardWindowClassForWidth
import pl.onegeekypal.homepilot.dashboard.maxItemsAcross
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

private fun DashboardContainerUiState.deleteDraftMessage(): String =
    when (blockType) {
        DashboardBlockType.BlockGroup ->
            "This removes the section, its ${children.size} child blocks, and ${children.sumOf {
                it.cards.size
            }} cards from draft."
        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        DashboardBlockType.CollapsibleHeaderSection,
        -> {
            val nestedCards = children.sumOf { child -> child.cards.size + child.children.sumOf { it.cards.size } }
            "This removes the section, its ${children.size} child blocks, and $nestedCards cards from draft."
        }
        else -> "This removes block and ${cards.size} card${if (cards.size == 1) "" else "s"} from draft."
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    navigation: DashboardNavigationState,
    onSelectDashboard: (String) -> Unit,
    connectionState: ConnectionState,
    onReconnect: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val editorState by viewModel.editorState.collectAsState()
    val scope = rememberCoroutineScope()
    var addTargetId by remember { mutableStateOf<String?>(null) }
    var editContainerId by remember { mutableStateOf<String?>(null) }
    var selectedBlockId by remember { mutableStateOf<String?>(null) }
    var cardEditorId by remember { mutableStateOf<String?>(null) }
    var cardEditorContainerId by remember { mutableStateOf<String?>(null) }
    var showCreateContainer by remember { mutableStateOf(false) }
    var showCreateDynamicBlock by remember { mutableStateOf(false) }
    var createParentSectionId by remember { mutableStateOf<String?>(null) }
    var deleteContainer by remember { mutableStateOf<DashboardContainerUiState?>(null) }
    var previousWindowClass by remember { mutableStateOf<DashboardWindowClass?>(null) }
    LaunchedEffect(navigation.addContentRequest) {
        if (navigation.addContentRequest > 0 && uiState.isEditing) showCreateContainer = true
    }
    LaunchedEffect(navigation.inspectorRequest) {
        if (navigation.inspectorRequest > 0 && uiState.isEditing) editContainerId = selectedBlockId
    }
    val returnBuffer = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(uiState.activeDashboardId) {
        navigation.listState.scrollToItem(0)
        navigation.showFallback = false
    }
    LaunchedEffect(uiState.isEditing, uiState.isLoading, returnBuffer) {
        if (uiState.isEditing || uiState.isLoading) {
            navigation.showFallback = false
            navigation.menuExpanded = false
        } else {
            snapshotFlow {
                val layout = navigation.listState.layoutInfo
                val row = layout.visibleItemsInfo.firstOrNull { it.key == "dashboard-navigation" }
                when {
                    row != null -> (row.offset - layout.viewportStartOffset).toFloat()
                    layout.totalItemsCount > 0 -> -1f
                    else -> returnBuffer
                }
            }.collect { top -> navigation.updateChipTop(top, returnBuffer) }
        }
    }
    val failedAction = uiState.cards.firstOrNull { it.actionStatus == CardActionStatus.Failed }

    BackHandler(enabled = uiState.isEditing) {
        if (!uiState.isSaving) {
            if (uiState.hasDraftChanges) navigation.confirmDiscard = true else viewModel.cancelEditing()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowClass = dashboardWindowClassForWidth(maxWidth.value.toDouble())
        LaunchedEffect(windowClass, uiState.isEditing) {
            if (uiState.isEditing) {
                when {
                    previousWindowClass == DashboardWindowClass.Narrow &&
                        windowClass != DashboardWindowClass.Narrow -> editContainerId = null
                    previousWindowClass != null &&
                        previousWindowClass != DashboardWindowClass.Narrow &&
                        windowClass == DashboardWindowClass.Narrow -> {
                        selectedBlockId = null
                        editContainerId = null
                    }
                }
                previousWindowClass = windowClass
            } else {
                previousWindowClass = null
            }
        }
        LaunchedEffect(windowClass, selectedBlockId, uiState.isEditing) {
            navigation.editorNarrow = windowClass == DashboardWindowClass.Narrow
            navigation.editorWindowClass = windowClass
            navigation.selectedEditorBlockId = selectedBlockId
        }
        when {
            uiState.isLoading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            uiState.isEditing ->
                DashboardStudio(
                    rootContainers = uiState.rootContainers,
                    allContainers = uiState.allContainers,
                    windowClass = windowClass,
                    saving = uiState.isSaving,
                    selectedContainerId = selectedBlockId,
                    viewModel = viewModel,
                    candidates = editorState.candidates,
                    onSelect = {
                        selectedBlockId = it
                        if (windowClass == DashboardWindowClass.Narrow) editContainerId = it
                    },
                    onEdit = { editContainerId = it },
                    onOpenCard = { containerId, cardId ->
                        cardEditorContainerId = containerId
                        cardEditorId = cardId
                    },
                    onAddRoot = { showCreateContainer = true },
                    onAddSectionBlock = { sectionId ->
                        createParentSectionId = sectionId
                        showCreateContainer = true
                    },
                    onAddCards = { addTargetId = it },
                    onDelete = { id ->
                        deleteContainer = uiState.allContainers.firstOrNull { it.id == id }
                    },
                )
            else ->
                LazyColumn(
                    modifier =
                        Modifier
                            .widthIn(
                                max = DashboardDesign.maxCanvasWidth,
                            ).fillMaxSize()
                            .align(Alignment.TopCenter),
                    state = navigation.listState,
                    contentPadding =
                        PaddingValues(
                            horizontal = DashboardDesign.spaceM,
                            vertical = DashboardDesign.spaceL,
                        ),
                    verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceXl),
                ) {
                    item(key = "dashboard-navigation") {
                        DashboardNavigationRow(
                            dashboards = uiState.dashboards,
                            activeDashboardId = uiState.activeDashboardId,
                            onSelect = onSelectDashboard,
                            onManage = { navigation.openManager(create = false) },
                        )
                    }
                    uiState.globalError?.let { error ->
                        item(key = "dashboard-error") {
                            Text(
                                error,
                                color = MaterialTheme.colorScheme.error,
                                modifier =
                                    Modifier
                                        .semantics { contentDescription = "dashboardError" },
                            )
                            if (uiState.canRetryInitialization) {
                                TextButton(onClick = viewModel::retryDashboardInitialization) { Text("Retry") }
                            }
                        }
                    }
                    editorState.sessionNotice?.let { notice ->
                        item(key = "dashboard-session-notice") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(notice, modifier = Modifier.weight(1f))
                                TextButton(onClick = viewModel::dismissSessionNotice) { Text("Dismiss") }
                            }
                        }
                    }
                    editorState.error?.takeIf { it != uiState.globalError }?.let { error ->
                        item(key = "dashboard-edit-error") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    error,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = viewModel::dismissEditingError) { Text("Dismiss") }
                            }
                        }
                    }
                    if (uiState.blocks.isEmpty()) {
                        item(key = "dashboard-empty") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Build your dashboard", style = MaterialTheme.typography.titleLarge)
                                Text("Choose a ready-made dashboard or build your own in the editor.")
                                Button(
                                    onClick = { navigation.openManager(create = true) },
                                ) { Text("Choose a template") }
                                OutlinedButton(onClick = {
                                    viewModel.beginEditing()
                                }) { Text("Edit dashboard") }
                            }
                        }
                    }
                    items(uiState.blocks, key = DashboardBlockUiState::id) { block ->
                        val dismissState = rememberSwipeToDismissBoxState()
                        LaunchedEffect(dismissState.currentValue) {
                            if (uiState.isEditing && dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                                deleteContainer = block.container
                                dismissState.reset()
                            }
                        }
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = uiState.isEditing && !uiState.isSaving,
                            backgroundContent = {
                                Row(
                                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) { Icon(Icons.Default.Delete, "Delete block") }
                            },
                        ) {
                            DashboardPageBlock(
                                block = block,
                                windowClass = windowClass,
                                editing = uiState.isEditing,
                                selected = selectedBlockId == block.id,
                                saving = uiState.isSaving,
                                scopeMismatchIds = editorState.scopeMismatchItemIds.toSet(),
                                allContainers = uiState.allContainers,
                                viewModel = viewModel,
                                onAddCard = { addTargetId = it },
                                onSelect = {
                                    selectedBlockId = block.id
                                    editContainerId = block.id
                                },
                                onMoveUp = {
                                    val index = uiState.blocks.indexOfFirst { it.id == block.id }
                                    if (index > 0) viewModel.moveBlock(block.id, uiState.blocks[index - 1].id)
                                },
                                onMoveDown = {
                                    val index = uiState.blocks.indexOfFirst { it.id == block.id }
                                    if (index in 0 until uiState.blocks.lastIndex) {
                                        viewModel.moveBlock(block.id, uiState.blocks.getOrNull(index + 2)?.id)
                                    }
                                },
                                onEditContainer = { editContainerId = it },
                                onDeleteContainer = { id ->
                                    deleteContainer = uiState.allContainers.firstOrNull { it.id == id }
                                },
                                onAddSectionBlock = { sectionId ->
                                    createParentSectionId = sectionId
                                    showCreateContainer = true
                                },
                            )
                        }
                    }
                    if (uiState.isEditing) {
                        item(key = "add-container") {
                            OutlinedButton(
                                onClick = { showCreateContainer = true },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Add, null)
                                Text("Add block")
                            }
                        }
                    }
                    item(key = "dashboard-bottom-space") { Spacer(Modifier.height(24.dp)) }
                }
        }
        AnimatedVisibility(
            visible =
                !uiState.isLoading &&
                    !uiState.isEditing &&
                    connectionState !is ConnectionState.Connected,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = DashboardDesign.maxCanvasWidth)
                    .padding(
                        horizontal = DashboardDesign.spaceM,
                        vertical = DashboardDesign.spaceL,
                    ),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            DashboardConnectionBanner(connectionState, onReconnect)
        }
        if (uiState.isSaving) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDrag = { change, _ -> change.consume() },
                        )
                    },
            )
        }
    }

    failedAction?.let { card ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissActionError(card.itemId) },
            title = { Text("Could not complete action") },
            text = { Text(card.actionError ?: "Action failed") },
            confirmButton = {
                TextButton(
                    enabled = uiState.isConnected,
                    onClick = { viewModel.retryAction(card.itemId) },
                ) { Text("Retry") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissActionError(card.itemId) }) { Text("OK") }
            },
        )
    }
    addTargetId?.let { containerId ->
        DashboardCardCatalogSheet(containerId, viewModel, onAdded = { id ->
            addTargetId = null
            editContainerId = null
            cardEditorContainerId = containerId
            cardEditorId = id
        }, onDismiss = { addTargetId = null })
    }
    editContainerId?.let { id ->
        uiState.allContainers.firstOrNull { it.id == id }?.let { container ->
            ContainerEditorSheet(
                container = container,
                allContainers = uiState.allContainers,
                candidates = editorState.candidates,
                viewModel = viewModel,
                onOpenChild = { editContainerId = it },
                onDuplicate = { id -> scope.launch { viewModel.duplicateContainerLayout(id) } },
                onDelete = { id -> deleteContainer = uiState.allContainers.firstOrNull { it.id == id } },
                onAddCards = { addTargetId = it },
                onOpenCard = { card ->
                    cardEditorId = card.itemId
                    cardEditorContainerId = container.id
                    editContainerId = null
                },
                onDismiss = { editContainerId = null },
                windowClass = navigation.editorWindowClass,
            )
        }
    }
    cardEditorId?.let { itemId ->
        val cardContainer =
            uiState.allContainers.firstOrNull { container ->
                container.cards.any { it.itemId == itemId }
            }
        val card = cardContainer?.cards?.firstOrNull { it.itemId == itemId }
        if (card != null) {
            DashboardCardEditorSheet(
                card = card,
                container = cardContainer,
                allContainers = uiState.allContainers,
                viewModel = viewModel,
                onDismiss = {
                    cardEditorId = null
                    editContainerId = cardEditorContainerId
                    cardEditorContainerId = null
                },
            )
        }
    }
    if (showCreateContainer) {
        CreateContainerSheet(
            allowedTypes =
                DashboardBlockType.entries.filterNot {
                    it == DashboardBlockType.BlockGroup || it == DashboardBlockType.CollapsibleHeaderSection
                },
            onCreate = { type ->
                scope.launch {
                    val parentSectionId = createParentSectionId
                    val id =
                        if (parentSectionId != null) {
                            viewModel.createSectionBlock(parentSectionId, type)
                        } else {
                            viewModel.createDashboardBlock(type)
                        }
                    if (id != null) {
                        createParentSectionId = null
                        editContainerId = id
                        showCreateContainer = false
                    }
                }
            },
            onDismiss = {
                showCreateContainer = false
                createParentSectionId = null
            },
            onCreateDynamic = {
                showCreateContainer = false
                showCreateDynamicBlock = true
            },
            onCreateOverview =
                if (createParentSectionId == null) {
                    { kind ->
                        scope.launch {
                            val id = viewModel.createOverviewSection(kind)
                            showCreateContainer = false
                            editContainerId = id
                        }
                    }
                } else {
                    null
                },
        )
    }
    if (showCreateDynamicBlock) {
        DynamicBlockCreateSheet(
            viewModel = viewModel,
            onAdded = { id ->
                showCreateDynamicBlock = false
                showCreateContainer = false
                editContainerId = id
            },
            onDismiss = { showCreateDynamicBlock = false },
        )
    }
    deleteContainer?.let { container ->
        AlertDialog(
            onDismissRequest = { deleteContainer = null },
            title = { Text("Remove ${container.title ?: container.layoutPreset.displayName}?") },
            text = {
                Text(container.deleteDraftMessage())
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { viewModel.deleteContainer(container.id) }
                    deleteContainer = null
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteContainer = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun DashboardConnectionBanner(
    connectionState: ConnectionState,
    onReconnect: () -> Unit,
) {
    if (connectionState is ConnectionState.Connected) return
    val offline = connectionState is ConnectionState.Disconnected || connectionState is ConnectionState.Error
    Card(
        modifier = Modifier.fillMaxWidth().semantics { testTag = "dashboardConnectionBanner" },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(DashboardDesign.spaceM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
        ) {
            if (offline) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            } else {
                CircularProgressIndicator(Modifier.width(20.dp), strokeWidth = 2.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    when (connectionState) {
                        is ConnectionState.Connecting -> "Connecting to Home Assistant…"
                        is ConnectionState.DataLoading -> "Connected — syncing data…"
                        else -> "Offline"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (offline) {
                    Text(
                        "Showing saved dashboard. Controls unavailable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (offline) {
                OutlinedButton(
                    onClick = onReconnect,
                    modifier = Modifier.semantics { testTag = "dashboardReconnect" },
                ) {
                    Text("Retry now")
                }
            }
        }
    }
}

@Composable
private fun DashboardStudio(
    rootContainers: List<DashboardContainerUiState>,
    allContainers: List<DashboardContainerUiState>,
    windowClass: DashboardWindowClass,
    saving: Boolean,
    selectedContainerId: String?,
    viewModel: DashboardViewModel,
    candidates: List<DashboardEntityCandidate>,
    onSelect: (String) -> Unit,
    onEdit: (String) -> Unit,
    onOpenCard: (String, String) -> Unit,
    onAddRoot: () -> Unit,
    onAddSectionBlock: (String) -> Unit,
    onAddCards: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val selectedContainer = allContainers.firstOrNull { it.id == selectedContainerId }
    if (windowClass == DashboardWindowClass.Narrow) {
        Column(Modifier.fillMaxSize()) {
            DashboardStudioTree(
                containers = rootContainers,
                allContainers = allContainers,
                saving = saving,
                selectedContainerId = selectedContainerId,
                viewModel = viewModel,
                onSelect = onSelect,
                onEdit = onEdit,
                onOpenCard = onOpenCard,
                onAddSectionBlock = onAddSectionBlock,
                onDelete = onDelete,
                onAddRoot = onAddRoot,
                modifier = Modifier.weight(1f),
            )
            selectedContainer?.let { container ->
                DashboardStudioCardShelf(
                    container = container,
                    saving = saving,
                    onOpenCard = { onOpenCard(container.id, it) },
                )
            }
        }
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Row(Modifier.widthIn(max = DashboardDesign.maxCanvasWidth).fillMaxSize()) {
                DashboardStudioTree(
                    containers = rootContainers,
                    allContainers = allContainers,
                    saving = saving,
                    selectedContainerId = selectedContainerId,
                    viewModel = viewModel,
                    onSelect = onSelect,
                    onEdit = onEdit,
                    onOpenCard = onOpenCard,
                    onAddSectionBlock = onAddSectionBlock,
                    onDelete = onDelete,
                    onAddRoot = onAddRoot,
                    modifier =
                        Modifier
                            .weight(
                                if (windowClass ==
                                    DashboardWindowClass.Wide
                                ) {
                                    0.58f
                                } else {
                                    0.52f
                                },
                            ).fillMaxHeight(),
                )
                if (selectedContainer != null) {
                    ContainerEditorSheet(
                        container = selectedContainer,
                        allContainers = allContainers,
                        candidates = candidates,
                        viewModel = viewModel,
                        onOpenChild = onSelect,
                        onDuplicate = { scopeId ->
                            if (!saving) scope.launch { viewModel.duplicateContainerLayout(scopeId) }
                        },
                        onDelete = onDelete,
                        onAddCards = onAddCards,
                        onOpenCard = { onOpenCard(selectedContainer.id, it.itemId) },
                        onDismiss = {},
                        embedded = true,
                        windowClass = windowClass,
                        modifier =
                            Modifier
                                .width(
                                    if (windowClass ==
                                        DashboardWindowClass.Wide
                                    ) {
                                        DashboardDesign.wideInspectorWidth
                                    } else {
                                        DashboardDesign.regularInspectorWidth
                                    },
                                ).fillMaxHeight(),
                    )
                } else {
                    Box(
                        Modifier
                            .width(
                                if (windowClass ==
                                    DashboardWindowClass.Wide
                                ) {
                                    DashboardDesign.wideInspectorWidth
                                } else {
                                    DashboardDesign.regularInspectorWidth
                                },
                            ).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) { Text("Select a block") }
                }
            }
        }
    }
}

@Composable
private fun DashboardStudioCardShelf(
    container: DashboardContainerUiState,
    saving: Boolean,
    onOpenCard: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Cards — ${container.title ?: container.blockType.displayName()}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        if (container.cards.isEmpty()) {
            Text(
                "No cards in this block",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(container.cards, key = DashboardCard::itemId) { card ->
                    FilledTonalButton(
                        enabled = !saving,
                        onClick = { onOpenCard(card.itemId) },
                        modifier = Modifier.semantics { contentDescription = "dashboardStudioCard_${card.itemId}" },
                    ) { Text(card.title, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun DashboardStudioTree(
    containers: List<DashboardContainerUiState>,
    allContainers: List<DashboardContainerUiState>,
    saving: Boolean,
    selectedContainerId: String?,
    viewModel: DashboardViewModel,
    onSelect: (String) -> Unit,
    onEdit: (String) -> Unit,
    onOpenCard: (String, String) -> Unit,
    onAddSectionBlock: (String) -> Unit,
    onDelete: (String) -> Unit,
    onAddRoot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.semantics { contentDescription = "dashboardStudioCanvas" },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            Text(
                "Arrange dashboard",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 4.dp),
            )
        }
        item {
            DashboardStudioTreeBranch(
                containers = containers,
                parentId = null,
                depth = 0,
                allContainers = allContainers,
                saving = saving,
                selectedContainerId = selectedContainerId,
                viewModel = viewModel,
                onSelect = onSelect,
                onEdit = onEdit,
                onOpenCard = onOpenCard,
                onAddSectionBlock = onAddSectionBlock,
                onDelete = onDelete,
            )
        }
        item {
            OutlinedButton(
                enabled = !saving,
                onClick = onAddRoot,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                Icon(Icons.Default.Add, null)
                Text("Add Content")
            }
        }
    }
}

@Composable
private fun DashboardStudioTreeBranch(
    containers: List<DashboardContainerUiState>,
    parentId: String?,
    depth: Int,
    allContainers: List<DashboardContainerUiState>,
    saving: Boolean,
    selectedContainerId: String?,
    viewModel: DashboardViewModel,
    onSelect: (String) -> Unit,
    onEdit: (String) -> Unit,
    onOpenCard: (String, String) -> Unit,
    onAddSectionBlock: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val moveThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
    containers.sortedBy { it.rank }.forEachIndexed { index, container ->
        var menuExpanded by remember(container.id) { mutableStateOf(false) }
        var dragOffset by remember(container.id) { mutableFloatStateOf(0f) }
        val siblings = containers.sortedBy { it.rank }
        val targetParents = compatibleParentTargets(container, allContainers)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = (depth * 18).dp, end = 8.dp)
                    .graphicsLayer {
                        translationY = dragOffset.coerceIn(-moveThresholdPx, moveThresholdPx)
                        scaleX = if (dragOffset != 0f) 1.02f else 1f
                        scaleY = if (dragOffset != 0f) 1.02f else 1f
                    }.background(
                        if (selectedContainerId == container.id) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        },
                        RoundedCornerShape(12.dp),
                    ).clickable(enabled = !saving) { onSelect(container.id) }
                    .semantics {
                        contentDescription = "dashboardStudioBlock_${container.id}"
                        customActions =
                            listOf(
                                CustomAccessibilityAction("Move Earlier") {
                                    if (index <= 0) {
                                        false
                                    } else {
                                        scope.launch {
                                            viewModel.moveBlockToParent(container.id, parentId, siblings[index - 1].id)
                                        }
                                        true
                                    }
                                },
                                CustomAccessibilityAction("Move Later") {
                                    if (index >= siblings.lastIndex) {
                                        false
                                    } else {
                                        scope.launch {
                                            viewModel.moveBlockToParent(
                                                container.id,
                                                parentId,
                                                siblings.getOrNull(index + 2)?.id,
                                            )
                                        }
                                        true
                                    }
                                },
                            )
                    },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.DragHandle,
                "Reorder ${container.title ?: container.blockType.displayName()}",
                modifier =
                    Modifier
                        .padding(8.dp)
                        .pointerInput(container.id, siblings.map { it.id }, saving) {
                            if (saving) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDragCancel = { dragOffset = 0f },
                                onDragEnd = {
                                    when {
                                        dragOffset < -moveThresholdPx && index > 0 ->
                                            scope.launch {
                                                viewModel.moveBlockToParent(
                                                    container.id,
                                                    parentId,
                                                    siblings[index - 1].id,
                                                )
                                            }
                                        dragOffset > moveThresholdPx && index < siblings.lastIndex ->
                                            scope.launch {
                                                viewModel.moveBlockToParent(
                                                    container.id,
                                                    parentId,
                                                    siblings.getOrNull(index + 2)?.id,
                                                )
                                            }
                                    }
                                    dragOffset = 0f
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                },
                            )
                        },
            )
            Column(Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 10.dp)) {
                Text(container.title ?: container.blockType.displayName(), style = MaterialTheme.typography.titleSmall)
                Text(
                    "${container.blockType.displayName()} · ${container.cards.size} cards",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Box {
                IconButton(enabled = !saving, onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, "Actions for ${container.title ?: container.blockType.displayName()}")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit(container.id)
                        },
                    )
                    if (index > 0) {
                        DropdownMenuItem(
                            text = { Text("Move earlier") },
                            onClick = {
                                menuExpanded = false
                                scope.launch {
                                    viewModel.moveBlockToParent(
                                        container.id,
                                        parentId,
                                        siblings[index - 1].id,
                                    )
                                }
                            },
                        )
                    }
                    if (index < siblings.lastIndex) {
                        DropdownMenuItem(
                            text = { Text("Move later") },
                            onClick = {
                                menuExpanded = false
                                scope.launch {
                                    viewModel.moveBlockToParent(
                                        container.id,
                                        parentId,
                                        siblings.getOrNull(index + 2)?.id,
                                    )
                                }
                            },
                        )
                    }
                    if (parentId != null) {
                        DropdownMenuItem(
                            text = { Text("Move to dashboard") },
                            onClick = {
                                menuExpanded = false
                                scope.launch { viewModel.moveBlockToParent(container.id, null, null) }
                            },
                        )
                    }
                    targetParents.forEach { target ->
                        DropdownMenuItem(
                            text = { Text("Move into ${target.title ?: target.blockType.displayName()}") },
                            onClick = {
                                menuExpanded = false
                                scope.launch { viewModel.moveBlockToParent(container.id, target.id, null) }
                            },
                        )
                    }
                    if (container.blockType.isSection) {
                        DropdownMenuItem(
                            text = { Text("Add child block") },
                            leadingIcon = { Icon(Icons.Default.Add, null) },
                            onClick = {
                                menuExpanded = false
                                onAddSectionBlock(container.id)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = {
                            menuExpanded = false
                            onDelete(container.id)
                        },
                    )
                }
            }
        }
        if (container.children.isNotEmpty()) {
            DashboardStudioTreeBranch(
                containers = container.children,
                parentId = container.id,
                depth = depth + 1,
                allContainers = allContainers,
                saving = saving,
                selectedContainerId = selectedContainerId,
                viewModel = viewModel,
                onSelect = onSelect,
                onEdit = onEdit,
                onOpenCard = onOpenCard,
                onAddSectionBlock = onAddSectionBlock,
                onDelete = onDelete,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("DEPRECATION")
fun DashboardTopBar(
    viewModel: DashboardViewModel,
    navigation: DashboardNavigationState,
    onSelectDashboard: (String) -> Unit,
    profileAction: @Composable () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val editorState by viewModel.editorState.collectAsState()
    val scope = rememberCoroutineScope()
    val hostView = LocalView.current
    TopAppBar(
        title = {
            if (uiState.isEditing) {
                Text("Edit Dashboard")
            } else {
                DashboardPickerMenu(
                    navigation = navigation,
                    dashboards = uiState.dashboards,
                    activeDashboardId = uiState.activeDashboardId,
                    activeDashboardName = uiState.activeDashboardName,
                    enabled = !uiState.isSaving && !uiState.isLoading,
                    onSelect = onSelectDashboard,
                )
            }
        },
        navigationIcon = {
            if (uiState.isEditing) {
                TextButton(enabled = !uiState.isSaving, onClick = {
                    if (uiState.hasDraftChanges) {
                        navigation.confirmDiscard = true
                    } else {
                        viewModel.cancelEditing()
                        hostView.announceForAccessibility("Dashboard editing cancelled")
                    }
                }) { Text("Cancel") }
            }
        },
        actions = {
            if (uiState.isEditing) {
                IconButton(
                    enabled = uiState.canUndo && !uiState.isSaving,
                    onClick = {
                        viewModel.undoEditingChange()
                        hostView.announceForAccessibility("Dashboard change undone")
                    },
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, "Undo dashboard change")
                }
                IconButton(
                    enabled = !uiState.isSaving,
                    onClick = { navigation.addContentRequest += 1 },
                ) { Icon(Icons.Default.Add, "Add Content") }
                if (navigation.editorNarrow) {
                    IconButton(
                        enabled = navigation.selectedEditorBlockId != null && !uiState.isSaving,
                        onClick = { navigation.inspectorRequest += 1 },
                    ) { Icon(Icons.Default.Tune, "Inspector") }
                }
                TextButton(
                    enabled = !uiState.isSaving,
                    onClick = {
                        scope.launch {
                            val saved = viewModel.saveEditing()
                            hostView.announceForAccessibility(
                                if (saved) "Dashboard saved" else "Dashboard could not be saved",
                            )
                        }
                    },
                ) {
                    Text(if (uiState.isSaving) "Saving…" else "Done")
                }
            } else {
                TextButton(
                    onClick = {
                        viewModel.beginEditing()
                        hostView.announceForAccessibility("Dashboard editing started")
                    },
                    modifier = Modifier.semantics { contentDescription = "dashboardEditToggle" },
                ) { Text("Edit") }
                profileAction()
            }
        },
    )
    if (navigation.showManage && !uiState.isEditing) {
        DashboardManagerSheet(
            dashboards = uiState.dashboards,
            viewModel = viewModel,
            focusNewDashboardName = navigation.focusNewDashboard,
            onDismiss = { navigation.showManage = false },
        )
    }
    if (navigation.confirmDiscard) {
        AlertDialog(
            onDismissRequest = { navigation.confirmDiscard = false },
            title = { Text("Discard dashboard changes?") },
            text = { Text("Unsaved layout changes will be lost.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cancelEditing()
                    hostView.announceForAccessibility("Dashboard changes discarded")
                    navigation.confirmDiscard = false
                }) { Text("Discard Changes", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { navigation.confirmDiscard = false }) { Text("Keep Editing") }
            },
        )
    }
    if (uiState.isEditing && editorState.saveError != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSaveError,
            title = { Text("Fix dashboard before saving") },
            text = { Text(editorState.saveError ?: "Dashboard save failed") },
            confirmButton = {
                TextButton(onClick = viewModel::dismissSaveError) { Text("Cancel") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.cancelEditing()
                    hostView.announceForAccessibility("Dashboard changes discarded")
                }) { Text("Discard Changes", color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardPageBlock(
    block: DashboardBlockUiState,
    windowClass: DashboardWindowClass,
    editing: Boolean,
    selected: Boolean,
    saving: Boolean,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: (String) -> Unit,
    onSelect: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEditContainer: (String) -> Unit,
    onDeleteContainer: (String) -> Unit,
    onAddSectionBlock: (String) -> Unit,
) {
    var dragOffset by remember(block.id) { mutableFloatStateOf(0f) }
    var menuExpanded by remember(block.id) { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = editing, onClick = onSelect)
                .semantics { contentDescription = "dashboardBlock_${block.id}" },
        border =
            if (selected) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else if (editing) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .45f))
            } else {
                null
            },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(if (editing) 18.dp else 0.dp),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (editing) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
            ),
    ) {
        if (editing) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    block.typeLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                )
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Text(
                        "Selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Icon(
                    Icons.Default.DragHandle,
                    "Reorder ${block.typeLabel}",
                    modifier =
                        Modifier
                            .padding(12.dp)
                            .pointerInput(block.id, saving) {
                                if (saving) return@pointerInput
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                    onDragEnd = { dragOffset = 0f },
                                    onDragCancel = { dragOffset = 0f },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragOffset += amount.y
                                        if (dragOffset > 36f) {
                                            onMoveDown()
                                            dragOffset = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else if (dragOffset < -36f) {
                                            onMoveUp()
                                            dragOffset = 0f
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                )
                            },
                )
                Box {
                    IconButton(enabled = !saving, onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, "Actions for ${block.container?.title ?: block.typeLabel}")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Default.Edit, null) },
                            onClick = {
                                menuExpanded = false
                                onEditContainer(block.id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Duplicate Layout") },
                            onClick = {
                                menuExpanded = false
                                scope.launch { viewModel.duplicateContainerLayout(block.id) }
                            },
                        )
                        if (!block.blockType.isSection) {
                            allContainers
                                .filter { it.blockType.isSection }
                                .forEach { section ->
                                    DropdownMenuItem(
                                        text = { Text("Move into ${section.title ?: "Section"}") },
                                        onClick = {
                                            menuExpanded = false
                                            scope.launch { viewModel.moveBlockIntoSection(block.id, section.id) }
                                        },
                                    )
                                }
                        }
                        DropdownMenuItem(
                            text = { Text("Remove") },
                            leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDeleteContainer(block.id)
                            },
                        )
                    }
                }
            }
        }
        block.container?.let { container ->
            DashboardBlockContent(
                container = container,
                windowClass = windowClass,
                editing = editing,
                scopeMismatchIds = scopeMismatchIds,
                allContainers = allContainers,
                viewModel = viewModel,
                onAddCard = onAddCard,
                showEditingControls = false,
                onEditContainer = onEditContainer,
                onDeleteContainer = onDeleteContainer,
                onAddSectionBlock = onAddSectionBlock,
            )
        }
    }
}

@Composable
private fun DashboardBlockContent(
    container: DashboardContainerUiState,
    windowClass: DashboardWindowClass,
    editing: Boolean,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: (String) -> Unit,
    showEditingControls: Boolean,
    onEditContainer: (String) -> Unit = {},
    onDeleteContainer: (String) -> Unit = {},
    onAddSectionBlock: (String) -> Unit = {},
    headerLaneHeight: Dp? = null,
    onHeaderMeasured: (Int) -> Unit = {},
    onOpenRoomDetails: ((String) -> Unit)? = null,
    persistCollapse: Boolean = true,
    cardInteractionsEnabled: Boolean = true,
    generatedRoomDomain: Boolean = false,
    roomDesign: DashboardRoomDesign? = null,
) {
    when (container.blockType) {
        DashboardBlockType.Heading -> {
            DashboardBlockHeader(
                container,
                editing,
                viewModel,
                modifier = Modifier.dashboardHeaderLane(headerLaneHeight, onHeaderMeasured),
                onOpenRoomDetails = onOpenRoomDetails,
            )
        }
        DashboardBlockType.BlockGroup,
        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        DashboardBlockType.CollapsibleHeaderSection,
        -> {
            DashboardSection(
                container = container,
                windowClass = windowClass,
                editing = editing,
                scopeMismatchIds = scopeMismatchIds,
                allContainers = allContainers,
                viewModel = viewModel,
                onAddCard = onAddCard,
                onEditContainer = onEditContainer,
                onDeleteContainer = onDeleteContainer,
                onAddSectionBlock = onAddSectionBlock,
                headerLaneHeight = headerLaneHeight,
                onHeaderMeasured = onHeaderMeasured,
                onOpenRoomDetails = onOpenRoomDetails,
                persistCollapse = persistCollapse,
                cardInteractionsEnabled = cardInteractionsEnabled,
                roomDesign = roomDesign,
            )
        }
        else -> {
            DashboardContainerSection(
                container = container,
                windowClass = windowClass,
                editing = editing,
                scopeMismatchIds = scopeMismatchIds,
                allContainers = allContainers,
                viewModel = viewModel,
                onAddCard = { onAddCard(container.id) },
                showEditingControls = showEditingControls,
                headerLaneHeight = headerLaneHeight,
                onHeaderMeasured = onHeaderMeasured,
                onOpenRoomDetails = onOpenRoomDetails,
                cardInteractionsEnabled = cardInteractionsEnabled,
                persistCollapse = persistCollapse,
                generatedRoomDomain = generatedRoomDomain,
                roomDesign = roomDesign,
            )
        }
    }
}

@Composable
private fun DashboardHeaderItemChips(
    container: DashboardContainerUiState,
    editing: Boolean,
    viewModel: DashboardViewModel,
) {
    if (container.headerItems.isEmpty()) return
    val uiState by viewModel.uiState.collectAsState()
    var moreExpanded by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        container.headerItems.take(2).forEach { item ->
            when (item.kind) {
                DashboardHeaderItemKind.Status ->
                    Card(shape = RoundedCornerShape(50)) {
                        Text(
                            "${item.label ?: item.entityId}: ${item.displayState ?: "Unavailable"}",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                DashboardHeaderItemKind.Action ->
                    FilledTonalButton(
                        enabled = !editing && uiState.isConnected,
                        onClick = { viewModel.triggerHeaderItem(container.id, item.id) },
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            item.label ?: item.action?.displayName.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
            }
        }
        if (container.headerItems.size > 2) {
            Box {
                TextButton(onClick = { moreExpanded = true }) { Text("More") }
                DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                    container.headerItems.drop(2).forEach { item ->
                        when (item.kind) {
                            DashboardHeaderItemKind.Status ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            "${item.label ?: item.entityId}: ${item.displayState ?: "Unavailable"}",
                                        )
                                    },
                                    onClick = {},
                                    enabled = false,
                                )
                            DashboardHeaderItemKind.Action ->
                                DropdownMenuItem(
                                    text = { Text(item.label ?: item.action?.displayName.orEmpty()) },
                                    onClick = {
                                        moreExpanded = false
                                        viewModel.triggerHeaderItem(container.id, item.id)
                                    },
                                    enabled = !editing && uiState.isConnected,
                                )
                        }
                    }
                }
            }
        }
    }
}

private fun validHeaderActions(domain: String): List<DashboardHeaderActionType> =
    when (domain) {
        "light", "switch", "input_boolean", "fan" ->
            listOf(
                DashboardHeaderActionType.Toggle,
                DashboardHeaderActionType.TurnOn,
                DashboardHeaderActionType.TurnOff,
            )
        "cover" ->
            listOf(
                DashboardHeaderActionType.Open,
                DashboardHeaderActionType.Close,
                DashboardHeaderActionType.Stop,
            )
        "lock" -> listOf(DashboardHeaderActionType.Lock, DashboardHeaderActionType.Unlock)
        else -> emptyList()
    }

@Composable
internal fun DashboardBlockHeader(
    container: DashboardContainerUiState,
    editing: Boolean,
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false,
    onToggleCollapsed: (() -> Unit)? = null,
    onOpenRoomDetails: ((String) -> Unit)? = null,
    generatedRoomHeader: Boolean = false,
    generatedRoomDomainLabel: Boolean = false,
) {
    val title = container.title ?: if (container.blockType == DashboardBlockType.Heading) "Heading" else null
    val collapseToggle = onToggleCollapsed

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            if (generatedRoomHeader) {
                Modifier.weight(1f, fill = false).then(
                    if (collapseToggle != null && container.title != null) {
                        Modifier.clickable(enabled = !editing, onClick = collapseToggle)
                    } else {
                        Modifier
                    },
                )
            } else if (collapseToggle != null && container.title != null) {
                Modifier.weight(1f).clickable(enabled = !editing, onClick = collapseToggle)
            } else {
                Modifier.weight(1f)
            },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            title?.let {
                Text(
                    it,
                    style =
                        if (generatedRoomDomainLabel) {
                            MaterialTheme.typography.labelLarge
                        } else {
                            when (container.headingSize) {
                                DashboardHeadingSize.Small -> MaterialTheme.typography.titleMedium
                                DashboardHeadingSize.Medium -> MaterialTheme.typography.titleLarge
                                DashboardHeadingSize.Large -> MaterialTheme.typography.headlineLarge
                            }
                        },
                )
            }
            container.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (generatedRoomHeader) {
            container.roomAreaId?.let { areaId ->
                if (onOpenRoomDetails != null) {
                    TextButton(onClick = { onOpenRoomDetails(areaId) }, enabled = !editing) { Text("Details") }
                }
            }
        }
        if (collapseToggle != null && container.title != null) {
            val chevronRotation by animateFloatAsState(
                targetValue = if (collapsed) 0f else 180f,
                label = "dashboardHeaderChevronRotation",
            )
            IconButton(onClick = collapseToggle, enabled = !editing) {
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (collapsed) "Expand ${container.title}" else "Collapse ${container.title}",
                    modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
                )
            }
        }
        if (!generatedRoomHeader) {
            container.roomAreaId?.let { areaId ->
                if (onOpenRoomDetails !=
                    null
                ) {
                    TextButton(onClick = { onOpenRoomDetails(areaId) }, enabled = !editing) { Text("Details") }
                }
            }
        }
        DashboardHeaderItemChips(container, editing, viewModel)
    }
}

private fun Modifier.dashboardHeaderLane(
    minimumHeight: Dp?,
    onMeasured: (Int) -> Unit,
): Modifier =
    then(if (minimumHeight == null) Modifier else Modifier.heightIn(min = minimumHeight))
        .onGloballyPositioned { onMeasured(it.size.height) }

@Composable
internal fun DashboardSection(
    container: DashboardContainerUiState,
    windowClass: DashboardWindowClass,
    editing: Boolean,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: (String) -> Unit,
    onEditContainer: (String) -> Unit,
    onDeleteContainer: (String) -> Unit,
    onAddSectionBlock: (String) -> Unit,
    headerLaneHeight: Dp? = null,
    onHeaderMeasured: (Int) -> Unit = {},
    onOpenRoomDetails: ((String) -> Unit)? = null,
    persistCollapse: Boolean = true,
    cardInteractionsEnabled: Boolean = true,
    roomDesign: DashboardRoomDesign? = container.roomDesign,
) {
    val scope = rememberCoroutineScope()
    val dashboardState by viewModel.uiState.collectAsState()
    val slideOffset = with(LocalDensity.current) { 12.dp.roundToPx() }
    var collapsed by rememberSaveable(container.id) { mutableStateOf(false) }
    var collapseStateLoaded by rememberSaveable(container.id) { mutableStateOf(false) }
    val hasHeaderLane = container.title != null || container.headerItems.isNotEmpty() || headerLaneHeight != null
    val generatedRoom = container.roomAreaId != null && container.dynamicOwnerBlockId != null
    val effectiveRoomDesign = roomDesign ?: container.roomDesign
    LaunchedEffect(container.id, dashboardState.activeDashboardId, persistCollapse, container.isCollapsible) {
        collapseStateLoaded = false
        collapsed = if (persistCollapse && container.isCollapsible) viewModel.isBlockCollapsed(container.id) else false
        collapseStateLoaded = true
    }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(
                    if (generatedRoom && effectiveRoomDesign == DashboardRoomDesign.Panels) {
                        Modifier
                            .clip(RoundedCornerShape(DashboardDesign.cardRadius))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(16.dp)
                    } else if (generatedRoom) {
                        Modifier.padding(16.dp)
                    } else {
                        Modifier
                    },
                ).semantics { contentDescription = "dashboardCollapsibleSection_${container.id}" },
    ) {
        if ((container.title != null || container.headerItems.isNotEmpty()) &&
            (container.dynamicBlock == null || container.isCollapsible)
        ) {
            DashboardBlockHeader(
                container = container,
                editing = editing,
                viewModel = viewModel,
                collapsed = collapsed,
                onToggleCollapsed =
                    if (container.isCollapsible) {
                        {
                            collapsed = !collapsed
                            if (persistCollapse) scope.launch { viewModel.setBlockCollapsed(container.id, collapsed) }
                        }
                    } else {
                        null
                    },
                modifier = Modifier.dashboardHeaderLane(headerLaneHeight, onHeaderMeasured),
                onOpenRoomDetails = onOpenRoomDetails,
                generatedRoomHeader = generatedRoom,
            )
        } else if (headerLaneHeight != null) {
            Spacer(Modifier.height(headerLaneHeight))
        }
        if (generatedRoom && container.title != null) {
            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }

        container.dynamicBlock?.let { dynamic ->
            DashboardDynamicBlockContent(dynamic, windowClass, editing, viewModel)
            return
        }
        if (editing) {
            if (hasHeaderLane) Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                container.children.forEachIndexed { index, child ->
                    DashboardSectionOrganizerRow(
                        child = child,
                        index = index,
                        siblings = container.children,
                        sections = allContainers.filter { it.blockType.isSection },
                        saving = dashboardState.isSaving,
                        viewModel = viewModel,
                        onEdit = { onEditContainer(child.id) },
                        onDelete = { onDeleteContainer(child.id) },
                    )
                }
                OutlinedButton(
                    enabled = !dashboardState.isSaving && !container.isSectionChildCapacityReached,
                    onClick = { onAddSectionBlock(container.id) },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "dashboardSectionAddBlock_${container.id}" },
                ) {
                    Icon(
                        if (container.isSectionChildCapacityReached) Icons.Default.WarningAmber else Icons.Default.Add,
                        null,
                    )
                    Text(
                        container.sectionChildCapacity?.let { capacity ->
                            if (container.isSectionChildCapacityReached) {
                                "Full — ${container.children.size}/$capacity blocks"
                            } else {
                                "Add Block"
                            }
                        } ?: "Add Block",
                    )
                }
            }
        } else if (generatedRoom && container.children.isEmpty()) {
            AnimatedVisibility(visible = !container.isCollapsible || !collapsed) {
                Text(
                    if (container.subtitle ==
                        "No devices assigned"
                    ) {
                        "Assign devices to this room in Home Assistant."
                    } else {
                        "Select dashboard controls to show devices in this room."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        } else if (collapseStateLoaded) {
            AnimatedVisibility(
                visible = !container.isCollapsible || !collapsed,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -slideOffset }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -slideOffset }),
            ) {
                Column {
                    if (hasHeaderLane) Spacer(Modifier.height(12.dp))
                    DashboardSectionChildren(
                        container,
                        windowClass,
                        scopeMismatchIds,
                        allContainers,
                        viewModel,
                        onAddCard,
                        onOpenRoomDetails,
                        persistCollapse,
                        cardInteractionsEnabled,
                        generatedRoom,
                        effectiveRoomDesign,
                    )
                }
            }
        } else if (!container.isCollapsible || !collapsed) {
            Column {
                if (hasHeaderLane) Spacer(Modifier.height(12.dp))
                DashboardSectionChildren(
                    container,
                    windowClass,
                    scopeMismatchIds,
                    allContainers,
                    viewModel,
                    onAddCard,
                    onOpenRoomDetails,
                    persistCollapse,
                    cardInteractionsEnabled,
                    generatedRoom,
                    effectiveRoomDesign,
                )
            }
        }
    }
}

@Composable
private fun DashboardSectionChildren(
    container: DashboardContainerUiState,
    windowClass: DashboardWindowClass,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: (String) -> Unit,
    onOpenRoomDetails: ((String) -> Unit)? = null,
    persistCollapse: Boolean = true,
    cardInteractionsEnabled: Boolean = true,
    generatedRoom: Boolean = false,
    roomDesign: DashboardRoomDesign? = null,
) {
    val spec = container.responsiveLayouts.forWindow(windowClass)
    var sharedHeaderHeightPx by remember(container.id) { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val sharedHeaderHeight = with(density) { sharedHeaderHeightPx.toDp() }
    when (spec.flow) {
        ContainerFlow.List -> {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                container.children.forEach { child ->
                    DashboardBlockContent(
                        child,
                        windowClass,
                        false,
                        scopeMismatchIds,
                        allContainers,
                        viewModel,
                        onAddCard,
                        false,
                        onOpenRoomDetails = onOpenRoomDetails,
                        persistCollapse = persistCollapse,
                        cardInteractionsEnabled = cardInteractionsEnabled,
                        generatedRoomDomain = generatedRoom,
                        roomDesign = roomDesign,
                    )
                }
            }
        }
        ContainerFlow.Horizontal ->
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val blocksAcross = spec.columns.coerceAtLeast(1)
                val childWidth = (maxWidth - 12.dp * (blocksAcross - 1)) / blocksAcross
                // Measure every Section child so the row height follows the tallest block,
                // including blocks that begin outside the visible horizontal viewport.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .wrapContentHeight(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    container.children.forEach { child ->
                        Box(Modifier.width(childWidth).wrapContentHeight()) {
                            DashboardBlockContent(
                                child,
                                windowClass,
                                false,
                                scopeMismatchIds,
                                allContainers,
                                viewModel,
                                onAddCard,
                                false,
                                onOpenRoomDetails = onOpenRoomDetails,
                                persistCollapse = persistCollapse,
                                cardInteractionsEnabled = cardInteractionsEnabled,
                                headerLaneHeight = sharedHeaderHeight,
                                onHeaderMeasured = { sharedHeaderHeightPx = maxOf(sharedHeaderHeightPx, it) },
                                generatedRoomDomain = generatedRoom,
                                roomDesign = roomDesign,
                            )
                        }
                    }
                }
            }
        ContainerFlow.Wrap ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                container.children.chunked(spec.columns.coerceAtLeast(1)).forEach { rowChildren ->
                    DashboardWrappedSectionRow(
                        children = rowChildren,
                        itemsAcross = spec.columns.coerceAtLeast(1),
                        windowClass = windowClass,
                        scopeMismatchIds = scopeMismatchIds,
                        allContainers = allContainers,
                        viewModel = viewModel,
                        onAddCard = onAddCard,
                        onOpenRoomDetails = onOpenRoomDetails,
                        persistCollapse = persistCollapse,
                        cardInteractionsEnabled = cardInteractionsEnabled,
                        generatedRoom = generatedRoom,
                        roomDesign = roomDesign,
                    )
                }
            }
        ContainerFlow.Vertical, ContainerFlow.Feature -> Unit
    }
}

@Composable
private fun DashboardWrappedSectionRow(
    children: List<DashboardContainerUiState>,
    itemsAcross: Int,
    windowClass: DashboardWindowClass,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: (String) -> Unit,
    onOpenRoomDetails: ((String) -> Unit)? = null,
    persistCollapse: Boolean = true,
    cardInteractionsEnabled: Boolean = true,
    generatedRoom: Boolean = false,
    roomDesign: DashboardRoomDesign? = null,
) {
    var sharedHeaderHeightPx by remember(children.map(DashboardContainerUiState::id)) { mutableIntStateOf(0) }
    val sharedHeaderHeight = with(LocalDensity.current) { sharedHeaderHeightPx.toDp() }
    Row(
        Modifier.fillMaxWidth().wrapContentHeight(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        children.forEach { child ->
            Box(Modifier.weight(1f).wrapContentHeight()) {
                DashboardBlockContent(
                    child,
                    windowClass,
                    false,
                    scopeMismatchIds,
                    allContainers,
                    viewModel,
                    onAddCard,
                    false,
                    headerLaneHeight = sharedHeaderHeight,
                    onHeaderMeasured = { sharedHeaderHeightPx = maxOf(sharedHeaderHeightPx, it) },
                    onOpenRoomDetails = onOpenRoomDetails,
                    persistCollapse = persistCollapse,
                    cardInteractionsEnabled = cardInteractionsEnabled,
                    generatedRoomDomain = generatedRoom,
                    roomDesign = roomDesign,
                )
            }
        }
        repeat((itemsAcross - children.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun DashboardSectionOrganizerRow(
    child: DashboardContainerUiState,
    index: Int,
    siblings: List<DashboardContainerUiState>,
    sections: List<DashboardContainerUiState>,
    saving: Boolean,
    viewModel: DashboardViewModel,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember(child.id) { mutableStateOf(false) }
    var dragOffset by remember(child.id) { mutableFloatStateOf(0f) }

    fun moveEarlier(): Boolean {
        if (index <= 0 || saving) return false
        viewModel.moveBlock(child.id, siblings[index - 1].id)
        return true
    }

    fun moveLater(): Boolean {
        if (index !in 0 until siblings.lastIndex || saving) return false
        viewModel.moveBlock(child.id, siblings.getOrNull(index + 2)?.id)
        return true
    }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "dashboardSectionChild_${child.id}"
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Move block earlier") { moveEarlier() },
                            CustomAccessibilityAction("Move block later") { moveLater() },
                        )
                },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Default.DragHandle,
                "Reorder ${child.title ?: child.blockType.displayName()}",
                modifier =
                    Modifier
                        .pointerInput(child.id, siblings.map { it.id }, saving) {
                            if (saving) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDragCancel = { dragOffset = 0f },
                                onDragEnd = { dragOffset = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    if (dragOffset > 36f && moveLater()) {
                                        dragOffset = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    } else if (dragOffset < -36f && moveEarlier()) {
                                        dragOffset = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                            )
                        }.padding(12.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(child.title ?: child.blockType.displayName(), style = MaterialTheme.typography.titleSmall)
                Text(
                    "${child.blockType.displayName()} • ${child.cards.size} " +
                        "card${if (child.cards.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (child.hasBlockingWarning) {
                DashboardBlockingWarningIcon(child.id)
            }
            Box {
                IconButton(enabled = !saving, onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, "Actions for ${child.title ?: child.blockType.displayName()}")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Move Earlier") },
                        enabled = index > 0,
                        leadingIcon = { Icon(Icons.Default.ArrowUpward, null) },
                        onClick = {
                            menuExpanded = false
                            moveEarlier()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Move Later") },
                        enabled = index < siblings.lastIndex,
                        leadingIcon = { Icon(Icons.Default.ArrowDownward, null) },
                        onClick = {
                            menuExpanded = false
                            moveLater()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate Layout") },
                        onClick = {
                            menuExpanded = false
                            scope.launch { viewModel.duplicateContainerLayout(child.id) }
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Move out to Dashboard") },
                        onClick = {
                            menuExpanded = false
                            scope.launch { viewModel.moveBlockOutOfSection(child.id) }
                        },
                    )
                    sections.filterNot { section -> section.children.any { it.id == child.id } }.forEach { section ->
                        DropdownMenuItem(
                            text = { Text("Move into ${section.title ?: "Section"}") },
                            onClick = {
                                menuExpanded = false
                                scope.launch { viewModel.moveBlockIntoSection(child.id, section.id) }
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Remove") },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardContainerSection(
    container: DashboardContainerUiState,
    windowClass: DashboardWindowClass,
    editing: Boolean,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: () -> Unit,
    showEditingControls: Boolean,
    headerLaneHeight: Dp? = null,
    onHeaderMeasured: (Int) -> Unit = {},
    onOpenRoomDetails: ((String) -> Unit)? = null,
    cardInteractionsEnabled: Boolean = true,
    persistCollapse: Boolean = true,
    generatedRoomDomain: Boolean = false,
    roomDesign: DashboardRoomDesign? = container.roomDesign,
) {
    val spec = container.responsiveLayouts.forWindow(windowClass)
    val effectiveRoomDesign = roomDesign ?: container.roomDesign
    val generatedRoomContentMaxWidth =
        400.dp * spec.columns.coerceAtLeast(1) + 12.dp * (spec.columns.coerceAtLeast(1) - 1)
    val scope = rememberCoroutineScope()
    val dashboardState by viewModel.uiState.collectAsState()
    val slideOffset = with(LocalDensity.current) { 12.dp.roundToPx() }
    var collapsed by rememberSaveable(container.id) { mutableStateOf(false) }
    var collapseStateLoaded by rememberSaveable(container.id) { mutableStateOf(false) }
    val hasHeaderLane = container.title != null || container.headerItems.isNotEmpty() || headerLaneHeight != null
    LaunchedEffect(container.id, dashboardState.activeDashboardId, persistCollapse) {
        collapseStateLoaded = false
        collapsed = if (persistCollapse) viewModel.isBlockCollapsed(container.id) else false
        collapseStateLoaded = true
    }
    Column(
        modifier =
            Modifier
                .then(if (generatedRoomDomain) Modifier.widthIn(max = generatedRoomContentMaxWidth) else Modifier)
                .fillMaxWidth()
                .semantics { contentDescription = "dashboardContainer_${container.id}" },
    ) {
        if ((container.title != null || container.headerItems.isNotEmpty()) &&
            (container.dynamicBlock == null || container.isCollapsible)
        ) {
            DashboardBlockHeader(
                container = container,
                editing = editing,
                viewModel = viewModel,
                collapsed = collapsed,
                onToggleCollapsed =
                    if (container.isCollapsible) {
                        {
                            collapsed = !collapsed
                            if (persistCollapse) scope.launch { viewModel.setBlockCollapsed(container.id, collapsed) }
                        }
                    } else {
                        null
                    },
                modifier = Modifier.dashboardHeaderLane(headerLaneHeight, onHeaderMeasured),
                onOpenRoomDetails = onOpenRoomDetails,
                generatedRoomDomainLabel = generatedRoomDomain,
            )
        } else if (headerLaneHeight != null) {
            Spacer(Modifier.height(headerLaneHeight))
        }
        if (editing) {
            if (hasHeaderLane) Spacer(Modifier.height(10.dp))
            DashboardContainerBody(
                container = container,
                spec = spec,
                editing = true,
                scopeMismatchIds = scopeMismatchIds,
                allContainers = allContainers,
                viewModel = viewModel,
                onAddCard = onAddCard,
                showEditingControls = showEditingControls,
                interactionsEnabled = cardInteractionsEnabled,
                windowClass = windowClass,
                contentDrivenHeight = generatedRoomDomain,
                roomDesign = effectiveRoomDesign,
            )
        } else if (collapseStateLoaded) {
            AnimatedVisibility(
                visible = !container.isCollapsible || !collapsed,
                enter = fadeIn() + slideInVertically(initialOffsetY = { -slideOffset }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { -slideOffset }),
            ) {
                Column {
                    if (hasHeaderLane) Spacer(Modifier.height(10.dp))
                    DashboardContainerBody(
                        container = container,
                        spec = spec,
                        editing = false,
                        scopeMismatchIds = scopeMismatchIds,
                        allContainers = allContainers,
                        viewModel = viewModel,
                        onAddCard = onAddCard,
                        showEditingControls = showEditingControls,
                        interactionsEnabled = cardInteractionsEnabled,
                        windowClass = windowClass,
                        contentDrivenHeight = generatedRoomDomain,
                        roomDesign = effectiveRoomDesign,
                    )
                }
            }
        } else if (!container.isCollapsible || !collapsed) {
            Column {
                if (hasHeaderLane) Spacer(Modifier.height(10.dp))
                DashboardContainerBody(
                    container = container,
                    spec = spec,
                    editing = false,
                    scopeMismatchIds = scopeMismatchIds,
                    allContainers = allContainers,
                    viewModel = viewModel,
                    onAddCard = onAddCard,
                    showEditingControls = showEditingControls,
                    interactionsEnabled = cardInteractionsEnabled,
                    windowClass = windowClass,
                    contentDrivenHeight = generatedRoomDomain,
                    roomDesign = effectiveRoomDesign,
                )
            }
        }
    }
}

@Composable
internal fun DashboardContainerBody(
    container: DashboardContainerUiState,
    spec: ContainerLayoutSpec,
    editing: Boolean,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onAddCard: () -> Unit,
    showEditingControls: Boolean,
    interactionsEnabled: Boolean = true,
    windowClass: DashboardWindowClass = DashboardWindowClass.Narrow,
    contentDrivenHeight: Boolean = false,
    roomDesign: DashboardRoomDesign? = container.roomDesign,
) {
    if (container.overviewKind != null && container.overview != null) {
        DashboardOverviewContent(container, viewModel, editing, allContainers, spec.cardSize)
        return
    }
    container.dynamicBlock?.let { dynamic ->
        DashboardDynamicBlockContent(
            dynamic,
            windowClass,
            editing,
            viewModel,
            controlsEnabled = interactionsEnabled && !editing,
            showTitle = !container.isCollapsible && container.headerItems.isEmpty(),
        )
        return
    }
    if (container.cards.isEmpty()) {
        val rows = spec.reservedRows.coerceAtLeast(1)
        val emptyHeight = spec.cardSize.fixedHeight * rows + 12.dp * (rows - 1)
        Card(
            Modifier.fillMaxWidth().height(emptyHeight),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Empty container", color = MaterialTheme.colorScheme.secondary)
                if (showEditingControls) Button(onClick = onAddCard) { Text("Add cards") }
            }
        }
    } else {
        DashboardContainerCards(
            container = container,
            spec = spec,
            editing = editing,
            scopeMismatchIds = scopeMismatchIds,
            allContainers = allContainers,
            viewModel = viewModel,
            showEditingControls = showEditingControls,
            interactionsEnabled = interactionsEnabled,
            contentDrivenHeight = contentDrivenHeight,
            roomDesign = roomDesign,
        )
        if (editing && showEditingControls) TextButton(onClick = onAddCard) { Text("Add cards") }
    }
}

@Composable
private fun DashboardOverviewContent(
    container: DashboardContainerUiState,
    viewModel: DashboardViewModel,
    editing: Boolean,
    allContainers: List<DashboardContainerUiState>,
    size: DashboardCardSize,
) {
    val overview = container.overview ?: return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (overview.loading) Text("Loading home data…")
        if (overview.stale) Text("Last known data · not live", color = MaterialTheme.colorScheme.secondary)
        when (container.overviewKind) {
            pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.HomeAtAGlance -> {
                if (overview.lights.supported) {
                    Text(
                        "Lights on: ${overview.lights.count}${if (overview.lights.incomplete) " · incomplete" else ""}",
                    )
                }
                if (overview.openings.supported) {
                    Text(
                        "Open entities / configured pairs: ${overview.openings.count}${if (overview.openings.incomplete) " · incomplete" else ""}",
                    )
                }
                overview.temperatures.forEach { temperature ->
                    val display =
                        buildString {
                            append(temperature.areaName).append(": ")
                            append(temperature.value ?: temperature.unavailableReason ?: "Unavailable")
                            temperature.unit?.let { append(" $it") }
                        }
                    Text(display)
                }
            }
            pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.NeedsAttention -> {
                if (overview.alertsExcluded) Text("Some alerts excluded", color = MaterialTheme.colorScheme.error)
                if (overview.attentionIncomplete) Text("Some safety or battery data is incomplete")
                if (!overview.attentionSupported && !overview.loading) Text("No supported safety or battery data")
                overview.issues.forEach { issue -> Text("${issue.title}: ${issue.category.name}") }
                if (editing && overview.hideAttention) Text("Hidden while all included alerts are clear")
            }
            pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.Favourites -> {
                if (container.overviewFavourites.isEmpty()) Text("No favourites yet. Add them in the dashboard editor.")
                container.overviewFavourites.forEach { favourite ->
                    val card = favourite.card
                    if (card != null) {
                        DashboardCardView(
                            card,
                            size,
                            editing || !favourite.available,
                            false,
                            container.id,
                            allContainers,
                            viewModel,
                            showEditingControls = false,
                        )
                    } else {
                        Text(favourite.title)
                        if (favourite.routine) {
                            Button(
                                enabled = favourite.available && !favourite.pending && !editing,
                                onClick = { viewModel.runOverviewRoutine(favourite.identity) },
                            ) { Text(if (favourite.entityId.startsWith("scene.")) "Activate" else "Run") }
                        } else {
                            Text("Unavailable")
                        }
                    }
                    favourite.feedback?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
                    if (favourite.entityId.startsWith("script.") &&
                        favourite.feedback?.contains("requirements are unknown") == true
                    ) {
                        TextButton(onClick = viewModel::refreshOverviewScriptEligibility) { Text("Check script again") }
                    }
                }
            }
            null -> Unit
        }
    }
}

@Composable
private fun DashboardContainerCards(
    container: DashboardContainerUiState,
    spec: ContainerLayoutSpec,
    editing: Boolean,
    scopeMismatchIds: Set<String>,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    showEditingControls: Boolean,
    interactionsEnabled: Boolean,
    contentDrivenHeight: Boolean,
    roomDesign: DashboardRoomDesign?,
) {
    DashboardItemLayout(
        container.cards,
        spec,
        container.visibleRows,
        DashboardCard::itemId,
        fixedWrapRowHeight = !contentDrivenHeight,
    ) { card, modifier ->
        DashboardCardView(
            card,
            spec.cardSize,
            editing || !interactionsEnabled,
            card.itemId in scopeMismatchIds,
            container.id,
            allContainers,
            viewModel,
            modifier,
            showEditingControls,
            roomDesign,
        )
    }
}

/** Shared layout for manually added cards, generated cards, and room summaries. */
@Composable
internal fun <T> DashboardItemLayout(
    entries: List<T>,
    spec: ContainerLayoutSpec,
    visibleRows: Int,
    key: (T) -> String,
    fixedWrapRowHeight: Boolean = true,
    content: @Composable (T, Modifier) -> Unit,
) {
    when (spec.flow) {
        ContainerFlow.Horizontal ->
            BoxWithConstraints {
                val width = (maxWidth - 12.dp * (spec.columns - 1)) / spec.columns
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(entries, key = key) { entry ->
                        content(entry, Modifier.width(width))
                    }
                }
            }
        ContainerFlow.Vertical -> {
            val viewportHeight = spec.cardSize.fixedHeight * visibleRows + 12.dp * (visibleRows - 1)
            LazyColumn(
                modifier = Modifier.height(viewportHeight),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(entries, key = key) { entry ->
                    content(entry, Modifier)
                }
            }
        }
        ContainerFlow.List, ContainerFlow.Feature ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                entries.forEach { entry ->
                    androidx.compose.runtime.key(key(entry)) { content(entry, Modifier) }
                }
            }
        ContainerFlow.Wrap ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val cardRows = entries.chunked(spec.columns)
                val rowCount = maxOf(cardRows.size, spec.reservedRows)
                repeat(rowCount) { rowIndex ->
                    val rowCards = cardRows.getOrElse(rowIndex) { emptyList() }
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().then(
                                if (fixedWrapRowHeight) {
                                    Modifier.height(
                                        spec.cardSize.fixedHeight,
                                    )
                                } else {
                                    Modifier.wrapContentHeight()
                                },
                            ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowCards.forEach { entry ->
                            androidx.compose.runtime.key(key(entry)) { content(entry, Modifier.weight(1f)) }
                        }
                        repeat(spec.columns - rowCards.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun DashboardCardView(
    card: DashboardCard,
    size: DashboardCardSize,
    editing: Boolean,
    scopeMismatch: Boolean,
    containerId: String,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier,
    showEditingControls: Boolean = true,
    roomDesign: DashboardRoomDesign? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    val controlsState = remember(card.itemId) { mutableStateOf(false) }
    var showControls by controlsState
    var confirmUnlock by remember { mutableStateOf(false) }
    val presentation = DashboardCardPresentationPolicy.resolve(card, size)
    val primaryActionEnabled =
        !editing &&
            uiState.isConnected &&
            card.actionStatus != CardActionStatus.Pending &&
            presentation.primaryAction != null

    fun primaryAction() {
        if (!primaryActionEnabled) return
        if (presentation.primaryAction?.requiresConfirmation == true) {
            confirmUnlock = true
        } else if (presentation.primaryAction != null) {
            viewModel.primaryAction(card.itemId)
        }
    }

    val interactionModifier =
        modifier
            .semantics {
                contentDescription = "${card.semanticTitle}, ${card.semanticState}"
                testTag = "dashboardCard_${card.itemId}"
                customActions =
                    if (!editing) {
                        listOf(
                            CustomAccessibilityAction("More Controls") {
                                showControls = true
                                true
                            },
                        )
                    } else {
                        emptyList()
                    }
            }

    DashboardCardFrame(card = card, size = size, roomDesign = roomDesign, modifier = interactionModifier) {
        DashboardCardFace(
            card,
            size,
            editing,
            viewModel,
            compositeDetailsState = controlsState,
            primaryAction = ::primaryAction,
            onDetails =
                if (!editing) {
                    { showControls = true }
                } else {
                    null
                },
            roomDesign = roomDesign,
        )
        if (editing && showEditingControls) {
            Box(Modifier.align(Alignment.TopEnd)) {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Card options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    viewModel.supportedVariants(card.itemId).forEach { variant ->
                        DropdownMenuItem(text = { Text("Display: ${variant.name}") }, onClick = {
                            menu = false
                            scope.launch { viewModel.changeVariant(card.itemId, variant) }
                        })
                    }
                    allContainers.filter { it.id != containerId }.forEach { target ->
                        DropdownMenuItem(text = { Text("Move to ${target.title ?: "Untitled"}") }, onClick = {
                            menu = false
                            scope.launch { viewModel.moveItem(card.itemId, target.id, null) }
                        })
                    }
                    DropdownMenuItem(text = { Text("Move earlier") }, onClick = {
                        menu = false
                        scope.launch { viewModel.moveItemEarlier(card.itemId) }
                    })
                    DropdownMenuItem(text = { Text("Move later") }, onClick = {
                        menu = false
                        scope.launch { viewModel.moveItemLater(card.itemId) }
                    })
                    DropdownMenuItem(text = { Text("Remove") }, onClick = {
                        menu = false
                        scope.launch { viewModel.removeItem(card.itemId) }
                    })
                }
            }
        }
        if (card.actionStatus == CardActionStatus.Pending && size == DashboardCardSize.Small) {
            LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.BottomCenter))
        }
        if (editing && scopeMismatch) {
            Text(
                "Outside dashboard area",
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
    if (!editing && showControls && card.contentType == DashboardCardContentType.Entity) {
        ModalBottomSheet(onDismissRequest = { showControls = false }) {
            DashboardCardControlsSheetContent(card, viewModel)
        }
    }
    if (confirmUnlock) {
        AlertDialog(
            onDismissRequest = { confirmUnlock = false },
            title = { Text("Unlock ${card.title}?") },
            text = { Text("Unlocking changes home security state.") },
            confirmButton = {
                TextButton(enabled = primaryActionEnabled, onClick = {
                    if (primaryActionEnabled) {
                        confirmUnlock = false
                        viewModel.primaryAction(card.itemId)
                    }
                }) { Text("Unlock") }
            },
            dismissButton = { TextButton(onClick = { confirmUnlock = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateContainerSheet(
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
private fun ContainerEditorSheet(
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

@Composable
private fun DashboardOverviewEditor(
    container: DashboardContainerUiState,
    viewModel: DashboardViewModel,
) {
    val state by viewModel.uiState.collectAsState()
    val editor by viewModel.editorState.collectAsState()
    val prefs = state.overviewPreferences
    val scope = rememberCoroutineScope()
    var threshold by remember(prefs.attention.lowBatteryThresholdPercent) {
        mutableStateOf(prefs.attention.lowBatteryThresholdPercent.toString())
    }
    var pendingConfirmation by remember { mutableStateOf<(() -> Unit)?>(null) }
    var contact by remember { mutableStateOf("") }
    var cover by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (container.overviewKind) {
            pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.Favourites -> {
                Text("Favourites", style = MaterialTheme.typography.titleMedium)
                prefs.favourites.forEachIndexed { index, ref ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ref.entityId, modifier = Modifier.weight(1f))
                        TextButton(enabled = index > 0, onClick = {
                            scope.launch { viewModel.moveOverviewFavourite(ref.identity, -1) }
                        }) { Text("Up") }
                        TextButton(enabled = index < prefs.favourites.lastIndex, onClick = {
                            scope.launch { viewModel.moveOverviewFavourite(ref.identity, 1) }
                        }) { Text("Down") }
                        TextButton(
                            onClick = { scope.launch { viewModel.removeOverviewFavourite(ref.identity) } },
                        ) { Text("Remove") }
                    }
                }
                Text("Add an entity or routine", style = MaterialTheme.typography.labelLarge)
                editor.catalogCandidates
                    .filter {
                        it.domain in
                            setOf(
                                "light",
                                "switch",
                                "input_boolean",
                                "fan",
                                "cover",
                                "climate",
                                "lock",
                                "sensor",
                                "binary_sensor",
                                "scene",
                                "script",
                            )
                    }.forEach { candidate ->
                        TextButton(onClick = {
                            scope.launch { viewModel.addOverviewFavourite(candidate.entityId) }
                        }) { Text("Add ${candidate.title}") }
                    }
            }
            pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.NeedsAttention -> {
                OutlinedTextField(value = threshold, onValueChange = {
                    threshold = it
                }, label = { Text("Low battery threshold (%)") }, singleLine = true)
                TextButton(
                    enabled = threshold.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..100.0 } == true,
                    onClick = { scope.launch { viewModel.setOverviewBatteryThreshold(threshold.toDouble()) } },
                ) { Text("Set threshold") }
                pl.onegeekypal.homepilot.dashboard.DashboardAttentionCategory.entries.forEach { category ->
                    val excluded = category in prefs.attention.excludedCategories
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Exclude ${category.name}", modifier = Modifier.weight(1f))
                        Switch(
                            checked = excluded,
                            modifier =
                                Modifier.semantics {
                                    contentDescription =
                                        "Exclude ${category.name}"
                                },
                            onCheckedChange = { checked ->
                                val run = {
                                    scope.launch {
                                        viewModel.setOverviewAttentionCategoryExcluded(
                                            category,
                                            checked,
                                            true,
                                        )
                                    }
                                    Unit
                                }
                                if (checked &&
                                    category != pl.onegeekypal.homepilot.dashboard.DashboardAttentionCategory.LowBattery
                                ) {
                                    pendingConfirmation =
                                        run
                                } else {
                                    run()
                                }
                            },
                        )
                    }
                }
                Text("Exclude individual alerts", style = MaterialTheme.typography.labelLarge)
                editor.catalogCandidates
                    .filter {
                        it.deviceClass in
                            setOf("smoke", "gas", "moisture", "safety", "battery")
                    }.forEach { candidate ->
                        val excluded = prefs.attention.excludedEntities.any { it.identity == candidate.identity }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(candidate.title, modifier = Modifier.weight(1f))
                            Switch(
                                checked = excluded,
                                modifier =
                                    Modifier.semantics {
                                        contentDescription =
                                            "Exclude ${candidate.title}"
                                    },
                                onCheckedChange = { checked ->
                                    val run = {
                                        scope.launch {
                                            viewModel.setOverviewAttentionEntityExcluded(
                                                candidate.entityId,
                                                checked,
                                                true,
                                            )
                                        }
                                        Unit
                                    }
                                    if (checked) pendingConfirmation = run else run()
                                },
                            )
                        }
                    }
                prefs.attention.excludedEntities
                    .filter { ref ->
                        editor.catalogCandidates.none {
                            it.identity ==
                                ref.identity
                        }
                    }.forEach { ref ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${ref.entityId} · unavailable", modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch { viewModel.removeOverviewEntityExclusion(ref.identity, true) }
                            }) { Text("Remove exclusion") }
                        }
                    }
            }
            pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind.HomeAtAGlance -> {
                pl.onegeekypal.homepilot.dashboard.DashboardGlanceCategory.entries.forEach { category ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Exclude ${category.name}", modifier = Modifier.weight(1f))
                        Switch(
                            checked = category in prefs.glance.excludedCategories,
                            modifier =
                                Modifier.semantics {
                                    contentDescription =
                                        "Exclude ${category.name}"
                                },
                            onCheckedChange = { checked ->
                                scope.launch { viewModel.setOverviewGlanceCategoryExcluded(category, checked) }
                            },
                        )
                    }
                }
                Text("Room temperature sources", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = viewModel::refreshOverviewTemperatureUnits) { Text("Refresh temperature units") }
                editor.areas.forEach { area ->
                    Text(area.name)
                    prefs.glance.temperatureSourcesByArea[area.id]?.let { ref -> Text("Selected: ${ref.entityId}") }
                    TextButton(
                        onClick = { scope.launch { viewModel.setOverviewTemperatureSource(area.id, null) } },
                    ) { Text("Automatic") }
                    editor.catalogCandidates
                        .filter {
                            it.areaId == area.id &&
                                (it.deviceClass == "temperature" || it.domain == "climate")
                        }.forEach { candidate ->
                            TextButton(onClick = {
                                scope.launch {
                                    viewModel.setOverviewTemperatureSource(area.id, candidate.entityId)
                                }
                            }) { Text("Use ${candidate.title}") }
                        }
                }
                prefs.glance.temperatureSourcesByArea
                    .filterKeys { id ->
                        editor.areas.none { it.id == id }
                    }.forEach { (areaId, ref) ->
                        Text("$areaId: ${ref.entityId} · unavailable")
                        TextButton(onClick = {
                            scope.launch { viewModel.setOverviewTemperatureSource(areaId, null) }
                        }) { Text("Use automatic source") }
                    }
                Text("Opening pairs", style = MaterialTheme.typography.labelLarge)
                prefs.glance.openingPairs.forEach { pair ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${pair.contact.entityId} + ${pair.cover.entityId}", modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = { scope.launch { viewModel.removeOverviewOpeningPair(pair.id) } },
                        ) { Text("Remove") }
                    }
                }
                OutlinedTextField(contact, { contact = it }, label = { Text("Contact entity ID") }, singleLine = true)
                OutlinedTextField(cover, { cover = it }, label = { Text("Cover entity ID") }, singleLine = true)
                TextButton(enabled = contact.isNotBlank() && cover.isNotBlank(), onClick = {
                    scope.launch { viewModel.addOverviewOpeningPair(contact, cover) }
                }) { Text("Pair opening") }
                Text("Exclude individual readings", style = MaterialTheme.typography.labelLarge)
                editor.catalogCandidates
                    .filter {
                        it.domain in
                            setOf("light", "cover", "binary_sensor", "sensor", "climate")
                    }.forEach { candidate ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(candidate.title, modifier = Modifier.weight(1f))
                            Switch(
                                checked = prefs.glance.excludedEntities.any { it.identity == candidate.identity },
                                modifier =
                                    Modifier.semantics {
                                        contentDescription =
                                            "Exclude ${candidate.title}"
                                    },
                                onCheckedChange = { checked ->
                                    scope.launch {
                                        viewModel.setOverviewGlanceEntityExcluded(
                                            candidate.entityId,
                                            checked,
                                        )
                                    }
                                },
                            )
                        }
                    }
                prefs.glance.excludedEntities
                    .filter { ref ->
                        editor.catalogCandidates.none {
                            it.identity ==
                                ref.identity
                        }
                    }.forEach { ref ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${ref.entityId} · unavailable", modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                scope.launch { viewModel.removeOverviewEntityExclusion(ref.identity, false) }
                            }) { Text("Remove exclusion") }
                        }
                    }
            }
            null -> Unit
        }
    }
    pendingConfirmation?.let { confirm ->
        AlertDialog(
            onDismissRequest = { pendingConfirmation = null },
            title = { Text("Exclude alerts?") },
            text = {
                Text(
                    "Excluded safety alerts will not appear on this dashboard. This is not a replacement for safety alarms.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingConfirmation = null
                    confirm()
                }) { Text("Exclude alerts") }
            },
            dismissButton = { TextButton(onClick = { pendingConfirmation = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DashboardBlockingWarningIcon(blockId: String) {
    Icon(
        Icons.Default.WarningAmber,
        contentDescription = "Needs attention",
        tint = Color(0xFFFFA000),
        modifier = Modifier.semantics { testTag = "dashboardBlockWarning_$blockId" },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardCardEditorSheet(
    card: DashboardCard,
    container: DashboardContainerUiState,
    allContainers: List<DashboardContainerUiState>,
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var confirmRemove by remember { mutableStateOf(false) }
    var configuration by remember { mutableStateOf<pl.onegeekypal.homepilot.dashboard.DashboardCardDraft?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        if (configuration != null) {
            TextButton({ configuration = null }) { Text("Cancel configuration") }
            DashboardCardConfiguration(container.id, card.itemId, configuration!!, { configuration = it }, viewModel, {
                configuration =
                    null
            })
        } else {
            LazyColumn(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Text(card.title, style = MaterialTheme.typography.titleLarge) }
                item { Button({ configuration = viewModel.cardDraft(card.itemId) }) { Text("Configure Card") } }
                item {
                    Text(
                        "Card settings",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                item { Text("Display", style = MaterialTheme.typography.titleSmall) }
                items(viewModel.supportedVariants(card.itemId), key = { it.name }) { variant ->
                    OutlinedButton(
                        onClick = { scope.launch { viewModel.changeVariant(card.itemId, variant) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (variant == card.variant) "✓ ${variant.name}" else variant.name)
                    }
                }
                item { Text("Move", style = MaterialTheme.typography.titleSmall) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { scope.launch { viewModel.moveItemEarlier(card.itemId) } },
                        ) { Text("Earlier") }
                        OutlinedButton(
                            onClick = { scope.launch { viewModel.moveItemLater(card.itemId) } },
                        ) { Text("Later") }
                    }
                }
                allContainers
                    .filter {
                        it.id != container.id &&
                            it.blockType in
                            setOf(
                                DashboardBlockType.CardGrid,
                                DashboardBlockType.CardCollection,
                                DashboardBlockType.FeatureCard,
                            ) &&
                            !it.isCardCapacityReached
                    }.forEach { target ->
                        item(key = target.id) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch { viewModel.moveItem(card.itemId, target.id, null) }
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Move to ${target.title ?: target.blockType.displayName()}") }
                        }
                    }
                item {
                    TextButton(onClick = { confirmRemove = true }) {
                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                        Text("Remove card", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text("Remove ${card.title}?") },
            text = { Text("This removes the card from the unsaved dashboard draft.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { viewModel.removeItem(card.itemId) }
                    confirmRemove = false
                    onDismiss()
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun DashboardResponsiveLayoutControls(
    container: DashboardContainerUiState,
    viewModel: DashboardViewModel,
) {
    val scope = rememberCoroutineScope()
    val layout = container.responsiveLayout
    val flowOptions =
        when (container.blockType) {
            DashboardBlockType.CardGrid -> listOf(DashboardLayoutFlow.Wrap)
            DashboardBlockType.CardCollection ->
                listOf(
                    DashboardLayoutFlow.Wrap,
                    DashboardLayoutFlow.HorizontalScroll,
                    DashboardLayoutFlow.VerticalScroll,
                )
            DashboardBlockType.VerticalSection, DashboardBlockType.HorizontalSection,
            DashboardBlockType.CollapsibleHeaderSection, DashboardBlockType.BlockGroup,
            ->
                listOf(DashboardLayoutFlow.Stack, DashboardLayoutFlow.Wrap, DashboardLayoutFlow.HorizontalScroll)
            else -> emptyList()
        }
    var error by rememberSaveable(container.id) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "dashboardResponsiveLayoutInspector" },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Arrangement by screen size", style = MaterialTheme.typography.titleSmall)
        DashboardWindowClass.entries.forEach { windowClass ->
            val override =
                when (windowClass) {
                    DashboardWindowClass.Narrow -> null
                    DashboardWindowClass.Regular -> layout.smallTablet
                    DashboardWindowClass.Wide -> layout.largeTablet
                }
            val resolved = layout.resolved(windowClass)
            val option =
                ResponsiveLayoutChoice.current(
                    windowClass,
                    override,
                    resolved,
                    flowOptions,
                    container.blockType.isSection,
                )
            var expanded by rememberSaveable(container.id, windowClass) { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(windowClass.previewName, style = MaterialTheme.typography.titleSmall)
                Box {
                    OutlinedButton(
                        onClick = { expanded = true },
                        modifier =
                            Modifier.heightIn(min = 48.dp).semantics {
                                contentDescription =
                                    "${windowClass.previewName} ${if (container.blockType.isSection) "child block" else "card"} arrangement"
                            },
                    ) { Text(option.label) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        if (option.mixedOrInvalid) {
                            DropdownMenuItem(
                                text = { Text("Current settings: ${option.effectiveLabel}") },
                                onClick = { expanded = false },
                            )
                        }
                        if (windowClass != DashboardWindowClass.Narrow) {
                            DropdownMenuItem(
                                text = { Text("Follow ${windowClass.inheritanceSource}") },
                                onClick = {
                                    error = null
                                    scope.launch {
                                        try {
                                            if (!viewModel.updateBreakpointLayout(
                                                    container.id,
                                                    windowClass,
                                                    null,
                                                    null,
                                                )
                                            ) {
                                                error =
                                                    "This arrangement could not be applied. Keep the current layout or choose another arrangement."
                                            }
                                        } catch (exception: IllegalArgumentException) {
                                            error = exception.message ?: "This arrangement is not supported here."
                                        }
                                    }
                                    expanded = false
                                },
                            )
                        }
                        flowOptions.forEach { flow ->
                            val counts = if (flow.usesItemsAcross) 1..windowClass.maxItemsAcross else 1..1
                            counts.forEach { count ->
                                val choice = responsiveArrangementLabel(container.blockType.isSection, flow, count)
                                DropdownMenuItem(
                                    text = { Text(choice) },
                                    onClick = {
                                        error = null
                                        scope.launch {
                                            try {
                                                if (!viewModel.updateBreakpointLayout(
                                                        container.id,
                                                        windowClass,
                                                        flow,
                                                        count,
                                                    )
                                                ) {
                                                    error =
                                                        "This arrangement could not be applied. Keep the current layout or choose another arrangement."
                                                }
                                            } catch (exception: IllegalArgumentException) {
                                                error = exception.message ?: "This arrangement is not supported here."
                                            }
                                        }
                                        expanded = false
                                    },
                                )
                            }
                        }
                    }
                }
                Text(
                    option.helper,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (windowClass != DashboardWindowClass.Narrow) {
                    Text(
                        "Selecting a specific arrangement sets both arrangement and count at this size. Follow clears both.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

private data class ResponsiveLayoutChoice(
    val label: String,
    val effectiveLabel: String,
    val helper: String,
    val mixedOrInvalid: Boolean,
) {
    companion object {
        fun current(
            windowClass: DashboardWindowClass,
            override: pl.onegeekypal.homepilot.dashboard.DashboardBreakpointOverride?,
            resolved: pl.onegeekypal.homepilot.dashboard.DashboardBreakpointLayout,
            supportedFlows: List<DashboardLayoutFlow>,
            section: Boolean,
        ): ResponsiveLayoutChoice {
            val effective = responsiveArrangementLabel(section, resolved.flow, resolved.itemsAcross)
            if (windowClass == DashboardWindowClass.Narrow) {
                return ResponsiveLayoutChoice(
                    effective,
                    effective,
                    "Starting layout. This sets arrangement and count for Phone.",
                    resolved.flow !in supportedFlows,
                )
            }
            val mixed = (override?.flow == null) != (override?.itemsAcross == null)
            val invalid =
                resolved.flow !in supportedFlows ||
                    (resolved.flow.usesItemsAcross && resolved.itemsAcross !in 1..windowClass.maxItemsAcross)
            val helper =
                if (mixed) {
                    val arrangement =
                        if (override?.flow == null) {
                            "Arrangement follows ${windowClass.inheritanceSource}"
                        } else {
                            "Arrangement is set here"
                        }
                    val columns =
                        if (override?.itemsAcross == null) {
                            "column count follows ${windowClass.inheritanceSource}"
                        } else {
                            "column count is set here"
                        }
                    "$arrangement; $columns. Choosing an arrangement sets both here."
                } else if (override == null) {
                    "Following ${windowClass.inheritanceSource}: $effective"
                } else {
                    "Separate settings for this size. Choosing an arrangement sets both here."
                }
            return ResponsiveLayoutChoice(
                label =
                    if (mixed ||
                        invalid
                    ) {
                        "Current settings: $effective"
                    } else if (override ==
                        null
                    ) {
                        "Follow ${windowClass.inheritanceSource}: $effective"
                    } else {
                        effective
                    },
                effectiveLabel = effective,
                helper = helper,
                mixedOrInvalid = mixed || invalid,
            )
        }
    }
}

private val DashboardLayoutFlow.usesItemsAcross: Boolean
    get() = this == DashboardLayoutFlow.Wrap || this == DashboardLayoutFlow.HorizontalScroll

private val DashboardWindowClass.inheritanceSource: String
    get() = if (this == DashboardWindowClass.Regular) "Phone" else "Small Tablet"

private fun responsiveArrangementLabel(
    section: Boolean,
    flow: DashboardLayoutFlow,
    itemsAcross: Int,
): String =
    when (flow) {
        DashboardLayoutFlow.Stack -> "One block per row"
        DashboardLayoutFlow.VerticalScroll -> "Scroll vertically"
        DashboardLayoutFlow.Wrap -> {
            val noun = if (section) "blocks" else "cards"
            "$itemsAcross $noun per row"
        }
        DashboardLayoutFlow.HorizontalScroll -> {
            val noun = if (section) "blocks" else "cards"
            "$itemsAcross $noun visible horizontally"
        }
    }

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun DashboardNumberPicker(
    label: String,
    value: Int,
    options: IntRange = 1..3,
    enabled: (Int) -> Boolean = { true },
    onValueChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                OutlinedButton(enabled = enabled(option), onClick = { onValueChange(option) }) {
                    Text(
                        if (option ==
                            value
                        ) {
                            "✓ $option"
                        } else {
                            "$option"
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun <T> DashboardChoicePicker(
    label: String,
    selected: T,
    options: Iterable<T>,
    onSelect: (T) -> Unit,
) where T : Enum<T> {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text(selected.name.replaceFirstChar { it.uppercase() }) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(text = { Text(option.name.replaceFirstChar { it.uppercase() }) }, onClick = {
                        onSelect(option)
                        expanded = false
                    })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardManagerSheet(
    dashboards: List<DashboardSummary>,
    viewModel: DashboardViewModel,
    focusNewDashboardName: Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    var showComposer by remember(focusNewDashboardName) { mutableStateOf(focusNewDashboardName) }
    var renameTarget by remember { mutableStateOf<DashboardSummary?>(null) }
    var renameName by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<DashboardSummary?>(null) }
    var busyDashboardId by remember { mutableStateOf<String?>(null) }
    var rowErrors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val haptic = LocalHapticFeedback.current
    val moveThresholdPx = with(LocalDensity.current) { 36.dp.toPx() }

    if (showComposer) {
        DashboardTemplateGallery(viewModel, onDismiss = { showComposer = false }, onAdded = onDismiss)
        return
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Manage dashboards", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Done") }
            }
            TextButton(
                onClick = { showComposer = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Add, null)
                Text("New Dashboard", modifier = Modifier.padding(start = 8.dp))
            }
            LazyColumn {
                itemsIndexed(dashboards, key = { _, dashboard -> dashboard.id }) { index, dashboard ->
                    var menuOpen by remember(dashboard.id) { mutableStateOf(false) }
                    var dragOffset by remember(dashboard.id) { mutableFloatStateOf(0f) }

                    fun moveDashboard(beforeId: String?) {
                        if (busyDashboardId != null) return
                        busyDashboardId = dashboard.id
                        rowErrors = rowErrors - dashboard.id
                        scope.launch {
                            val result = viewModel.moveDashboard(dashboard.id, beforeId)
                            busyDashboardId = null
                            if (!result.succeeded) {
                                rowErrors =
                                    rowErrors +
                                    (dashboard.id to (result.errorMessage ?: "Dashboard could not be moved"))
                            }
                        }
                    }

                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(
                            modifier =
                                Modifier
                                    .graphicsLayer {
                                        translationY =
                                            dragOffset.coerceIn(-moveThresholdPx, moveThresholdPx)
                                    }.semantics {
                                        customActions =
                                            listOf(
                                                CustomAccessibilityAction("Move Earlier") {
                                                    if (index == 0) {
                                                        false
                                                    } else {
                                                        moveDashboard(dashboards[index - 1].id)
                                                        true
                                                    }
                                                },
                                                CustomAccessibilityAction("Move Later") {
                                                    if (index == dashboards.lastIndex) {
                                                        false
                                                    } else {
                                                        moveDashboard(dashboards.getOrNull(index + 2)?.id)
                                                        true
                                                    }
                                                },
                                            )
                                    },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.DragHandle,
                                "Reorder ${dashboard.name}",
                                modifier =
                                    Modifier
                                        .padding(12.dp)
                                        .pointerInput(dashboard.id, dashboards.map { it.id }, busyDashboardId) {
                                            if (busyDashboardId != null) return@pointerInput
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    dragOffset = 0f
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragCancel = { dragOffset = 0f },
                                                onDragEnd = {
                                                    when {
                                                        dragOffset < -moveThresholdPx && index > 0 ->
                                                            moveDashboard(dashboards[index - 1].id)
                                                        dragOffset > moveThresholdPx && index < dashboards.lastIndex ->
                                                            moveDashboard(dashboards.getOrNull(index + 2)?.id)
                                                    }
                                                    dragOffset = 0f
                                                },
                                                onDrag = { change, amount ->
                                                    change.consume()
                                                    dragOffset += amount.y
                                                },
                                            )
                                        },
                            )
                            Text(dashboard.name, modifier = Modifier.weight(1f), maxLines = 1)
                            if (dashboard.id == uiState.activeDashboardId) {
                                Text("✓", color = MaterialTheme.colorScheme.primary)
                            }
                            if (busyDashboardId == dashboard.id) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    Modifier.width(24.dp),
                                    strokeWidth = 2.dp,
                                )
                            }
                            Box {
                                IconButton(enabled = busyDashboardId == null, onClick = { menuOpen = true }) {
                                    Icon(Icons.Default.MoreVert, "Actions for ${dashboard.name}")
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Rename") }, onClick = {
                                        menuOpen = false
                                        renameTarget = dashboard
                                        renameName = dashboard.name
                                        renameError = null
                                    })
                                    DropdownMenuItem(
                                        text = { Text("Move Earlier") },
                                        enabled = index > 0,
                                        onClick = {
                                            menuOpen = false
                                            moveDashboard(dashboards[index - 1].id)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Move Later") },
                                        enabled = index < dashboards.lastIndex,
                                        onClick = {
                                            menuOpen = false
                                            moveDashboard(dashboards.getOrNull(index + 2)?.id)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        enabled = dashboards.size > 1,
                                        onClick = {
                                            menuOpen = false
                                            deleteTarget = dashboard
                                        },
                                    )
                                }
                            }
                        }
                        rowErrors[dashboard.id]?.let {
                            Text(
                                it,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { dashboard ->
        AlertDialog(
            onDismissRequest = { if (busyDashboardId == null) renameTarget = null },
            title = { Text("Rename Dashboard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(renameName, { renameName = it }, label = { Text("Dashboard name") })
                    renameError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = renameName.isNotBlank() && busyDashboardId == null,
                    onClick = {
                        busyDashboardId = dashboard.id
                        renameError = null
                        scope.launch {
                            val result = viewModel.renameDashboard(dashboard.id, renameName.trim())
                            busyDashboardId = null
                            if (result.succeeded) renameTarget = null else renameError = result.errorMessage
                        }
                    },
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
        )
    }

    deleteTarget?.let { dashboard ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete ${dashboard.name}?") },
            text = { Text("This removes the dashboard and its layout from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    busyDashboardId = dashboard.id
                    scope.launch {
                        val result = viewModel.deleteDashboard(dashboard.id)
                        busyDashboardId = null
                        if (!result.succeeded) {
                            rowErrors =
                                rowErrors + (dashboard.id to (result.errorMessage ?: "Dashboard could not be deleted"))
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

private val ContainerLayoutPreset.displayName: String
    get() =
        when (this) {
            ContainerLayoutPreset.AdaptiveGrid -> "Adaptive grid"
            ContainerLayoutPreset.ControlRow -> "Control row"
            ContainerLayoutPreset.HorizontalStrip -> "Horizontal strip"
            ContainerLayoutPreset.StatusList -> "Status list"
            ContainerLayoutPreset.FeaturePanel -> "Feature panel"
            ContainerLayoutPreset.AutoFit -> "Auto fit"
        }

private fun cardHeightMatchingHelp(size: DashboardCardSize): String =
    when (size) {
        DashboardCardSize.Small -> "Small matches a 1-row Control Grid."
        DashboardCardSize.Medium -> "Medium matches a 2-row Control Grid."
        DashboardCardSize.Large -> "Large matches a 3-row Control Grid."
    }

private val DashboardFragmentType.displayName: String
    get() =
        when (this) {
            DashboardFragmentType.QuickActions -> "Quick Actions"
            DashboardFragmentType.AtAGlance -> "At a Glance"
            DashboardFragmentType.DeviceSpotlight -> "Device Spotlight"
            DashboardFragmentType.Metrics -> "Metrics"
            DashboardFragmentType.Browse -> "Browse"
        }

private val DashboardFragmentType.description: String
    get() =
        when (this) {
            DashboardFragmentType.QuickActions -> "Direct controls for lights, switches, and fans"
            DashboardFragmentType.AtAGlance -> "Security and device state at a glance"
            DashboardFragmentType.DeviceSpotlight -> "One full-size climate, cover, or lock control"
            DashboardFragmentType.Metrics -> "A compact list of sensor readings"
            DashboardFragmentType.Browse -> "A compact rail of controllable devices"
        }

private fun DashboardFragmentType.supports(domain: String): Boolean =
    when (this) {
        DashboardFragmentType.QuickActions -> domain in setOf("light", "switch", "input_boolean", "fan")
        DashboardFragmentType.AtAGlance -> domain in setOf("binary_sensor", "lock", "cover", "climate")
        DashboardFragmentType.DeviceSpotlight -> domain in setOf("climate", "cover", "lock")
        DashboardFragmentType.Metrics -> domain == "sensor"
        DashboardFragmentType.Browse ->
            domain in
                setOf("light", "switch", "input_boolean", "fan", "cover", "climate", "lock")
    }

private fun DashboardBlockType.displayName(): String =
    when (this) {
        DashboardBlockType.Heading -> "Heading"
        DashboardBlockType.CardGrid -> "Control Grid"
        DashboardBlockType.CardCollection -> "Device Collection"
        DashboardBlockType.FeatureCard -> "Featured Control"
        DashboardBlockType.BlockGroup -> "Section"
        DashboardBlockType.VerticalSection -> "Section"
        DashboardBlockType.HorizontalSection -> "Section"
        DashboardBlockType.CollapsibleHeaderSection -> "Section"
    }

private fun DashboardBlockType.description(): String =
    when (this) {
        DashboardBlockType.Heading -> "A text heading. It does not contain cards or blocks."
        DashboardBlockType.CardGrid -> "A fixed-capacity group of cards, arranged in rows."
        DashboardBlockType.CardCollection -> "A flexible collection of cards that can wrap or scroll."
        DashboardBlockType.FeatureCard -> "One card with more space for its content."
        DashboardBlockType.BlockGroup,
        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
        DashboardBlockType.CollapsibleHeaderSection,
        -> "A group of child blocks. Add cards inside those blocks."
    }

private fun DashboardContainerUiState.inspectorExplanation(): String =
    dynamicBlock?.let { dynamic ->
        when (dynamic.definition.source.kind) {
            DashboardDynamicSourceKind.Room -> "Devices discovered from one Home Assistant room."
            DashboardDynamicSourceKind.Rooms -> "Discovered rooms, shown as summaries or expanded controls."
            DashboardDynamicSourceKind.Category -> "Light controls discovered from Home Assistant."
            DashboardDynamicSourceKind.Unassigned -> "Non-light controls and sensors without a Home Assistant room."
        }
    } ?: blockType.description()

private fun DashboardContainerUiState.contentSummary(): String =
    cardCapacity?.let { capacity -> "${cards.size} of $capacity cards" }
        ?: "${cards.size} ${if (cards.size == 1) "card" else "cards"}"

private fun DashboardContainerUiState.inspectorLayoutSummary(): String =
    when (blockType) {
        DashboardBlockType.CardGrid -> "$gridCapacity cards • responsive wrap"
        DashboardBlockType.CardCollection -> "Responsive • ${cardSize.displayName()}"
        DashboardBlockType.FeatureCard -> cardSize.displayName()
        DashboardBlockType.BlockGroup -> "${children.size} blocks"
        DashboardBlockType.Heading -> headingSize.displayName()
        DashboardBlockType.VerticalSection, DashboardBlockType.HorizontalSection,
        DashboardBlockType.CollapsibleHeaderSection,
        -> "${children.size} blocks"
    }

private fun DashboardCollectionFlow.displayName(): String =
    when (this) {
        DashboardCollectionFlow.Expand -> "Expand"
        DashboardCollectionFlow.VerticalScroll -> "Vertical scroll"
        DashboardCollectionFlow.HorizontalScroll -> "Horizontal scroll"
    }

private fun DashboardCardSize.displayName(): String =
    when (this) {
        DashboardCardSize.Small -> "Small"
        DashboardCardSize.Medium -> "Medium"
        DashboardCardSize.Large -> "Large"
    }

private fun DashboardHeadingSize.displayName(): String =
    when (this) {
        DashboardHeadingSize.Small -> "Small"
        DashboardHeadingSize.Medium -> "Medium"
        DashboardHeadingSize.Large -> "Large"
    }

private fun DashboardBlockType.acceptsCards(): Boolean =
    this in setOf(DashboardBlockType.CardGrid, DashboardBlockType.CardCollection, DashboardBlockType.FeatureCard)

private fun compatibleParentTargets(
    block: DashboardContainerUiState,
    allContainers: List<DashboardContainerUiState>,
): List<DashboardContainerUiState> {
    val currentParentId = allContainers.firstOrNull { it.children.any { child -> child.id == block.id } }?.id
    return allContainers.filter { target ->
        target.id != block.id &&
            target.id != currentParentId &&
            !block.containsBlock(target.id) &&
            target.acceptsChildBlock(block)
    }
}

private fun DashboardContainerUiState.acceptsChildBlock(block: DashboardContainerUiState): Boolean =
    blockType.isSection && !isSectionChildCapacityReached

private fun DashboardContainerUiState.containsBlock(id: String): Boolean =
    this.id == id || children.any { it.containsBlock(id) }

private fun DashboardHeaderAction.displayLabel(): String =
    label ?: when (action) {
        DashboardHeaderActionType.Toggle -> "Toggle"
        DashboardHeaderActionType.TurnOn -> "Turn On"
        DashboardHeaderActionType.TurnOff -> "Turn Off"
        DashboardHeaderActionType.Open -> "Open"
        DashboardHeaderActionType.Close -> "Close"
        DashboardHeaderActionType.Stop -> "Stop"
        DashboardHeaderActionType.Lock -> "Lock"
        DashboardHeaderActionType.Unlock -> "Unlock"
    }

private val DashboardHeaderActionType.displayName: String
    get() =
        when (this) {
            DashboardHeaderActionType.Toggle -> "Toggle"
            DashboardHeaderActionType.TurnOn -> "Turn on"
            DashboardHeaderActionType.TurnOff -> "Turn off"
            DashboardHeaderActionType.Open -> "Open"
            DashboardHeaderActionType.Close -> "Close"
            DashboardHeaderActionType.Stop -> "Stop"
            DashboardHeaderActionType.Lock -> "Lock"
            DashboardHeaderActionType.Unlock -> "Unlock"
        }

private val DashboardWindowClass.previewName: String
    get() =
        when (this) {
            DashboardWindowClass.Narrow -> "Phone"
            DashboardWindowClass.Regular -> "Small Tablet"
            DashboardWindowClass.Wide -> "Large Tablet"
        }

private val ContainerFlow.displayName: String
    get() = name.lowercase().replaceFirstChar { it.uppercase() }
