package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

/** Three years either side of today, so the strip can be swiped freely. */
private const val STRIP_SPAN_DAYS = 3 * 366L

/**
 * A row of days, seven to the width, that scrolls with the finger and snaps to days. When
 * a swipe settles the selection moves by the same number of days (it keeps its place in
 * the row), like swiping the grid. Tapping a day selects it. When the selection changes
 * elsewhere the row scrolls to show it. The days shown on the grid are drawn as one band:
 * one in Day view, three in the phone Week view.
 */
@Composable
internal fun AgendaDayStrip(
    selected: AgendaDay,
    today: AgendaDay,
    daysWithItems: Set<AgendaDay>,
    bandDays: Int,
    onSelect: (AgendaDay) -> Unit,
    modifier: Modifier = Modifier,
) {
    val origin = remember(today) { today.toLocalDate().minusDays(STRIP_SPAN_DAYS) }
    val count = (STRIP_SPAN_DAYS * 2 + 1).toInt()

    fun indexOf(day: AgendaDay) =
        ChronoUnit.DAYS
            .between(origin, day.toLocalDate())
            .toInt()
            .coerceIn(0, count - 1)

    fun weekStartIndex(day: AgendaDay): Int {
        val date = day.toLocalDate()
        return indexOf(date.minusDays((date.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong()).toAgendaDay())
    }
    val selectedIndex = indexOf(selected)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = weekStartIndex(selected))
    val isDragged by listState.interactionSource.collectIsDraggedAsState()
    var swipeColumn by remember { mutableStateOf<Int?>(null) }

    // A swipe keeps the selected day's column: remember it, then select there on settle.
    LaunchedEffect(isDragged) {
        if (isDragged && swipeColumn == null) {
            swipeColumn = (selectedIndex - listState.firstVisibleItemIndex).coerceIn(0, 6)
        }
    }
    LaunchedEffect(listState.isScrollInProgress) {
        val column = swipeColumn ?: return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        swipeColumn = null
        val target = (listState.firstVisibleItemIndex + column).coerceIn(0, count - 1)
        if (target != selectedIndex) onSelect(origin.plusDays(target.toLong()).toAgendaDay())
    }
    // Selection changed elsewhere: scroll only when it (and its band) would be off screen.
    LaunchedEffect(selectedIndex) {
        if (swipeColumn != null) return@LaunchedEffect
        val first = listState.firstVisibleItemIndex
        val lastNeeded = selectedIndex + maxOf(bandDays, 1) - 1
        if (selectedIndex < first || lastNeeded > first + 6) {
            listState.animateScrollToItem(weekStartIndex(selected))
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().testTag("agendaDayStrip")) {
        val chipWidth = maxWidth / 7
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState, SnapPosition.Start),
        ) {
            items(count = count, key = { it }) { index ->
                val day = origin.plusDays(index.toLong())
                val inBand = bandDays > 0 && index in selectedIndex until selectedIndex + bandDays
                DayChip(
                    date = day,
                    isToday = day.toAgendaDay() == today,
                    hasItems = day.toAgendaDay() in daysWithItems,
                    bandStart = inBand && index == selectedIndex,
                    bandEnd = inBand && index == selectedIndex + bandDays - 1,
                    inBand = inBand,
                    modifier = Modifier.width(chipWidth),
                    onClick = { onSelect(day.toAgendaDay()) },
                )
            }
        }
    }
}

@Composable
private fun DayChip(
    date: LocalDate,
    isToday: Boolean,
    hasItems: Boolean,
    inBand: Boolean,
    bandStart: Boolean,
    bandEnd: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val locale = currentLocale()
    val band =
        // The selected range is a pill: round only at its two ends.
        RoundedCornerShape(
            topStartPercent = if (bandStart) 50 else 0,
            bottomStartPercent = if (bandStart) 50 else 0,
            topEndPercent = if (bandEnd) 50 else 0,
            bottomEndPercent = if (bandEnd) 50 else 0,
        )
    val weekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    val label =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)) +
            if (hasItems) ", has items" else ""
    Column(
        modifier =
            modifier
                .padding(vertical = Space.x4)
                .then(
                    if (inBand) {
                        Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), band)
                    } else {
                        Modifier
                    },
                ).clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 6.dp)
                .semantics {
                    contentDescription = label
                    selected = inBand
                },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
            style = MaterialTheme.typography.labelSmall,
            color =
                if (weekend) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
        Text(
            "${date.dayOfMonth}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
            color = if (isToday) AgendaUi.nowLine else MaterialTheme.colorScheme.onSurface,
        )
        val dot = if (hasItems) MaterialTheme.colorScheme.onSurfaceVariant else Color.Transparent
        Box(Modifier.size(4.dp).background(dot, CircleShape))
    }
}
