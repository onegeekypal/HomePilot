package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDay
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

private const val FIRST_YEAR = 1900
private const val YEARS = 200

/**
 * Pages through months (or years) with the finger. When a page settles the model moves to
 * it ([onShowPage]); when the model moves elsewhere (Today, date picker) the pager follows.
 */
@Composable
private fun rememberAgendaPager(
    page: Int,
    pageCount: Int,
    onShowPage: (Int) -> Unit,
): PagerState {
    val state = rememberPagerState(initialPage = page) { pageCount }
    LaunchedEffect(state.settledPage) {
        if (state.settledPage != page) onShowPage(state.settledPage)
    }
    LaunchedEffect(page) {
        if (state.currentPage != page && !state.isScrollInProgress) state.animateScrollToPage(page)
    }
    return state
}

// ── Month ─────────────────────────────────────────────────────────────────────

@Composable
internal fun AgendaMonthPager(
    items: List<AgendaItem>,
    selected: AgendaDay,
    today: AgendaDay,
    compact: Boolean,
    onShowMonth: (AgendaDay) -> Unit,
    onSelectDay: (AgendaDay) -> Unit,
    onSelectItem: (AgendaItem) -> Unit,
) {
    val byDay = remember(items) { items.groupBy { it.agendaDay } }
    val page = (selected.year - FIRST_YEAR) * 12 + selected.month - 1
    val pager =
        rememberAgendaPager(page, YEARS * 12) { shown ->
            onShowMonth(AgendaDay(FIRST_YEAR + shown / 12, shown % 12 + 1, 1))
        }
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("agendaMonthPager")) { index ->
        val month = YearMonth.of(FIRST_YEAR + index / 12, index % 12 + 1)
        MonthGrid(
            month = month,
            byDay = byDay,
            selected = selected.takeIf { index == page },
            today = today,
            compact = compact,
            onSelectDay = onSelectDay,
            onSelectItem = onSelectItem,
        )
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    byDay: Map<AgendaDay, List<AgendaItem>>,
    selected: AgendaDay?,
    today: AgendaDay,
    compact: Boolean,
    onSelectDay: (AgendaDay) -> Unit,
    onSelectItem: (AgendaItem) -> Unit,
) {
    val locale = currentLocale()
    val first = month.atDay(1)
    val gridStart = first.minusDays((first.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            for (i in 0 until 7) {
                Text(
                    gridStart.plusDays(i.toLong()).dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val rowHeight = maxHeight / 6
            // Lines that fit under the day number in each cell.
            val lines = ((rowHeight - 26.dp) / (if (compact) 15.dp else 17.dp)).toInt().coerceAtLeast(0)
            Column {
                for (week in 0 until 6) {
                    Row(Modifier.height(rowHeight)) {
                        for (weekday in 0 until 7) {
                            val date = gridStart.plusDays((week * 7 + weekday).toLong())
                            MonthCell(
                                date = date,
                                inMonth = YearMonth.from(date) == month,
                                items = byDay[date.toAgendaDay()].orEmpty(),
                                isToday = date.toAgendaDay() == today,
                                isSelected = date.toAgendaDay() == selected,
                                lines = lines,
                                onSelectDay = onSelectDay,
                                onSelectItem = onSelectItem,
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthCell(
    date: LocalDate,
    inMonth: Boolean,
    items: List<AgendaItem>,
    isToday: Boolean,
    isSelected: Boolean,
    lines: Int,
    onSelectDay: (AgendaDay) -> Unit,
    onSelectItem: (AgendaItem) -> Unit,
    modifier: Modifier,
) {
    val numberColor =
        when {
            isToday -> MaterialTheme.colorScheme.surface
            !inMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.onSurface
        }
    val circle =
        when {
            isToday -> AgendaUi.nowLine
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            else -> Color.Transparent
        }
    Column(
        modifier
            .clickable(role = Role.Button) { onSelectDay(date.toAgendaDay()) }
            .padding(2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Box(Modifier.size(24.dp).background(circle, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                "${date.dayOfMonth}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
                color = numberColor,
            )
        }
        if (!inMonth) return@Column
        val shown = if (items.size > lines) (lines - 1).coerceAtLeast(0) else items.size
        items.take(shown).forEach { item -> MonthLine(item, onSelectItem) }
        if (items.size > shown) {
            Text(
                "+${items.size - shown} more",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** Apple-style lines: all-day items as a tinted bar, timed ones as "● 10:00 Title". */
@Composable
private fun MonthLine(
    item: AgendaItem,
    onSelectItem: (AgendaItem) -> Unit,
) {
    val hue = agendaHue(item.hueHex)
    val modifier = Modifier.fillMaxWidth().clickable { onSelectItem(item) }
    if (item.allDay) {
        Text(
            item.title,
            style = MaterialTheme.typography.labelSmall,
            color = hue.text.agendaColor(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                modifier
                    .background(
                        hue.fill.agendaColor(),
                        RoundedCornerShape(4.dp),
                    ).padding(horizontal = Space.x4),
        )
    } else {
        val time =
            when (item) {
                is AgendaItem.Event -> agendaTime(item.startHour, item.startMinute)
                is AgendaItem.Todo -> agendaTime(item.dueHour, item.dueMinute)
            }
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(hue.swatch.agendaColor(), CircleShape))
            Text(
                " $time ${item.title}",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ── Year ──────────────────────────────────────────────────────────────────────

@Composable
internal fun AgendaYearPager(
    items: List<AgendaItem>,
    selectedYear: Int,
    today: AgendaDay,
    onShowYear: (Int) -> Unit,
    onSelectMonth: (Int, Int) -> Unit,
) {
    val counts = remember(items) { items.groupingBy { it.agendaDay }.eachCount() }
    val pager = rememberAgendaPager(selectedYear - FIRST_YEAR, YEARS) { onShowYear(FIRST_YEAR + it) }
    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("agendaYearPager")) { index ->
        Column(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                modifier = Modifier.weight(1f).padding(horizontal = DashboardDesign.spaceM),
                horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
                verticalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
            ) {
                items((1..12).toList()) { month ->
                    MiniMonth(YearMonth.of(FIRST_YEAR + index, month), counts, today) {
                        onSelectMonth(FIRST_YEAR + index, month)
                    }
                }
            }
            BusyKey()
        }
    }
}

@Composable
private fun MiniMonth(
    month: YearMonth,
    counts: Map<AgendaDay, Int>,
    today: AgendaDay,
    onClick: () -> Unit,
) {
    val locale = currentLocale()
    val isCurrent = month.year == today.year && month.monthValue == today.month
    val first = month.atDay(1)
    val leading = first.dayOfWeek.value - DayOfWeek.MONDAY.value
    Column(
        Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = month.month.getDisplayName(TextStyle.FULL, locale) },
    ) {
        Text(
            month.month.getDisplayName(TextStyle.FULL, locale),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (isCurrent) AgendaUi.nowLine else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = Space.x4),
        )
        for (week in 0 until 6) {
            Row {
                for (weekday in 0 until 7) {
                    val dayNumber = week * 7 + weekday - leading + 1
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (dayNumber in 1..month.lengthOfMonth()) {
                            val day = AgendaDay(month.year, month.monthValue, dayNumber)
                            HeatDay(dayNumber, counts[day] ?: 0, day == today, day < today)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatDay(
    number: Int,
    count: Int,
    isToday: Boolean,
    isPast: Boolean,
) {
    val level = if (count == 0) -1 else (count - 1).coerceAtMost(2)
    val background =
        when {
            isToday -> AgendaUi.nowLine
            level >= 0 -> AgendaUi.heat[level]
            else -> Color.Transparent
        }
    val text =
        when {
            isToday -> MaterialTheme.colorScheme.surface
            level == 2 -> AgendaUi.heatInk
            isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.onSurface
        }
    Box(Modifier.fillMaxSize().padding(1.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
        Text("$number", style = MaterialTheme.typography.labelSmall, color = text)
    }
}

/** "Quieter … Busier": what the heat map's shades mean. */
@Composable
private fun BusyKey() {
    Row(
        Modifier.fillMaxWidth().padding(DashboardDesign.spaceM),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Quieter", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        AgendaUi.heat.forEach { shade ->
            Box(Modifier.padding(horizontal = 2.dp).size(12.dp).background(shade, CircleShape))
        }
        Spacer(Modifier.width(6.dp))
        Text("Busier", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
