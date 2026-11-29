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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.WeekFields

// ─────────────────────────────────────────────────────────────────────────────
// Week view
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun AgendaWeekView(
    items: List<AgendaItem>,
    weekStartYear: Int,
    weekStartMonth: Int,
    weekStartDay: Int,
    onSelectDay: (Int, Int, Int) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    // Compute Monday-start of the selected week
    val anchor = LocalDate.of(weekStartYear, weekStartMonth, weekStartDay)
    val weekFields = WeekFields.of(LocalLocale.current.platformLocale)
    val dowValue = anchor.get(weekFields.dayOfWeek()) // Mon=1 … Sun=7 for ISO
    val monday = anchor.minusDays((dowValue - 1).toLong())

    val days = (0..6).map { monday.plusDays(it.toLong()) }
    val today = LocalDate.now()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val dayColWidth = (maxWidth - TIME_COLUMN_WIDTH) / 7

        Column(modifier = Modifier.fillMaxSize()) {
            // Day header row
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Spacer(modifier = Modifier.width(TIME_COLUMN_WIDTH))
                days.forEach { d ->
                    Column(
                        modifier =
                            Modifier
                                .width(dayColWidth)
                                .fillMaxHeight()
                                .clickable { onSelectDay(d.year, d.monthValue, d.dayOfMonth) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text =
                                d.dayOfWeek.name
                                    .take(3)
                                    .lowercase()
                                    .replaceFirstChar { it.uppercaseChar() },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val isToday = d == today
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent),
                        ) {
                            Text(
                                text = "${d.dayOfMonth}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                color =
                                    if (isToday) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            val scrollState = rememberScrollState()
            LaunchedEffect(Unit) {
                val h = ZonedDateTime.now(ZoneId.systemDefault()).hour
                scrollState.scrollTo((h * HOUR_ROW_HEIGHT.value * 3).toInt().coerceAtLeast(0))
            }

            Box(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
                // Hour grid lines
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.width(TIME_COLUMN_WIDTH)) {
                        for (h in 0..23) {
                            Box(modifier = Modifier.height(HOUR_ROW_HEIGHT).width(TIME_COLUMN_WIDTH)) {
                                Text(
                                    text = "%02d:00".format(h),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 4.dp, top = 2.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(HOUR_ROW_HEIGHT))
                    }
                    // 7 day columns
                    days.forEach { d ->
                        Column(
                            modifier =
                                Modifier
                                    .width(dayColWidth)
                                    .border(start = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            for (h in 0..23) {
                                Box(
                                    modifier =
                                        Modifier
                                            .height(HOUR_ROW_HEIGHT)
                                            .fillMaxWidth()
                                            .border(
                                                bottom = 0.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                                            ),
                                ) {}
                            }
                            Spacer(modifier = Modifier.height(HOUR_ROW_HEIGHT))
                        }
                    }
                }

                // Timed items
                days.forEachIndexed { colIdx, d ->
                    val dayItems =
                        items.filter { item ->
                            when (item) {
                                is AgendaItem.Event ->
                                    item.year == d.year &&
                                        item.month == d.monthValue &&
                                        item.day == d.dayOfMonth
                                is AgendaItem.Todo ->
                                    !item.isAllDay &&
                                        item.year == d.year &&
                                        item.month == d.monthValue &&
                                        item.day == d.dayOfMonth
                            }
                        }
                    val layouts = computeColumnLayouts(dayItems, CONCURRENT_THRESHOLD_WEEK)
                    val colX = TIME_COLUMN_WIDTH + dayColWidth * colIdx
                    val colAvail = dayColWidth - 2.dp
                    val weekCascadeStep = 6.dp
                    val weekMaxCascadeLevels = 3

                    dayItems.forEach { item ->
                        val layout = layouts[item] ?: ItemColumnInfo(0, 1)
                        val depth = layout.columnIndex
                        val total = layout.totalColumns
                        val cascadeX: Dp
                        val cardWidth: Dp
                        if (!layout.useCascade) {
                            val colW = (colAvail - 1.dp) / total
                            cascadeX = colW * depth
                            cardWidth = colW - 1.dp
                        } else {
                            val cascadeLevels = minOf(total - 1, weekMaxCascadeLevels)
                            val totalCascadeOffset = weekCascadeStep * cascadeLevels
                            if (total <= weekMaxCascadeLevels + 1) {
                                cascadeX = weekCascadeStep * depth
                                cardWidth = colAvail - totalCascadeOffset - 1.dp
                            } else {
                                val extraEvents = total - weekMaxCascadeLevels
                                val sharedWidth = (colAvail - totalCascadeOffset - 1.dp) / extraEvents
                                if (depth < weekMaxCascadeLevels) {
                                    cascadeX = weekCascadeStep * depth
                                    cardWidth = colAvail - totalCascadeOffset - 1.dp
                                } else {
                                    cascadeX = totalCascadeOffset + sharedWidth * (depth - weekMaxCascadeLevels)
                                    cardWidth = sharedWidth
                                }
                            }
                        }
                        val xOff = colX + 1.dp + cascadeX
                        WeekItemCard(
                            item = item,
                            xOffset = xOff,
                            width = cardWidth,
                            zDepth = if (layout.useCascade) depth else 0,
                            onCompleteTodo = onCompleteTodo,
                        )
                    }
                }

                // Now-indicator line
                val nowMinutes = ZonedDateTime.now(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }
                val nowY = (nowMinutes * HOUR_ROW_HEIGHT.value / 60f).dp
                Row(modifier = Modifier.offset(x = TIME_COLUMN_WIDTH - 4.dp, y = nowY).fillMaxWidth()) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.Red))
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.Red))
                }
            }
        }
    }
}

@Composable
private fun WeekItemCard(
    item: AgendaItem,
    xOffset: Dp,
    width: Dp,
    zDepth: Int = 0,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    val startHour: Int
    val startMinute: Int
    val durationMin: Int
    val title: String
    val colorHex: String
    val isEvent: Boolean
    val isCompleted: Boolean

    when (item) {
        is AgendaItem.Event -> {
            startHour = item.startHour
            startMinute = item.startMinute
            durationMin = ((item.endHour - item.startHour) * 60 + (item.endMinute - item.startMinute)).coerceAtLeast(30)
            title = item.title
            colorHex = item.colorHex
            isEvent = true
            isCompleted = false
        }
        is AgendaItem.Todo -> {
            startHour = item.dueHour
            startMinute = item.dueMinute
            durationMin = 30
            title = item.title
            colorHex = item.colorHex
            isEvent = false
            isCompleted = item.isCompleted
        }
    }

    val topOffset = (startHour * HOUR_ROW_HEIGHT.value + startMinute * HOUR_ROW_HEIGHT.value / 60f).dp
    val cardHeight = (durationMin * HOUR_ROW_HEIGHT.value / 60f).coerceAtLeast(20f).dp
    val accent = parseHexColor(colorHex)

    Box(
        modifier =
            Modifier
                .zIndex(zDepth.toFloat())
                .offset(x = xOffset, y = topOffset)
                .width(width)
                .height(cardHeight)
                .clip(RoundedCornerShape(3.dp))
                // Opaque background so cascaded cards fully occlude the one beneath.
                .background(MaterialTheme.colorScheme.surface)
                .background(accent.copy(alpha = 0.15f))
                .startAccentBorder(width = 2.dp, color = accent)
                .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!isEvent) {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = accent,
                    modifier =
                        Modifier
                            .size(10.dp)
                            .padding(top = 1.dp)
                            .clickable(
                                enabled = !isCompleted,
                            ) { (item as? AgendaItem.Todo)?.let { onCompleteTodo(it) } },
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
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
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Month view
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun MonthDayCellContent(
    year: Int,
    month: Int,
    day: Int,
    isCurrentMonth: Boolean,
    isToday: Boolean,
    isPast: Boolean,
    isSelected: Boolean,
    cellItems: List<AgendaItem>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier =
            modifier
                .fillMaxHeight()
                .background(
                    when {
                        isSelected && isCurrentMonth -> accent.copy(alpha = 0.08f)
                        else -> Color.Transparent
                    },
                ).border(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                .clickable(enabled = isCurrentMonth, onClick = onClick)
                .padding(3.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        // Day number
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isToday) accent else Color.Transparent),
        ) {
            Text(
                text = if (isCurrentMonth) "$day" else "",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                color =
                    when {
                        !isCurrentMonth -> Color.Transparent
                        isToday -> MaterialTheme.colorScheme.onPrimary
                        isPast -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
            )
        }
        // Chips (up to 2)
        cellItems.take(2).forEach { item ->
            val (chipTitle, chipColor) =
                when (item) {
                    is AgendaItem.Event -> Pair(item.title, parseHexColor(item.colorHex))
                    is AgendaItem.Todo -> Pair(item.title, parseHexColor(item.colorHex))
                }
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .background(chipColor.copy(alpha = 0.15f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(chipColor))
                Text(
                    text = chipTitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color =
                        if (isPast) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (cellItems.size > 2) {
            Text(
                text = "+${cellItems.size - 2}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun AgendaMonthView(
    items: List<AgendaItem>,
    selectedYear: Int,
    selectedMonth: Int,
    selectedDay: Int,
    onSelectDay: (Int, Int, Int) -> Unit,
) {
    data class MC(
        val year: Int,
        val month: Int,
        val day: Int,
        val cur: Boolean,
        val today: Boolean,
        val past: Boolean,
    )

    val todayDate = LocalDate.now()
    val firstDay = LocalDate.of(selectedYear, selectedMonth, 1)
    val wf = WeekFields.ISO
    val leadCount = ((firstDay.get(wf.dayOfWeek()) - 1) + 7) % 7
    val daysInM = firstDay.lengthOfMonth()

    val cells = mutableListOf<MC>()
    for (i in leadCount downTo 1) {
        val d = firstDay.minusDays(i.toLong())
        cells += MC(d.year, d.monthValue, d.dayOfMonth, false, false, true)
    }
    for (i in 1..daysInM) {
        val d = LocalDate.of(selectedYear, selectedMonth, i)
        cells += MC(selectedYear, selectedMonth, i, true, d == todayDate, d.isBefore(todayDate))
    }
    val trailing = (7 - cells.size % 7) % 7
    val lastDay = LocalDate.of(selectedYear, selectedMonth, daysInM)
    for (i in 1..trailing) {
        val d = lastDay.plusDays(i.toLong())
        cells += MC(d.year, d.monthValue, d.dayOfMonth, false, false, false)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        HorizontalDivider()
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            cells.chunked(7).forEach { rowCells ->
                Row(modifier = Modifier.fillMaxWidth().height(80.dp)) {
                    rowCells.forEach { cell ->
                        val isSelected =
                            cell.cur &&
                                cell.year == selectedYear &&
                                cell.month == selectedMonth &&
                                cell.day == selectedDay
                        val ci =
                            items.filter { item ->
                                when (item) {
                                    is AgendaItem.Event ->
                                        item.year == cell.year &&
                                            item.month == cell.month &&
                                            item.day == cell.day
                                    is AgendaItem.Todo ->
                                        item.year == cell.year &&
                                            item.month == cell.month &&
                                            item.day == cell.day
                                }
                            }
                        MonthDayCellContent(
                            year = cell.year,
                            month = cell.month,
                            day = cell.day,
                            isCurrentMonth = cell.cur,
                            isToday = cell.today,
                            isPast = cell.past,
                            isSelected = isSelected,
                            cellItems = ci,
                            modifier = Modifier.weight(1f),
                            onClick = { if (cell.cur) onSelectDay(cell.year, cell.month, cell.day) },
                        )
                    }
                }
                HorizontalDivider(thickness = 0.5.dp)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Year view
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun AgendaYearView(
    items: List<AgendaItem>,
    selectedYear: Int,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onSelectMonth: (Int, Int) -> Unit,
    viewOptionsMenu: @Composable () -> Unit,
) {
    val monthNames =
        listOf(
            "January",
            "February",
            "March",
            "April",
            "May",
            "June",
            "July",
            "August",
            "September",
            "October",
            "November",
            "December",
        )

    Column(modifier = Modifier.fillMaxSize()) {
        // Year nav header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            viewOptionsMenu()
            IconButton(onClick = onPreviousYear) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous year")
            }
            Text(
                text = "$selectedYear",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            IconButton(onClick = onNextYear) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next year")
            }
            Spacer(modifier = Modifier.size(48.dp)) // mirror options menu width
        }
        HorizontalDivider()

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            // 2-column grid of mini months
            val rows = (1..12).chunked(2)
            items(rows) { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { month ->
                        MiniMonthBlock(
                            year = selectedYear,
                            month = month,
                            monthName = monthNames[month - 1],
                            items = items,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectMonth(selectedYear, month) },
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MiniMonthBlock(
    year: Int,
    month: Int,
    monthName: String,
    items: List<AgendaItem>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val todayDate = LocalDate.now()
    val firstDay = LocalDate.of(year, month, 1)
    val wf = WeekFields.ISO
    val leadCount = ((firstDay.get(wf.dayOfWeek()) - 1) + 7) % 7
    val daysInM = firstDay.lengthOfMonth()

    data class MC(
        val day: Int,
        val cur: Boolean,
        val today: Boolean,
        val past: Boolean,
        val hasItems: Boolean,
    )
    val cells = mutableListOf<MC>()
    for (i in leadCount downTo 1) cells += MC(0, false, false, true, false)
    for (i in 1..daysInM) {
        val d = LocalDate.of(year, month, i)
        val hi =
            items.any { item ->
                when (item) {
                    is AgendaItem.Event -> item.year == year && item.month == month && item.day == i
                    is AgendaItem.Todo -> item.year == year && item.month == month && item.day == i
                }
            }
        cells += MC(i, true, d == todayDate, d.isBefore(todayDate), hi)
    }
    val trailing = (7 - cells.size % 7) % 7
    for (i in 0 until trailing) cells += MC(0, false, false, false, false)

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick)
                .padding(8.dp),
    ) {
        Text(
            text = monthName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        // Day-of-week abbreviations
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { l ->
                Text(
                    l,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
        // Calendar grid
        cells.chunked(7).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { cell ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (cell.today) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    ),
                        ) {
                            Text(
                                text = if (cell.cur) "${cell.day}" else "",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color =
                                    when {
                                        !cell.cur -> Color.Transparent
                                        cell.today -> MaterialTheme.colorScheme.onPrimary
                                        cell.past -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                            )
                        }
                        Box(
                            modifier =
                                Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (cell.hasItems) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    ),
                        )
                    }
                }
            }
        }
    }
}
