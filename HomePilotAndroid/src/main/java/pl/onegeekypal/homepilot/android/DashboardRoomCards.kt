package pl.onegeekypal.homepilot.android

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.android.components.HPButton
import pl.onegeekypal.homepilot.android.components.HPButtonVariant
import pl.onegeekypal.homepilot.android.components.SectionHeader
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.DashboardRoomButtonUiState
import pl.onegeekypal.homepilot.dashboard.DashboardRoomCustomisationUiState
import pl.onegeekypal.homepilot.dashboard.DashboardRoomUiState
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.ROOM_LIGHTS_BUTTON
import pl.onegeekypal.homepilot.dashboard.RoomAccent
import pl.onegeekypal.homepilot.dashboard.RoomSensorKind
import pl.onegeekypal.homepilot.dashboard.WidgetSize
import pl.onegeekypal.homepilot.dashboard.WidgetSpecs

internal val roomCardSizes = listOf(WidgetSize.Small, WidgetSize.Wide, WidgetSize.Large)

/** Icons offered when customising a room, as `mdi:` names so iOS shows the same choice. */
internal val roomIconChoices =
    listOf(
        "mdi:sofa",
        "mdi:bed",
        "mdi:silverware-fork-knife",
        "mdi:stove",
        "mdi:shower",
        "mdi:toilet",
        "mdi:desk",
        "mdi:television",
        "mdi:baby",
        "mdi:washing-machine",
        "mdi:garage",
        "mdi:car",
        "mdi:door",
        "mdi:stairs",
        "mdi:flower",
        "mdi:tree",
        "mdi:dumbbell",
        "mdi:home",
    )

@Composable
internal fun RoomAccent?.color(onLightFill: Boolean = false): Color =
    when (this) {
        null, RoomAccent.Amber -> WidgetColors.pick(WidgetColors.amber, onLightFill)
        RoomAccent.Sage -> WidgetColors.pick(WidgetColors.sage, onLightFill)
        RoomAccent.Blue -> WidgetColors.pick(WidgetColors.blue, onLightFill)
        RoomAccent.Terracotta -> WidgetColors.pick(WidgetColors.terracotta, onLightFill)
        RoomAccent.Teal -> WidgetColors.pick(WidgetColors.teal, onLightFill)
        RoomAccent.Plum -> WidgetColors.pick(Color(0xFF8C6190) to Color(0xFFD9B3DC), onLightFill)
        RoomAccent.Graphite -> WidgetColors.pick(Color(0xFF6B6B6B) to Color(0xFFBDBDBD), onLightFill)
    }

/**
 * Home's rooms on the widget grid. A card opens its room; its buttons act without leaving Home.
 * Long-press for Customise, Size, Hide and Edit Page. In edit mode cards jiggle, hold-and-drag
 * reorders, ⊖ hides, the badge resizes and tapping a card customises it.
 */
@Composable
internal fun RoomCards(
    rooms: List<DashboardRoomUiState>,
    hiddenRooms: List<DashboardRoomUiState>,
    viewModel: DashboardViewModel,
    onOpen: (DashboardRoomUiState) -> Unit,
) {
    val page by viewModel.pageState.collectAsState()
    var customising by remember { mutableStateOf<String?>(null) }
    val sizes = rooms.map { shownWidgetSize(it.size) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader("Rooms") {
            if (page.isEditing && hiddenRooms.isNotEmpty()) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    HPButton(
                        text = "Show Rooms",
                        onClick = { menu = true },
                        variant = HPButtonVariant.Secondary,
                        icon = Icons.Default.Add,
                        modifier = Modifier.testTag("showHiddenRooms"),
                    )
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        hiddenRooms.forEach { room ->
                            DropdownMenuItem(
                                text = { Text(room.title) },
                                leadingIcon = { Icon(roomIcon(room.icon), contentDescription = null) },
                                onClick = {
                                    menu = false
                                    viewModel.setRoomHidden(room.areaId, false)
                                },
                            )
                        }
                    }
                }
            }
        }
        if (page.isEditing) {
            EditableRoomGrid(rooms, sizes, viewModel) { customising = it }
        } else {
            WidgetGrid(sizes) {
                rooms.forEachIndexed { index, room ->
                    // Keyed, so state and gestures follow their item when the grid reorders.
                    key(room.areaId) {
                        var menu by remember(room.areaId) { mutableStateOf(false) }
                        Box {
                            RoomCard(
                                room,
                                sizes[index],
                                viewModel,
                                onOpen = { onOpen(room) },
                                onLongPress = { menu = true },
                            )
                            RoomMenu(room, viewModel, menu, onDismiss = { menu = false }) { customising = room.areaId }
                        }
                    }
                }
            }
        }
    }
    customising?.let { areaId ->
        RoomCustomiseSheet(areaId, viewModel) { customising = null }
    }
}

@Composable
private fun RoomMenu(
    room: DashboardRoomUiState,
    viewModel: DashboardViewModel,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCustomise: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Customise Room…") }, onClick = {
            onDismiss()
            onCustomise()
        })
        HorizontalDivider()
        Text(
            "Size",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        roomCardSizes.forEach { size ->
            DropdownMenuItem(
                text = { Text(size.displayName + if (size == room.size) "  ✓" else "") },
                onClick = {
                    onDismiss()
                    viewModel.setRoomCardSize(room.areaId, size)
                },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text("Hide Room", color = MaterialTheme.colorScheme.error) },
            onClick = {
                onDismiss()
                viewModel.setRoomHidden(room.areaId, true)
            },
        )
        DropdownMenuItem(text = { Text("Edit Page") }, onClick = {
            onDismiss()
            viewModel.beginPageEditing()
        })
    }
}

// MARK: - Card

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RoomCard(
    room: DashboardRoomUiState,
    size: WidgetSize,
    viewModel: DashboardViewModel,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    interactive: Boolean = true,
) {
    val lightsOn = room.activeLightCount > 0
    val accent = room.accent.color(onLightFill = lightsOn)
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(22.dp)
    val background by animateColorAsState(
        if (lightsOn) lerp(accent, Color.White, if (dark) 0.6f else 0.82f) else MaterialTheme.colorScheme.surface,
        label = "roomFill",
    )
    val primary = if (lightsOn) Color.Black.copy(alpha = 0.86f) else MaterialTheme.colorScheme.onSurface
    val secondary = if (lightsOn) Color.Black.copy(alpha = 0.58f) else MaterialTheme.colorScheme.onSurfaceVariant
    val summary = roomSummary(room)
    val readings =
        listOfNotNull(
            room.temperature?.let { "${formatNumber(it)}°" },
            room.humidity?.let { "${it.toInt()}%" },
        ).joinToString(" · ").ifEmpty { null }
    val summaryColor = if (room.alert != null) MaterialTheme.colorScheme.error else secondary

    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(background)
            .then(if (lightsOn) Modifier else Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, shape))
            .then(
                if (interactive) {
                    Modifier.combinedClickable(
                        onClickLabel = "Open ${room.title}",
                        onLongClickLabel = "Room options",
                        onLongClick = onLongPress,
                        onClick = onOpen,
                    )
                } else {
                    Modifier
                },
            ).semantics {
                contentDescription = room.title
                stateDescription = summary
            }.padding(if (size == WidgetSize.Small) 12.dp else 14.dp)
            .testTag("roomCard_${room.areaId}"),
    ) {
        when (size) {
            WidgetSize.Small -> {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    RoomIconDisc(room, accent, lightsOn, 40)
                    Column(Modifier.weight(1f)) {
                        Text(
                            room.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            readings ?: summary,
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                if (readings ==
                                    null
                                ) {
                                    summaryColor
                                } else {
                                    secondary
                                },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            WidgetSize.Wide -> {
                Row(
                    Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RoomIconDisc(room, accent, lightsOn, 40)
                    Column(Modifier.weight(1f)) {
                        Text(
                            room.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(readings, summary).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = summaryColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    RoomButtons(room, viewModel, interactive, lightsOn, limit = 4)
                }
            }

            else -> {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        RoomIconDisc(room, accent, lightsOn, 44)
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            room.temperature?.let {
                                Text(
                                    "${formatNumber(it)}°",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primary,
                                )
                            }
                            room.humidity?.let {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.WaterDrop,
                                        contentDescription = null,
                                        tint = secondary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        " ${it.toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = secondary,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        room.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        maxLines = if (room.buttons.isEmpty()) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = summaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (room.buttons.isNotEmpty()) {
                        RoomButtons(room, viewModel, interactive, lightsOn, limit = 3)
                    }
                }
            }
        }
    }
}

private fun roomSummary(room: DashboardRoomUiState): String {
    room.alert?.let { return it }
    val parts = mutableListOf<String>()
    if (room.lightCount > 0) {
        parts +=
            if (room.activeLightCount > 0) {
                "${room.activeLightCount} ${if (room.activeLightCount == 1) "light" else "lights"} on"
            } else {
                "Lights off"
            }
    }
    if (room.openCount > 0) parts += "${room.openCount} open"
    if (parts.isEmpty()) return "${room.deviceCount} ${if (room.deviceCount == 1) "device" else "devices"}"
    return parts.joinToString(" · ")
}

@Composable
private fun RoomIconDisc(
    room: DashboardRoomUiState,
    accent: Color,
    lightsOn: Boolean,
    diameter: Int,
) {
    Box(
        Modifier.size(diameter.dp).clip(CircleShape).background(if (lightsOn) accent else accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            roomIcon(room.icon),
            contentDescription = null,
            tint = if (lightsOn) Color.White else accent,
            modifier =
                Modifier.size(
                    (
                        diameter *
                            0.5
                    ).dp,
                ),
        )
    }
}

@Composable
private fun RoomButtons(
    room: DashboardRoomUiState,
    viewModel: DashboardViewModel,
    interactive: Boolean,
    onFilled: Boolean,
    limit: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        room.buttons.take(limit).forEach { RoomQuickButton(it, room, viewModel, interactive, onFilled) }
    }
}

/** One round button on a room card: all the room's lights, or one device's quick action. */
@Composable
private fun RoomQuickButton(
    button: DashboardRoomButtonUiState,
    room: DashboardRoomUiState,
    viewModel: DashboardViewModel,
    interactive: Boolean,
    onFilled: Boolean,
) {
    val page by viewModel.pageState.collectAsState()
    val card = button.widget?.card
    val action = card?.let { WidgetSpecs.spec(it).quickAction }
    val active = if (button.isRoomLights) room.activeLightCount > 0 else card?.widgetIsActive == true
    val tint =
        if (button.isRoomLights) {
            WidgetColors.pick(WidgetColors.amber, onFilled)
        } else {
            card?.widgetTint(onFilled)
                ?: MaterialTheme.colorScheme.onSurfaceVariant
        }
    val enabled =
        interactive &&
            page.isConnected &&
            !page.isEditing &&
            card?.actionStatus != CardActionStatus.Pending &&
            (button.isRoomLights || action != null)
    var confirmUnlock by remember(button.id) { mutableStateOf(false) }
    val label =
        if (button.isRoomLights) {
            if (active) "Turn off lights in ${room.title}" else "Turn on lights in ${room.title}"
        } else {
            "${action?.label ?: "Control"} ${card?.semanticTitle.orEmpty()}"
        }
    IconButton(
        onClick = {
            if (button.isRoomLights) {
                viewModel.setRoomLights(room.areaId, room.activeLightCount == 0)
            } else if (card != null && action != null) {
                if (action.requiresConfirmation) confirmUnlock = true else viewModel.primaryAction(card.itemId)
            }
        },
        enabled = enabled,
        modifier =
            Modifier
                .size(44.dp)
                .semantics {
                    contentDescription = label
                }.testTag("roomButton_${room.areaId}_${button.id}"),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    when {
                        active -> tint
                        onFilled -> Color.Black.copy(alpha = 0.08f)
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (card?.actionStatus == CardActionStatus.Pending) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    if (button.isRoomLights) {
                        if (active) Icons.Default.Lightbulb else Icons.Outlined.Lightbulb
                    } else {
                        card?.widgetIcon() ?: Icons.Outlined.Lightbulb
                    },
                    contentDescription = null,
                    tint = if (active) Color.White else tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
    if (confirmUnlock && card != null) {
        UnlockConfirmation(card, onDismiss = { confirmUnlock = false }) {
            confirmUnlock = false
            viewModel.setPower(card.itemId, false)
        }
    }
}

// MARK: - Editing

@Composable
private fun EditableRoomGrid(
    rooms: List<DashboardRoomUiState>,
    sizes: List<WidgetSize>,
    viewModel: DashboardViewModel,
    onCustomise: (String) -> Unit,
) {
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    val currentRooms by rememberUpdatedState(rooms)
    val wiggle =
        rememberInfiniteTransition(label = "roomJiggle").animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(130), RepeatMode.Reverse),
            label = "roomJiggleAngle",
        )
    val context = LocalContext.current
    val reduceMotion =
        remember {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }
    WidgetGrid(sizes) {
        rooms.forEachIndexed { index, room ->
            // Keyed, so state and gestures follow their item when the grid reorders.
            key(room.areaId) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { bounds[room.areaId] = it.boundsInRoot() }
                        .rotate(if (reduceMotion) 0f else wiggle.value * if (index % 2 == 0) 1f else -1f)
                        .pointerInput(room.areaId) {
                            var pointer = Offset.Zero
                            detectDragGesturesAfterLongPress(
                                onDragStart = { start ->
                                    draggingId = room.areaId
                                    pointer = (bounds[room.areaId]?.topLeft ?: Offset.Zero) + start
                                },
                                onDragEnd = { draggingId = null },
                                onDragCancel = { draggingId = null },
                            ) { change, amount ->
                                change.consume()
                                pointer += amount
                                val target =
                                    bounds.entries
                                        .firstOrNull {
                                            it.key != room.areaId &&
                                                it.value.contains(pointer)
                                        }?.key
                                val targetIndex = currentRooms.indexOfFirst { it.areaId == target }
                                if (target != null && targetIndex >= 0) viewModel.moveRoom(room.areaId, targetIndex)
                            }
                        }.clickable(onClickLabel = "Customise ${room.title}") { onCustomise(room.areaId) }
                        .semantics {
                            contentDescription = "${room.title}, editing"
                            customActions =
                                listOf(
                                    CustomAccessibilityAction("Move earlier") {
                                        viewModel.moveRoom(room.areaId, (index - 1).coerceAtLeast(0))
                                        true
                                    },
                                    CustomAccessibilityAction("Move later") {
                                        viewModel.moveRoom(room.areaId, index + 1)
                                        true
                                    },
                                )
                        },
                ) {
                    RoomCard(room, sizes[index], viewModel, onOpen = {}, interactive = false)
                    EditBadge(
                        icon = Icons.Default.Remove,
                        label = "Hide ${room.title}",
                        modifier =
                            Modifier
                                .align(
                                    Alignment.TopStart,
                                ).offset((-10).dp, (-10).dp)
                                .testTag("roomHide_${room.areaId}"),
                    ) { viewModel.setRoomHidden(room.areaId, true) }
                    var menu by remember(room.areaId) { mutableStateOf(false) }
                    Box(Modifier.align(Alignment.BottomEnd).offset(8.dp, 8.dp)) {
                        EditBadge(
                            icon = Icons.Default.OpenInFull,
                            label = "Size, ${room.size.displayName}",
                            modifier = Modifier.testTag("roomSize_${room.areaId}"),
                        ) { menu = true }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            roomCardSizes.forEach { size ->
                                DropdownMenuItem(
                                    text = { Text(size.displayName + if (size == room.size) "  ✓" else "") },
                                    onClick = {
                                        menu = false
                                        viewModel.setRoomCardSize(room.areaId, size)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Customise sheet

/**
 * How one room card looks and what it does. Each change applies at once; inside edit mode it
 * joins the page's Undo and Done.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RoomCustomiseSheet(
    areaId: String,
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
) {
    val found = remember(areaId) { viewModel.roomCustomisation(areaId) }
    if (found == null) {
        androidx.compose.runtime.LaunchedEffect(areaId) { onDismiss() }
        return
    }
    val loaded: DashboardRoomCustomisationUiState = found
    val page by viewModel.pageState.collectAsState()
    var size by remember { mutableStateOf(page.rooms.firstOrNull { it.areaId == areaId }?.size ?: WidgetSize.Large) }
    var icon by remember { mutableStateOf(loaded.options.icon) }
    var accent by remember { mutableStateOf(loaded.options.accent) }
    var temperature by remember { mutableStateOf(loaded.temperatureSensorEntityId) }
    var humidity by remember { mutableStateOf(loaded.humiditySensorEntityId) }
    val buttons = remember { mutableStateListOf<String>().apply { addAll(loaded.buttonEntityIds) } }
    var confirmReset by remember { mutableStateOf(false) }

    fun saveButtons() = viewModel.setRoomButtons(areaId, buttons.toList())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .testTag("roomCustomiseSheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    loaded.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("roomCustomiseDone")) { Text("Done") }
            }

            SheetLabel("Size")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().testTag("roomCustomiseSize")) {
                roomCardSizes.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = size == option,
                        onClick = {
                            size = option
                            viewModel.setRoomCardSize(areaId, option)
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, roomCardSizes.size),
                    ) { Text(option.displayName) }
                }
            }

            SheetLabel("Colour")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf<RoomAccent?>(null) + RoomAccent.entries).forEach { option ->
                    val selected = accent == option
                    Box(
                        Modifier
                            .size(44.dp)
                            .clickable(onClickLabel = option?.name ?: "Automatic") {
                                accent = option
                                viewModel.setRoomCardAccent(areaId, option)
                            }.semantics { stateDescription = if (selected) "Selected" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(32.dp)
                                .then(
                                    if (selected) {
                                        Modifier
                                            .border(
                                                2.5.dp,
                                                MaterialTheme.colorScheme.onSurface,
                                                CircleShape,
                                            ).padding(4.dp)
                                    } else {
                                        Modifier
                                    },
                                ).clip(CircleShape)
                                .background(option.color()),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (option ==
                                null
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }

            SheetLabel("Icon")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (listOf<String?>(null) + roomIconChoices).forEach { choice ->
                    val selected = icon == choice
                    val tint = accent.color()
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) tint else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            .clickable(onClickLabel = choice?.removePrefix("mdi:") ?: "Automatic") {
                                icon = choice
                                viewModel.setRoomCardIcon(areaId, choice)
                            }.semantics { stateDescription = if (selected) "Selected" else "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (choice == null) Icons.Default.AutoAwesome else roomIcon(choice),
                            contentDescription = null,
                            tint = if (selected) Color.White else tint,
                        )
                    }
                }
            }

            SheetLabel("Readings")
            SensorPicker("Temperature", temperature, loaded.temperatureSensors.map { it.entityId to it.title }) {
                temperature = it
                viewModel.setRoomSensor(areaId, RoomSensorKind.Temperature, it)
            }
            SensorPicker("Humidity", humidity, loaded.humiditySensors.map { it.entityId to it.title }) {
                humidity = it
                viewModel.setRoomSensor(areaId, RoomSensorKind.Humidity, it)
            }
            Text(
                "Automatic uses the room's first sensor, then its thermostat.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SheetLabel("Buttons")

            fun title(id: String) =
                if (id ==
                    ROOM_LIGHTS_BUTTON
                ) {
                    "All Lights"
                } else {
                    loaded.buttonDevices.firstOrNull { it.entityId == id }?.title
                        ?: id
                }
            buttons.forEachIndexed { index, id ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(title(id), modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        buttons.add(index - 1, buttons.removeAt(index))
                        saveButtons()
                    }, enabled = index > 0) {
                        Icon(
                            Icons.Default.KeyboardArrowUp,
                            contentDescription = "Move ${title(id)} up",
                        )
                    }
                    IconButton(onClick = {
                        buttons.add(index + 1, buttons.removeAt(index))
                        saveButtons()
                    }, enabled = index < buttons.size - 1) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move ${title(id)} down")
                    }
                    IconButton(onClick = {
                        buttons.removeAt(index)
                        saveButtons()
                    }) { Icon(Icons.Default.Close, contentDescription = "Remove ${title(id)}") }
                }
            }
            if (buttons.size < 4) {
                var menu by remember { mutableStateOf(false) }
                Box {
                    FilledTonalButton(onClick = {
                        menu = true
                    }, modifier = Modifier.testTag("roomCustomiseAddButton")) { Text("Add Button") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (loaded.hasLights && ROOM_LIGHTS_BUTTON !in buttons) {
                            DropdownMenuItem(text = { Text("All Lights") }, onClick = {
                                menu = false
                                buttons += ROOM_LIGHTS_BUTTON
                                saveButtons()
                            })
                        }
                        loaded.buttonDevices.filter { it.entityId !in buttons }.forEach { device ->
                            DropdownMenuItem(text = { Text(device.title) }, onClick = {
                                menu = false
                                buttons += device.entityId
                                saveButtons()
                            })
                        }
                    }
                }
            }
            Text(
                "Up to four one-tap buttons. Large cards show three, Wide cards four, Small cards none.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TextButton(onClick = { confirmReset = true }, modifier = Modifier.testTag("roomCustomiseReset")) {
                Text("Reset to Automatic", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset ${loaded.title}?") },
            text = { Text("Size, colour, icon, readings and buttons go back to automatic.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    viewModel.resetRoomCard(areaId)
                    onDismiss()
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SensorPicker(
    title: String,
    selected: String?,
    options: List<Pair<String, String>>,
    onSelect: (String?) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = options.isNotEmpty()) { menu = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Box {
            Text(
                options.firstOrNull { it.first == selected }?.second ?: "Automatic",
                color =
                    if (options.isEmpty()) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Automatic") }, onClick = {
                    menu = false
                    onSelect(null)
                })
                options.forEach { (id, name) ->
                    DropdownMenuItem(text = { Text(name) }, onClick = {
                        menu = false
                        onSelect(id)
                    })
                }
            }
        }
    }
}
