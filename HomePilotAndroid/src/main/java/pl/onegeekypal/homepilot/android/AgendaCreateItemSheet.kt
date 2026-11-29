package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

// ─────────────────────────────────────────────────────────────────────────────
// Create item bottom sheet
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateItemSheet(
    defaultYear: Int,
    defaultMonth: Int,
    defaultDay: Int,
    calendarEntityIds: List<String>,
    todoEntityIds: List<String>,
    onCreateEvent: (
        entityId: String,
        title: String,
        description: String,
        year: Int,
        month: Int,
        day: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) -> Unit,
    onCreateTodo: (
        entityId: String,
        title: String,
        description: String,
        dueYear: Int,
        dueMonth: Int,
        dueDay: Int,
        dueHour: Int,
        dueMinute: Int,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var year by remember { mutableIntStateOf(defaultYear) }
    var month by remember { mutableIntStateOf(defaultMonth) }
    var day by remember { mutableIntStateOf(defaultDay) }
    var showDatePickerForCreate by remember { mutableStateOf(false) }
    var hasDueDate by remember { mutableStateOf(false) }
    var hasDueTime by remember { mutableStateOf(false) }
    var dueHour by remember { mutableIntStateOf(9) }
    var dueMinute by remember { mutableIntStateOf(0) }
    var startHour by remember { mutableIntStateOf(9) }
    var startMinute by remember { mutableIntStateOf(0) }
    var endHour by remember { mutableIntStateOf(10) }
    var endMinute by remember { mutableIntStateOf(0) }
    var calendarExpanded by remember { mutableStateOf(false) }
    var selectedCalendarId by remember { mutableStateOf(calendarEntityIds.firstOrNull() ?: "") }
    var todoExpanded by remember { mutableStateOf(false) }
    var selectedTodoId by remember { mutableStateOf(todoEntityIds.firstOrNull() ?: "") }

    LaunchedEffect(calendarEntityIds) {
        if (selectedCalendarId.isEmpty()) {
            selectedCalendarId =
                calendarEntityIds.firstOrNull() ?: ""
        }
    }
    LaunchedEffect(todoEntityIds) {
        if (selectedTodoId.isEmpty()) {
            selectedTodoId =
                todoEntityIds.firstOrNull() ?: ""
        }
    }

    val todayUtcMillis =
        remember {
            val now = ZonedDateTime.now(ZoneId.of("UTC"))
            ZonedDateTime
                .of(
                    now.year,
                    now.monthValue,
                    now.dayOfMonth,
                    0,
                    0,
                    0,
                    0,
                    ZoneId.of("UTC"),
                ).toInstant()
                .toEpochMilli()
        }
    val futureDates =
        remember(todayUtcMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= todayUtcMillis
            }
        }

    val allDates =
        remember {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = true
            }
        }

    if (showDatePickerForCreate) {
        // For todos allow any date (past or future); for events keep future-only.
        val dpState =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    ZonedDateTime
                        .of(
                            year,
                            month,
                            day,
                            0,
                            0,
                            0,
                            0,
                            ZoneId.of("UTC"),
                        ).toInstant()
                        .toEpochMilli(),
                selectableDates = if (selectedTab == 0) futureDates else allDates,
            )
        DatePickerDialog(
            onDismissRequest = { showDatePickerForCreate = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { millis ->
                        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.of("UTC"))
                        year = zdt.year
                        month = zdt.monthValue
                        day = zdt.dayOfMonth
                    }
                    showDatePickerForCreate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePickerForCreate = false }) { Text("Cancel") } },
        ) { DatePicker(state = dpState) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("New item", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 4.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Event", "To-do").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 2),
                        label = { Text(label) },
                    )
                }
            }
            OutlinedTextField(value = title, onValueChange = {
                title = it
            }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = {
                description = it
            }, label = { Text("Description (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())

            if (selectedTab == 0) {
                OutlinedTextField(
                    value = "%04d-%02d-%02d".format(year, month, day),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Date") },
                    trailingIcon = {
                        IconButton(
                            onClick = { showDatePickerForCreate = true },
                        ) { Icon(Icons.Default.CalendarMonth, null) }
                    },
                    modifier = Modifier.fillMaxWidth().clickable { showDatePickerForCreate = true },
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Set due date", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = hasDueDate, onCheckedChange = {
                        hasDueDate = it
                        if (!it) hasDueTime = false
                    })
                }
                if (hasDueDate) {
                    OutlinedTextField(
                        value = "%04d-%02d-%02d".format(year, month, day),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Due date") },
                        trailingIcon = {
                            IconButton(
                                onClick = { showDatePickerForCreate = true },
                            ) { Icon(Icons.Default.CalendarMonth, null) }
                        },
                        modifier = Modifier.fillMaxWidth().clickable { showDatePickerForCreate = true },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Set due time", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = hasDueTime, onCheckedChange = { hasDueTime = it })
                    }
                    if (hasDueTime) {
                        TimeField("Due time", dueHour, dueMinute, { dueHour = it.coerceIn(0, 23) }, {
                            dueMinute =
                                it.coerceIn(0, 59)
                        }, Modifier.fillMaxWidth())
                    }
                }
            }

            if (selectedTab == 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField("Start", startHour, startMinute, { startHour = it.coerceIn(0, 23) }, {
                        startMinute =
                            it.coerceIn(0, 59)
                    }, Modifier.weight(1f))
                    TimeField("End", endHour, endMinute, { endHour = it.coerceIn(0, 23) }, {
                        endMinute =
                            it.coerceIn(0, 59)
                    }, Modifier.weight(1f))
                }
                if (calendarEntityIds.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = calendarExpanded, onExpandedChange = { calendarExpanded = it }) {
                        OutlinedTextField(
                            value = selectedCalendarId,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Calendar") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(calendarExpanded) },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(
                            expanded = calendarExpanded,
                            onDismissRequest = { calendarExpanded = false },
                        ) {
                            calendarEntityIds.forEach { id ->
                                DropdownMenuItem(text = { Text(id) }, onClick = {
                                    selectedCalendarId =
                                        id
                                    ; calendarExpanded = false
                                })
                            }
                        }
                    }
                } else {
                    Text(
                        "No calendar entities found in Home Assistant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                if (todoEntityIds.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = todoExpanded, onExpandedChange = { todoExpanded = it }) {
                        OutlinedTextField(
                            value = selectedTodoId,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("To-do list") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(todoExpanded) },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = todoExpanded, onDismissRequest = { todoExpanded = false }) {
                            todoEntityIds.forEach { id ->
                                DropdownMenuItem(text = { Text(id) }, onClick = {
                                    selectedTodoId =
                                        id
                                    ; todoExpanded = false
                                })
                            }
                        }
                    }
                } else {
                    Text(
                        "No to-do list entities found in Home Assistant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            val endBeforeStart =
                selectedTab == 0 && (endHour < startHour || (endHour == startHour && endMinute <= startMinute))
            val canSave =
                title.isNotBlank() &&
                    !endBeforeStart &&
                    when (selectedTab) {
                        0 -> selectedCalendarId.isNotEmpty()
                        else -> selectedTodoId.isNotEmpty()
                    }
            if (endBeforeStart) {
                Text(
                    "End time must be after start time",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(
                onClick = {
                    if (selectedTab ==
                        0
                    ) {
                        onCreateEvent(
                            selectedCalendarId,
                            title,
                            description,
                            year,
                            month,
                            day,
                            startHour,
                            startMinute,
                            endHour,
                            endMinute,
                        )
                    } else {
                        onCreateTodo(
                            selectedTodoId,
                            title,
                            description,
                            if (hasDueDate) year else 0,
                            if (hasDueDate) month else 0,
                            if (hasDueDate) day else 0,
                            if (hasDueDate && hasDueTime) dueHour else -1,
                            if (hasDueDate && hasDueTime) dueMinute else -1,
                        )
                    }
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (selectedTab == 0) "Create event" else "Create to-do")
            }
        }
    }
}

// ── Time field ─────────────────────────────────────────────────────────────────

@Composable
private fun TimeField(
    label: String,
    hour: Int,
    minute: Int,
    onHourChange: (Int) -> Unit,
    onMinuteChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = {
                    onHourChange(hour + 1)
                }, modifier = Modifier.size(28.dp)) { Text("▲", style = MaterialTheme.typography.labelSmall) }
                Text("%02d".format(hour), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                IconButton(onClick = {
                    onHourChange(hour - 1)
                }, modifier = Modifier.size(28.dp)) { Text("▼", style = MaterialTheme.typography.labelSmall) }
            }
            Text(":", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 2.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = {
                    onMinuteChange(minute + 5)
                }, modifier = Modifier.size(28.dp)) { Text("▲", style = MaterialTheme.typography.labelSmall) }
                Text(
                    "%02d".format(minute),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = {
                    onMinuteChange(minute - 5)
                }, modifier = Modifier.size(28.dp)) { Text("▼", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

// ── Calendar picker bottom sheet ───────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalendarPickerSheet(
    calendarIds: List<String>,
    hiddenIds: Set<String>,
    onToggle: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Calendars",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismiss) { Text("Done") }
            }
            HorizontalDivider()

            if (calendarIds.isEmpty()) {
                Text(
                    text = "No calendars available",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                calendarIds.forEach { id ->
                    val isVisible = id !in hiddenIds
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(id) }
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = id,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.Switch(
                            checked = isVisible,
                            onCheckedChange = { onToggle(id) },
                        )
                    }
                }
            }
        }
    }
}
