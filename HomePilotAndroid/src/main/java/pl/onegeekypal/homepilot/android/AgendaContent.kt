package pl.onegeekypal.homepilot.android

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewDay
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.CalendarViewMode
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

// ─────────────────────────────────────────────────────────────────────────────
// Main entry point
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaContent(viewModel: AgendaViewModel) {
    val selectedDateFormatted by viewModel.selectedDateFormatted.collectAsState()
    val weekDays by viewModel.weekDays.collectAsState()
    val agendaItems by viewModel.agendaItems.collectAsState()
    val agendaListItems by viewModel.agendaListItems.collectAsState()
    val overdueItems by viewModel.overdueItems.collectAsState()
    val year by viewModel.selectedYear.collectAsState()
    val month by viewModel.selectedMonth.collectAsState()
    val day by viewModel.selectedDay.collectAsState()
    val calendarEntityIds by viewModel.calendarEntityIds.collectAsState()
    val todoEntityIds by viewModel.todoEntityIds.collectAsState()
    val hiddenCalendarIds by viewModel.hiddenCalendarIds.collectAsState()
    val createError by viewModel.createError.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val syncError by viewModel.syncError.collectAsState()
    val lastSyncedAt by viewModel.lastSyncedAtFormatted.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    val showTodos by viewModel.showTodosOnCalendar.collectAsState()
    val viewModeHeader by viewModel.viewModeHeader.collectAsState()

    var showDatePicker by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var showViewMenu by remember { mutableStateOf(false) }
    var showCalendarPicker by remember { mutableStateOf(false) }
    var swipeForward by remember { mutableStateOf(true) }

    val now = remember { ZonedDateTime.now(ZoneId.systemDefault()) }
    val isToday = year == now.year && month == now.monthValue && day == now.dayOfMonth

    // ── Error dialog ───────────────────────────────────────────────────────
    createError?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.clearCreateError() },
            title = { Text("Could not complete action") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearCreateError() }) { Text("OK") }
            },
        )
    }

    // ── Date picker ────────────────────────────────────────────────────────
    if (showDatePicker) {
        val datePickerState =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    run {
                        ZonedDateTime
                            .of(year, month, day, 0, 0, 0, 0, ZoneId.of("UTC"))
                            .toInstant()
                            .toEpochMilli()
                    },
            )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val zdt = ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.of("UTC"))
                        viewModel.selectDate(zdt.year, zdt.monthValue, zdt.dayOfMonth)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) { DatePicker(state = datePickerState) }
    }

    // ── Create item sheet ──────────────────────────────────────────────────
    if (showCreateSheet) {
        CreateItemSheet(
            defaultYear = year,
            defaultMonth = month,
            defaultDay = day,
            calendarEntityIds = calendarEntityIds,
            todoEntityIds = todoEntityIds,
            onCreateEvent = { entityId, title, desc, yr, mo, dy, sh, sm, eh, em ->
                viewModel.createEvent(entityId, title, desc, yr, mo, dy, sh, sm, eh, em)
                showCreateSheet = false
            },
            onCreateTodo = { entityId, title, desc, yr, mo, dy, dh, dm ->
                viewModel.createTodo(entityId, title, desc, yr, mo, dy, dh, dm)
                showCreateSheet = false
            },
            onDismiss = { showCreateSheet = false },
        )
    }

    // ── Calendar picker sheet ──────────────────────────────────────────────
    if (showCalendarPicker) {
        CalendarPickerSheet(
            calendarIds = calendarEntityIds,
            hiddenIds = hiddenCalendarIds,
            onToggle = { viewModel.toggleCalendarVisibility(it) },
            onDismiss = { showCalendarPicker = false },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Navigation header ──────────────────────────────────────────
            // Year mode gets its own compact header below; other modes share this one.
            if (viewMode != CalendarViewMode.YEAR) {
                AgendaDateHeader(
                    dateFormatted = viewModeHeader,
                    isToday = isToday,
                    showTodayButton =
                        viewMode == CalendarViewMode.SINGLE_DAY ||
                            viewMode == CalendarViewMode.WEEK ||
                            viewMode == CalendarViewMode.AGENDA,
                    onPrevious = {
                        swipeForward = false
                        viewModel.goToPreviousPage()
                    },
                    onNext = {
                        swipeForward = true
                        viewModel.goToNextPage()
                    },
                    onGoToToday = {
                        val today = ZonedDateTime.now(ZoneId.systemDefault())
                        val curVal = year * 10000 + month * 100 + day
                        val todVal = today.year * 10000 + today.monthValue * 100 + today.dayOfMonth
                        swipeForward = curVal < todVal
                        viewModel.selectDate(today.year, today.monthValue, today.dayOfMonth)
                    },
                    onOpenDatePicker = { showDatePicker = true },
                    // View options menu anchored here
                    viewOptionsMenu = {
                        ViewOptionsMenuButton(
                            expanded = showViewMenu,
                            onExpandChange = { showViewMenu = it },
                            currentMode = viewMode,
                            showTodos = showTodos,
                            onSelectMode = {
                                viewModel.setViewMode(it)
                                showViewMenu = false
                            },
                            onToggleTodos = { viewModel.toggleShowTodos() },
                            onShowCalendarPicker = { showCalendarPicker = true },
                        )
                    },
                )
            }

            AgendaSyncStatus(
                state = syncState,
                lastSyncedAt = lastSyncedAt,
                error = syncError,
                onRetry = { viewModel.retryRefresh() },
            )

            // ── Week strip (SINGLE_DAY and WEEK modes only) ────────────────
            if (viewMode == CalendarViewMode.SINGLE_DAY || viewMode == CalendarViewMode.WEEK) {
                WeekStrip(
                    weekDays = weekDays,
                    onDaySelected = { d ->
                        val cur = year * 10000 + month * 100 + day
                        val tapped = d.year * 10000 + d.month * 100 + d.day
                        swipeForward = tapped >= cur
                        viewModel.selectDate(d.year, d.month, d.day)
                    },
                )
                HorizontalDivider()
            }

            // ── Mode-specific content ──────────────────────────────────────
            when (viewMode) {
                CalendarViewMode.SINGLE_DAY -> {
                    val dayKey = Triple(year, month, day)
                    var dragAccum by remember { mutableFloatStateOf(0f) }
                    AnimatedContent(
                        targetState = dayKey,
                        transitionSpec = {
                            if (swipeForward) {
                                slideInHorizontally { it } + fadeIn() togetherWith
                                    slideOutHorizontally { -it } + fadeOut()
                            } else {
                                slideInHorizontally { -it } + fadeIn() togetherWith
                                    slideOutHorizontally { it } + fadeOut()
                            }
                        },
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { dragAccum = 0f },
                                        onDragEnd = {
                                            if (dragAccum < -80.dp.toPx()) {
                                                swipeForward = true
                                                viewModel.goToNextDay()
                                            } else if (dragAccum > 80.dp.toPx()) {
                                                swipeForward = false
                                                viewModel.goToPreviousDay()
                                            }
                                            dragAccum = 0f
                                        },
                                        onHorizontalDrag = { _, delta -> dragAccum += delta },
                                    )
                                },
                        label = "DayTimelineSlide",
                    ) { (yr, mo, dy) ->
                        DayTimeline(
                            agendaItems = agendaItems,
                            overdueItems = overdueItems,
                            selectedYear = yr,
                            selectedMonth = mo,
                            selectedDay = dy,
                            onCompleteTodo = { todo ->
                                viewModel.completeTodo(todo.entityId, todo.uid ?: todo.title)
                            },
                        )
                    }
                }

                CalendarViewMode.WEEK -> {
                    AgendaWeekView(
                        items = agendaListItems,
                        weekStartYear = year,
                        weekStartMonth = month,
                        weekStartDay = day,
                        onSelectDay = { y, m, d ->
                            viewModel.setViewMode(CalendarViewMode.SINGLE_DAY)
                            viewModel.selectDate(y, m, d)
                        },
                        onCompleteTodo = { todo ->
                            viewModel.completeTodo(todo.entityId, todo.uid ?: todo.title)
                        },
                    )
                }

                CalendarViewMode.MONTH -> {
                    AgendaMonthView(
                        items = agendaListItems,
                        selectedYear = year,
                        selectedMonth = month,
                        selectedDay = day,
                        onSelectDay = { y, m, d ->
                            viewModel.setViewMode(CalendarViewMode.SINGLE_DAY)
                            viewModel.selectDate(y, m, d)
                        },
                    )
                }

                CalendarViewMode.YEAR -> {
                    AgendaYearView(
                        items = agendaListItems,
                        selectedYear = year,
                        onPreviousYear = {
                            swipeForward = false
                            viewModel.goToPreviousPage()
                        },
                        onNextYear = {
                            swipeForward = true
                            viewModel.goToNextPage()
                        },
                        onSelectMonth = { y, m ->
                            viewModel.selectDate(y, m, 1)
                            viewModel.setViewMode(CalendarViewMode.MONTH)
                        },
                        viewOptionsMenu = {
                            ViewOptionsMenuButton(
                                expanded = showViewMenu,
                                onExpandChange = { showViewMenu = it },
                                currentMode = viewMode,
                                showTodos = showTodos,
                                onSelectMode = {
                                    viewModel.setViewMode(it)
                                    showViewMenu = false
                                },
                                onToggleTodos = { viewModel.toggleShowTodos() },
                                onShowCalendarPicker = { showCalendarPicker = true },
                            )
                        },
                    )
                }

                CalendarViewMode.AGENDA -> {
                    AgendaListViewCompose(
                        items = agendaListItems,
                        onCompleteTodo = { todo ->
                            viewModel.completeTodo(todo.entityId, todo.uid ?: todo.title)
                        },
                        onSelectDay = { y, m, d ->
                            viewModel.setViewMode(CalendarViewMode.SINGLE_DAY)
                            viewModel.selectDate(y, m, d)
                        },
                    )
                }
            }
        }

        // ── FAB ───────────────────────────────────────────────────────────
        FloatingActionButton(
            onClick = { showCreateSheet = true },
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create event or to-do")
        }

        // ── Swipe gesture (day mode only) ──────────────────────────────────
        // NOTE: No overlay Box here — the swipe modifier is applied directly on
        // the DayTimeline content inside the AnimatedContent block above so that
        // buttons in the header and week strip remain fully touchable.
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// View options menu
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun ViewOptionsMenuButton(
    expanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    currentMode: CalendarViewMode,
    showTodos: Boolean,
    onSelectMode: (CalendarViewMode) -> Unit,
    onToggleTodos: () -> Unit,
    onShowCalendarPicker: () -> Unit,
) {
    Box {
        IconButton(onClick = { onExpandChange(true) }) {
            Icon(Icons.Default.Tune, contentDescription = "View options")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { onExpandChange(false) }) {
            // Section label
            Text(
                text = "View",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            data class ModeOption(
                val mode: CalendarViewMode,
                val label: String,
                val icon: androidx.compose.ui.graphics.vector.ImageVector,
            )

            val options =
                listOf(
                    ModeOption(CalendarViewMode.SINGLE_DAY, "Day", Icons.Default.CalendarViewDay),
                    ModeOption(CalendarViewMode.WEEK, "Week", Icons.Default.CalendarViewWeek),
                    ModeOption(CalendarViewMode.MONTH, "Month", Icons.Default.CalendarViewMonth),
                    ModeOption(CalendarViewMode.YEAR, "Year", Icons.Default.DateRange),
                    ModeOption(CalendarViewMode.AGENDA, "Agenda", Icons.AutoMirrored.Filled.List),
                )

            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = { onSelectMode(option.mode) },
                    leadingIcon = {
                        RadioButton(
                            selected = currentMode == option.mode,
                            onClick = null, // row onClick handles selection; null avoids double-call
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        Icon(
                            option.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Show To-Dos toggle
            DropdownMenuItem(
                text = { Text("Show To-Dos") },
                onClick = { onToggleTodos() },
                leadingIcon = {
                    Icon(
                        if (showTodos) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint =
                            if (showTodos) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                    )
                },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            // Calendars picker
            DropdownMenuItem(
                text = { Text("Calendars…") },
                onClick = {
                    onExpandChange(false)
                    onShowCalendarPicker()
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
    }
}
