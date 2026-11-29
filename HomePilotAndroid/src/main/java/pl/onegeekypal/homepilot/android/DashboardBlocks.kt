package pl.onegeekypal.homepilot.android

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
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.ContainerFlow
import pl.onegeekypal.homepilot.dashboard.ContainerLayoutSpec
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardBlockUiState
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardCardContentType
import pl.onegeekypal.homepilot.dashboard.DashboardCardPresentationPolicy
import pl.onegeekypal.homepilot.dashboard.DashboardCardSize
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderActionType
import pl.onegeekypal.homepilot.dashboard.DashboardHeaderItemKind
import pl.onegeekypal.homepilot.dashboard.DashboardHeadingSize
import pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind
import pl.onegeekypal.homepilot.dashboard.DashboardRoomDesign
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardPageBlock(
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
        DashboardBlockType.VerticalSection,
        DashboardBlockType.HorizontalSection,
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

internal fun validHeaderActions(domain: String): List<DashboardHeaderActionType> =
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
internal fun DashboardContainerSection(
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
