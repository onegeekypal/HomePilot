package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.CardVariant
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardCardContentType
import pl.onegeekypal.homepilot.dashboard.DashboardCardHeightLattice
import pl.onegeekypal.homepilot.dashboard.DashboardCardKind
import pl.onegeekypal.homepilot.dashboard.DashboardCardPresentationPolicy
import pl.onegeekypal.homepilot.dashboard.DashboardCardSize
import pl.onegeekypal.homepilot.dashboard.DashboardPrimaryActionPlacement
import pl.onegeekypal.homepilot.dashboard.DashboardRoomDesign
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel

internal val DashboardCardSize.fixedHeight: Dp
    get() = DashboardCardHeightLattice.points(this).dp

@Composable
internal fun DashboardCardFrame(
    card: DashboardCard,
    size: DashboardCardSize,
    roomDesign: DashboardRoomDesign? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().height(size.fixedHeight),
        shape = RoundedCornerShape(DashboardDesign.cardRadius),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (roomDesign == DashboardRoomDesign.Ledger || roomDesign == DashboardRoomDesign.Panels) {
                        Color.Transparent
                    } else if (card.isActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
        border =
            if (roomDesign == DashboardRoomDesign.Ledger || roomDesign == DashboardRoomDesign.Panels) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            },
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Box(Modifier.fillMaxSize()) {
            content()
            if (roomDesign == DashboardRoomDesign.Ledger) {
                HorizontalDivider(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
        }
    }
}

@Composable
internal fun DashboardCardFace(
    card: DashboardCard,
    size: DashboardCardSize,
    editing: Boolean,
    viewModel: DashboardViewModel,
    compositeDetailsState: MutableState<Boolean>? = null,
    primaryAction: (() -> Unit)? = null,
    onDetails: (() -> Unit)? = null,
    roomDesign: DashboardRoomDesign? = null,
) {
    when (card.contentType) {
        DashboardCardContentType.Entity ->
            DashboardEntityCardFace(
                card,
                size,
                editing,
                viewModel,
                primaryAction,
                onDetails,
                roomDesign,
            )
        else -> DashboardCompositeCardFace(card, size, editing, viewModel, compositeDetailsState)
    }
}

@Composable
private fun DashboardEntityCardFace(
    card: DashboardCard,
    size: DashboardCardSize,
    editing: Boolean,
    viewModel: DashboardViewModel,
    primaryAction: (() -> Unit)?,
    onDetails: (() -> Unit)?,
    roomDesign: DashboardRoomDesign?,
) {
    val uiState by viewModel.uiState.collectAsState()
    when (size) {
        DashboardCardSize.Small ->
            DashboardSmallCardFace(
                card,
                editing,
                uiState.isConnected,
                primaryAction,
                onDetails,
                roomDesign,
            )
        DashboardCardSize.Medium -> DashboardMediumCardFace(card, editing, viewModel, onDetails)
        DashboardCardSize.Large -> DashboardLargeCardFace(card, editing, viewModel, onDetails)
    }
}

@Composable
private fun DashboardSmallCardFace(
    card: DashboardCard,
    editing: Boolean,
    connected: Boolean,
    primaryAction: (() -> Unit)?,
    onDetails: (() -> Unit)?,
    roomDesign: DashboardRoomDesign?,
) {
    val presentation = DashboardCardPresentationPolicy.resolve(card, DashboardCardSize.Small)
    val action = presentation.primaryAction
    Row(
        modifier = Modifier.fillMaxSize().padding(if (roomDesign == DashboardRoomDesign.Ledger) 8.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = card.identityIcon(),
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            tint = if (card.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            DashboardCardTitle(card, maxLines = 2)
            val state = card.actionMessage(connected)
            if (card.value != null && action == null) {
                Text(
                    "${card.value}${card.unit.orEmpty()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            val repeatsSensorValue =
                card.kind == DashboardCardKind.Sensor &&
                    card.value != null &&
                    action == null &&
                    connected &&
                    card.actionStatus == CardActionStatus.Idle
            if (state.isNotEmpty() && !repeatsSensorValue) {
                Text(
                    state,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        if (card.actionStatus ==
                            CardActionStatus.Failed
                        ) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
        }
        Column(Modifier.widthIn(max = 112.dp), horizontalAlignment = Alignment.End) {
            if (presentation.primaryActionPlacement == DashboardPrimaryActionPlacement.Inline && action != null) {
                TextButton(
                    onClick = { primaryAction?.invoke() },
                    enabled =
                        !editing && connected && primaryAction != null && card.actionStatus != CardActionStatus.Pending,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Default.PowerSettingsNew, contentDescription = null)
                    Text(action.label, modifier = Modifier.padding(start = 4.dp))
                }
            }
            DashboardCardDetailsButton(card, onDetails)
        }
    }
}

@Composable
private fun DashboardMediumCardFace(
    card: DashboardCard,
    editing: Boolean,
    viewModel: DashboardViewModel,
    onDetails: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DashboardCardIdentity(card, onDetails)
        card.value?.let { Text("$it${card.unit ?: ""}", style = MaterialTheme.typography.titleLarge) }
        Spacer(Modifier.weight(1f))
        DashboardCardControls(card, DashboardCardSize.Medium, editing, viewModel)
    }
}

@Composable
private fun DashboardLargeCardFace(
    card: DashboardCard,
    editing: Boolean,
    viewModel: DashboardViewModel,
    onDetails: (() -> Unit)?,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DashboardCardIdentity(card, onDetails)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Text(
                card.value?.let { "$it${card.unit ?: ""}" } ?: card.displayState,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DashboardCardControls(card, DashboardCardSize.Large, editing, viewModel)
    }
}

@Composable
private fun DashboardCardIdentity(
    card: DashboardCard,
    onDetails: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Icon(
            imageVector = card.identityIcon(),
            contentDescription = null,
            modifier = Modifier.padding(end = 12.dp).size(28.dp),
            tint = if (card.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            DashboardCardTitle(card)
            if (card.displayState.isNotEmpty()) {
                Text(
                    card.displayState,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DashboardCardDetailsButton(card, onDetails)
    }
}

@Composable
private fun DashboardCardTitle(
    card: DashboardCard,
    maxLines: Int = 1,
) {
    if (card.title.isEmpty()) return
    Text(card.title, maxLines = maxLines, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun DashboardCardDetailsButton(
    card: DashboardCard,
    onDetails: (() -> Unit)?,
) {
    if (onDetails != null) {
        androidx.compose.material3.IconButton(
            onClick = onDetails,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(Icons.Default.MoreVert, contentDescription = "Details for ${card.semanticTitle}")
        }
    }
}

private fun DashboardCard.identityIcon() =
    when (kind) {
        DashboardCardKind.Light -> Icons.Default.Lightbulb
        DashboardCardKind.Lock -> Icons.Default.Lock
        DashboardCardKind.Fan, DashboardCardKind.Cover, DashboardCardKind.Climate -> Icons.Default.Settings
        else -> Icons.Default.Info
    }

private fun DashboardCard.actionMessage(connected: Boolean): String =
    when {
        !connected -> "Offline — commands unavailable"
        actionStatus == CardActionStatus.Pending -> "Updating"
        actionStatus == CardActionStatus.Failed -> actionError ?: "Action failed"
        else -> displayState
    }

@Composable
internal fun DashboardCardControls(
    card: DashboardCard,
    size: DashboardCardSize,
    editing: Boolean,
    viewModel: DashboardViewModel,
) {
    val uiState by viewModel.uiState.collectAsState()
    val presentation = DashboardCardPresentationPolicy.resolve(card, size)
    var percentage by remember(card.itemId, card.percentage) {
        mutableFloatStateOf((card.percentage ?: 0).toFloat())
    }
    var modeMenu by remember(card.itemId) { mutableStateOf(false) }
    var confirmUnlock by remember(card.itemId) { mutableStateOf(false) }
    val enabled = !editing && uiState.isConnected && card.actionStatus != CardActionStatus.Pending
    val primaryActionEnabled = enabled && presentation.primaryAction != null

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!uiState.isConnected) {
            Text(
                "Offline — commands unavailable",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (card.actionStatus == CardActionStatus.Pending) {
            Text("Updating", style = MaterialTheme.typography.bodySmall)
        } else if (card.actionStatus == CardActionStatus.Failed) {
            Text(
                card.actionError ?: "Action failed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (presentation.showsVariantControl) {
            when (card.variant) {
                CardVariant.Brightness, CardVariant.Speed, CardVariant.Position -> {
                    Row(Modifier.fillMaxWidth()) {
                        Text(card.variant.name, style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.weight(1f))
                        Text("${percentage.toInt()}%", style = MaterialTheme.typography.labelMedium)
                    }
                    Slider(
                        value = percentage,
                        onValueChange = { percentage = it },
                        onValueChangeFinished = { viewModel.setPercentage(card.itemId, percentage.toInt()) },
                        valueRange = 0f..100f,
                        enabled = enabled,
                    )
                }
                CardVariant.Thermostat -> DashboardThermostatControl(card, enabled, viewModel)
                CardVariant.Status -> {
                    if (card.kind == DashboardCardKind.Cover) DashboardCoverControls(card, enabled, viewModel)
                    if (card.kind == DashboardCardKind.Climate && card.modes.isNotEmpty()) {
                        DashboardHvacControl(card, enabled, modeMenu, { modeMenu = it }, viewModel)
                    }
                }
                else -> Unit
            }
        }
        if (presentation.showsSupportingControls) {
            if (card.kind == DashboardCardKind.Cover && card.variant == CardVariant.Position) {
                DashboardCoverControls(card, enabled, viewModel)
            }
            if (card.kind == DashboardCardKind.Climate &&
                card.variant == CardVariant.Thermostat &&
                card.modes.isNotEmpty()
            ) {
                DashboardHvacControl(card, enabled, modeMenu, { modeMenu = it }, viewModel)
            }
        }
        if (presentation.primaryActionPlacement == DashboardPrimaryActionPlacement.Inline) {
            Button(
                modifier = Modifier.fillMaxWidth().height(48.dp),
                enabled = primaryActionEnabled,
                onClick = {
                    if (!primaryActionEnabled) return@Button
                    if (presentation.primaryAction?.requiresConfirmation == true) {
                        confirmUnlock = true
                    } else {
                        viewModel.primaryAction(card.itemId)
                    }
                },
            ) {
                Text(
                    presentation.primaryAction?.label ?: "Unavailable",
                )
            }
        }
        if (card.actionStatus == CardActionStatus.Pending) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (confirmUnlock) {
        AlertDialog(
            onDismissRequest = { confirmUnlock = false },
            title = { Text("Unlock ${card.semanticTitle}?") },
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

@Composable
private fun DashboardCoverControls(
    card: DashboardCard,
    enabled: Boolean,
    viewModel: DashboardViewModel,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (card.entityCard?.canOpen ==
            true
        ) {
            TextButton(onClick = {
                viewModel.openCover(card.itemId)
            }, modifier = Modifier.weight(1f).height(48.dp), enabled = enabled) { Text("Open") }
        }
        if (card.entityCard?.canStop ==
            true
        ) {
            TextButton(onClick = {
                viewModel.stopCover(card.itemId)
            }, modifier = Modifier.weight(1f).height(48.dp), enabled = enabled) { Text("Stop") }
        }
        if (card.entityCard?.canClose ==
            true
        ) {
            TextButton(onClick = {
                viewModel.closeCover(card.itemId)
            }, modifier = Modifier.weight(1f).height(48.dp), enabled = enabled) { Text("Close") }
        }
    }
}

@Composable
private fun DashboardThermostatControl(
    card: DashboardCard,
    enabled: Boolean,
    viewModel: DashboardViewModel,
) {
    val current = card.value ?: 20.0
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = {
            viewModel.setTargetTemperature(card.itemId, current - 0.5)
        }, modifier = Modifier.size(48.dp), enabled = enabled) { Text("−") }
        Text(
            "${card.value ?: "—"}${card.unit ?: ""}",
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        TextButton(onClick = {
            viewModel.setTargetTemperature(card.itemId, current + 0.5)
        }, modifier = Modifier.size(48.dp), enabled = enabled) { Text("+") }
    }
}

@Composable
private fun DashboardHvacControl(
    card: DashboardCard,
    enabled: Boolean,
    expanded: Boolean,
    setExpanded: (Boolean) -> Unit,
    viewModel: DashboardViewModel,
) {
    Box {
        OutlinedButton(
            modifier = Modifier.fillMaxWidth().height(48.dp),
            enabled = enabled,
            onClick = { setExpanded(true) },
        ) { Text(card.selectedMode ?: "HVAC mode") }
        DropdownMenu(expanded = expanded, onDismissRequest = { setExpanded(false) }) {
            card.modes.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode) },
                    enabled = enabled,
                    onClick = {
                        setExpanded(false)
                        viewModel.setHvacMode(card.itemId, mode)
                    },
                )
            }
        }
    }
}

@Composable
internal fun DashboardCardControlsSheetContent(
    card: DashboardCard,
    viewModel: DashboardViewModel,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        DashboardCardIdentity(card)
        DashboardCardControls(card, DashboardCardSize.Large, editing = false, viewModel = viewModel)
        Spacer(Modifier.fillMaxHeight(0.05f))
    }
}

@Preview(name = "Dashboard card gallery", heightDp = 1080, widthDp = 420)
@Composable
private fun DashboardCardGalleryPreview() {
    MaterialTheme {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            dashboardPreviewCards.forEach { card ->
                DashboardCardFrame(card, DashboardCardSize.Small) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(card.identityIcon(), null, modifier = Modifier.size(28.dp))
                        Column(Modifier.weight(1f)) {
                            Text(card.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                card.value?.let { "$it${card.unit.orEmpty()}" } ?: card.displayState,
                                style = MaterialTheme.typography.bodySmall,
                                color =
                                    if (card.actionStatus ==
                                        CardActionStatus.Failed
                                    ) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                maxLines = 1,
                            )
                        }
                        if (card.actionStatus == CardActionStatus.Pending) {
                            Text("Updating", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

private val dashboardPreviewCards =
    listOf(
        DashboardCard(
            "preview-light-off",
            "light.reading",
            DashboardCardKind.Light,
            "Reading light",
            displayState = "Off",
            variant = CardVariant.Brightness,
            isOn = false,
        ),
        DashboardCard(
            "preview-light-on",
            "light.kitchen",
            DashboardCardKind.Light,
            "Kitchen lights",
            displayState = "On · 72%",
            variant = CardVariant.Brightness,
            isOn = true,
            percentage = 72,
        ),
        DashboardCard(
            "preview-sensor",
            "sensor.living_room_temperature",
            DashboardCardKind.Sensor,
            "Living room",
            displayState = "22.4 °C",
            variant = CardVariant.Status,
            value = 22.4,
            unit = " °C",
        ),
        DashboardCard(
            "preview-climate",
            "climate.downstairs",
            DashboardCardKind.Climate,
            "Downstairs",
            displayState = "Heating · 21 °C",
            variant = CardVariant.Thermostat,
            value = 21.0,
            unit = " °C",
        ),
        DashboardCard(
            "preview-lock",
            "lock.front_door",
            DashboardCardKind.Lock,
            "Front door",
            displayState = "Locked",
            variant = CardVariant.Status,
            isOn = true,
        ),
        DashboardCard(
            "preview-pending",
            "light.hall",
            DashboardCardKind.Light,
            "Hall light",
            displayState = "On",
            variant = CardVariant.Status,
            isOn = true,
            actionStatus = CardActionStatus.Pending,
        ),
        DashboardCard(
            "preview-failed",
            "switch.garage",
            DashboardCardKind.Toggle,
            "Garage switch",
            displayState = "Unavailable",
            variant = CardVariant.Status,
            actionStatus = CardActionStatus.Failed,
            actionError = "Action failed",
        ),
        DashboardCard(
            "preview-unavailable",
            "sensor.guest_room",
            DashboardCardKind.Unavailable,
            "Guest room sensor",
            displayState = "Unavailable",
            variant = CardVariant.Status,
        ),
        DashboardCard(
            itemId = "preview-composite",
            contentType = DashboardCardContentType.EntitiesList,
            title = "Evening devices",
            displayState = "3 devices active",
        ),
    )
