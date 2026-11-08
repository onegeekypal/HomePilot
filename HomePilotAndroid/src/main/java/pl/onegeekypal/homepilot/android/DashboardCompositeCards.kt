package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.dashboard.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardCompositeCardFace(
    card: DashboardCard,
    size: DashboardCardSize,
    editing: Boolean,
    viewModel: DashboardViewModel,
    detailsState: MutableState<Boolean>? = null,
) {
    val localDetailsState = remember(card.itemId) { mutableStateOf(false) }
    val resolvedDetailsState = detailsState ?: localDetailsState
    var details by resolvedDetailsState
    val ui by viewModel.uiState.collectAsState()
    val current = ui.cards.firstOrNull { it.itemId == card.itemId } ?: card
    val composite = current.composite
    val count =
        if (size == DashboardCardSize.Small ||
            LocalDensity.current.fontScale > 1.3f
        ) {
            0
        } else if (size == DashboardCardSize.Medium) {
            1
        } else {
            3
        }
    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (current.title.isNotEmpty()) Text(current.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        if (current.gaugeState != null) {
            GaugeContent(requireNotNull(current.gaugeState), size != DashboardCardSize.Small)
        } else {
            if (current.displayState.isNotEmpty()) {
                Text(
                    current.displayState,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                )
            }
            if (size != DashboardCardSize.Small &&
                composite?.canControlGroup == true
            ) {
                GroupButtons(current, editing, viewModel)
            }
            val primary = composite?.members?.firstOrNull { it.entityId == composite.primaryEntityId }
            if (size != DashboardCardSize.Small &&
                primary?.kind in listOf(DashboardCardKind.Light, DashboardCardKind.Toggle, DashboardCardKind.Fan)
            ) {
                OutlinedButton(
                    { viewModel.memberPrimaryAction(card.itemId, requireNotNull(primary).entityId) },
                    enabled =
                        !editing && !ui.isEditing && ui.isConnected && current.actionStatus != CardActionStatus.Pending,
                ) {
                    Text(
                        if (primary?.isOn ==
                            true
                        ) {
                            "Turn off"
                        } else {
                            "Turn on"
                        },
                    )
                }
            }
            composite?.members?.take(count)?.forEach { member ->
                Row {
                    Text(
                        member.semanticTitle,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                    )
                    Text(member.displayState, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(
            {
                details = true
            },
            enabled = !editing,
            modifier =
                Modifier
                    .heightIn(
                        min = 44.dp,
                    ).testTag("dashboardCardDetails_${card.itemId}"),
        ) {
            Text("Details")
        }
    }
    if (details) {
        ModalBottomSheet(onDismissRequest = {
            details = false
        }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { Text(current.semanticTitle, style = MaterialTheme.typography.headlineSmall) }
                current.gaugeState?.let { gauge -> item { GaugeContent(gauge, true) } }
                if (composite?.isLive == true) item { Text("Live selection includes future matching entities.") }
                if (composite?.canControlGroup ==
                    true
                ) {
                    item { GroupButtons(current, editing || ui.isEditing, viewModel) }
                }
                items(composite?.members.orEmpty(), key = { it.entityId }) { member ->
                    Column {
                        Text(member.semanticTitle, style = MaterialTheme.typography.titleMedium)
                        Text("${member.entityId} · ${member.displayState}", style = MaterialTheme.typography.bodySmall)
                        MemberControls(
                            member,
                            !editing &&
                                !ui.isEditing &&
                                ui.isConnected &&
                                current.actionStatus !=
                                CardActionStatus.Pending,
                            viewModel,
                        )
                    }
                }
                items(composite?.results.orEmpty(), key = {
                    "result-${it.entityId}"
                }) { result -> Text("${result.entityId}: ${result.message}") }
                if (composite?.results?.any { it.status == DashboardCommandStatus.Failed } == true) {
                    item {
                        TextButton(
                            { viewModel.retryAction(card.itemId) },
                            enabled =
                                !editing &&
                                    !ui.isEditing &&
                                    ui.isConnected &&
                                    current.actionStatus !=
                                    CardActionStatus.Pending,
                        ) { Text("Retry failed commands") }
                    }
                }
                item { TextButton({ details = false }) { Text("Done") } }
            }
        }
    }
}

@Composable
private fun GaugeContent(
    gauge: DashboardGaugeUiState,
    showRange: Boolean,
) {
    if (gauge.value == null) {
        Text("Unavailable")
    } else {
        Text("${gauge.value} ${gauge.unit.orEmpty()}", style = MaterialTheme.typography.titleMedium)
        if (showRange) {
            LinearProgressIndicator(
                progress = { gauge.fraction.toFloat() },
                color =
                    when (gauge.tone) {
                        DashboardGaugeTone.Critical -> MaterialTheme.colorScheme.error
                        DashboardGaugeTone.Warning ->
                            androidx.compose.ui.graphics
                                .Color(0xFFFF9800)
                        else -> MaterialTheme.colorScheme.primary
                    },
            )
            Text("${gauge.minimum} – ${gauge.maximum} · ${gauge.tone.name}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun GroupButtons(
    card: DashboardCard,
    editing: Boolean,
    viewModel: DashboardViewModel,
) {
    val ui by viewModel.uiState.collectAsState()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            { viewModel.setGroupOn(card.itemId, true) },
            enabled =
                !editing && ui.isConnected && card.actionStatus != CardActionStatus.Pending,
        ) { Text("All on") }
        OutlinedButton(
            { viewModel.setGroupOn(card.itemId, false) },
            enabled =
                !editing && ui.isConnected && card.actionStatus != CardActionStatus.Pending,
        ) { Text("All off") }
    }
}

@Composable
private fun MemberControls(
    card: DashboardCard,
    enabled: Boolean,
    viewModel: DashboardViewModel,
) {
    var confirmUnlock by remember { mutableStateOf(false) }
    var percentage by remember(card.percentage) { mutableFloatStateOf(card.percentage?.toFloat() ?: 0f) }
    if (card.kind in
        listOf(DashboardCardKind.Light, DashboardCardKind.Toggle, DashboardCardKind.Fan, DashboardCardKind.Lock)
    ) {
        OutlinedButton({
            if (card.kind == DashboardCardKind.Lock && card.isOn == true) {
                confirmUnlock = true
            } else {
                viewModel.memberPrimaryAction(card.itemId, card.entityId)
            }
        }, enabled = enabled) {
            Text(
                if (card.kind ==
                    DashboardCardKind.Lock
                ) {
                    if (card.isOn ==
                        true
                    ) {
                        "Unlock"
                    } else {
                        "Lock"
                    }
                } else if (card.isOn == true) {
                    "Turn off"
                } else {
                    "Turn on"
                },
            )
        }
    }
    if (card.variant in listOf(CardVariant.Brightness, CardVariant.Speed, CardVariant.Position)) {
        Text("${card.variant.name}: ${percentage.toInt()}%")
        Slider(percentage, {
            percentage = it
        }, enabled = enabled, valueRange = 0f..100f, onValueChangeFinished = {
            viewModel.memberPercentage(card.itemId, card.entityId, percentage.toInt())
        })
    }
    if (card.kind == DashboardCardKind.Cover) {
        Row {
            listOfNotNull(
                "open".takeIf { card.entityCard?.canOpen == true },
                "stop".takeIf {
                    card.entityCard?.canStop ==
                        true
                },
                "close".takeIf { card.entityCard?.canClose == true },
            ).forEach { command ->
                TextButton({
                    viewModel.memberCover(card.itemId, card.entityId, command)
                }, enabled = enabled) { Text(command.replaceFirstChar { it.uppercase() }) }
            }
        }
    }
    if (card.variant == CardVariant.Thermostat) {
        Row {
            TextButton({
                viewModel.memberTemperature(card.itemId, card.entityId, (card.value ?: 20.0) - 0.5)
            }, enabled = enabled) { Text("Decrease") }
            Text("${card.value ?: "—"} ${card.unit.orEmpty()}")
            TextButton({
                viewModel.memberTemperature(card.itemId, card.entityId, (card.value ?: 20.0) + 0.5)
            }, enabled = enabled) { Text("Increase") }
        }
    }
    if (card.kind == DashboardCardKind.Climate) {
        var expanded by remember { mutableStateOf(false) }
        Box {
            TextButton({ expanded = true }, enabled = enabled) { Text(card.selectedMode ?: "HVAC mode") }
            DropdownMenu(expanded, { expanded = false }) {
                card.modes.forEach { mode ->
                    DropdownMenuItem(text = { Text(mode) }, enabled = enabled, onClick = {
                        viewModel.memberHvacMode(card.itemId, card.entityId, mode)
                        expanded =
                            false
                    })
                }
            }
        }
    }
    if (confirmUnlock) {
        AlertDialog(onDismissRequest = {
            confirmUnlock = false
        }, title = { Text("Unlock ${card.semanticTitle}?") }, confirmButton = {
            TextButton({
                confirmUnlock = false
                viewModel.memberPrimaryAction(card.itemId, card.entityId)
            }, enabled = enabled) { Text("Unlock") }
        }, dismissButton = { TextButton({ confirmUnlock = false }) { Text("Cancel") } })
    }
}
