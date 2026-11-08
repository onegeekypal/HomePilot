package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.Wc
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.CardVariant
import pl.onegeekypal.homepilot.dashboard.ContainerFlow
import pl.onegeekypal.homepilot.dashboard.ContainerLayoutSpec
import pl.onegeekypal.homepilot.dashboard.ContainerWidthPolicy
import pl.onegeekypal.homepilot.dashboard.DashboardCardSize
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicBlockDefinition
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicBlockUiState
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicCardPresentation
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicGroupUiState
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicLayout
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicPresentation
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicRoomOverride
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicRoomUiState
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicSourceKind
import pl.onegeekypal.homepilot.dashboard.DashboardLayoutFlow
import pl.onegeekypal.homepilot.dashboard.DashboardResponsiveLayout
import pl.onegeekypal.homepilot.dashboard.DashboardRoomDesign
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass
import pl.onegeekypal.homepilot.dashboard.maxItemsAcross

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardDynamicBlockContent(
    dynamic: DashboardDynamicBlockUiState,
    windowClass: DashboardWindowClass,
    editing: Boolean,
    viewModel: DashboardViewModel,
    controlsEnabled: Boolean = !editing,
    showTitle: Boolean = true,
) {
    var detailsAreaId by remember { mutableStateOf<String?>(null) }
    val roomsSource = dynamic.definition.source.kind == DashboardDynamicSourceKind.Rooms
    val dashboardUi by viewModel.uiState.collectAsState()
    val roomSummaries = roomsSource && dynamic.definition.presentation == DashboardDynamicPresentation.RoomSummaries
    val standaloneRoomPanels =
        dynamic.definition.source.kind == DashboardDynamicSourceKind.Room &&
            dynamic.definition.roomDesign == DashboardRoomDesign.Panels
    val validationError = dynamic.definition.validationError()
    val groups = if (roomsSource) emptyList() else dynamic.groups.filter { it.container.cards.isNotEmpty() }
    Column(
        Modifier
            .fillMaxWidth()
            .then(
                if (standaloneRoomPanels) {
                    Modifier
                        .clip(RoundedCornerShape(DashboardDesign.cardRadius))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(DashboardDesign.spaceM)
                } else {
                    Modifier
                },
            ),
        verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp).then(
                    if (dynamic.definition.source.kind == DashboardDynamicSourceKind.Room && dynamic.areaId != null) {
                        Modifier.clickable(enabled = controlsEnabled) { detailsAreaId = dynamic.areaId }
                    } else {
                        Modifier
                    },
                ),
            ) {
                if (showTitle) Text(dynamic.title, style = MaterialTheme.typography.titleLarge)
                Text(
                    dynamic.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (dynamic.definition.source.kind == DashboardDynamicSourceKind.Category && dynamic.canTurnOff) {
                OutlinedButton(
                    onClick = { viewModel.turnOffDynamicLights(dynamic.blockId) },
                    enabled = controlsEnabled,
                ) { Text("All off") }
            }
        }
        if (dynamic.isStale) {
            Text(
                "Live data is stale. Showing last known state.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (groups.isEmpty() && (!roomsSource || dynamic.roomCompositions.isEmpty())) {
            Text(
                dashboardUi.discoveryNotice ?: if (dynamic.definition.source.kind ==
                    DashboardDynamicSourceKind.Room
                ) {
                    "No important devices to show. Open room details."
                } else if (dynamic.definition.source.kind ==
                    DashboardDynamicSourceKind.Rooms
                ) {
                    "No rooms available"
                } else if (dynamic.definition.source.kind == DashboardDynamicSourceKind.Unassigned) {
                    "No unassigned devices selected. Matching controls and sensors appear here according to your visibility settings."
                } else {
                    "No matching lights. Lights will appear when Home Assistant reports them."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        validationError?.let { error ->
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (validationError == null && roomsSource) {
            DynamicRoomsLayout(dynamic.definition.resolvedRoomLayout(), windowClass, dynamic.roomCompositions) { room ->
                if (roomSummaries) {
                    DynamicRoomSummaryCard(
                        room = room,
                        controlsEnabled = controlsEnabled,
                        onOpenDetails = { detailsAreaId = room.areaId },
                    )
                } else {
                    DashboardSection(
                        container = room.section,
                        windowClass = windowClass,
                        editing = false,
                        scopeMismatchIds = emptySet(),
                        allContainers = emptyList(),
                        viewModel = viewModel,
                        onAddCard = {},
                        onEditContainer = {},
                        onDeleteContainer = {},
                        onAddSectionBlock = {},
                        onOpenRoomDetails = if (controlsEnabled) ({ detailsAreaId = it }) else null,
                        persistCollapse = !editing && controlsEnabled,
                        cardInteractionsEnabled = controlsEnabled,
                    )
                }
            }
        } else if (validationError == null) {
            DynamicGroupsLayout(dynamic.definition.resolvedRoomLayout(), windowClass, roomSummaries, groups) { group ->
                val roomDesign =
                    when (dynamic.definition.source.kind) {
                        DashboardDynamicSourceKind.Room -> dynamic.definition.roomDesign
                        DashboardDynamicSourceKind.Rooms ->
                            group.areaId
                                ?.let(
                                    dynamic.definition::roomOptions,
                                )?.roomDesign
                        DashboardDynamicSourceKind.Category -> null
                        DashboardDynamicSourceKind.Unassigned -> null
                    }
                val groupedPanel = roomDesign == DashboardRoomDesign.Panels && !standaloneRoomPanels
                val deviceGridSummary = roomSummaries && roomDesign == DashboardRoomDesign.DeviceGrid
                Card(
                    modifier =
                        Modifier
                            .then(
                                if (roomSummaries) Modifier.widthIn(max = 400.dp) else Modifier,
                            ).fillMaxWidth()
                            .then(
                                if (roomSummaries &&
                                    group.areaId != null
                                ) {
                                    Modifier.clickable(enabled = controlsEnabled) {
                                        detailsAreaId =
                                            group.areaId
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    colors =
                        CardDefaults.cardColors(
                            containerColor =
                                if (groupedPanel || deviceGridSummary) {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                } else {
                                    androidx.compose.ui.graphics.Color.Transparent
                                },
                        ),
                    shape =
                        RoundedCornerShape(
                            if (roomDesign ==
                                DashboardRoomDesign.Ledger
                            ) {
                                0.dp
                            } else {
                                DashboardDesign.cardRadius
                            },
                        ),
                    border =
                        if (deviceGridSummary) {
                            BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                            )
                        } else {
                            null
                        },
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(
                        Modifier.padding(if (groupedPanel || deviceGridSummary) DashboardDesign.spaceM else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().then(
                                if (group.areaId !=
                                    null
                                ) {
                                    Modifier.heightIn(min = 48.dp).clickable(enabled = controlsEnabled) {
                                        detailsAreaId =
                                            group.areaId
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
                        ) {
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(group.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    group.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (group.areaId !=
                                null
                            ) {
                                TextButton(
                                    onClick = { detailsAreaId = group.areaId },
                                    enabled = controlsEnabled,
                                ) { Text("Details") }
                            }
                        }
                        if (roomDesign == DashboardRoomDesign.Ledger) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        if (!roomSummaries) {
                            if (group.container.cards.isEmpty()) {
                                Text(
                                    if (dynamic.definition.source.kind ==
                                        DashboardDynamicSourceKind.Room
                                    ) {
                                        "No devices in this room"
                                    } else {
                                        "No matching devices"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                DynamicProductionContainer(
                                    group.container,
                                    windowClass,
                                    viewModel,
                                    disabled = !controlsEnabled,
                                    roomDesign = roomDesign,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    detailsAreaId?.let { areaId ->
        viewModel.roomDetails(dynamic.blockId, areaId)?.let { details ->
            ModalBottomSheet(onDismissRequest = { detailsAreaId = null }) {
                LazyColumn(
                    contentPadding = PaddingValues(DashboardDesign.spaceM),
                    verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
                ) {
                    item {
                        Text(details.title, style = MaterialTheme.typography.headlineSmall)
                        Text(details.summary, style = MaterialTheme.typography.bodySmall)
                        if (details.isStale) {
                            Text(
                                "Showing last known state",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(details.groups, key = { it.id }) { group ->
                        Text(group.title, style = MaterialTheme.typography.titleMedium)
                        DynamicProductionContainer(
                            group.allContainer,
                            windowClass,
                            viewModel,
                            disabled = !controlsEnabled,
                            roomDesign = group.allContainer.roomDesign,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DynamicRoomSummaryCard(
    room: DashboardDynamicRoomUiState,
    controlsEnabled: Boolean,
    onOpenDetails: () -> Unit,
) {
    val status =
        buildList {
            room.temperature?.takeIf { it.isNotBlank() }?.let(::add)
            room.activeLightCount?.let { count ->
                if (count == 0) {
                    add("All lights off")
                } else if (count > 0) {
                    add("$count ${if (count == 1) "light" else "lights"} on")
                }
            }
        }.joinToString(" · ")
    val alert =
        buildList {
            room.alert?.takeIf { it.isNotBlank() }?.let(::add)
            room.unavailableCount.takeIf { it > 0 }?.let { count ->
                add("$count ${if (count == 1) "device" else "devices"} unavailable")
            }
        }.joinToString(" · ")
    Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 400.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(DashboardDesign.cardRadius),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.padding(DashboardDesign.spaceM),
            verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
            ) {
                androidx.compose.foundation.Image(
                    imageVector = roomIcon(room.icon),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    colorFilter =
                        androidx.compose.ui.graphics.ColorFilter.tint(
                            MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                )
                Text(
                    room.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier =
                        Modifier.weight(1f).heightIn(min = 48.dp).then(
                            if (controlsEnabled) Modifier.clickable(onClick = onOpenDetails) else Modifier,
                        ),
                )
                TextButton(onClick = onOpenDetails, enabled = controlsEnabled) { Text("Details") }
            }
            if (status.isNotBlank()) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (alert.isNotBlank()) {
                Text(alert, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun roomIcon(icon: String?): ImageVector =
    when (icon?.removePrefix("mdi:")?.lowercase()) {
        "home", "house" -> Icons.Filled.Home
        "sofa" -> Icons.Filled.Weekend
        "bed", "bedroom" -> Icons.Filled.Bed
        "kitchen", "stove" -> Icons.Filled.Kitchen
        "shower" -> Icons.Filled.Shower
        "toilet" -> Icons.Filled.Wc
        "car" -> Icons.Filled.DirectionsCar
        "office-building" -> Icons.Filled.Business
        "tree" -> Icons.Filled.Park
        else -> Icons.Filled.Home
    }

@Composable
private fun DynamicRoomsLayout(
    layout: DashboardResponsiveLayout,
    windowClass: DashboardWindowClass,
    rooms: List<DashboardDynamicRoomUiState>,
    content: @Composable (DashboardDynamicRoomUiState) -> Unit,
) {
    val spec = dynamicLayoutSpec(layout, windowClass, rooms.firstOrNull()?.section)
    DashboardItemLayout(rooms, spec, 0, { it.id }, fixedWrapRowHeight = false) { room, modifier ->
        Box(modifier) { content(room) }
    }
}

@Composable
private fun DynamicGroupsLayout(
    layout: pl.onegeekypal.homepilot.dashboard.DashboardResponsiveLayout,
    windowClass: DashboardWindowClass,
    summaries: Boolean,
    groups: List<pl.onegeekypal.homepilot.dashboard.DashboardDynamicGroupUiState>,
    content: @Composable (pl.onegeekypal.homepilot.dashboard.DashboardDynamicGroupUiState) -> Unit,
) {
    if (!summaries) {
        groups.forEach { content(it) }
        return
    }
    val spec = dynamicLayoutSpec(layout, windowClass, groups.firstOrNull()?.container)
    DashboardItemLayout(groups, spec, 0, { it.id }, fixedWrapRowHeight = false) { group, modifier ->
        Box(modifier) { content(group) }
    }
}

private fun dynamicLayoutSpec(
    layout: pl.onegeekypal.homepilot.dashboard.DashboardResponsiveLayout,
    windowClass: DashboardWindowClass,
    fallback: DashboardContainerUiState?,
): ContainerLayoutSpec {
    val breakpoint = layout.resolved(windowClass)
    val fallbackSpec = fallback?.responsiveLayouts?.forWindow(windowClass)
    val flow =
        when (breakpoint.flow) {
            DashboardLayoutFlow.HorizontalScroll -> ContainerFlow.Horizontal
            DashboardLayoutFlow.Stack -> ContainerFlow.List
            DashboardLayoutFlow.Wrap, DashboardLayoutFlow.VerticalScroll -> ContainerFlow.Wrap
        }
    return ContainerLayoutSpec(
        columns = breakpoint.itemsAcross.coerceIn(1, windowClass.maxItemsAcross),
        flow = flow,
        cardSize = fallbackSpec?.cardSize ?: DashboardCardSize.Small,
        widthPolicy = fallbackSpec?.widthPolicy ?: ContainerWidthPolicy.Adaptive,
    )
}

@Composable
private fun DynamicProductionContainer(
    container: DashboardContainerUiState,
    windowClass: DashboardWindowClass,
    viewModel: DashboardViewModel,
    disabled: Boolean = false,
    roomDesign: DashboardRoomDesign? = container.roomDesign,
) {
    DashboardContainerBody(
        container = container,
        spec = container.responsiveLayouts.forWindow(windowClass),
        editing = disabled,
        scopeMismatchIds = emptySet(),
        allContainers = emptyList(),
        viewModel = viewModel,
        onAddCard = {},
        showEditingControls = false,
        roomDesign = roomDesign,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DynamicBlockCreateSheet(
    viewModel: DashboardViewModel,
    onAdded: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val editor by viewModel.editorState.collectAsState()
    val rooms = editor.areas.map { it.id to it.name }
    var kind by remember { mutableStateOf(DashboardDynamicSourceKind.Room) }
    var areaId by remember { mutableStateOf(rooms.firstOrNull()?.first) }
    var roomDesign by remember { mutableStateOf(DashboardRoomDesign.Ledger) }
    var saving by remember { mutableStateOf(false) }
    val definition = viewModel.newDynamicBlock(kind, areaId).withRoomDesign(roomDesign)
    val preview = viewModel.previewDynamicBlock("new-dynamic", definition)
    val validationError = definition.validationError()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(DashboardDesign.spaceM),
            verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
        ) {
            item { Text("Generated block", style = MaterialTheme.typography.headlineSmall) }
            item {
                Text(
                    "Choose rooms, lights, or unassigned devices. Content is discovered from Home Assistant.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { DynamicSourceChoice(kind) { kind = it } }
            if (kind ==
                DashboardDynamicSourceKind.Category
            ) {
                item { Text("Category: Lights", style = MaterialTheme.typography.titleSmall) }
            }
            if (kind == DashboardDynamicSourceKind.Room || kind == DashboardDynamicSourceKind.Rooms) {
                item {
                    DashboardRoomDesignChoice(roomDesign, label = "Room composition") { roomDesign = it }
                }
            }
            if (kind == DashboardDynamicSourceKind.Room) {
                item {
                    var roomMenu by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { roomMenu = true }) {
                            Text("Room: ${rooms.firstOrNull { it.first == areaId }?.second ?: "Choose"}")
                        }
                        DropdownMenu(expanded = roomMenu, onDismissRequest = { roomMenu = false }) {
                            rooms.forEach { (id, title) ->
                                DropdownMenuItem(text = { Text(title) }, onClick = {
                                    areaId = id
                                    roomMenu = false
                                })
                            }
                        }
                    }
                }
                if (rooms.isEmpty()) item { Text("No rooms available", color = MaterialTheme.colorScheme.error) }
            }
            item { Text("Preview", style = MaterialTheme.typography.titleSmall) }
            item {
                DashboardDynamicBlockContent(
                    dynamic = preview,
                    windowClass = DashboardWindowClass.Narrow,
                    editing = true,
                    viewModel = viewModel,
                    controlsEnabled = false,
                )
            }
            item {
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    enabled = !saving && validationError == null,
                    onClick = {
                        saving = true
                        scope.launch {
                            val id = viewModel.saveDynamicBlock(null, definition)
                            saving = false
                            if (id.isNotEmpty()) onAdded(id)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (saving) "Adding…" else "Add") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DynamicBlockEditorSheet(
    container: DashboardContainerUiState,
    dynamic: DashboardDynamicBlockUiState,
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    embedded: Boolean,
    modifier: Modifier,
    windowClass: DashboardWindowClass,
) {
    val scope = rememberCoroutineScope()
    viewModel.uiState.collectAsState().value
    val editor by viewModel.editorState.collectAsState()
    var definition by remember(dynamic.blockId) { mutableStateOf(dynamic.definition) }
    var saving by remember { mutableStateOf(false) }
    var customize by rememberSaveable(dynamic.blockId) { mutableStateOf(false) }
    var roomOverridesExpanded by rememberSaveable(dynamic.blockId) { mutableStateOf(false) }
    var advancedDeviceAppearance by rememberSaveable(dynamic.blockId) { mutableStateOf(false) }
    var applyError by remember { mutableStateOf<String?>(null) }
    var pendingSource by remember(dynamic.blockId) { mutableStateOf<PendingDynamicSource?>(null) }
    var pendingRoomReset by rememberSaveable(dynamic.blockId) { mutableStateOf<String?>(null) }
    val preview = viewModel.previewDynamicBlock(dynamic.blockId, definition)

    fun update(next: DashboardDynamicBlockDefinition) {
        definition = next
    }

    fun requestSource(
        kind: DashboardDynamicSourceKind,
        areaId: String?,
    ) {
        if (definition.source.kind == kind && definition.source.areaId == areaId) return
        val proposed = PendingDynamicSource(kind, areaId)
        val nextPresentation =
            if (kind ==
                DashboardDynamicSourceKind.Rooms
            ) {
                DashboardDynamicPresentation.RoomSummaries
            } else {
                DashboardDynamicPresentation.Standard
            }
        if (definition.hasOverrides() || definition.presentation != nextPresentation) {
            pendingSource = proposed
        } else {
            update(definition.withSource(proposed.kind, proposed.areaId))
        }
    }
    val validationError = definition.validationError()
    val body: @Composable () -> Unit = {
        LazyColumn(
            modifier = modifier.padding(DashboardDesign.spaceM),
            verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
        ) {
            item {
                Text(definition.source.kind.inspectorName(), style = MaterialTheme.typography.headlineSmall)
                Text(
                    definition.source.kind.inspectorExplanation(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { Text("Content", style = MaterialTheme.typography.titleSmall) }
            item {
                DynamicSourceChoice(definition.source.kind) { source ->
                    val area =
                        if (source == DashboardDynamicSourceKind.Room) {
                            definition.source.areaId ?: editor.areas.firstOrNull()?.id
                        } else {
                            null
                        }
                    if (source != DashboardDynamicSourceKind.Room || area != null) requestSource(source, area)
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Category) {
                item {
                    Text(
                        "Category: Lights",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Room) {
                item {
                    var roomMenu by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(onClick = { roomMenu = true }) {
                            val roomName =
                                editor.areas
                                    .firstOrNull { it.id == definition.source.areaId }
                                    ?.name
                                    ?: "Choose"
                            Text("Room: $roomName")
                        }
                        DropdownMenu(
                            expanded = roomMenu,
                            onDismissRequest = { roomMenu = false },
                        ) {
                            editor.areas.forEach { room ->
                                DropdownMenuItem(
                                    text = { Text(room.name) },
                                    onClick = {
                                        requestSource(DashboardDynamicSourceKind.Room, room.id)
                                        roomMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }
            item {
                val choices =
                    if (definition.source.kind == DashboardDynamicSourceKind.Rooms) {
                        listOf(
                            DashboardDynamicPresentation.RoomSummaries,
                            DashboardDynamicPresentation.RoomControls,
                            DashboardDynamicPresentation.ExpandedRooms,
                        )
                    } else {
                        listOf(
                            DashboardDynamicPresentation.Compact,
                            DashboardDynamicPresentation.Standard,
                            DashboardDynamicPresentation.Detailed,
                            DashboardDynamicPresentation.Categories,
                        )
                    }
                if (definition.source.kind == DashboardDynamicSourceKind.Rooms) {
                    DynamicRoomsPresentationChoice(definition.presentation) { update(definition.withPresentation(it)) }
                    if (definition.presentation == DashboardDynamicPresentation.RoomControls) {
                        Text(
                            "Up to four controls. Favorite devices appear first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    DynamicEnumChoice(
                        "Device detail",
                        definition.presentation,
                        choices,
                    ) { update(definition.withPresentation(it)) }
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Rooms) {
                item {
                    Text("Layout", style = MaterialTheme.typography.titleSmall)
                    Text("Room arrangement", style = MaterialTheme.typography.titleSmall)
                    DashboardChoicePicker(
                        "Arrangement",
                        definition
                            .resolvedRoomLayout()
                            .resolved(DashboardWindowClass.Narrow)
                            .flow
                            .toDynamicLayout(),
                        DashboardDynamicLayout.entries,
                    ) {
                        update(definition.withRoomLayout(it))
                    }
                    if (definition.resolvedRoomLayout().phone.flow == DashboardLayoutFlow.Wrap) {
                        DynamicColumnsChoice("Room grid columns", definition.resolvedRoomLayout().phone.itemsAcross) {
                            update(definition.withRoomColumns(it))
                        }
                    }
                    if (definition.presentation == DashboardDynamicPresentation.ExpandedRooms) {
                        Text("Devices inside rooms", style = MaterialTheme.typography.titleSmall)
                        DynamicEnumChoice(
                            "Device detail",
                            definition.roomPresentation,
                            listOf(
                                DashboardDynamicPresentation.Standard,
                                DashboardDynamicPresentation.Compact,
                                DashboardDynamicPresentation.Detailed,
                                DashboardDynamicPresentation.Categories,
                            ),
                        ) { update(definition.withRoomPresentation(it)) }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Allow individual rooms to collapse")
                                Text(
                                    "Each room keeps its own collapse state.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                definition.roomsCollapsible,
                                onCheckedChange = { update(definition.withRoomsCollapsible(it)) },
                            )
                        }
                    }
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Room ||
                definition.source.kind == DashboardDynamicSourceKind.Rooms
            ) {
                item {
                    DashboardRoomDesignChoice(
                        definition.roomDesign,
                        label = "Room composition",
                    ) { update(definition.withRoomDesign(it)) }
                }
            }
            val showLayoutSection =
                definition.source.kind != DashboardDynamicSourceKind.Rooms ||
                    definition.presentation == DashboardDynamicPresentation.ExpandedRooms
            if (showLayoutSection) {
                item {
                    if (definition.source.kind !=
                        DashboardDynamicSourceKind.Rooms
                    ) {
                        Text("Layout", style = MaterialTheme.typography.titleSmall)
                    }
                    Text("Device arrangement", style = MaterialTheme.typography.titleSmall)
                    DashboardChoicePicker(
                        "Arrangement",
                        definition
                            .resolvedDeviceLayout()
                            .resolved(DashboardWindowClass.Narrow)
                            .flow
                            .toDynamicLayout(),
                        DashboardDynamicLayout.entries,
                    ) {
                        update(definition.withDeviceLayout(it))
                    }
                    if (definition.resolvedDeviceLayout().phone.flow == DashboardLayoutFlow.Wrap) {
                        DynamicColumnsChoice(
                            "Device grid columns",
                            definition.resolvedDeviceLayout().phone.itemsAcross,
                        ) {
                            update(definition.withDeviceColumns(it))
                        }
                    }
                    TextButton(onClick = {
                        advancedDeviceAppearance = !advancedDeviceAppearance
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            if (advancedDeviceAppearance) {
                                "Hide advanced device appearance"
                            } else {
                                "Advanced device appearance"
                            },
                        )
                    }
                    if (advancedDeviceAppearance) {
                        DynamicEnumChoice(
                            "Default card appearance",
                            definition.cardPresentation,
                            DashboardDynamicCardPresentation.entries,
                        ) {
                            update(definition.withCardPresentation(it))
                        }
                    }
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Category) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Group by room")
                            Text(
                                "Show lights under room headings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(definition.groupByRoom, onCheckedChange = { update(definition.withGrouping(it)) })
                    }
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Category) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Allow All Off")
                            Text(
                                "Shows a dashboard action for matching lights; editing never sends this command.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            definition.aggregateActions,
                            onCheckedChange = { update(definition.withAggregateActions(it)) },
                        )
                    }
                }
            }
            item { Text("Preview", style = MaterialTheme.typography.titleSmall) }
            item {
                DashboardDynamicBlockContent(
                    preview,
                    windowClass,
                    editing = true,
                    viewModel = viewModel,
                    controlsEnabled = false,
                )
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Unassigned) {
                item {
                    DashboardUnassignedSelectionControls(definition, viewModel, dynamic.blockId, onChange = ::update)
                }
            }
            item {
                TextButton(onClick = { customize = !customize }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (customize) "Hide customization" else "Customize devices")
                }
            }
            if (customize) item { Text("Devices", style = MaterialTheme.typography.titleSmall) }
            if (customize) {
                items(preview.entities, key = { it.identity }) { entity ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(entity.title)
                        Text(
                            entity.entityId,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                update(definition.withFavorite(entity.identity, !entity.favorite))
                            }) { Text(if (entity.favorite) "Unfavorite" else "Favorite") }
                            TextButton(onClick = {
                                if (definition.source.kind == DashboardDynamicSourceKind.Unassigned) {
                                    update(
                                        viewModel.setUnassignedEntityVisible(
                                            definition,
                                            entity.identity,
                                            entity.hidden,
                                        ),
                                    )
                                } else {
                                    update(definition.withHidden(entity.identity, !entity.hidden))
                                }
                            }) { Text(if (entity.hidden) "Restore" else "Hide") }
                            TextButton(onClick = {
                                update(
                                    definition.withEntityOrder(
                                        moveDynamicId(
                                            preview.entities.map {
                                                it.identity
                                            },
                                            definition.overrides.entityOrder,
                                            entity.identity,
                                            -1,
                                        ),
                                    ),
                                )
                            }) { Text("Earlier") }
                            TextButton(onClick = {
                                update(
                                    definition.withEntityOrder(
                                        moveDynamicId(
                                            preview.entities.map {
                                                it.identity
                                            },
                                            definition.overrides.entityOrder,
                                            entity.identity,
                                            1,
                                        ),
                                    ),
                                )
                            }) { Text("Later") }
                        }
                        if (entity.variants.isNotEmpty()) {
                            DynamicEnumChoice(
                                "Card",
                                definition.overrides.presentationOverrides[entity.identity],
                                listOf<CardVariant?>(null) + entity.variants,
                            ) {
                                update(definition.withEntityPresentation(entity.identity, it))
                            }
                        }
                    }
                }
            }
            if (customize &&
                definition.source.kind == DashboardDynamicSourceKind.Rooms
            ) {
                item { Text("Rooms", style = MaterialTheme.typography.titleSmall) }
            }
            if (customize &&
                definition.source.kind == DashboardDynamicSourceKind.Rooms
            ) {
                items(preview.rooms, key = { it.areaId }) { room ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(room.title, Modifier.weight(1f))
                        TextButton(onClick = {
                            update(definition.withRoomHidden(room.areaId, !room.hidden))
                        }) { Text(if (room.hidden) "Restore" else "Hide") }
                        TextButton(onClick = {
                            update(
                                definition.withRoomOrder(
                                    moveDynamicId(
                                        preview.rooms.map {
                                            it.areaId
                                        },
                                        definition.overrides.roomOrder,
                                        room.areaId,
                                        -1,
                                    ),
                                ),
                            )
                        }) { Text("Earlier") }
                        TextButton(onClick = {
                            update(
                                definition.withRoomOrder(
                                    moveDynamicId(
                                        preview.rooms.map {
                                            it.areaId
                                        },
                                        definition.overrides.roomOrder,
                                        room.areaId,
                                        1,
                                    ),
                                ),
                            )
                        }) { Text("Later") }
                    }
                }
            }
            if (definition.source.kind == DashboardDynamicSourceKind.Rooms) {
                item {
                    TextButton(
                        onClick = { roomOverridesExpanded = !roomOverridesExpanded },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            if (roomOverridesExpanded) {
                                "Hide individual room settings"
                            } else {
                                "Customize individual rooms"
                            },
                        )
                    }
                }
            }
            if (roomOverridesExpanded && definition.source.kind == DashboardDynamicSourceKind.Rooms) {
                items(preview.roomCompositions, key = { it.areaId }) { room ->
                    val options = definition.roomOptions(room.areaId)
                    val designOverride = definition.overrides.roomOverrides[room.areaId]?.roomDesign
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(room.title, style = MaterialTheme.typography.titleSmall)
                        DashboardRoomDesignChoice(options.roomDesign, label = "Room composition") {
                            update(definition.withRoomDesignOverride(room.areaId, it))
                        }
                        if (designOverride != null) {
                            TextButton(onClick = {
                                val old = definition.overrides.roomOverrides[room.areaId] ?: return@TextButton
                                val next = old.copy(roomDesign = null)
                                val overrides = definition.overrides.roomOverrides.toMutableMap()
                                if (next ==
                                    pl.onegeekypal.homepilot.dashboard
                                        .DashboardDynamicRoomOverride()
                                ) {
                                    overrides.remove(room.areaId)
                                } else {
                                    overrides[room.areaId] = next
                                }
                                update(
                                    definition.copy(overrides = definition.overrides.copy(roomOverrides = overrides)),
                                )
                            }) { Text("Use inherited room design") }
                        }
                        DashboardChoicePicker(
                            "Device arrangement",
                            options.deviceLayout
                                .resolved(DashboardWindowClass.Narrow)
                                .flow
                                .toDynamicLayout(),
                            DashboardDynamicLayout.entries,
                        ) {
                            update(definition.withRoomDeviceLayout(room.areaId, it))
                        }
                        DynamicColumnsChoice(
                            "Device grid columns",
                            options.deviceLayout.resolved(DashboardWindowClass.Narrow).itemsAcross,
                        ) {
                            update(definition.withRoomDeviceColumns(room.areaId, it))
                        }
                        if (definition.presentation == DashboardDynamicPresentation.ExpandedRooms) {
                            DynamicEnumChoice(
                                "Device detail",
                                options.presentation,
                                listOf(
                                    DashboardDynamicPresentation.Standard,
                                    DashboardDynamicPresentation.Compact,
                                    DashboardDynamicPresentation.Detailed,
                                    DashboardDynamicPresentation.Categories,
                                ),
                            ) { update(definition.withRoomContentPresentation(room.areaId, it)) }
                        }
                        DynamicEnumChoice(
                            "Device appearance",
                            options.cardPresentation,
                            DashboardDynamicCardPresentation.entries,
                        ) {
                            update(definition.withRoomCardPresentation(room.areaId, it))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Allow this room to collapse", Modifier.weight(1f))
                            Switch(
                                options.collapsible,
                                onCheckedChange = { update(definition.withRoomCollapsible(room.areaId, it)) },
                            )
                        }
                        val resetFields =
                            definition.overrides.roomOverrides[room.areaId]
                                ?.resetFields()
                                .orEmpty()
                        if (resetFields.isNotEmpty()) {
                            Text(
                                "Use this block's defaults for ${resetFields.joinToString()}. Device-specific card choices stay unchanged.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { pendingRoomReset = room.areaId },
                            enabled = resetFields.isNotEmpty(),
                        ) { Text("Use this block's defaults") }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS)) {
                    OutlinedButton(onClick = { definition = dynamic.definition }, enabled = !saving) { Text("Reset") }
                    Button(enabled = !saving && validationError == null, onClick = {
                        val submitted = definition
                        saving = true
                        applyError = null
                        scope.launch {
                            val id = viewModel.saveDynamicBlock(dynamic.blockId, submitted)
                            saving = false
                            if (id.isEmpty()) {
                                applyError = "Block could not be applied"
                            } else if (!embedded) {
                                onDismiss()
                            }
                        }
                    }) { Text("Apply") }
                    if (!embedded) TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
                }
            }
            validationError?.let { error -> item { Text(error, color = MaterialTheme.colorScheme.error) } }
            applyError?.let { error -> item { Text(error, color = MaterialTheme.colorScheme.error) } }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS)) {
                    TextButton(onClick = { onDuplicate(dynamic.blockId) }) { Text("Duplicate") }
                    TextButton(
                        onClick = { onDelete(dynamic.blockId) },
                    ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
            if (saving) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
    }
    if (embedded) body() else ModalBottomSheet(onDismissRequest = onDismiss) { body() }
    pendingSource?.let { proposed ->
        AlertDialog(
            onDismissRequest = { pendingSource = null },
            title = { Text("Change generated source?") },
            text = {
                val nextPresentation =
                    if (proposed.kind ==
                        DashboardDynamicSourceKind.Rooms
                    ) {
                        DashboardDynamicPresentation.RoomSummaries
                    } else {
                        DashboardDynamicPresentation.Standard
                    }
                val changedSettings =
                    definition.overrideSummary() +
                        if (definition.presentation != nextPresentation) {
                            listOf(
                                if (proposed.kind ==
                                    DashboardDynamicSourceKind.Rooms
                                ) {
                                    "Room presentation (reset to Summary)"
                                } else {
                                    "Device detail (reset to Standard)"
                                },
                            )
                        } else {
                            emptyList()
                        }
                Text(
                    "Changing to ${proposed.kind.inspectorName()} resets ${changedSettings.joinToString()}. " +
                        "Other block settings remain unchanged.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    update(definition.withSource(proposed.kind, proposed.areaId))
                    pendingSource = null
                }) { Text("Change source") }
            },
            dismissButton = { TextButton(onClick = { pendingSource = null }) { Text("Cancel") } },
        )
    }
    pendingRoomReset?.let { areaId ->
        val fields =
            definition.overrides.roomOverrides[areaId]
                ?.resetFields()
                .orEmpty()
        val title = preview.roomCompositions.firstOrNull { it.areaId == areaId }?.title ?: "this room"
        AlertDialog(
            onDismissRequest = { pendingRoomReset = null },
            title = { Text("Use this block's defaults?") },
            text = {
                Text(
                    "This clears ${fields.joinToString()} for $title in this block. " +
                        "It does not change device-specific card variants.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    update(definition.resetRoomOptions(areaId))
                    pendingRoomReset = null
                }) { Text("Use block defaults") }
            },
            dismissButton = { TextButton(onClick = { pendingRoomReset = null }) { Text("Cancel") } },
        )
    }
}

private fun moveDynamicId(
    seed: List<String>,
    overrides: List<String>,
    id: String,
    direction: Int,
): List<String> {
    val ordered = (overrides + seed.filterNot { it in overrides } + id).distinct().toMutableList()
    val index = ordered.indexOf(id)
    val target = (index + direction).coerceIn(0, ordered.lastIndex)
    if (target != index) {
        ordered.removeAt(index)
        ordered.add(target, id)
    }
    return ordered
}

private data class PendingDynamicSource(
    val kind: DashboardDynamicSourceKind,
    val areaId: String?,
)

private fun DashboardDynamicBlockDefinition.hasOverrides(): Boolean =
    overrides.favoriteEntities.isNotEmpty() ||
        overrides.hiddenEntities.isNotEmpty() ||
        overrides.entityOrder.isNotEmpty() ||
        overrides.presentationOverrides.isNotEmpty() ||
        overrides.hiddenRooms.isNotEmpty() ||
        overrides.roomOrder.isNotEmpty() ||
        overrides.roomOverrides.isNotEmpty() ||
        source.kind == DashboardDynamicSourceKind.Unassigned

private fun DashboardDynamicBlockDefinition.overrideSummary(): List<String> =
    buildList {
        if (overrides.favoriteEntities.isNotEmpty()) add("favorites")
        if (overrides.hiddenEntities.isNotEmpty()) add("hidden devices")
        if (overrides.entityOrder.isNotEmpty()) add("device ordering")
        if (overrides.presentationOverrides.isNotEmpty()) add("device card variants")
        if (overrides.hiddenRooms.isNotEmpty()) add("hidden rooms")
        if (overrides.roomOrder.isNotEmpty()) add("room ordering")
        if (overrides.roomOverrides.isNotEmpty()) add("room-specific settings")
        if (source.kind == DashboardDynamicSourceKind.Unassigned) add("unassigned device selection")
    }

private fun DashboardDynamicRoomOverride.resetFields(): List<String> =
    buildList {
        if (deviceLayout != null) add("device arrangement")
        if (presentation != null) add("device detail")
        if (cardPresentation != null) add("device appearance")
        if (collapsible != null) add("room collapse")
        if (roomDesign != null) add("room composition")
    }

@Composable
private fun <T> DynamicEnumChoice(
    label: String,
    selected: T,
    options: List<T>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = {
            expanded = true
        }) { Text("$label: ${selected?.toString()?.substringAfterLast('.') ?: "Automatic"}") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = {
                    Text(
                        option?.toString()?.substringAfterLast('.') ?: "Automatic",
                    )
                }, onClick = {
                    onSelect(option)
                    expanded =
                        false
                })
            }
        }
    }
}

@Composable
private fun DynamicSourceChoice(
    selected: DashboardDynamicSourceKind,
    onSelect: (DashboardDynamicSourceKind) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("Source: ${selected.inspectorName()}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DashboardDynamicSourceKind.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.inspectorName()) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun DashboardDynamicSourceKind.inspectorName(): String =
    when (this) {
        DashboardDynamicSourceKind.Room -> "Room"
        DashboardDynamicSourceKind.Rooms -> "Rooms"
        DashboardDynamicSourceKind.Category -> "Lights"
        DashboardDynamicSourceKind.Unassigned -> "Unassigned devices"
    }

private fun DashboardDynamicSourceKind.inspectorExplanation(): String =
    when (this) {
        DashboardDynamicSourceKind.Room -> "Devices discovered from one selected Home Assistant room."
        DashboardDynamicSourceKind.Rooms -> "A collection of discovered rooms, shown as summaries or expanded controls."
        DashboardDynamicSourceKind.Category -> "Light controls discovered from Home Assistant."
        DashboardDynamicSourceKind.Unassigned -> "Non-light controls and sensors. Excludes hidden entries."
    }

@Composable
private fun DynamicRoomsPresentationChoice(
    selected: DashboardDynamicPresentation,
    onSelect: (DashboardDynamicPresentation) -> Unit,
) {
    val options =
        listOf(
            DashboardDynamicPresentation.RoomSummaries,
            DashboardDynamicPresentation.RoomControls,
            DashboardDynamicPresentation.ExpandedRooms,
        )
    var expanded by remember { mutableStateOf(false) }

    fun label(option: DashboardDynamicPresentation) =
        when (option) {
            DashboardDynamicPresentation.RoomSummaries -> "Summary"
            DashboardDynamicPresentation.RoomControls -> "Controls"
            DashboardDynamicPresentation.ExpandedRooms -> "Expanded"
            else -> option.toString().substringAfterLast('.')
        }
    Box {
        OutlinedButton(onClick = {
            expanded = true
        }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show rooms as: ${label(selected)}") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(label(option)) }, onClick = {
                    onSelect(option)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun DashboardRoomDesignChoice(
    selected: DashboardRoomDesign,
    label: String = "Room design",
    onSelect: (DashboardRoomDesign) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    fun name(value: DashboardRoomDesign) =
        when (value) {
            DashboardRoomDesign.Ledger -> "Ledger"
            DashboardRoomDesign.Panels -> "Panels"
            DashboardRoomDesign.DeviceGrid -> "Device grid"
        }

    fun description(value: DashboardRoomDesign) =
        when (value) {
            DashboardRoomDesign.Ledger -> "Compact rows with dividers and aligned actions"
            DashboardRoomDesign.Panels -> "One grouped room surface with plain device content"
            DashboardRoomDesign.DeviceGrid -> "Individual device tiles with clear state and actions"
        }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("$label: ${name(selected)}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DashboardRoomDesign.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(name(option))
                            Text(
                                description(option),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun DynamicColumnsChoice(
    label: String,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    DynamicEnumChoice(label, selected.coerceIn(1, 2), listOf(1, 2), onSelect)
}

private fun DashboardLayoutFlow.toDynamicLayout(): DashboardDynamicLayout =
    when (this) {
        DashboardLayoutFlow.Wrap -> DashboardDynamicLayout.Grid
        DashboardLayoutFlow.HorizontalScroll -> DashboardDynamicLayout.HorizontalScroll
        DashboardLayoutFlow.Stack, DashboardLayoutFlow.VerticalScroll -> DashboardDynamicLayout.List
    }
