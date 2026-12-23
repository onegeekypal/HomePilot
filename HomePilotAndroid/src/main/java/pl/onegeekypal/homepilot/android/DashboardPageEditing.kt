package pl.onegeekypal.homepilot.android

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.android.components.HPButton
import pl.onegeekypal.homepilot.android.components.HPButtonVariant
import pl.onegeekypal.homepilot.dashboard.DashboardPageSectionUiState
import pl.onegeekypal.homepilot.dashboard.DashboardPageUiState
import pl.onegeekypal.homepilot.dashboard.DashboardRoute
import pl.onegeekypal.homepilot.dashboard.DashboardRouteKind
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.WidgetSize

/** Shown while editing: Undo on the left, Done on the right, like the home screen. */
@Composable
internal fun EditingBar(
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
) {
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            onClick = viewModel::undoPageEditing,
            enabled = page.canUndo,
            modifier = Modifier.testTag("pageEditUndo"),
        ) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null)
            Spacer(Modifier.size(Space.x4))
            Text("Undo")
        }
        Spacer(Modifier.weight(1f))
        if (page.route.kind == DashboardRouteKind.Custom) {
            Box {
                TextButton(
                    onClick = { menu = true },
                    modifier = Modifier.testTag("customDashboardOptions"),
                ) { Text("Dashboard") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Rename Dashboard") }, onClick = {
                        menu = false
                        rename = page.title
                    })
                    DropdownMenuItem(text = {
                        Text(
                            "Delete Dashboard",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }, onClick = {
                        menu = false
                        confirmDelete = true
                    })
                }
            }
        } else {
            Text(
                "Hold and drag to arrange",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        HPButton(
            text = "Done",
            onClick = {
                saving = true
                scope.launch {
                    viewModel.finishPageEditing()
                    saving = false
                }
            },
            enabled = !saving,
            modifier = Modifier.testTag("pageEditDone"),
        )
    }
    rename?.let { current ->
        RenameDialog("Rename Dashboard", current, onDismiss = { rename = null }) { name ->
            page.route.id?.let { viewModel.renameCustomDashboard(it, name) }
            rename = null
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete “${page.title}”?") },
            text = { Text("Its layout is removed. Your devices and Home Assistant are not affected.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    page.route.id?.let(viewModel::deleteCustomDashboard)
                }) { Text("Delete Dashboard", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** Rename or delete a custom dashboard section while editing. */
@Composable
internal fun CustomSectionHeader(
    section: DashboardPageSectionUiState,
    viewModel: DashboardViewModel,
) {
    var menu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.testTag("sectionOptions_${section.id}")) {
                Icon(Icons.Default.MoreVert, contentDescription = "Section options")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Rename Section") }, onClick = {
                    menu = false
                    rename = section.title.orEmpty()
                })
                DropdownMenuItem(text = { Text("Delete Section", color = MaterialTheme.colorScheme.error) }, onClick = {
                    menu = false
                    viewModel.removeCustomSection(section.id)
                })
            }
        }
    }
    rename?.let { current ->
        RenameDialog("Rename Section", current, onDismiss = { rename = null }) { title ->
            viewModel.renameCustomSection(section.id, title)
            rename = null
        }
    }
}

@Composable
private fun RenameDialog(
    title: String,
    initial: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                label = { Text("Name") },
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Jiggle mode for one section: ⊖ removes, the size badge picks a shape, and holding then dragging
 * a widget over another reorders the grid live. Screen readers get "Move earlier/later" actions.
 */
@Composable
internal fun EditableSectionGrid(
    section: DashboardPageSectionUiState,
    viewModel: DashboardViewModel,
    onAdd: () -> Unit,
) {
    val bounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    val currentSection by rememberUpdatedState(section)
    val sizes = section.widgets.map { shownWidgetSize(it.size) } + shownWidgetSize(WidgetSize.Small)
    val wiggle =
        rememberInfiniteTransition(label = "jiggle").animateFloat(
            initialValue = -1.2f,
            targetValue = 1.2f,
            animationSpec = infiniteRepeatable(tween(130), RepeatMode.Reverse),
            label = "jiggleAngle",
        )
    // "Remove animations" in system settings sets the animator scale to 0: then widgets don't jiggle.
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
        section.widgets.forEachIndexed { index, widget ->
            // Keyed, so state and gestures follow their item when the grid reorders.
            key(widget.id) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { bounds[widget.id] = it.boundsInRoot() }
                        .rotate(if (reduceMotion) 0f else wiggle.value * if (index % 2 == 0) 1f else -1f)
                        .scale(if (draggingId == widget.id) 1.05f else 1f)
                        .pointerInput(widget.id) {
                            var pointer = Offset.Zero
                            detectDragGesturesAfterLongPress(
                                onDragStart = { start ->
                                    draggingId = widget.id
                                    pointer = (bounds[widget.id]?.topLeft ?: Offset.Zero) + start
                                },
                                onDragEnd = { draggingId = null },
                                onDragCancel = { draggingId = null },
                            ) { change, amount ->
                                change.consume()
                                pointer += amount
                                val target =
                                    bounds.entries
                                        .firstOrNull {
                                            it.key != widget.id &&
                                                it.value.contains(
                                                    pointer,
                                                )
                                        }?.key
                                val targetIndex = currentSection.widgets.indexOfFirst { it.id == target }
                                if (target != null &&
                                    targetIndex >= 0
                                ) {
                                    viewModel.moveWidget(currentSection.id, widget.id, targetIndex)
                                }
                            }
                        }.semantics {
                            contentDescription = "${widget.card.semanticTitle}, editing"
                            customActions =
                                listOf(
                                    CustomAccessibilityAction("Move earlier") {
                                        viewModel.moveWidget(section.id, widget.id, (index - 1).coerceAtLeast(0))
                                        true
                                    },
                                    CustomAccessibilityAction("Move later") {
                                        viewModel.moveWidget(section.id, widget.id, index + 1)
                                        true
                                    },
                                )
                        },
                ) {
                    DashboardWidget(
                        card = widget.card,
                        size = sizes[index],
                        viewModel = viewModel,
                        roomName = widget.roomName,
                        history = widget.history,
                        interactive = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    EditBadge(
                        icon = Icons.Default.Remove,
                        label = "Remove ${widget.card.semanticTitle}",
                        modifier =
                            Modifier
                                .align(
                                    Alignment.TopStart,
                                ).offset((-10).dp, (-10).dp)
                                .testTag("editRemove_${widget.id}"),
                    ) { viewModel.removeWidget(section.id, widget.id) }
                    if (widget.supportedSizes.size > 1) {
                        var menu by remember(widget.id) { mutableStateOf(false) }
                        Box(Modifier.align(Alignment.BottomEnd).offset(8.dp, 8.dp)) {
                            EditBadge(
                                icon = Icons.Default.OpenInFull,
                                label = "Size, ${widget.size.displayName}",
                                modifier = Modifier.testTag("editSize_${widget.id}"),
                            ) { menu = true }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                widget.supportedSizes.forEach { size ->
                                    DropdownMenuItem(
                                        text = { Text(size.displayName + if (size == widget.size) "  ✓" else "") },
                                        onClick = {
                                            menu = false
                                            viewModel.setWidgetSize(section.id, widget.id, size)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .clip(Radius.lgShape)
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), Radius.lgShape)
                .clickable(onClickLabel = "Add devices", onClick = onAdd)
                .testTag("editAdd_${section.id}"),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(6.dp))
                Text("Add", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
internal fun EditBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(48.dp)
            .clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(HomePilotTheme.colors.text),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = HomePilotTheme.colors.card, modifier = Modifier.size(16.dp))
        }
    }
}

// MARK: - Add devices

/** Pick devices to add, grouped by room and searchable. Devices already in the section are left out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddWidgetSheet(
    section: DashboardPageSectionUiState,
    route: DashboardRoute,
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
) {
    // Candidates follow the page: a room offers its devices, a category its kinds.
    val offered = remember(route) { viewModel.addCandidates() }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    val present = section.widgets.map { it.card.entityId }.toSet()
    val candidates =
        offered.filter { candidate ->
            candidate.entityId !in present &&
                (
                    query.isBlank() ||
                        candidate.title.contains(query, true) ||
                        candidate.areaName.orEmpty().contains(query, true)
                )
        }
    val groups = candidates.groupBy { it.areaName ?: "No room" }.toSortedMap(compareBy({ it == "No room" }, { it }))
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.x16).testTag("addWidgetSheet")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Add Devices",
                    style = HomePilotType.title,
                    modifier = Modifier.weight(1f),
                )
                HPButton(
                    text = if (selected.isEmpty()) "Add" else "Add ${selected.size}",
                    onClick = {
                        viewModel.addWidgets(section.id, selected.toList())
                        onDismiss()
                    },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.testTag("addWidgetsConfirm"),
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Devices and rooms") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = Space.x8),
            )
            if (groups.isEmpty()) {
                Text(
                    if (query.isBlank()) "All matching devices are already on this page." else "No matching devices.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Space.x24),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
                groups.forEach { (room, items) ->
                    item(key = "room:$room") {
                        Text(
                            room,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Space.x12, bottom = Space.x4),
                        )
                    }
                    items(items.sortedBy { it.title }, key = { it.entityId }) { candidate ->
                        val isSelected = candidate.entityId in selected
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected =
                                        if (isSelected) selected - candidate.entityId else selected + candidate.entityId
                                }.heightIn(min = 56.dp)
                                .testTag("addCandidate_${candidate.entityId}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(candidate.title)
                                Text(
                                    candidate.deviceType,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Selected" else null,
                                tint =
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

// MARK: - New dashboard

private enum class DashboardStart(
    val label: String,
) {
    Empty("Empty"),
    Room("A room"),
    Category("A category"),
}

/** New dashboard in three choices: a name, an icon, and what to start from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewDashboardSheet(
    page: DashboardPageUiState,
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf(dashboardIconKeys.first()) }
    var start by remember { mutableStateOf(DashboardStart.Empty) }
    var choice by remember { mutableStateOf<DashboardRoute?>(null) }
    var creating by remember { mutableStateOf(false) }
    var choiceMenu by remember { mutableStateOf(false) }
    val options =
        page.navigation.filter {
            it.route.kind == if (start == DashboardStart.Room) DashboardRouteKind.Room else DashboardRouteKind.Category
        }
    val canCreate = name.isNotBlank() && !creating && (start == DashboardStart.Empty || choice != null)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(Space.x16).testTag("newDashboardSheet"),
            verticalArrangement = Arrangement.spacedBy(Space.x16),
        ) {
            Text("New Dashboard", style = HomePilotType.title)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(50) },
                label = { Text("Name") },
                placeholder = { Text("Evening, Kids' rooms, Garden…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("newDashboardName"),
            )
            Text("Icon", style = MaterialTheme.typography.labelLarge)
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.heightIn(max = 140.dp),
                verticalArrangement = Arrangement.spacedBy(Space.x8),
                horizontalArrangement = Arrangement.spacedBy(Space.x8),
            ) {
                items(dashboardIconKeys) { key ->
                    val chosen = key == icon
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (chosen) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                        .copy(
                                            alpha = 0.12f,
                                        )
                                },
                            ).clickable(onClickLabel = key) { icon = key },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            dashboardIcon(key),
                            contentDescription = key,
                            tint =
                                if (chosen) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                        )
                    }
                }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                DashboardStart.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = start == option,
                        onClick = {
                            start = option
                            choice = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, DashboardStart.entries.size),
                    ) { Text(option.label) }
                }
            }
            if (start != DashboardStart.Empty) {
                Box {
                    OutlinedButton(onClick = { choiceMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(options.firstOrNull { it.route == choice }?.title ?: "Choose…")
                    }
                    DropdownMenu(expanded = choiceMenu, onDismissRequest = { choiceMenu = false }) {
                        options.forEach { entry ->
                            DropdownMenuItem(text = { Text(entry.title) }, onClick = {
                                choice = entry.route
                                choiceMenu = false
                            })
                        }
                    }
                }
            }
            Text(
                if (start ==
                    DashboardStart.Empty
                ) {
                    "Add devices with Edit after creating it."
                } else {
                    "Its devices are copied in; you can rearrange or remove them afterwards."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.x8)) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Button(
                    onClick = {
                        creating = true
                        scope.launch {
                            val created =
                                viewModel.createCustomDashboard(
                                    name,
                                    icon,
                                    if (start ==
                                        DashboardStart.Empty
                                    ) {
                                        null
                                    } else {
                                        choice
                                    },
                                )
                            creating = false
                            if (created != null) onDismiss()
                        }
                    },
                    enabled = canCreate,
                    modifier = Modifier.testTag("newDashboardCreate"),
                ) { Text("Create") }
            }
        }
    }
}

/**
 * Shown when a layout change could not be saved, or the saved layout file can't be read. For an
 * unreadable file the only way forward is an explicit reset, so it asks first.
 */
@Composable
internal fun LayoutErrorBanner(
    message: String,
    isUnsupportedFile: Boolean,
    viewModel: DashboardViewModel,
) {
    val scope = rememberCoroutineScope()
    var confirmReset by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(Radius.lgShape)
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(Space.x16)
            .testTag("layoutErrorBanner"),
        verticalArrangement = Arrangement.spacedBy(Space.x8),
    ) {
        Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        if (isUnsupportedFile) {
            HPButton(
                text = "Reset Page Layouts",
                onClick = { confirmReset = true },
                variant = HPButtonVariant.Destructive,
                modifier = Modifier.testTag("layoutErrorReset"),
            )
        } else {
            HPButton(
                text = "Dismiss",
                onClick = { viewModel.dismissError() },
                variant = HPButtonVariant.Secondary,
                modifier = Modifier.testTag("layoutErrorDismiss"),
            )
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset page layouts?") },
            text = {
                Text(
                    "Favourites, page changes, room cards and custom dashboards go back to the defaults for " +
                        "every connection. Your devices and Home Assistant are not affected.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    scope.launch { viewModel.resetPageLayouts() }
                }) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

/**
 * Asked before something ends layout editing (changing connection, signing in again): save,
 * discard or keep editing, as on iOS. It only continues once the edits are saved or discarded.
 */
@Composable
internal fun DashboardEditExitDialog(
    viewModel: DashboardViewModel,
    message: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    val page by viewModel.pageState.collectAsState()
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save dashboard changes?") },
        text = { Text(page.error ?: message) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(
                    enabled = !saving,
                    onClick = {
                        saving = true
                        scope.launch {
                            val saved = viewModel.finishPageEditing()
                            saving = false
                            // A failed save keeps the dialog open with the error, so nothing is lost.
                            if (saved) onContinue()
                        }
                    },
                    modifier = Modifier.testTag("editExitSave"),
                ) { Text("Save and Continue") }
                TextButton(
                    onClick = {
                        viewModel.cancelPageEditing()
                        onContinue()
                    },
                    modifier = Modifier.testTag("editExitDiscard"),
                ) { Text("Discard and Continue", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("editExitKeep")) { Text("Keep Editing") }
            }
        },
    )
}
