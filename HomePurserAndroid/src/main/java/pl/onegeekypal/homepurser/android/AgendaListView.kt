package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDates
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDay
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaItem
import java.time.format.TextStyle

private data class AgendaListSection(
    val day: AgendaDay,
    val items: List<AgendaItem>,
)

/**
 * The scrolling list: a card per day under a pinned header with the big day number.
 * Opens at today; [scrollToTodayToken] jumps back there (scrollToItem also stops a fling).
 * Overdue to-dos sit in an orange card at the top of today.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AgendaListView(
    items: List<AgendaItem>,
    today: AgendaDay,
    scrollToTodayToken: Int,
    onSelectDay: (AgendaDay) -> Unit,
    onSelectItem: (AgendaItem) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    onLoadMorePast: () -> Unit,
    onLoadMoreFuture: () -> Unit,
) {
    val overdue =
        remember(items) {
            items.filterIsInstance<AgendaItem.Todo>().filter { it.isOverdue && !it.isCompleted }
        }
    val sections =
        remember(items, today) {
            val grouped =
                items
                    .filterNot { it is AgendaItem.Todo && it.isOverdue && !it.isCompleted }
                    .groupBy { it.agendaDay }
                    .toMutableMap()
            if (overdue.isNotEmpty()) grouped.getOrPut(today) { emptyList() }
            grouped.entries.sortedBy { it.key }.map { AgendaListSection(it.key, it.value) }
        }
    val listState = rememberLazyListState()
    // Two rows per section: header and card.
    val todayIndex = sections.indexOfFirst { it.day >= today }.coerceAtLeast(0) * 2
    var paging by remember { mutableStateOf(false) }

    LaunchedEffect(scrollToTodayToken, sections.isNotEmpty()) {
        if (sections.isNotEmpty()) listState.scrollToItem(todayIndex)
    }
    // Load more once the user scrolls near either end.
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { if (it) paging = true }
    }
    LaunchedEffect(listState, paging, sections.size) {
        if (!paging) return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex to
                listState.layoutInfo.visibleItemsInfo
                    .lastOrNull()
                    ?.index
        }.collect { (first, last) ->
            if (first <= 1) onLoadMorePast()
            if (last != null && last >= listState.layoutInfo.totalItemsCount - 2) onLoadMoreFuture()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("agendaList"),
        contentPadding = PaddingValues(bottom = AgendaUi.floatingInset),
    ) {
        sections.forEach { section ->
            stickyHeader(key = "h-${section.day.key}") {
                DayHeader(section.day, today) { onSelectDay(section.day) }
            }
            item(key = "c-${section.day.key}") {
                Column(
                    Modifier.padding(horizontal = DashboardDesign.spaceM).padding(top = Space.x8, bottom = Space.x24),
                    verticalArrangement = Arrangement.spacedBy(Space.x8),
                ) {
                    if (section.day == today && overdue.isNotEmpty()) {
                        OverdueCard(overdue, onSelectItem, onCompleteTodo)
                    }
                    if (section.items.isNotEmpty()) {
                        DayCard(section.items, isPast = section.day < today, tint = null, onSelectItem, onCompleteTodo)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(
    day: AgendaDay,
    today: AgendaDay,
    onClick: () -> Unit,
) {
    val locale = currentLocale()
    val date = day.toLocalDate()
    val relative =
        when (day) {
            today -> "Today"
            AgendaDates.shifted(today, 1) -> "Tomorrow"
            else -> null
        }
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
    val month = date.month.getDisplayName(TextStyle.SHORT, locale)
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = DashboardDesign.spaceM, vertical = 6.dp)
            .semantics { heading() }
            .alpha(if (day < today) 0.55f else 1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = if (day == today) AgendaUi.nowLine else MaterialTheme.colorScheme.onSurface,
        )
        Column {
            Text(relative ?: weekday, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                if (relative != null) "$weekday, $month" else "$month ${date.year}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Overdue to-dos: the first two, then "+N more" to expand (as iOS). */
@Composable
private fun OverdueCard(
    overdue: List<AgendaItem.Todo>,
    onSelectItem: (AgendaItem) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val collapsible = overdue.size > 2
    val shown = if (collapsible && !expanded) overdue.take(2) else overdue
    Column {
        DayCard(shown, isPast = false, tint = AgendaUi.overdue, onSelectItem, onCompleteTodo)
        if (collapsible) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.testTag("agendaOverdueToggle"),
            ) {
                Text(if (expanded) "Show less" else "+${overdue.size - 2} more")
            }
        }
    }
}

@Composable
private fun DayCard(
    items: List<AgendaItem>,
    isPast: Boolean,
    tint: Color?,
    onSelectItem: (AgendaItem) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    val shape = RoundedCornerShape(AgendaUi.cardRadius)
    Column(
        Modifier
            .fillMaxWidth()
            .background(tint?.copy(alpha = 0.14f) ?: MaterialTheme.colorScheme.surfaceContainerLow, shape)
            .alpha(if (isPast) 0.6f else 1f),
    ) {
        items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(thickness = 0.5.dp, modifier = Modifier.padding(start = 76.dp))
            ListRow(item, onSelectItem, onCompleteTodo)
        }
    }
}

@Composable
private fun ListRow(
    item: AgendaItem,
    onSelectItem: (AgendaItem) -> Unit,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    val hue = agendaHue(item.hueHex)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) { onSelectItem(item) }
            .padding(horizontal = DashboardDesign.spaceM, vertical = 10.dp)
            .semantics { contentDescription = "${item.title}, ${item.timeLabel()}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.width(48.dp)) {
            when {
                item.allDay -> TimeText("All day")
                item is AgendaItem.Event -> {
                    TimeText(agendaTime(item.startHour, item.startMinute))
                    TimeText(agendaTime(item.endHour, item.endMinute), secondary = true)
                }
                item is AgendaItem.Todo -> TimeText(agendaTime(item.dueHour, item.dueMinute))
            }
        }
        if (item is AgendaItem.Todo) {
            AgendaTodoCheck(item, hue.swatch.agendaColor(), onCompleteTodo)
        } else {
            Box(Modifier.size(8.dp).background(hue.swatch.agendaColor(), CircleShape))
        }
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.description.isNotBlank()) {
                Text(
                    item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TimeText(
    text: String,
    secondary: Boolean = false,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (secondary) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
}
