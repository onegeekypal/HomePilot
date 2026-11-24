package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicBlockDefinition
import pl.onegeekypal.homepilot.dashboard.DashboardDynamicSourceKind
import pl.onegeekypal.homepilot.dashboard.DashboardEntitySelectionMode
import pl.onegeekypal.homepilot.dashboard.DashboardTemplate
import pl.onegeekypal.homepilot.dashboard.DashboardTemplateDraft
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.dashboardWindowClassForWidth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardTemplateGallery(
    viewModel: DashboardViewModel,
    onDismiss: () -> Unit,
    onAdded: () -> Unit,
) {
    val ui by viewModel.uiState.collectAsState()
    viewModel.editorState.collectAsState().value
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf<DashboardTemplateDraft?>(null) }
    var name by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val current = draft
    val sameServer = current == null || current.connectionId == ui.instanceId

    ModalBottomSheet(
        onDismissRequest = { if (!adding) onDismiss() },
        sheetState =
            rememberModalBottomSheetState(
                skipPartiallyExpanded = true,
                confirmValueChange = { !adding },
            ),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val windowClass = dashboardWindowClassForWidth((maxWidth - 32.dp).value.toDouble())
            val previews = current?.let(viewModel::previewTemplate).orEmpty()
            LazyColumn(
                contentPadding = PaddingValues(DashboardDesign.spaceM),
                verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
            ) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            current?.template?.title ?: "New dashboard",
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismiss, enabled = !adding) { Text("Cancel") }
                    }
                }
                if (current == null) {
                    items(DashboardTemplate.entries, key = { it.name }) { template ->
                        OutlinedButton(
                            onClick = {
                                draft = viewModel.newTemplateDraft(template)
                                name = draft?.dashboard?.name.orEmpty()
                                error = null
                            },
                            enabled = ui.instanceId != null,
                            modifier =
                                Modifier.fillMaxWidth().semantics {
                                    contentDescription =
                                        "dashboardTemplate-${template.name}"
                                },
                        ) {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(template.title, style = MaterialTheme.typography.titleMedium)
                                Text(template.subtitle, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                } else {
                    item {
                        TextButton(onClick = {
                            draft = null
                            error = null
                        }, enabled = !adding) { Text("Choose another template") }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Dashboard name") },
                            enabled = !adding,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "dashboardNewName" },
                        )
                        Text(
                            "Creates an editable copy. Your existing dashboards stay unchanged.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item {
                        if (!sameServer) {
                            Text(
                                "The Home Assistant server changed. Choose a template again.",
                                color = MaterialTheme.colorScheme.error,
                            )
                        } else {
                            ui.discoveryNotice?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    current.dashboard.containers
                        .firstOrNull {
                            it.dynamicDefinition?.source?.kind == DashboardDynamicSourceKind.Unassigned
                        }?.let { block ->
                            item {
                                Text("Unassigned devices", style = MaterialTheme.typography.titleMedium)
                                DashboardUnassignedSelectionControls(
                                    definition = requireNotNull(block.dynamicDefinition),
                                    viewModel = viewModel,
                                    blockId = "gallery:${block.id}",
                                    enabled = !adding && sameServer,
                                    onChange = { draft = draft?.withUnassignedDefinition(it) },
                                )
                            }
                        }
                    item {
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Button(
                            onClick = {
                                if (!adding) {
                                    adding = true
                                    error = null
                                    scope.launch {
                                        try {
                                            val result = viewModel.addTemplateDashboard(current, name)
                                            if (result.succeeded) {
                                                onAdded()
                                            } else {
                                                error = result.errorMessage ?: "Dashboard could not be added"
                                            }
                                        } finally {
                                            adding = false
                                        }
                                    }
                                }
                            },
                            enabled = !adding && sameServer && name.isNotBlank(),
                            modifier =
                                Modifier.fillMaxWidth().semantics {
                                    contentDescription = "dashboardTemplateAdd"
                                },
                        ) { Text(if (adding) "Adding…" else "Add dashboard") }
                    }
                    item {
                        HorizontalDivider()
                        Text("Preview", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Device controls are disabled in this preview.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (current.template == DashboardTemplate.Blank) {
                            Text(
                                "Add this blank dashboard, then open the editor to add content.",
                                Modifier.padding(vertical = 24.dp),
                            )
                        }
                    }
                    items(previews.filterNot { it.definition.isHiddenBySelection }, key = { it.blockId }) { preview ->
                        DashboardDynamicBlockContent(
                            preview,
                            windowClass,
                            editing = true,
                            viewModel = viewModel,
                            controlsEnabled = false,
                        )
                    }
                }
            }
        }
    }
}

/** These switches select dashboard visibility, never physical device power. */
@Composable
internal fun DashboardUnassignedSelectionControls(
    definition: DashboardDynamicBlockDefinition,
    viewModel: DashboardViewModel,
    blockId: String,
    enabled: Boolean = true,
    onChange: (DashboardDynamicBlockDefinition) -> Unit,
) {
    val ui by viewModel.uiState.collectAsState()
    viewModel.editorState.collectAsState().value
    var expanded by remember { mutableStateOf(false) }
    var showIndividuals by remember { mutableStateOf(false) }
    val options = viewModel.previewDynamicBlock(blockId, definition).entities

    fun label(mode: DashboardEntitySelectionMode) =
        when (mode) {
            DashboardEntitySelectionMode.ShowAll -> "Show all"
            DashboardEntitySelectionMode.ShowNone -> "Show none"
            DashboardEntitySelectionMode.Pick -> "Pick devices"
        }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = enabled,
            ) { Text(label(definition.unassignedSelection.mode)) }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DashboardEntitySelectionMode.entries.forEach { mode ->
                    DropdownMenuItem(text = { Text(label(mode)) }, onClick = {
                        onChange(definition.withSelectionMode(mode))
                        expanded = false
                    })
                }
            }
        }
        Text(
            when (definition.unassignedSelection.mode) {
                DashboardEntitySelectionMode.ShowAll -> "Show current and new entries. Switching changes visibility."
                DashboardEntitySelectionMode.ShowNone -> "Hide this section. Restore it in the editor."
                DashboardEntitySelectionMode.Pick -> "Show only selected entries. New entries stay hidden."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = {
                onChange(definition.withSelectionMode(DashboardEntitySelectionMode.ShowAll))
            }, enabled = enabled) { Text("Show all") }
            TextButton(onClick = {
                onChange(definition.withSelectionMode(DashboardEntitySelectionMode.ShowNone))
            }, enabled = enabled) { Text("Hide all") }
        }
        TextButton(onClick = { showIndividuals = !showIndividuals }, enabled = enabled) {
            Text(if (showIndividuals) "Hide individual choices" else "Choose individual controls and sensors")
        }
        if (showIndividuals) {
            options.forEach { entity ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(entity.title)
                        Text(
                            entity.entityId,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = !entity.hidden,
                        enabled = enabled && ui.canSelectDynamicEntities,
                        onCheckedChange = {
                            onChange(
                                viewModel.setUnassignedEntityVisible(definition, entity.identity, it),
                            )
                        },
                    )
                }
            }
            if (!ui.canSelectDynamicEntities) {
                Text(
                    "Connect and wait for room and device information to select individual entries. You can still choose a visibility mode.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
