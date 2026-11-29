package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// Agenda list view
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun AgendaListViewCompose(
    items: List<AgendaItem>,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    onSelectDay: (Int, Int, Int) -> Unit,
) {
    data class Section(
        val dateKey: Int,
        val header: String,
        val isPast: Boolean,
        val items: List<AgendaItem>,
    )

    val today = LocalDate.now()

    // Overdue: incomplete todos with isOverdue flag
    val overdueItems =
        items
            .filterIsInstance<AgendaItem.Todo>()
            .filter { it.isOverdue && !it.isCompleted }

    var overdueExpanded by remember { mutableStateOf(false) }
    val overdueCollapsed = overdueItems.size > 2
    val visibleOverdue = if (overdueCollapsed && !overdueExpanded) overdueItems.take(2) else overdueItems

    val sections = mutableListOf<Section>()
    val seen = mutableMapOf<Int, Int>()

    for (item in items) {
        val (y, m, d) =
            when (item) {
                is AgendaItem.Event -> Triple(item.year, item.month, item.day)
                is AgendaItem.Todo -> Triple(item.year, item.month, item.day)
            }
        val dateKey = y * 10000 + m * 100 + d
        val date = runCatching { LocalDate.of(y, m, d) }.getOrNull() ?: continue
        val isPast = date.isBefore(today)
        val header =
            when {
                date == today -> "Today"
                date == today.plusDays(1) -> "Tomorrow"
                date == today.minusDays(1) -> "Yesterday"
                else -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy"))
            }
        val idx = seen[dateKey]
        if (idx != null) {
            val existing = sections[idx]
            sections[idx] = existing.copy(items = existing.items + item)
        } else {
            seen[dateKey] = sections.size
            sections += Section(dateKey, header, isPast, listOf(item))
        }
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        // ── Overdue section ───────────────────────────────────────────────────
        if (overdueItems.isNotEmpty()) {
            stickyHeader(key = "header-overdue") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Overdue",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                }
                HorizontalDivider()
            }
            items(visibleOverdue, key = { "overdue-${it.id}" }) { todo ->
                AgendaListRow(item = todo, isPast = true, onCompleteTodo = onCompleteTodo)
                HorizontalDivider(thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            }
            if (overdueCollapsed) {
                item(key = "overdue-toggle") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { overdueExpanded = !overdueExpanded }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (overdueExpanded) "Show less" else "+ ${overdueItems.size - 2} more",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    HorizontalDivider()
                }
            }
        }

        // ── Chronological sections ────────────────────────────────────────────
        sections.forEach { section ->
            stickyHeader(key = "header-${section.dateKey}") {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                            .clickable {
                                val y = section.dateKey / 10000
                                val m = (section.dateKey / 100) % 100
                                val d = section.dateKey % 100
                                onSelectDay(y, m, d)
                            }.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = section.header,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        fontStyle = if (section.isPast) FontStyle.Italic else FontStyle.Normal,
                        color =
                            if (section.isPast) {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
                HorizontalDivider()
            }
            items(section.items, key = { it.id }) { item ->
                AgendaListRow(item = item, isPast = section.isPast, onCompleteTodo = onCompleteTodo)
                HorizontalDivider(thickness = 0.5.dp, modifier = Modifier.padding(start = 56.dp))
            }
        }
    }
}

@Composable
private fun AgendaListRow(
    item: AgendaItem,
    isPast: Boolean,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    val (title, colorHex, timeLabel, isTodo, isCompleted) =
        when (item) {
            is AgendaItem.Event ->
                ItemRowData(
                    title = item.title,
                    colorHex = item.colorHex,
                    timeLabel =
                        "%02d:%02d – %02d:%02d".format(
                            item.startHour,
                            item.startMinute,
                            item.endHour,
                            item.endMinute,
                        ),
                    isTodo = false,
                    isCompleted = false,
                )
            is AgendaItem.Todo ->
                ItemRowData(
                    title = item.title,
                    colorHex = item.colorHex,
                    timeLabel = if (item.isAllDay) "All day" else "%02d:%02d".format(item.dueHour, item.dueMinute),
                    isTodo = true,
                    isCompleted = item.isCompleted,
                )
        }
    val accent = parseHexColor(colorHex)

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .width(4.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent.copy(alpha = if (isPast) 0.4f else 1f)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                fontStyle = if (isPast && !isCompleted) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (isCompleted) TextDecoration.LineThrough else null,
                color =
                    when {
                        isCompleted -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        isPast -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        else -> MaterialTheme.colorScheme.onSurface
                    },
            )
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (isTodo) {
            IconButton(
                onClick = { if (!isCompleted) (item as? AgendaItem.Todo)?.let { onCompleteTodo(it) } },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = if (isCompleted) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (isCompleted) "Completed" else "Mark complete",
                    tint = if (isCompleted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class ItemRowData(
    val title: String,
    val colorHex: String,
    val timeLabel: String,
    val isTodo: Boolean,
    val isCompleted: Boolean,
)
