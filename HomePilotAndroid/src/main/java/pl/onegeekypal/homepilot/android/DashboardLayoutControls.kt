package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardLayoutFlow
import pl.onegeekypal.homepilot.dashboard.DashboardSummary
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.DashboardWindowClass
import pl.onegeekypal.homepilot.dashboard.maxItemsAcross

@Composable
internal fun DashboardResponsiveLayoutControls(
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
internal fun DashboardNumberPicker(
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
internal fun DashboardManagerSheet(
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
