package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDayInfo
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaSyncState
import java.time.ZoneId
import java.time.ZonedDateTime

// ── Constants ──────────────────────────────────────────────────────────────────
internal val HOUR_ROW_HEIGHT = 64.dp
internal val TIME_COLUMN_WIDTH = 52.dp

// ── Date navigation header ─────────────────────────────────────────────────────

@Composable
internal fun AgendaDateHeader(
    dateFormatted: String,
    isToday: Boolean,
    showTodayButton: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onGoToToday: () -> Unit,
    onOpenDatePicker: () -> Unit,
    viewOptionsMenu: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        viewOptionsMenu()
        IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous") }
        Text(
            text = dateFormatted,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(
            onClick = onOpenDatePicker,
        ) { Icon(Icons.Default.CalendarMonth, contentDescription = "Open date picker") }
        if (showTodayButton) {
            TextButton(onClick = onGoToToday, enabled = !isToday) {
                Text(
                    "Today",
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (isToday) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                )
            }
        }
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next") }
    }
}

@Composable
internal fun AgendaSyncStatus(
    state: AgendaSyncState,
    lastSyncedAt: String?,
    error: String?,
    onRetry: () -> Unit,
) {
    val message =
        when (state) {
            AgendaSyncState.LOADING_CACHE ->
                "Loading saved agenda..."
            AgendaSyncState.SHOWING_CACHED_DATA ->
                lastSyncedAt?.let { "Showing saved agenda · $it" } ?: "Showing saved agenda"
            AgendaSyncState.REFRESHING ->
                lastSyncedAt?.let { "Updating agenda... · $it" } ?: "Updating agenda..."
            AgendaSyncState.REFRESH_FAILED ->
                error ?: "Could not update agenda"
            AgendaSyncState.REFRESHED ->
                lastSyncedAt
            AgendaSyncState.IDLE ->
                null
        } ?: return

    val isError = state == AgendaSyncState.REFRESH_FAILED
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    if (isError) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                ).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isError) {
            TextButton(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
    HorizontalDivider()
}

// ── Week strip ─────────────────────────────────────────────────────────────────

@Composable
internal fun WeekStrip(
    weekDays: List<AgendaDayInfo>,
    onDaySelected: (AgendaDayInfo) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(weekDays) { listState.scrollToItem((weekDays.indexOfFirst { it.isSelected }).coerceAtLeast(0)) }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(horizontal = 12.dp),
    ) {
        items(weekDays) { dayInfo ->
            WeekDayChip(dayInfo = dayInfo, onClick = { onDaySelected(dayInfo) })
        }
    }
}

@Composable
private fun WeekDayChip(
    dayInfo: AgendaDayInfo,
    onClick: () -> Unit,
) {
    val selectedBg = MaterialTheme.colorScheme.primary
    Column(
        modifier =
            Modifier
                .width(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (dayInfo.isSelected) selectedBg else Color.Transparent)
                .then(
                    if (dayInfo.isToday &&
                        !dayInfo.isSelected
                    ) {
                        Modifier.border(1.dp, selectedBg, RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    },
                ).clickable(onClick = onClick)
                .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            dayInfo.dayOfWeekShort,
            fontSize = 11.sp,
            color =
                if (dayInfo.isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
        Text(
            dayInfo.day.toString(),
            fontSize = 18.sp,
            fontWeight =
                if (dayInfo.isSelected ||
                    dayInfo.isToday
                ) {
                    FontWeight.Bold
                } else {
                    FontWeight.Normal
                },
            color =
                if (dayInfo.isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
        Box(
            modifier =
                Modifier.size(5.dp).clip(CircleShape).background(
                    when {
                        dayInfo.isSelected ->
                            MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = if (dayInfo.hasItems) 1f else 0f,
                            )
                        dayInfo.hasItems -> MaterialTheme.colorScheme.primary
                        else -> Color.Transparent
                    },
                ),
        )
    }
}

// ── Column layout helpers ──────────────────────────────────────────────────────

// Cascade is safe only when event B's top edge clears event A's title zone.
//
// Day view  (HOUR_ROW_HEIGHT = 64 dp, title area ≈ 20 dp):
//   ceil(20 × 60 / 64) = 19 min → round up to 20.
// Week view (HOUR_ROW_HEIGHT = 64 dp, title area ≈ 15 dp):
//   ceil(15 × 60 / 64) = 14 min → round up to 15.
private const val CONCURRENT_THRESHOLD_DAY = 20
internal const val CONCURRENT_THRESHOLD_WEEK = 15

/** useCascade = true  → Apple Calendar-style cascade (staggered starts)
 *              false → equal-width side-by-side columns (concurrent/similar starts) */
internal data class ItemColumnInfo(
    val columnIndex: Int,
    val totalColumns: Int,
    val useCascade: Boolean = false,
)

internal fun computeColumnLayouts(
    items: List<AgendaItem>,
    concurrentThresholdMinutes: Int = CONCURRENT_THRESHOLD_DAY,
): Map<AgendaItem, ItemColumnInfo> {
    data class Entry(
        val item: AgendaItem,
        val startMin: Int,
        val endMin: Int,
    )
    val entries =
        items
            .map { item ->
                val (s, e) =
                    when (item) {
                        is AgendaItem.Event ->
                            Pair(
                                item.startHour * 60 + item.startMinute,
                                maxOf(
                                    item.endHour * 60 + item.endMinute,
                                    item.startHour * 60 + item.startMinute + 30,
                                ),
                            )
                        is AgendaItem.Todo ->
                            item.dueHour * 60 + item.dueMinute to
                                item.dueHour * 60 + item.dueMinute + 30
                    }
                Entry(item, s, e)
            }.sortedBy { it.startMin }

    val clusters = mutableListOf<MutableList<Entry>>()
    for (entry in entries) {
        val cluster = clusters.firstOrNull { c -> c.any { it.endMin > entry.startMin } }
        if (cluster != null) cluster.add(entry) else clusters.add(mutableListOf(entry))
    }

    val result = mutableMapOf<AgendaItem, ItemColumnInfo>()
    for (cluster in clusters) {
        // Step 1: greedy column assignment.
        val colEnds = mutableListOf<Int>()
        val assigns = mutableMapOf<AgendaItem, Int>()
        for (entry in cluster.sortedBy { it.startMin }) {
            val col = colEnds.indexOfFirst { it <= entry.startMin }
            val assigned =
                if (col ==
                    -1
                ) {
                    colEnds.add(entry.endMin)
                    colEnds.size - 1
                } else {
                    colEnds[col] = entry.endMin
                    col
                }
            assigns[entry.item] = assigned
        }
        val total = colEnds.size

        // Step 2: cascade only if every adjacent depth pair is spread far enough
        // that the upper card's top clears the lower card's title zone.
        var useCascade = true
        if (total > 1) {
            val startsByCol = mutableMapOf<Int, MutableList<Int>>()
            for (entry in cluster) {
                startsByCol
                    .getOrPut(
                        assigns[entry.item] ?: 0,
                    ) { mutableListOf() }
                    .add(entry.startMin)
            }
            loop@ for (d in 0 until total - 1) {
                val startsD = startsByCol[d] ?: emptyList()
                val startsD1 = startsByCol[d + 1] ?: emptyList()
                for (s1 in startsD1) {
                    for (s0 in startsD) {
                        if ((s1 - s0) < concurrentThresholdMinutes) {
                            useCascade = false
                            break@loop
                        }
                    }
                }
            }
        }

        for ((item, col) in assigns) result[item] = ItemColumnInfo(col, total, useCascade)
    }
    return result
}

// ── Day timeline ───────────────────────────────────────────────────────────────

@Composable
internal fun DayTimeline(
    agendaItems: List<AgendaItem>,
    overdueItems: List<AgendaItem.Todo> = emptyList(),
    selectedYear: Int,
    selectedMonth: Int,
    selectedDay: Int,
    onCompleteTodo: (AgendaItem.Todo) -> Unit = {},
) {
    val allDayItems = agendaItems.filterIsInstance<AgendaItem.Todo>().filter { it.isAllDay }
    val timedItems =
        agendaItems.filter { item ->
            when (item) {
                is AgendaItem.Event -> true
                is AgendaItem.Todo -> !item.isAllDay
            }
        }
    val scrollState = rememberScrollState()
    val nowHour = remember { ZonedDateTime.now(ZoneId.systemDefault()).hour }
    LaunchedEffect(selectedYear, selectedMonth, selectedDay) {
        scrollState.animateScrollTo((nowHour * 64 * 3).coerceAtLeast(0))
    }
    val columnLayouts = remember(timedItems) { computeColumnLayouts(timedItems) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (overdueItems.isNotEmpty() || allDayItems.isNotEmpty()) {
            DayTopBanner(overdueItems = overdueItems, allDayItems = allDayItems, onCompleteTodo = onCompleteTodo)
            HorizontalDivider()
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
            val cardAreaWidth = maxWidth - TIME_COLUMN_WIDTH - 12.dp
            Column {
                for (hour in 0..23) HourRow(hour = hour)
                Spacer(modifier = Modifier.height(HOUR_ROW_HEIGHT))
            }
            val cascadeStep = 10.dp
            val maxCascadeLevels = 3
            timedItems.forEach { item ->
                val layout = columnLayouts[item] ?: ItemColumnInfo(0, 1)
                val depth = layout.columnIndex
                val total = layout.totalColumns
                val cascadeX: Dp
                val cardWidth: Dp
                if (!layout.useCascade) {
                    // Concurrent events: equal-width side-by-side columns.
                    val colW = (cardAreaWidth - 4.dp) / total
                    cascadeX = colW * depth
                    cardWidth = colW - 2.dp
                } else {
                    val cascadeLevels = minOf(total - 1, maxCascadeLevels)
                    val totalCascadeOffset = cascadeStep * cascadeLevels
                    if (total <= maxCascadeLevels + 1) {
                        cascadeX = cascadeStep * depth
                        cardWidth = cardAreaWidth - totalCascadeOffset - 4.dp
                    } else {
                        val extraEvents = total - maxCascadeLevels
                        val sharedWidth = (cardAreaWidth - totalCascadeOffset - 4.dp) / extraEvents
                        if (depth < maxCascadeLevels) {
                            cascadeX = cascadeStep * depth
                            cardWidth = cardAreaWidth - totalCascadeOffset - 4.dp
                        } else {
                            cascadeX = totalCascadeOffset + sharedWidth * (depth - maxCascadeLevels)
                            cardWidth = sharedWidth
                        }
                    }
                }
                val xOffset = TIME_COLUMN_WIDTH + 4.dp + cascadeX
                TimedItemCard(
                    item = item,
                    xOffset = xOffset,
                    cardWidth = cardWidth,
                    zDepth = if (layout.useCascade) depth else 0,
                    onCompleteTodo = onCompleteTodo,
                )
            }
        }
    }
}

// ── Combined day-top banner (overdue + all-day, max 2 visible) ─────────────────

private enum class DayTopItemKind { OVERDUE, ALL_DAY }

private data class DayTopItem(
    val todo: AgendaItem.Todo,
    val kind: DayTopItemKind,
)

@Composable
private fun DayTopBanner(
    overdueItems: List<AgendaItem.Todo>,
    allDayItems: List<AgendaItem.Todo>,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    val combined =
        remember(overdueItems, allDayItems) {
            overdueItems.map { DayTopItem(it, DayTopItemKind.OVERDUE) } +
                allDayItems.map { DayTopItem(it, DayTopItemKind.ALL_DAY) }
        }
    var expanded by remember { mutableStateOf(false) }
    val collapsed = combined.size > 2
    val visible = if (collapsed && !expanded) combined.take(2) else combined
    val hasOverdue = overdueItems.isNotEmpty()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    if (hasOverdue) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        visible.forEach { (todo, kind) ->
            val isOverdue = kind == DayTopItemKind.OVERDUE
            val accent = if (isOverdue) MaterialTheme.colorScheme.error else parseHexColor(todo.colorHex)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (todo.isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = accent,
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clickable(enabled = !todo.isCompleted) { onCompleteTodo(todo) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = todo.title,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                        color =
                            if (todo.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    )
                    if (isOverdue && !todo.isAllDay) {
                        Text(
                            "%02d:%02d".format(todo.dueHour, todo.dueMinute),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        )
                    }
                }
                if (isOverdue) {
                    Text(
                        "overdue",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    )
                }
            }
        }
        if (collapsed) {
            Text(
                text = if (expanded) "Show less" else "+ ${combined.size - 2} more",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { expanded = !expanded }.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun HourRow(hour: Int) {
    Row(modifier = Modifier.fillMaxWidth().height(HOUR_ROW_HEIGHT), verticalAlignment = Alignment.Top) {
        Text(
            "%02d:00".format(hour),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(TIME_COLUMN_WIDTH).padding(top = 4.dp, start = 8.dp),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(
                        0.5.dp,
                    ).padding(top = 10.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

@Composable
private fun TimedItemCard(
    item: AgendaItem,
    xOffset: Dp,
    cardWidth: Dp,
    zDepth: Int = 0,
    onCompleteTodo: (AgendaItem.Todo) -> Unit = {},
) {
    val startHour: Int
    val startMinute: Int
    val durationMinutes: Int
    val isEvent: Boolean
    val isCompleted: Boolean
    val colorHex: String
    val title: String
    val description: String
    when (item) {
        is AgendaItem.Event -> {
            startHour = item.startHour
            startMinute = item.startMinute
            durationMinutes =
                ((item.endHour - item.startHour) * 60 + (item.endMinute - item.startMinute)).coerceAtLeast(30)
            isEvent =
                true
            isCompleted = false
            colorHex = item.colorHex
            title = item.title
            description = item.description
        }
        is AgendaItem.Todo -> {
            startHour = item.dueHour
            startMinute = item.dueMinute
            durationMinutes = 30
            isEvent =
                false
            isCompleted = item.isCompleted
            colorHex = item.colorHex
            title = item.title
            description =
                item.description
        }
    }
    val topOffset = (startHour * HOUR_ROW_HEIGHT.value + startMinute * HOUR_ROW_HEIGHT.value / 60f).dp
    val cardHeight = (durationMinutes * HOUR_ROW_HEIGHT.value / 60f).coerceAtLeast(32f).dp
    val accent = parseHexColor(colorHex)
    Box(
        modifier =
            Modifier
                .zIndex(
                    zDepth.toFloat(),
                ).offset(x = xOffset, y = topOffset)
                .width(cardWidth)
                .height(cardHeight)
                .clip(RoundedCornerShape(6.dp))
                // Opaque background so cascaded cards fully occlude the one beneath —
                // prevents titles of lower-depth events bleeding through.
                .background(MaterialTheme.colorScheme.surface)
                .background(accent.copy(alpha = 0.15f))
                .startAccentBorder(width = 3.dp, color = accent)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!isEvent) {
                Icon(
                    if (isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    null,
                    tint = accent,
                    modifier =
                        Modifier
                            .size(
                                14.dp,
                            ).padding(top = 1.dp)
                            .clickable(enabled = !isCompleted) {
                                (item as? AgendaItem.Todo)?.let { onCompleteTodo(it) }
                            },
                )
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color =
                        if (isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (description.isNotBlank() &&
                    cardHeight >= 50.dp
                ) {
                    Text(
                        description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
