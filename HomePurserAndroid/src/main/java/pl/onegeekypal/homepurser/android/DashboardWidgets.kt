package pl.onegeekypal.homepurser.android

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Battery5Bar
import androidx.compose.material.icons.filled.Blinds
import androidx.compose.material.icons.filled.BlindsClosed
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.ToggleOn
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.dashboard.CardActionStatus
import pl.onegeekypal.homepurser.dashboard.DashboardCard
import pl.onegeekypal.homepurser.dashboard.DashboardCardActionDescriptor
import pl.onegeekypal.homepurser.dashboard.DashboardCardKind
import pl.onegeekypal.homepurser.dashboard.DashboardGridEngine
import pl.onegeekypal.homepurser.dashboard.DashboardViewModel
import pl.onegeekypal.homepurser.dashboard.WidgetContent
import pl.onegeekypal.homepurser.dashboard.WidgetHistory
import pl.onegeekypal.homepurser.dashboard.WidgetSize
import pl.onegeekypal.homepurser.dashboard.WidgetSpecs
import java.text.NumberFormat
import kotlin.math.roundToInt

// MARK: - Palette

/** What colours a widget's contents use on its current fill (DESIGN.md roles). */
internal data class WidgetPalette(
    val filled: Boolean,
    /** The tile's background: the role fill when active, otherwise the quiet card. */
    val surface: Color,
    /** The glyph disc colour, and the icon colour on a quiet tile. */
    val tint: Color,
    val primary: Color,
    val secondary: Color,
    val track: Color,
    val fill: Color,
    val control: Color,
    /** Icons and short labels on a solid [tint] disc. */
    val onTint: Color,
)

@Composable
internal fun widgetPalette(card: DashboardCard): WidgetPalette {
    val tokens = HomePurserTheme.colors
    val filled = card.widgetIsActive && card.actionStatus != CardActionStatus.Failed
    val role = card.toneColors()
    return if (filled) {
        WidgetPalette(
            filled = true,
            surface = role.fill,
            tint = role.glyph,
            // On a fill all text uses the role ink.
            primary = role.ink,
            secondary = role.ink,
            track = role.ink.copy(alpha = 0.10f),
            fill = tokens.levelFill,
            control = role.ink.copy(alpha = 0.08f),
            onTint = tokens.onGlyph,
        )
    } else {
        WidgetPalette(
            filled = false,
            surface = tokens.card,
            tint = role.glyph,
            primary = tokens.text,
            secondary = tokens.textSecondary,
            track = tokens.text.copy(alpha = 0.08f),
            fill = role.glyph.copy(alpha = 0.35f),
            control = tokens.text.copy(alpha = 0.07f),
            onTint = tokens.onGlyph,
        )
    }
}

// MARK: - Grid

/**
 * The one grid every dashboard page uses. Packing comes from the shared [DashboardGridEngine];
 * rows grow with the font scale so larger text never clips.
 */
@Composable
internal fun WidgetGrid(
    sizes: List<WidgetSize>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    val rowScale =
        when {
            fontScale <= 1.05f -> 1f
            fontScale <= 1.2f -> 1.12f
            fontScale <= 1.4f -> 1.3f
            fontScale <= 1.7f -> 1.55f
            else -> 1.85f
        }
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val widthPx = constraints.maxWidth
        val layout = DashboardGridEngine.layout(sizes.take(measurables.size), (widthPx / density).toDouble())
        val unit = (layout.unit * density).toFloat()
        val gap = (layout.gap * density).toFloat()
        val row = unit * rowScale
        val placeables =
            measurables.mapIndexedNotNull { index, measurable ->
                val placement = layout.placements.getOrNull(index) ?: return@mapIndexedNotNull null
                val width = (placement.columns * unit + (placement.columns - 1) * gap).roundToInt()
                val height = (placement.rows * row + (placement.rows - 1) * gap).roundToInt()
                placement to measurable.measure(Constraints.fixed(width, height))
            }
        val rows = layout.rowCount
        val height = if (rows == 0) 0 else (rows * row + (rows - 1) * gap).roundToInt()
        layout(widthPx, height) {
            placeables.forEach { (placement, placeable) ->
                placeable.place(
                    (placement.column * (unit + gap)).roundToInt(),
                    (placement.row * (row + gap)).roundToInt(),
                )
            }
        }
    }
}

/** At large font scales a widget takes the next larger shape instead of clipping. */
@Composable
internal fun shownWidgetSize(size: WidgetSize): WidgetSize =
    if (LocalDensity.current.fontScale >= 1.4f) WidgetSpecs.accessible(size) else size

// MARK: - Widget

/**
 * One device as a home-screen-style widget. The icon disc is the quick action (toggle, open,
 * lock with confirmation); the rest of the widget opens the device's details. Name and state each
 * appear once; an active device is a filled, warm tile.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun WidgetView(
    card: DashboardCard,
    size: WidgetSize,
    viewModel: DashboardViewModel,
    modifier: Modifier = Modifier,
    roomName: String? = null,
    history: WidgetHistory? = null,
    interactive: Boolean = true,
    onDetails: () -> Unit = {},
    onLongPress: (() -> Unit)? = null,
) {
    val page by viewModel.pageState.collectAsState()
    val spec = WidgetSpecs.spec(card)
    val palette = widgetPalette(card)
    val fill by animateColorAsState(palette.surface, label = "widgetFill")
    val canCommand =
        interactive && page.isConnected && !page.isEditing && card.actionStatus != CardActionStatus.Pending
    var confirmUnlock by remember(card.itemId) { mutableStateOf(false) }
    val shape = Radius.lgShape
    val content = WidgetSpecs.content(card, size)
    val showsLevelBar = content == WidgetContent.LevelBar || content == WidgetContent.Slab
    val state =
        when {
            card.actionStatus == CardActionStatus.Failed -> card.actionError ?: "Didn't respond"
            card.actionStatus == CardActionStatus.Pending -> "Updating…"
            interactive && !page.isConnected -> "Offline"
            showsLevelBar -> card.widgetStateTextWithoutLevel()
            else -> card.widgetStateText()
        }

    fun perform(action: DashboardCardActionDescriptor) {
        if (!canCommand) return
        if (action.requiresConfirmation) confirmUnlock = true else viewModel.primaryAction(card.itemId)
    }

    Box(
        modifier =
            modifier
                .clip(shape)
                .background(fill)
                .then(
                    if (palette.filled) {
                        Modifier
                    } else {
                        Modifier.border(
                            0.5.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            shape,
                        )
                    },
                ).then(
                    if (interactive) {
                        Modifier.combinedClickable(
                            onClickLabel = "Details",
                            onLongClickLabel = "Layout options",
                            onLongClick = onLongPress,
                            onClick = onDetails,
                        )
                    } else {
                        Modifier
                    },
                ).semantics(mergeDescendants = false) {
                    contentDescription = card.semanticTitle
                    stateDescription = state
                }.padding(if (size == WidgetSize.Mini) 10.dp else Space.x12),
    ) {
        val icon: @Composable (Int) -> Unit = { diameter ->
            WidgetIconDisc(card, palette, diameter, spec.quickAction, canCommand) { perform(it) }
        }
        WidgetContentView(
            WidgetScope(
                card = card,
                size = size,
                content = content,
                history = history,
                roomName = roomName,
                state = state,
                palette = palette,
                canCommand = canCommand,
                interactive = interactive,
                viewModel = viewModel,
                icon = icon,
                perform = { perform(it) },
                openDetails = onDetails,
            ),
        )
    }
    if (confirmUnlock) {
        UnlockConfirmation(card, onDismiss = { confirmUnlock = false }) {
            confirmUnlock = false
            if (canCommand) viewModel.setPower(card.itemId, false)
        }
    }
}

@Composable
internal fun UnlockConfirmation(
    card: DashboardCard,
    onDismiss: () -> Unit,
    onUnlock: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unlock ${card.semanticTitle}?") },
        text = { Text("Unlocking changes home security state.") },
        confirmButton = { TextButton(onClick = onUnlock) { Text("Unlock") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun WidgetIconDisc(
    card: DashboardCard,
    palette: WidgetPalette,
    diameter: Int,
    quickAction: DashboardCardActionDescriptor?,
    canCommand: Boolean,
    perform: (DashboardCardActionDescriptor) -> Unit,
) {
    val disc =
        Modifier
            .size(diameter.dp)
            .clip(CircleShape)
            .background(if (palette.filled) palette.tint else palette.control)
    val content: @Composable () -> Unit = {
        if (card.actionStatus == CardActionStatus.Pending) {
            CircularProgressIndicator(
                Modifier.size((diameter * 0.45).dp),
                strokeWidth = 2.dp,
                color = if (palette.filled) palette.onTint else palette.tint,
            )
        } else {
            Icon(
                if (card.actionStatus == CardActionStatus.Failed) Icons.Default.ErrorOutline else card.widgetIcon(),
                contentDescription = null,
                tint =
                    when {
                        palette.filled -> palette.onTint
                        card.actionStatus == CardActionStatus.Failed -> HomePurserTheme.colors.attentionText
                        card.kind == DashboardCardKind.Unavailable -> palette.secondary
                        else -> palette.tint
                    },
                modifier = Modifier.size((diameter * 0.52).dp),
            )
        }
    }
    if (quickAction != null) {
        // The layout keeps the disc's size; the 44 dp touch target overlaps the padding around it.
        Box(Modifier.size(diameter.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(maxOf(diameter, 44).dp)
                    .clip(CircleShape)
                    .clickable(enabled = canCommand, role = Role.Button, onClickLabel = quickAction.label) {
                        perform(quickAction)
                    }.semantics { contentDescription = quickAction.label },
                contentAlignment = Alignment.Center,
            ) {
                Box(disc, contentAlignment = Alignment.Center) { content() }
            }
        }
    } else {
        Box(disc, contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
internal fun WidgetRoundButton(
    icon: ImageVector,
    label: String,
    palette: WidgetPalette,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    showLabel: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            modifier
                .height(44.dp)
                .clip(Radius.pill)
                .background(palette.control)
                .clickable(enabled = enabled, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.primary.copy(alpha = if (enabled) 1f else 0.4f))
        if (showLabel) {
            Spacer(Modifier.size(6.dp))
            Text(label, color = palette.primary, style = HomePurserType.label)
        }
    }
}

/** Drag horizontally to set a level; one command when the finger lifts. */
@Composable
internal fun WidgetLevelBar(
    label: String,
    value: Float?,
    palette: WidgetPalette,
    enabled: Boolean,
    commit: (Int) -> Unit,
) {
    // The grid reuses this control for other widgets; gestures must call the current callback.
    val currentCommit by rememberUpdatedState(commit)
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var width by remember { mutableFloatStateOf(1f) }
    val shown = dragValue ?: value ?: 0f
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(Radius.pill)
                .background(palette.track)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    width = size.width.toFloat()
                    detectHorizontalDragGestures(
                        onDragStart = { dragValue = (it.x / width * 100f).coerceIn(0f, 100f) },
                        onDragEnd = {
                            dragValue?.let { currentCommit(it.roundToInt()) }
                            dragValue = null
                        },
                        onDragCancel = { dragValue = null },
                    ) { change, _ -> dragValue = (change.position.x / width * 100f).coerceIn(0f, 100f) }
                }.pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { currentCommit((it.x / size.width * 100f).coerceIn(0f, 100f).roundToInt()) }
                }.semantics {
                    contentDescription = label
                    stateDescription = value?.let { "${it.roundToInt()} percent" } ?: "Unknown"
                    customActions =
                        listOf(
                            CustomAccessibilityAction("Increase") {
                                currentCommit(((value ?: 0f) + 10f).coerceAtMost(100f).roundToInt())
                                true
                            },
                            CustomAccessibilityAction("Decrease") {
                                currentCommit(((value ?: 0f) - 10f).coerceAtLeast(0f).roundToInt())
                                true
                            },
                        )
                },
    ) {
        if (value != null && shown > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((shown / 100f).coerceIn(0.12f, 1f))
                    .clip(Radius.pill)
                    .background(palette.fill),
            )
        }
        Text(
            if (value == null) "—" else "${shown.roundToInt()}%",
            modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 14.dp),
            style = HomePurserType.label,
            color = palette.primary.copy(alpha = if (enabled) 1f else 0.55f),
        )
    }
}

@Composable
internal fun WidgetStepper(
    value: Double?,
    minimum: Double?,
    maximum: Double?,
    step: Double,
    palette: WidgetPalette,
    enabled: Boolean,
    large: Boolean,
    commit: (Double) -> Unit,
) {
    fun canChange(delta: Double): Boolean {
        val next = (value ?: return false) + delta
        return (minimum?.let { next >= it } ?: true) && (maximum?.let { next <= it } ?: true)
    }
    Row(
        Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(Radius.pill)
            .background(palette.control),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { value?.let { commit(it - step) } }, enabled = enabled && canChange(-step)) {
            Icon(Icons.Default.Remove, contentDescription = "Lower target temperature", tint = palette.primary)
        }
        Text(
            value?.let { "${formatNumber(it)}°" } ?: "—",
            modifier = Modifier.weight(1f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            style = if (large) HomePurserType.numeric else HomePurserType.headline,
            color = palette.primary,
        )
        IconButton(onClick = { value?.let { commit(it + step) } }, enabled = enabled && canChange(step)) {
            Icon(Icons.Default.Add, contentDescription = "Raise target temperature", tint = palette.primary)
        }
    }
}

// MARK: - Card presentation helpers (mirror the iOS widget helpers)

internal fun formatNumber(value: Double): String =
    NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 }.format(value)

internal val DashboardCard.widgetIsActive: Boolean
    get() =
        when (kind) {
            DashboardCardKind.Climate ->
                (selectedMode ?: entityCard?.reportedState).let {
                    !it.isNullOrEmpty() &&
                        it != "off"
                }
            DashboardCardKind.Sensor, DashboardCardKind.Unavailable, DashboardCardKind.Unsupported -> false
            DashboardCardKind.Lock -> entityCard?.reportedState == "unlocked"
            else -> isOn == true
        }

/** The glyph colour of a device's role (DESIGN.md): blue, or lights, heating or security. */
@Composable
internal fun DashboardCard.widgetTint(): Color = toneColors().glyph

internal fun DashboardCard.widgetIcon(): ImageVector =
    when (kind) {
        DashboardCardKind.Light -> if (widgetIsActive) Icons.Default.Lightbulb else Icons.Outlined.Lightbulb
        DashboardCardKind.Toggle -> Icons.Default.ToggleOn
        DashboardCardKind.Fan -> Icons.Default.Air
        DashboardCardKind.Cover ->
            if ((percentage ?: 0) > 0 ||
                entityCard?.reportedState == "open"
            ) {
                Icons.Default.Blinds
            } else {
                Icons.Default.BlindsClosed
            }
        DashboardCardKind.Climate -> Icons.Default.Thermostat
        DashboardCardKind.Lock ->
            if (entityCard?.reportedState ==
                "unlocked"
            ) {
                Icons.Default.LockOpen
            } else {
                Icons.Default.Lock
            }
        DashboardCardKind.Sensor -> {
            when (entityCard?.deviceClass) {
                "temperature" -> Icons.Default.Thermostat
                "humidity", "moisture" -> Icons.Default.WaterDrop
                "battery" -> Icons.Default.Battery5Bar
                "power", "energy" -> Icons.Default.Bolt
                "illuminance" -> Icons.Default.LightMode
                else -> Icons.Default.Speed
            }
        }
        DashboardCardKind.BinarySensor -> {
            when (entityCard?.deviceClass) {
                "door", "garage_door", "opening" -> Icons.Default.DoorFront
                "window" -> Icons.Default.Window
                "motion", "occupancy", "presence" -> Icons.Default.DirectionsWalk
                "moisture" -> Icons.Default.WaterDrop
                else -> Icons.Default.Sensors
            }
        }
        DashboardCardKind.Unavailable -> Icons.Default.ErrorOutline
        else -> Icons.Default.HelpOutline
    }

/** Reported state as a short label, e.g. "Open", "Locked", "Heat / cool". */
internal fun DashboardCard.widgetStateLabel(): String {
    if (displayState.isEmpty()) return ""
    val state = entityCard?.reportedState?.takeIf { it.isNotEmpty() } ?: displayState
    if (kind == DashboardCardKind.BinarySensor) {
        val on = isOn == true
        return when (entityCard?.deviceClass) {
            "motion", "occupancy", "presence" -> if (on) "Detected" else "Clear"
            "door", "window", "opening", "garage_door" -> if (on) "Open" else "Closed"
            "moisture" -> if (on) "Wet" else "Dry"
            "smoke", "gas", "problem", "safety" -> if (on) "Detected" else "Clear"
            else -> state.humanised()
        }
    }
    return if (state == "heat_cool") "Heat / cool" else state.humanised()
}

private fun String.humanised(): String =
    replace('_', ' ').split(' ').joinToString(" ") {
        it.replaceFirstChar(Char::uppercase)
    }

internal fun DashboardCard.widgetStateText(): String {
    return when (kind) {
        DashboardCardKind.Light, DashboardCardKind.Fan -> {
            val on = isOn ?: return widgetStateLabel()
            val percent = percentage
            if (on && percent != null) {
                "On · $percent%"
            } else if (on) {
                "On"
            } else {
                "Off"
            }
        }
        DashboardCardKind.Cover -> {
            val percent = percentage
            if (percent != null && percent in 1..99) "${widgetStateLabel()} · $percent%" else widgetStateLabel()
        }
        DashboardCardKind.Climate -> {
            val mode = entityCard?.climate?.activity?.humanised() ?: widgetStateLabel()
            entityCard?.climate?.target?.let { "$mode · to ${formatNumber(it)}°" } ?: mode
        }
        DashboardCardKind.Sensor ->
            value?.let { "${formatNumber(it)}${unit?.let { u -> " $u" } ?: ""}" }
                ?: widgetStateLabel()
        else -> widgetStateLabel()
    }
}

internal fun DashboardCard.widgetStateTextWithoutLevel(): String =
    when (kind) {
        DashboardCardKind.Light, DashboardCardKind.Fan -> isOn?.let { if (it) "On" else "Off" } ?: widgetStateLabel()
        else -> widgetStateLabel()
    }

internal fun DashboardCard.widgetShortStateText(): String =
    when (kind) {
        DashboardCardKind.Light, DashboardCardKind.Fan -> {
            val percent = percentage
            if (isOn == true && percent != null) {
                "$percent%"
            } else if (isOn == true) {
                "On"
            } else {
                "Off"
            }
        }
        DashboardCardKind.Climate -> entityCard?.climate?.target?.let { "${formatNumber(it)}°" } ?: widgetStateLabel()
        DashboardCardKind.Sensor -> value?.let { "${formatNumber(it)}${unit.orEmpty()}" } ?: widgetStateLabel()
        else -> widgetStateLabel()
    }
