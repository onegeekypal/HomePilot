package pl.onegeekypal.homepilot.android

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardBlockUiState
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass
import pl.onegeekypal.homepilot.dashboard.dashboardWindowClassForWidth
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

private fun DashboardContainerUiState.deleteDraftMessage(): String =
    when (blockType) {
        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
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
            allowedTypes = DashboardBlockType.entries,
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
