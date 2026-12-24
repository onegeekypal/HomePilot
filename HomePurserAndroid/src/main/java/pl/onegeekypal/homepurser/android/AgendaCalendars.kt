package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** One calendar in the menu and the Manage Calendars sheet. */
internal data class AgendaCalendarOption(
    val id: String,
    val name: String,
    /** Null until an item from it has loaded, so its colour isn't known. */
    val colorHex: String?,
)

/** Everything the calendars menu and sheet show and do. */
internal class AgendaCalendarsState(
    val showTodos: Boolean,
    val homeAssistant: List<AgendaCalendarOption>,
    val device: List<AgendaCalendarOption>,
    val hasDeviceAccess: Boolean,
    val hiddenIds: Set<String>,
    val onToggleTodos: () -> Unit,
    val onToggleCalendar: (String) -> Unit,
    val onRequestDeviceAccess: () -> Unit,
    val onRefresh: () -> Unit,
) {
    val hiddenCount: Int get() = (homeAssistant + device).count { it.id in hiddenIds }
}

/**
 * The calendars menu: it doubles as the colour legend, and toggles stay in place (the
 * menu stays open) so several calendars can be switched in one go.
 */
@Composable
internal fun AgendaCalendarsMenu(state: AgendaCalendarsState) {
    var open by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    val description = if (state.hiddenCount > 0) "Calendars, ${state.hiddenCount} hidden" else "Calendars"
    Box {
        IconButton(
            onClick = { open = true },
            modifier = Modifier.testTag("agendaCalendarsMenu").semantics { contentDescription = description },
        ) {
            val icon = if (state.hiddenCount > 0) Icons.Default.EditCalendar else Icons.Default.CalendarMonth
            Icon(icon, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("To-Dos on Calendar") },
                leadingIcon = { Icon(Icons.Default.Checklist, contentDescription = null) },
                trailingIcon = { Checkbox(checked = state.showTodos, onCheckedChange = null) },
                onClick = state.onToggleTodos,
            )
            if (state.homeAssistant.isNotEmpty()) {
                MenuSection("Home Assistant")
                state.homeAssistant.forEach { CalendarMenuItem(it, state) }
            }
            MenuSection("On this device")
            if (state.hasDeviceAccess) {
                state.device.forEach { CalendarMenuItem(it, state) }
            } else {
                DropdownMenuItem(
                    text = { Text("Show device calendars…") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    onClick = {
                        open = false
                        state.onRequestDeviceAccess()
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Refresh") },
                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                onClick = {
                    open = false
                    state.onRefresh()
                },
            )
            DropdownMenuItem(
                text = { Text("Manage Calendars…") },
                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                onClick = {
                    open = false
                    managing = true
                },
            )
        }
    }
    if (managing) AgendaManageCalendarsSheet(state, onDismiss = { managing = false })
}

@Composable
private fun MenuSection(title: String) {
    HorizontalDivider()
    Text(
        title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = Space.x16, vertical = 6.dp),
    )
}

@Composable
private fun CalendarMenuItem(
    calendar: AgendaCalendarOption,
    state: AgendaCalendarsState,
) {
    DropdownMenuItem(
        text = { Text(calendar.name) },
        leadingIcon = { Swatch(calendar.colorHex) },
        trailingIcon = { Checkbox(checked = calendar.id !in state.hiddenIds, onCheckedChange = null) },
        onClick = { state.onToggleCalendar(calendar.id) },
    )
}

/** The colour dot: it names what each colour on the grid means. */
@Composable
private fun Swatch(hex: String?) {
    val color = hex?.let { agendaHue(it).swatch.agendaColor() } ?: MaterialTheme.colorScheme.outline
    Box(Modifier.size(12.dp).background(color, CircleShape))
}

/** Every calendar the agenda can show, device access, and display options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AgendaManageCalendarsSheet(
    state: AgendaCalendarsState,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag("agendaManageCalendars"),
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = Space.x24)) {
            ListItem(
                headlineContent = { Text("Calendars", style = MaterialTheme.typography.titleLarge) },
                trailingContent = { TextButton(onClick = onDismiss) { Text("Done") } },
            )
            SheetSection("Home Assistant")
            if (state.homeAssistant.isEmpty()) {
                ListItem(headlineContent = { Text("No calendars found in Home Assistant.") })
            } else {
                state.homeAssistant.forEach { CalendarSwitch(it, state) }
            }
            SheetSection("On this device")
            if (state.hasDeviceAccess) {
                if (state.device.isEmpty()) {
                    ListItem(headlineContent = { Text("No calendars on this device.") })
                } else {
                    state.device.forEach { CalendarSwitch(it, state) }
                }
            } else {
                ListItem(
                    headlineContent = { Text("Show device calendars") },
                    supportingContent = {
                        Text(
                            "Your Google and other device calendars, next to Home Assistant's. " +
                                "They stay on this device.",
                        )
                    },
                    trailingContent = { TextButton(onClick = state.onRequestDeviceAccess) { Text("Allow") } },
                )
            }
            SheetSection("Display")
            ListItem(
                headlineContent = { Text("To-Dos on Calendar") },
                trailingContent = { Switch(checked = state.showTodos, onCheckedChange = { state.onToggleTodos() }) },
            )
        }
    }
}

@Composable
private fun SheetSection(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = Space.x16, top = Space.x16, bottom = Space.x4),
    )
}

@Composable
private fun CalendarSwitch(
    calendar: AgendaCalendarOption,
    state: AgendaCalendarsState,
) {
    ListItem(
        leadingContent = { Swatch(calendar.colorHex) },
        headlineContent = { Text(calendar.name) },
        trailingContent = {
            Switch(checked = calendar.id !in state.hiddenIds, onCheckedChange = { state.onToggleCalendar(calendar.id) })
        },
    )
}
