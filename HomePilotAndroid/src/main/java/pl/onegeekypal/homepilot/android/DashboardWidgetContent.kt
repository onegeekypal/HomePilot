package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.onegeekypal.homepilot.dashboard.CardActionStatus
import pl.onegeekypal.homepilot.dashboard.DashboardCard
import pl.onegeekypal.homepilot.dashboard.DashboardCardActionDescriptor
import pl.onegeekypal.homepilot.dashboard.DashboardCardKind
import pl.onegeekypal.homepilot.dashboard.DashboardViewModel
import pl.onegeekypal.homepilot.dashboard.WidgetContent
import pl.onegeekypal.homepilot.dashboard.WidgetHistory
import pl.onegeekypal.homepilot.dashboard.WidgetSize
import pl.onegeekypal.homepilot.dashboard.WidgetSpecs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Everything a widget layout needs, so each content layout stays a small function. */
internal class WidgetScope(
    val card: DashboardCard,
    val size: WidgetSize,
    val content: WidgetContent,
    val history: WidgetHistory?,
    val roomName: String?,
    val state: String,
    val palette: WidgetPalette,
    val canCommand: Boolean,
    val interactive: Boolean,
    val viewModel: DashboardViewModel,
    val icon: @Composable (Int) -> Unit,
    val perform: (DashboardCardActionDescriptor) -> Unit,
    val openDetails: () -> Unit,
) {
    val title: String get() = card.title.ifBlank { card.semanticTitle }
    val quickAction: DashboardCardActionDescriptor? get() = WidgetSpecs.spec(card).quickAction
    val large: Boolean get() = size == WidgetSize.Large || size == WidgetSize.Hero
}

/**
 * The layout for each [WidgetContent], mirroring iOS: Mini is icon and value, Small is icon and
 * two lines, Wide puts a control or graph on the right, Large is a header over one hero visual,
 * Hero adds a graph or secondary controls.
 */
@Composable
internal fun WidgetContentView(scope: WidgetScope) {
    when (scope.content) {
        WidgetContent.Badge -> Badge(scope)
        WidgetContent.Reading -> Reading(scope)
        WidgetContent.LevelBar -> LevelBarRow(scope)
        WidgetContent.CoverBar -> CoverBarRow(scope)
        WidgetContent.Switch -> SwitchContent(scope)
        WidgetContent.Stepper -> StepperRow(scope)
        WidgetContent.LockButton -> LockRow(scope)
        WidgetContent.Sparkline -> SparklineRow(scope)
        WidgetContent.Timeline -> TimelineRow(scope)
        WidgetContent.Slab -> Slab(scope)
        WidgetContent.BlindVisual -> Blind(scope)
        WidgetContent.Dial -> DialContent(scope)
        WidgetContent.LockPad -> LockPad(scope)
        WidgetContent.ValueGraph -> ValueGraph(scope)
        WidgetContent.DialGraph -> DialGraph(scope)
        WidgetContent.Chart -> ChartContent(scope)
        WidgetContent.Label -> Label(scope)
    }
}

// MARK: - Shared parts

/** Minutes since epoch, updated each minute, so "On · 2 h" stays current. */
@Composable
private fun rememberNowSeconds(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis() / 1000
        }
    }
    return now
}

internal fun durationText(seconds: Long): String {
    val minutes = (seconds / 60).coerceAtLeast(0)
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "$minutes min"
        minutes < 60 * 24 -> "${minutes / 60} h"
        else -> "${minutes / (60 * 24)} d"
    }
}

/** "Kitchen · On · 2 h": room (off its room page), state, and for switches and contacts how long. */
@Composable
private fun StateLine(scope: WidgetScope) {
    val now = rememberNowSeconds()
    val showsDuration =
        when (scope.card.kind) {
            DashboardCardKind.Toggle, DashboardCardKind.BinarySensor -> true
            DashboardCardKind.Light -> scope.content == WidgetContent.Switch || scope.content == WidgetContent.Label
            else -> false
        }
    val parts = mutableListOf<String>()
    scope.roomName?.takeIf { it.isNotBlank() }?.let(parts::add)
    parts += scope.state
    val since = scope.card.entityCard?.changedAtEpochSeconds
    if (showsDuration && since != null && scope.card.actionStatus == CardActionStatus.Idle) {
        parts += durationText(now - since)
    }
    Text(
        parts.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
        color =
            if (scope.card.actionStatus ==
                CardActionStatus.Failed
            ) {
                MaterialTheme.colorScheme.error
            } else {
                scope.palette.secondary
            },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun Identity(
    scope: WidgetScope,
    nameLines: Int = 2,
    large: Boolean = false,
) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
            scope.title,
            style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = scope.palette.primary,
            maxLines = nameLines,
            overflow = TextOverflow.Ellipsis,
        )
        StateLine(scope)
    }
}

/** A small icon and caption, used above readings. */
@Composable
private fun Caption(
    scope: WidgetScope,
    text: String = scope.title,
    trailing: String? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            scope.card.widgetIcon(),
            contentDescription = null,
            tint = if (scope.palette.filled) scope.palette.primary else scope.palette.tint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = scope.palette.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = scope.palette.secondary, maxLines = 1)
        }
    }
}

private val WidgetScope.readingValue: String
    get() {
        if (card.kind == DashboardCardKind.Climate) {
            val climate = card.entityCard?.climate
            return (climate?.current ?: climate?.target)?.let { "${formatNumber(it)}°" } ?: "—"
        }
        val value = card.value ?: return card.widgetStateLabel()
        val unit = card.unit
        return formatNumber(value) +
            when {
                unit == null -> ""
                unit == "%" || unit.startsWith("°") -> unit
                else -> " $unit"
            }
    }

@Composable
private fun ReadingText(
    scope: WidgetScope,
    fontSize: Int,
) {
    Text(
        scope.readingValue,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.SemiBold,
        color = scope.palette.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private val WidgetScope.climateActivity: String
    get() {
        if (card.actionStatus != CardActionStatus.Idle) return state
        return card.entityCard
            ?.climate
            ?.activity
            ?.replace('_', ' ')
            ?.replaceFirstChar(Char::uppercase) ?: card.widgetStateLabel()
    }

private val WidgetScope.levelLabel: String
    get() =
        when (card.kind) {
            DashboardCardKind.Fan -> "Speed"
            DashboardCardKind.Cover -> "Position"
            else -> "Brightness"
        }

private val WidgetScope.levelValue: Float?
    get() = card.percentage?.toFloat() ?: if (card.isOn == false) 0f else null

private fun WidgetScope.setLevel(value: Int) {
    if (canCommand) viewModel.setPercentage(card.itemId, value)
}

/** The light's current colour, for the swatch on colour-capable lights. */
private val DashboardCard.lightColor: Color?
    get() {
        val light = entityCard?.light ?: return null
        if (kind != DashboardCardKind.Light ||
            isOn != true ||
            !(light.supportsColor || light.supportsTemperature)
        ) {
            return null
        }
        val hue = light.hue
        val saturation = light.saturation
        if (light.colorMode in setOf("hs", "xy", "rgb") && hue != null && saturation != null) {
            return Color.hsv(hue.toFloat().coerceIn(0f, 360f), (saturation / 100).toFloat().coerceIn(0f, 1f), 1f)
        }
        // Device data, shown as reported (DESIGN.md): the light's own colour, never a token.
        val kelvin = light.kelvin ?: return null
        val warmth = ((6500 - kelvin) / 4500).toFloat().coerceIn(0f, 1f)
        return Color(1f, 1f - 0.25f * warmth, 1f - 0.55f * warmth)
    }

@Composable
private fun Swatch(
    color: Color,
    diameter: Int,
) {
    Box(
        Modifier
            .size(diameter.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, HomePilotTheme.colors.text.copy(alpha = 0.15f), CircleShape),
    )
}

// MARK: - Mini and Small

@Composable
private fun Badge(scope: WidgetScope) {
    Column(Modifier.fillMaxSize()) {
        scope.icon(30)
        Spacer(Modifier.weight(1f))
        Text(
            if (scope.card.actionStatus == CardActionStatus.Pending) "…" else scope.card.widgetShortStateText(),
            style = MaterialTheme.typography.labelLarge,
            color = scope.palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            scope.title,
            style = MaterialTheme.typography.labelSmall,
            color = scope.palette.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Label(scope: WidgetScope) {
    if (scope.large) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            scope.icon(44)
            Spacer(Modifier.weight(1f))
            Identity(scope, nameLines = 3, large = true)
        }
    } else {
        Row(
            Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            scope.icon(40)
            Box(Modifier.weight(1f)) { Identity(scope, nameLines = if (scope.roomName == null) 2 else 1) }
        }
    }
}

@Composable
private fun Reading(scope: WidgetScope) {
    Column(Modifier.fillMaxSize()) {
        Caption(scope)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ReadingText(scope, 26)
            val trailing = if (scope.card.kind == DashboardCardKind.Climate) scope.climateActivity else scope.roomName
            if (trailing != null) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.labelMedium,
                    color = scope.palette.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
    }
}

// MARK: - Wide

@Composable
private fun WideRow(
    scope: WidgetScope,
    trailingMin: Int,
    trailingMax: Int,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        scope.icon(40)
        Box(Modifier.weight(1f)) { Identity(scope, nameLines = 1) }
        Box(Modifier.widthIn(min = trailingMin.dp, max = trailingMax.dp)) { trailing() }
    }
}

@Composable
private fun LevelBarRow(scope: WidgetScope) {
    WideRow(scope, 140, 190) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            scope.card.lightColor?.let { Swatch(it, 22) }
            WidgetLevelBar(scope.levelLabel, scope.levelValue, scope.palette, scope.canCommand) { scope.setLevel(it) }
        }
    }
}

@Composable
private fun CoverButtons(scope: WidgetScope) {
    val entity = scope.card.entityCard
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (entity?.canOpen == true) {
            WidgetRoundButton(Icons.Default.ArrowUpward, "Open", scope.palette, scope.canCommand, Modifier.weight(1f)) {
                scope.viewModel.openCover(scope.card.itemId)
            }
        }
        if (entity?.canStop == true) {
            WidgetRoundButton(Icons.Default.Pause, "Stop", scope.palette, scope.canCommand, Modifier.weight(1f)) {
                scope.viewModel.stopCover(scope.card.itemId)
            }
        }
        if (entity?.canClose == true) {
            WidgetRoundButton(
                Icons.Default.ArrowDownward,
                "Close",
                scope.palette,
                scope.canCommand,
                Modifier.weight(1f),
            ) {
                scope.viewModel.closeCover(scope.card.itemId)
            }
        }
    }
}

@Composable
private fun CoverBarRow(scope: WidgetScope) {
    Row(
        Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        scope.icon(40)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Identity(scope, nameLines = 1)
            scope.card.percentage?.let { position ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(Radius.pill)
                        .background(scope.palette.track),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth((position / 100f).coerceIn(0.03f, 1f))
                            .background(scope.palette.tint),
                    )
                }
            }
        }
        Box(Modifier.widthIn(min = 140.dp, max = 160.dp)) { CoverButtons(scope) }
    }
}

@Composable
private fun PowerSwitch(scope: WidgetScope) {
    Switch(
        checked = scope.card.isOn == true,
        onCheckedChange = { on -> if (scope.canCommand) scope.viewModel.setPower(scope.card.itemId, on) },
        enabled = scope.canCommand,
        colors = SwitchDefaults.colors(checkedTrackColor = scope.palette.tint),
        modifier = Modifier.semantics { contentDescription = scope.title },
    )
}

@Composable
private fun SwitchContent(scope: WidgetScope) {
    if (scope.large) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                scope.icon(44)
                Spacer(Modifier.weight(1f))
                PowerSwitch(scope)
            }
            Spacer(Modifier.weight(1f))
            Identity(scope, large = true)
        }
    } else {
        WideRow(scope, 52, 60) { PowerSwitch(scope) }
    }
}

@Composable
private fun StepperRow(scope: WidgetScope) {
    val climate = scope.card.entityCard?.climate
    Row(
        Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        scope.icon(40)
        Box(Modifier.weight(1f)) { Identity(scope, nameLines = 1) }
        if (climate != null && climate.supportsTarget && climate.target != null) {
            Box(Modifier.widthIn(min = 140.dp, max = 170.dp)) {
                WidgetStepper(
                    climate.target,
                    climate.minimum,
                    climate.maximum,
                    climate.step,
                    scope.palette,
                    scope.canCommand,
                    large = false,
                ) { if (scope.canCommand) scope.viewModel.setTargetTemperature(scope.card.itemId, it) }
            }
        }
    }
}

@Composable
private fun LockRow(scope: WidgetScope) {
    WideRow(scope, 110, 140) {
        val action = scope.quickAction ?: return@WideRow
        WidgetRoundButton(
            if (action.label == "Unlock") Icons.Default.LockOpen else Icons.Default.Lock,
            action.label,
            scope.palette,
            scope.canCommand,
            Modifier.fillMaxWidth(),
            showLabel = true,
        ) { scope.perform(action) }
    }
}

private val WidgetScope.graphUnit: String
    get() =
        card.unit?.let {
            when {
                it.startsWith("°") -> "°"
                it == "%" -> "%"
                else -> ""
            }
        } ?: if (card.kind == DashboardCardKind.Climate) "°" else ""

@Composable
private fun SparklineRow(scope: WidgetScope) {
    Row(
        Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Caption(scope, scope.roomName?.let { "$it · ${scope.title}" } ?: scope.title)
            ReadingText(scope, 24)
        }
        WidgetSparkline(scope.history, scope.palette, Modifier.weight(1.5f).height(52.dp))
    }
}

@Composable
private fun TimelineRow(scope: WidgetScope) {
    WideRow(scope, 120, 160) { WidgetTimeline(scope.history, scope.palette) }
}

// MARK: - Large

@Composable
private fun Slab(scope: WidgetScope) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            scope.icon(44)
            Spacer(Modifier.weight(1f))
            scope.card.lightColor?.let { color ->
                Box(
                    Modifier
                        .size(44.dp, 32.dp)
                        .clickable(enabled = scope.interactive, onClickLabel = "Colour", onClick = scope.openDetails),
                    contentAlignment = Alignment.CenterStart,
                ) { Swatch(color, 26) }
            }
            Identity(scope, large = true)
        }
        WidgetLevelSlab(
            scope.levelLabel,
            scope.levelValue,
            scope.palette,
            scope.canCommand,
            Modifier.width(52.dp).fillMaxHeight(),
        ) { scope.setLevel(it) }
    }
}

@Composable
private fun Blind(scope: WidgetScope) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            scope.icon(44)
            Spacer(Modifier.weight(1f))
            WidgetBlindVisual(
                scope.card.percentage,
                scope.card.isOn == true,
                scope.palette,
                Modifier.size(46.dp, 54.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Identity(scope, nameLines = 1, large = true)
        CoverButtons(scope)
    }
}

@Composable
private fun DialHeader(scope: WidgetScope) {
    // With large text the name needs the width; the dial and modes show the state.
    val hideActivity = LocalDensity.current.fontScale >= 1.4f && scope.card.actionStatus == CardActionStatus.Idle
    Caption(scope, trailing = if (hideActivity) null else scope.climateActivity)
}

@Composable
private fun Dial(
    scope: WidgetScope,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val climate = scope.card.entityCard?.climate
    WidgetDial(
        target = if (climate?.supportsTarget == true) climate.target else null,
        current = climate?.current,
        minimum = climate?.minimum ?: 7.0,
        maximum = climate?.maximum ?: 30.0,
        step = climate?.step ?: 0.5,
        palette = scope.palette,
        enabled = scope.canCommand,
        compact = compact,
        modifier = modifier,
    ) { if (scope.canCommand) scope.viewModel.setTargetTemperature(scope.card.itemId, it) }
}

@Composable
private fun DialContent(scope: WidgetScope) {
    Column(Modifier.fillMaxSize()) {
        DialHeader(scope)
        Dial(scope, compact = true, modifier = Modifier.weight(1f).fillMaxWidth())
    }
}

@Composable
private fun LockPad(scope: WidgetScope) {
    val action = scope.quickAction
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            scope.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = scope.palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        StateLine(scope)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(if (scope.palette.filled) scope.palette.tint else scope.palette.control)
                    .clickable(
                        enabled = scope.canCommand && action != null,
                        onClickLabel = action?.label,
                    ) { action?.let(scope.perform) }
                    .semantics { contentDescription = action?.label ?: scope.card.widgetStateLabel() },
                contentAlignment = Alignment.Center,
            ) {
                if (scope.card.actionStatus == CardActionStatus.Pending) {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        scope.card.widgetIcon(),
                        contentDescription = null,
                        tint = if (scope.palette.filled) scope.palette.onTint else scope.palette.tint,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LowHigh(scope: WidgetScope) {
    val low = scope.history?.min
    val high = scope.history?.max
    Row(Modifier.fillMaxWidth()) {
        if (low != null && high != null) {
            Text(
                "Low ${formatNumber(low)}",
                style = MaterialTheme.typography.labelSmall,
                color = scope.palette.secondary,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "High ${formatNumber(high)}",
                style = MaterialTheme.typography.labelSmall,
                color = scope.palette.secondary,
                maxLines = 1,
                modifier = Modifier.padding(start = 6.dp),
            )
        } else {
            Text("Last 24 hours", style = MaterialTheme.typography.labelSmall, color = scope.palette.secondary)
        }
    }
}

@Composable
private fun ValueGraph(scope: WidgetScope) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Caption(scope, scope.roomName?.let { "$it · ${scope.title}" } ?: scope.title)
        ReadingText(scope, 32)
        WidgetSparkline(scope.history, scope.palette, Modifier.weight(1f).fillMaxWidth())
        LowHigh(scope)
    }
}

// MARK: - Hero

@Composable
private fun DialGraph(scope: WidgetScope) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight()) {
            DialHeader(scope)
            Dial(scope, compact = false, modifier = Modifier.weight(1f).fillMaxWidth())
        }
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Last 24 hours", style = MaterialTheme.typography.labelMedium, color = scope.palette.secondary)
            WidgetSparkline(scope.history, scope.palette, Modifier.weight(1f).fillMaxWidth())
            ModeButtons(scope)
        }
    }
}

@Composable
private fun ModeButtons(scope: WidgetScope) {
    val modes = scope.card.modes.take(3)
    if (modes.size < 2) return
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        modes.forEach { mode ->
            val selected = scope.card.selectedMode == mode
            Box(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(Radius.pill)
                    .background(if (selected) scope.palette.primary else scope.palette.control)
                    .clickable(enabled = scope.canCommand) { scope.viewModel.setHvacMode(scope.card.itemId, mode) }
                    .semantics { stateDescription = if (selected) "Selected" else "" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    mode.replace('_', ' ').replaceFirstChar(Char::uppercase),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) scope.palette.surface else scope.palette.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ChartContent(scope: WidgetScope) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // The reading column widens with the text, so "Low" and "High" stay on one line.
        val columnWidth = 130.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        Column(Modifier.width(columnWidth).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            scope.icon(36)
            Spacer(Modifier.weight(1f))
            Text(
                scope.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = scope.palette.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ReadingText(scope, 30)
            LowHigh(scope)
        }
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.weight(1f)) {
                WidgetSparkline(scope.history, scope.palette, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.fillMaxHeight().padding(start = 6.dp)) {
                    scope.history?.max?.let {
                        Text(
                            "${formatNumber(it)}${scope.graphUnit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scope.palette.secondary,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    scope.history?.min?.let {
                        Text(
                            "${formatNumber(it)}${scope.graphUnit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scope.palette.secondary,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                Text("24 h", style = MaterialTheme.typography.labelSmall, color = scope.palette.secondary)
                Spacer(Modifier.weight(1f))
                Text("12 h", style = MaterialTheme.typography.labelSmall, color = scope.palette.secondary)
                Spacer(Modifier.weight(1f))
                Text("Now", style = MaterialTheme.typography.labelSmall, color = scope.palette.secondary)
            }
        }
    }
}

// MARK: - Controls

/** A tall level control: the fill rises with brightness or speed. One command on release. */
@Composable
internal fun WidgetLevelSlab(
    label: String,
    value: Float?,
    palette: WidgetPalette,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    commit: (Int) -> Unit,
) {
    // The grid reuses this control for other widgets; gestures must call the current callback.
    val currentCommit by rememberUpdatedState(commit)
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var height by remember { mutableFloatStateOf(1f) }
    val shown = dragValue ?: value ?: 0f
    val shape = Radius.mdShape
    BoxWithConstraints(
        modifier =
            modifier
                .clip(shape)
                .background(palette.track)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    height = size.height.toFloat()
                    detectVerticalDragGestures(
                        onDragStart = { dragValue = ((1 - it.y / height) * 100f).coerceIn(0f, 100f) },
                        onDragEnd = {
                            dragValue?.let { currentCommit(it.roundToInt()) }
                            dragValue = null
                        },
                        onDragCancel = { dragValue = null },
                    ) { change, _ -> dragValue = ((1 - change.position.y / height) * 100f).coerceIn(0f, 100f) }
                }.pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures {
                        currentCommit(
                            ((1 - it.y / size.height) * 100f).coerceIn(0f, 100f).roundToInt(),
                        )
                    }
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
        if (shown > 0f) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(maxOf(16.dp, maxHeight * (shown / 100f)))
                    .clip(shape)
                    .background(palette.fill),
            )
        }
        Text(
            if (value == null) "—" else "${shown.roundToInt()}%",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.primary.copy(alpha = if (enabled) 1f else 0.55f),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
        )
    }
}

/** A thermostat dial: a 270° arc filled to the target, a dot at the room temperature, − / + below. */
@Composable
internal fun WidgetDial(
    target: Double?,
    current: Double?,
    minimum: Double,
    maximum: Double,
    step: Double,
    palette: WidgetPalette,
    enabled: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    commit: (Double) -> Unit,
) {
    fun fraction(value: Double): Float =
        if (maximum <= minimum) 0f else ((value - minimum) / (maximum - minimum)).toFloat().coerceIn(0f, 1f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .padding(4.dp)
                .semantics {
                    contentDescription = "Target temperature"
                    stateDescription = target?.let { "${formatNumber(it)}°" } ?: "Unavailable"
                },
            contentAlignment = Alignment.Center,
        ) {
            val track = palette.track
            val tint = palette.tint
            val dot = palette.primary
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    track,
                    135f,
                    270f,
                    false,
                    Offset(inset, inset),
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
                if (target != null) {
                    drawArc(
                        tint,
                        135f,
                        270f * fraction(target),
                        false,
                        Offset(inset, inset),
                        arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                }
                if (current != null) {
                    val angle = Math.toRadians((135 + 270 * fraction(current)).toDouble())
                    val radius = arcSize.width / 2
                    drawCircle(
                        dot,
                        3.5.dp.toPx(),
                        Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat()),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    (target ?: current)?.let { "${formatNumber(it)}°" } ?: "—",
                    fontSize = if (compact) 24.sp else 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primary,
                    maxLines = 1,
                )
                if (target != null && current != null) {
                    Text(
                        "Now ${formatNumber(current)}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.secondary,
                    )
                }
            }
        }
        if (target != null) {
            Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                DialButton(
                    Icons.Default.Remove,
                    "Lower target temperature",
                    palette,
                    enabled && target - step >= minimum,
                ) {
                    commit(target - step)
                }
                Spacer(Modifier.weight(1f))
                DialButton(
                    Icons.Default.Add,
                    "Raise target temperature",
                    palette,
                    enabled && target + step <= maximum,
                ) {
                    commit(target + step)
                }
            }
        }
    }
}

@Composable
private fun DialButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    palette: WidgetPalette,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(44.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(palette.control), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = palette.primary.copy(alpha = if (enabled) 1f else 0.4f))
        }
    }
}

/** A window with blind slats lowered to the cover's position (100 = fully open). */
@Composable
internal fun WidgetBlindVisual(
    position: Int?,
    isOpen: Boolean,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    val slat = palette.primary.copy(alpha = 0.35f)
    val frame = palette.primary.copy(alpha = 0.35f)
    val pane = palette.onTint.copy(alpha = if (isOpen) 0.55f else 0.25f)
    Canvas(modifier) {
        val corner =
            androidx.compose.ui.geometry
                .CornerRadius(6.dp.toPx())
        drawRoundRect(pane, cornerRadius = corner)
        val closed = 1f - (position ?: if (isOpen) 100 else 0) / 100f
        val covered = maxOf(8.dp.toPx(), size.height * closed)
        val gap = 5.dp.toPx()
        var y = 5.dp.toPx()
        while (y < covered) {
            drawLine(slat, Offset(5.dp.toPx(), y), Offset(size.width - 5.dp.toPx(), y), 3.dp.toPx(), StrokeCap.Round)
            y += gap
        }
        drawRoundRect(frame, cornerRadius = corner, style = Stroke(1.5.dp.toPx()))
    }
}

/** The last 24 hours as a soft line with a fading fill; a quiet baseline while loading. */
@Composable
internal fun WidgetSparkline(
    history: WidgetHistory?,
    palette: WidgetPalette,
    modifier: Modifier = Modifier,
) {
    val points = history?.points.orEmpty()
    val tint = palette.tint
    val track = palette.track
    Canvas(
        modifier.semantics {
            contentDescription = "Last 24 hours"
            stateDescription =
                if (points.size <
                    2
                ) {
                    "Loading"
                } else {
                    "Low ${formatNumber(points.min())}, high ${formatNumber(points.max())}"
                }
        },
    ) {
        if (points.size < 2) {
            drawLine(
                track,
                Offset(0f, size.height / 2),
                Offset(size.width, size.height / 2),
                3.dp.toPx(),
                StrokeCap.Round,
            )
            return@Canvas
        }
        val low = points.min()
        val high = points.max()
        val pad = maxOf((high - low) * 0.15, 0.2)
        val span = (high - low + 2 * pad).coerceAtLeast(0.0001)
        val stroke = 2.dp.toPx()

        fun point(index: Int): Offset =
            Offset(
                size.width * index / (points.size - 1),
                (size.height - stroke) * (1 - ((points[index] - low + pad) / span)).toFloat() + stroke / 2,
            )
        val line = Path()
        points.indices.forEach { i ->
            val p = point(i)
            if (i == 0) {
                line.moveTo(p.x, p.y)
            } else {
                val previous = point(i - 1)
                val midX = (previous.x + p.x) / 2
                line.cubicTo(midX, previous.y, midX, p.y, p.x, p.y)
            }
        }
        val area =
            Path().apply {
                addPath(line)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
        drawPath(area, Brush.verticalGradient(listOf(tint.copy(alpha = 0.35f), tint.copy(alpha = 0.02f))))
        drawPath(line, tint, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** The last 24 hours of an on/off device as a strip, filled where it was open, on or detected. */
@Composable
internal fun WidgetTimeline(
    history: WidgetHistory?,
    palette: WidgetPalette,
) {
    val spans = history?.spans.orEmpty()
    Column(
        Modifier.semantics {
            contentDescription = "Last 24 hours"
            stateDescription = history?.let { "${spans.size} times" } ?: "Loading"
        },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val tint = palette.tint
        val track = palette.track
        Canvas(Modifier.fillMaxWidth().height(12.dp).clip(Radius.pill)) {
            drawRect(track)
            spans.forEach { span ->
                drawRect(
                    tint,
                    topLeft = Offset((size.width * span.start).toFloat(), 0f),
                    size = Size(maxOf(3.dp.toPx(), (size.width * (span.end - span.start)).toFloat()), size.height),
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text("24 h", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
            Spacer(Modifier.weight(1f))
            Text("Now", style = MaterialTheme.typography.labelSmall, color = palette.secondary)
        }
    }
}
