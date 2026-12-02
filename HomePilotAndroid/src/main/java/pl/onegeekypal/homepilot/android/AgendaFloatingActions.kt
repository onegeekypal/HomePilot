package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDay
import java.time.format.TextStyle

/**
 * Floating over the calendar, in the thumb's reach: + at the bottom right on every size,
 * with Today at the bottom left on phones (tablets have it in the control row).
 */
@Composable
internal fun AgendaFloatingActions(
    showsToday: Boolean,
    today: AgendaDay,
    onGoToToday: () -> Unit,
    onNewEvent: () -> Unit,
    onNewTodo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(DashboardDesign.spaceM),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (showsToday) AgendaTodayButton(today, onGoToToday) else Spacer(Modifier.size(0.dp))
        AgendaCreateButton(onNewEvent, onNewTodo)
    }
}

/** Today, shown as today's date like a calendar page: the weekday small and red on top. */
@Composable
internal fun AgendaTodayButton(
    today: AgendaDay,
    onClick: () -> Unit,
) {
    val locale = currentLocale()
    val date = today.toLocalDate()
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).uppercase()
    val spoken = "Today, ${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)} ${date.dayOfMonth}"
    SmallFloatingActionButton(
        onClick = onClick,
        modifier =
            Modifier
                .size(48.dp)
                .testTag("agendaTodayButton")
                .semantics { contentDescription = spoken },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                weekday,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AgendaUi.nowLine,
            )
            Text(
                "${date.dayOfMonth}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** The one place to create: a tap makes an event, a long press offers a to-do too. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AgendaCreateButton(
    onNewEvent: () -> Unit,
    onNewTodo: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = FloatingActionButtonDefaults.shape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shadowElevation = 6.dp,
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(FloatingActionButtonDefaults.shape)
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = "New event",
                        onLongClickLabel = "Choose event or to-do",
                        onClick = onNewEvent,
                        onLongClick = { menuOpen = true },
                    ).semantics {
                        contentDescription = "New event"
                        onLongClick("Choose event or to-do") {
                            menuOpen = true
                            true
                        }
                    }.testTag("agendaCreateButton"),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, contentDescription = null) }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("New Event") },
                leadingIcon = { Icon(Icons.Default.Event, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onNewEvent()
                },
            )
            DropdownMenuItem(
                text = { Text("New To-Do") },
                leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                onClick = {
                    menuOpen = false
                    onNewTodo()
                },
            )
        }
    }
}
