package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.dashboard.DashboardBlockType
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardContainerUiState
import pl.onegeekypal.homepilot.dashboard.DashboardOverviewKind
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel

@Composable
internal fun DashboardOverviewEditor(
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
internal fun DashboardBlockingWarningIcon(blockId: String) {
    Icon(
        Icons.Default.WarningAmber,
        contentDescription = "Needs attention",
        tint = Color(0xFFFFA000),
        modifier = Modifier.semantics { testTag = "dashboardBlockWarning_$blockId" },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardCardEditorSheet(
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
