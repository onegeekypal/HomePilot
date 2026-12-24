package pl.onegeekypal.homepurser.android

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDates
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDay
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaOverlapLayout
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaOverlapSlot
import pl.onegeekypal.homepurser.mainTabs.agenda.endMinutes
import pl.onegeekypal.homepurser.mainTabs.agenda.startMinutes
import java.time.DayOfWeek
import java.time.format.TextStyle
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Day and Week grid: [dayCount] columns starting at [start] (the selected day is always
 * the left-most), sharing one vertical scroll so neighbouring days line up. A horizontal
 * swipe follows the finger and settles on whole days. Overlaps nest Apple-style (shared
 * with iOS): an event starting inside a longer one is drawn inside it.
 */
@Composable
internal fun AgendaTimeGrid(
    items: List<AgendaItem>,
    start: AgendaDay,
    dayCount: Int,
    showsDayHeaders: Boolean,
    today: AgendaDay,
    nowMinutes: Int,
    overdue: List<AgendaItem.Todo>,
    selectedItemId: String?,
    onSelectItem: (AgendaItem) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    onShiftDays: (Int) -> Unit,
    onSelectDay: (AgendaDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val byDay = remember(items) { items.groupBy { it.agendaDay } }
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    // Pinch to zoom the hours, like iOS; kept while the screen is shown.
    var hourHeight by rememberSaveable(stateSaver = DpSaver) { mutableStateOf(AgendaUi.hourHeight) }
    val hourPx = with(density) { hourHeight.toPx() }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    // Open at the morning, or an hour before now on today.
    LaunchedEffect(Unit) {
        val hour = if (start == today) (nowMinutes / 60 - 1).coerceAtLeast(0) else 7
        scroll.scrollTo((hour * hourPx).roundToInt())
    }

    BoxWithConstraints(modifier.fillMaxSize().testTag("agendaTimeGrid")) {
        val columnsWidth = maxWidth - AgendaUi.timeColumnWidth
        val columnWidth = columnsWidth / dayCount
        val columnPx = with(density) { columnWidth.toPx() }
        // Columns either side of the visible ones, so a swipe reveals real days.
        val days = (-1..dayCount).map { AgendaDates.shifted(start, it) }

        Column(Modifier.fillMaxSize()) {
            if (showsDayHeaders) {
                Row(Modifier.padding(start = AgendaUi.timeColumnWidth).clipToBounds()) {
                    days.forEach { day ->
                        DayHeader(day, today, Modifier.width(columnWidth).dragOffset(drag.value, columnPx)) {
                            onSelectDay(day)
                        }
                    }
                }
            }
            val allDay =
                days.map { day ->
                    val dayOverdue = if (dayCount == 1 && day == today) overdue else emptyList()
                    byDay[day].orEmpty().filter { it.allDay } + dayOverdue
                }
            if (allDay.any { it.isNotEmpty() }) {
                Row(Modifier.padding(start = AgendaUi.timeColumnWidth).clipToBounds()) {
                    days.forEachIndexed { index, day ->
                        AllDayCell(
                            items = allDay[index],
                            isPast = day < today,
                            onSelectItem = onSelectItem,
                            modifier = Modifier.width(columnWidth).dragOffset(drag.value, columnPx),
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 0.5.dp)

            Row(
                Modifier
                    .fillMaxSize()
                    .pinchToZoom { zoom ->
                        hourHeight = (hourHeight * zoom).coerceIn(AgendaUi.minHourHeight, AgendaUi.maxHourHeight)
                    }.verticalScroll(scroll),
            ) {
                HourRail(hourHeight, nowMinutes = nowMinutes.takeIf { days.drop(1).take(dayCount).contains(today) })
                Box(
                    Modifier
                        .weight(1f)
                        .height(hourHeight * 24)
                        .clipToBounds()
                        .pointerInput(start, dayCount, columnPx) {
                            val tracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = { tracker.resetTracking() },
                                onHorizontalDrag = { change, amount ->
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    scope.launch { drag.snapTo(drag.value + amount) }
                                },
                                onDragEnd = {
                                    val projected = drag.value + tracker.calculateVelocity().x * 0.2f
                                    val shift = (-projected / columnPx).roundToInt().coerceIn(-dayCount, dayCount)
                                    scope.launch {
                                        drag.animateTo(-shift * columnPx, spring(dampingRatio = 0.9f, stiffness = 500f))
                                        if (shift != 0) onShiftDays(shift)
                                        drag.snapTo(0f)
                                    }
                                },
                                onDragCancel = { scope.launch { drag.animateTo(0f) } },
                            )
                        },
                ) {
                    HourLines(hourHeight)
                    days.forEachIndexed { index, day ->
                        DayColumn(
                            items = byDay[day].orEmpty().filter { !it.allDay },
                            day = day,
                            today = today,
                            nowMinutes = nowMinutes,
                            hourHeight = hourHeight,
                            columnWidth = columnWidth,
                            dayCount = dayCount,
                            selectedItemId = selectedItemId,
                            onSelectItem = onSelectItem,
                            onCompleteTodo = onCompleteTodo,
                            modifier =
                                Modifier
                                    .width(columnWidth)
                                    .fillMaxHeight()
                                    .offset { IntOffset(((index - 1) * columnPx + drag.value).roundToInt(), 0) },
                        )
                    }
                }
            }
        }
    }
}

/** Header and all-day cells move with the swipe like the columns. */
private fun Modifier.dragOffset(
    drag: Float,
    columnPx: Float,
) = offset { IntOffset((drag - columnPx).roundToInt(), 0) }

@Composable
private fun DayHeader(
    day: AgendaDay,
    today: AgendaDay,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val locale = currentLocale()
    val date = day.toLocalDate()
    val isToday = day == today
    Column(
        modifier.clickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val circle = if (isToday) AgendaUi.nowLine else MaterialTheme.colorScheme.surfaceContainerLow
        Box(Modifier.size(30.dp).background(circle, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                "${date.dayOfMonth}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isToday) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun AllDayCell(
    items: List<AgendaItem>,
    isPast: Boolean,
    onSelectItem: (AgendaItem) -> Unit,
    modifier: Modifier,
) {
    Column(modifier.padding(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.take(2).forEach { item ->
            val overdue = item is AgendaItem.Todo && item.isOverdue && !item.isCompleted
            val hue = agendaHue(if (overdue) agendaOverdueHex() else item.hueHex)
            Text(
                item.title,
                style = MaterialTheme.typography.labelSmall,
                color = (if (isPast) hue.pastText else hue.text).agendaColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            (if (isPast) hue.pastFill else hue.fill).agendaColor(),
                            RoundedCornerShape(AgendaUi.chipRadius),
                        ).clickable { onSelectItem(item) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        if (items.size > 2) {
            Text(
                "+${items.size - 2}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

/** Hour labels, with a red "now" pill on today. */
@Composable
private fun HourRail(
    hourHeight: Dp,
    nowMinutes: Int?,
) {
    Box(Modifier.width(AgendaUi.timeColumnWidth).height(hourHeight * 24)) {
        for (hour in 1 until 24) {
            Text(
                agendaTime(hour, 0),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset(x = 8.dp, y = hourHeight * hour - 7.dp),
            )
        }
        if (nowMinutes != null) {
            Text(
                agendaTime(nowMinutes / 60, nowMinutes % 60),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.surface,
                modifier =
                    Modifier
                        .offset(x = 4.dp, y = hourHeight * (nowMinutes / 60f) - 8.dp)
                        .background(AgendaUi.nowLine, RoundedCornerShape(AgendaUi.chipRadius))
                        .padding(horizontal = Space.x4, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun HourLines(hourHeight: Dp) {
    val line = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    for (hour in 1 until 24) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = line,
            modifier = Modifier.offset(y = hourHeight * hour),
        )
    }
}

@Composable
private fun DayColumn(
    items: List<AgendaItem>,
    day: AgendaDay,
    today: AgendaDay,
    nowMinutes: Int,
    hourHeight: Dp,
    columnWidth: Dp,
    dayCount: Int,
    selectedItemId: String?,
    onSelectItem: (AgendaItem) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val hourPx = with(density) { hourHeight.toPx() }
    val weekend = day.toLocalDate().dayOfWeek.let { it == DayOfWeek.SATURDAY || it == DayOfWeek.SUNDAY }
    val tint =
        when {
            day < today -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.03f)
            weekend -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.02f)
            else -> Color.Transparent
        }
    // The block title row must stay visible above a nested block.
    val titlePx = with(density) { AgendaUi.titleRowHeight.toPx() }
    val threshold = AgendaOverlapLayout.threshold(hourPx.toDouble(), titlePx.toDouble())
    val minimumMinutes = ceil(with(density) { AgendaUi.minimumBlockHeight.toPx() } * 60 / hourPx).toInt()
    val slots =
        remember(items, threshold, minimumMinutes) {
            AgendaOverlapLayout.slots(items, threshold, minimumMinutes)
        }
    val widthPx = with(density) { (columnWidth - 2.dp).toPx() }
    val nestStep = with(density) { (if (dayCount == 1) 18.dp else AgendaUi.nestStep).toPx() }

    Box(modifier.background(tint)) {
        items.forEach { item ->
            val slot = slots[item.id] ?: AgendaOverlapSlot(0, 0, 1)
            val frame = AgendaOverlapLayout.frame(slot, widthPx.toDouble(), nestStep.toDouble(), maxDepth = 3)
            val top = item.startMinutes * hourPx / 60
            val minimumPx = with(density) { AgendaUi.minimumBlockHeight.toPx() }
            val seamPx = with(density) { AgendaUi.seam.toPx() }
            val heightPx = maxOf(minimumPx, (item.endMinutes - item.startMinutes) * hourPx / 60) - seamPx
            val isPast = day < today || (day == today && item.endMinutes <= nowMinutes)
            AgendaEventBlock(
                item = item,
                isPast = isPast,
                compact = dayCount > 2,
                isNested = slot.depth > 0,
                isSelected = item.id == selectedItemId,
                showsTime = heightPx >= with(density) { 38.dp.toPx() },
                showsNotes = heightPx >= with(density) { 72.dp.toPx() },
                onClick = { onSelectItem(item) },
                onCompleteTodo = onCompleteTodo,
                modifier =
                    Modifier
                        .offset { IntOffset((1 + frame.x).roundToInt(), top.roundToInt()) }
                        .width(with(density) { frame.width.toFloat().toDp() })
                        .height(with(density) { heightPx.toDp() }),
            )
        }
        if (day == today) {
            val y = with(density) { (nowMinutes * hourPx / 60).toDp() }
            Box(
                Modifier
                    .offset(y = y - 0.75.dp)
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(AgendaUi.nowLine),
            )
            Box(Modifier.offset(x = (-4).dp, y = y - 4.dp).size(8.dp).background(AgendaUi.nowLine, CircleShape))
        }
    }
}

/** One event or to-do on the grid: events filled with their colour, to-dos outlined. */
@Composable
internal fun AgendaEventBlock(
    item: AgendaItem,
    isPast: Boolean,
    compact: Boolean,
    isNested: Boolean,
    isSelected: Boolean,
    showsTime: Boolean,
    showsNotes: Boolean,
    onClick: () -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hue = agendaHue(item.hueHex)
    val shape = RoundedCornerShape(AgendaUi.eventRadius)
    val isTodo = item is AgendaItem.Todo
    val fill =
        if (isTodo) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            (if (isPast) hue.pastFill else hue.fill).agendaColor()
        }
    // To-dos sit on the bare card, so their text is checked against the card, not a fill.
    val text = if (isTodo) hue.surfaceText.agendaColor() else (if (isPast) hue.pastText else hue.text).agendaColor()
    val outline =
        when {
            isSelected -> text
            isTodo -> hue.swatch.agendaColor()
            else -> hue.rim.agendaColor()
        }
    Box(
        modifier
            .then(
                // A ring in the card colour separates a nested block from the one under it.
                if (isNested) Modifier.border(3.dp, MaterialTheme.colorScheme.surfaceContainerLow, shape) else Modifier,
            ).background(fill, shape)
            .border(if (isSelected) 2.dp else 0.75.dp, outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${item.title}, ${item.timeLabel()}" }
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.x4)) {
            if (item is AgendaItem.Todo) AgendaTodoCheck(item, hue.swatch.agendaColor(), onCompleteTodo)
            val secondary =
                if (isTodo) text else (if (isPast) hue.pastSecondaryText else hue.secondaryText).agendaColor()
            val titleStyle = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium
            Column {
                if (showsTime || compact) {
                    Text(
                        item.title,
                        style = titleStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = text,
                        maxLines = if (showsTime) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    // A short block: the start time beside the title, on one line.
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.x4)) {
                        Text(
                            item.title,
                            style = titleStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val start = agendaTime(item.startMinutes / 60, item.startMinutes % 60)
                        Text(start, style = titleStyle, color = secondary)
                    }
                }
                if (showsTime && !compact) {
                    Text(item.timeLabel(), style = MaterialTheme.typography.labelSmall, color = secondary, maxLines = 1)
                }
                if (showsNotes && !compact && item.description.isNotBlank()) {
                    Text(
                        item.description,
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** The to-do circle; tapping it completes the to-do. */
@Composable
internal fun AgendaTodoCheck(
    todo: AgendaItem.Todo,
    color: Color,
    onComplete: (AgendaItem.Todo) -> Unit,
) {
    Box(
        Modifier
            .size(16.dp)
            .border(1.5.dp, color, CircleShape)
            .background(if (todo.isCompleted) color else Color.Transparent, CircleShape)
            .clickable(role = Role.Checkbox, enabled = !todo.isCompleted) { onComplete(todo) }
            .semantics { contentDescription = if (todo.isCompleted) "Completed" else "Mark complete" },
    )
}

/** Saves the zoom across recompositions and configuration changes. */
private val DpSaver = Saver<Dp, Float>(save = { it.value }, restore = { it.dp })

/**
 * Reports pinch zoom factors while two or more fingers are down. One-finger drags pass
 * through untouched to the vertical scroll and the day swipe.
 */
private fun Modifier.pinchToZoom(onZoom: (Float) -> Unit) =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            do {
                val event = awaitPointerEvent()
                if (event.changes.count { it.pressed } >= 2) {
                    val zoom = event.calculateZoom()
                    if (zoom != 1f) {
                        onZoom(zoom)
                        event.changes.forEach { it.consume() }
                    }
                }
            } while (event.changes.any { it.pressed })
        }
    }
