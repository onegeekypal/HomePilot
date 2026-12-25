package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepurser.android.components.HPButton
import pl.onegeekypal.homepurser.android.components.HPButtonVariant
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepurser.mainTabs.agenda.endMinutes
import pl.onegeekypal.homepurser.mainTabs.agenda.startMinutes
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Phones: an event's or to-do's details in a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AgendaEventDetailSheet(
    item: AgendaItem,
    calendarName: String?,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("agendaEventDetail")) {
        AgendaEventDetailContent(item, calendarName, onCompleteTodo, Modifier.padding(bottom = Space.x24))
    }
}

/**
 * Tablet Day view: the selected item's details beside the grid. Empty by default ("No
 * event selected"), and reset by the caller when the day changes.
 */
@Composable
internal fun AgendaDayDetailPane(
    item: AgendaItem?,
    dayHasItems: Boolean,
    calendarName: String?,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    onAddItem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.testTag("agendaDayDetailPane")) {
        if (item != null) {
            AgendaEventDetailContent(item, calendarName, onCompleteTodo, Modifier.verticalScroll(rememberScrollState()))
        } else {
            Column(
                Modifier.fillMaxSize().padding(DashboardDesign.spaceL),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.x12, Alignment.CenterVertically),
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.EventNote,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "No Event Selected",
                    style = HomePurserType.headline,
                )
                Text(
                    if (dayHasItems) "Tap an event to see its details." else "Nothing is planned for this day.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                HPButton(text = "Add Item", variant = HPButtonVariant.Secondary, onClick = onAddItem)
            }
        }
    }
}

@Composable
private fun AgendaEventDetailContent(
    item: AgendaItem,
    calendarName: String?,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hue = agendaHue(item.hueHex)
    val date = item.agendaDay.toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    val minutes = item.endMinutes - item.startMinutes
    val duration =
        when {
            item.allDay || item is AgendaItem.Todo -> null
            minutes % 60 == 0 -> "${minutes / 60} h"
            minutes > 60 -> "${minutes / 60} h ${minutes % 60} min"
            else -> "$minutes min"
        }
    Column(
        modifier.fillMaxWidth().padding(horizontal = DashboardDesign.spaceL),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            item.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        if (calendarName != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.x8),
            ) {
                Box(Modifier.size(10.dp).background(hue.swatch.agendaColor(), CircleShape))
                Text(
                    calendarName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(date, style = MaterialTheme.typography.bodyLarge)
        Text(
            listOfNotNull(item.timeLabel(), duration).joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (item.description.isNotBlank()) {
            Text(item.description, style = MaterialTheme.typography.bodyMedium)
        }
        if (item is AgendaItem.Todo && !item.isCompleted) {
            HPButton(text = "Mark Complete", onClick = { onCompleteTodo(item) })
        }
    }
}
