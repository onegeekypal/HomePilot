package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardEntityCandidate
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass

@Composable
internal fun DashboardStudio(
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
