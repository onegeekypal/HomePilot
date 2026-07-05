package pl.onegeekypal.homepilot.android

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarViewDay
import androidx.compose.material.icons.filled.CalendarViewMonth
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDayInfo
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaSyncState
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.CalendarViewMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields

// ── Constants ──────────────────────────────────────────────────────────────────
private val HOUR_ROW_HEIGHT = 64.dp
private val TIME_COLUMN_WIDTH = 52.dp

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

// ─────────────────────────────────────────────────────────────────────────────
// Week view
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AgendaWeekView(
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
private fun AgendaMonthView(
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
private fun AgendaYearView(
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

// ─────────────────────────────────────────────────────────────────────────────
// Agenda list view
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun AgendaListViewCompose(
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

// ─────────────────────────────────────────────────────────────────────────────
// Create item bottom sheet
// ─────────────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateItemSheet(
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

// ── Date navigation header ─────────────────────────────────────────────────────

@Composable
private fun AgendaDateHeader(
    dateFormatted: String,
    isToday: Boolean,
    showTodayButton: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onGoToToday: () -> Unit,
    onOpenDatePicker: () -> Unit,
    viewOptionsMenu: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        viewOptionsMenu()
        IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous") }
        Text(
            text = dateFormatted,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(
            onClick = onOpenDatePicker,
        ) { Icon(Icons.Default.CalendarMonth, contentDescription = "Open date picker") }
        if (showTodayButton) {
            TextButton(onClick = onGoToToday, enabled = !isToday) {
                Text(
                    "Today",
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (isToday) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                )
            }
        }
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next") }
    }
}

@Composable
private fun AgendaSyncStatus(
    state: AgendaSyncState,
    lastSyncedAt: String?,
    error: String?,
    onRetry: () -> Unit,
) {
    val message =
        when (state) {
            AgendaSyncState.LOADING_CACHE ->
                "Loading saved agenda..."
            AgendaSyncState.SHOWING_CACHED_DATA ->
                lastSyncedAt?.let { "Showing saved agenda · $it" } ?: "Showing saved agenda"
            AgendaSyncState.REFRESHING ->
                lastSyncedAt?.let { "Updating agenda... · $it" } ?: "Updating agenda..."
            AgendaSyncState.REFRESH_FAILED ->
                error ?: "Could not update agenda"
            AgendaSyncState.REFRESHED ->
                lastSyncedAt
            AgendaSyncState.IDLE ->
                null
        } ?: return

    val isError = state == AgendaSyncState.REFRESH_FAILED
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    if (isError) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                ).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isError) {
            TextButton(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
    HorizontalDivider()
}

// ── Week strip ─────────────────────────────────────────────────────────────────

@Composable
private fun WeekStrip(
    weekDays: List<AgendaDayInfo>,
    onDaySelected: (AgendaDayInfo) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(weekDays) { listState.scrollToItem((weekDays.indexOfFirst { it.isSelected }).coerceAtLeast(0)) }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding =
            androidx.compose.foundation.layout
                .PaddingValues(horizontal = 12.dp),
    ) {
        items(weekDays) { dayInfo ->
            WeekDayChip(dayInfo = dayInfo, onClick = { onDaySelected(dayInfo) })
        }
    }
}

@Composable
private fun WeekDayChip(
    dayInfo: AgendaDayInfo,
    onClick: () -> Unit,
) {
    val selectedBg = MaterialTheme.colorScheme.primary
    Column(
        modifier =
            Modifier
                .width(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (dayInfo.isSelected) selectedBg else Color.Transparent)
                .then(
                    if (dayInfo.isToday &&
                        !dayInfo.isSelected
                    ) {
                        Modifier.border(1.dp, selectedBg, RoundedCornerShape(12.dp))
                    } else {
                        Modifier
                    },
                ).clickable(onClick = onClick)
                .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            dayInfo.dayOfWeekShort,
            fontSize = 11.sp,
            color =
                if (dayInfo.isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
        )
        Text(
            dayInfo.day.toString(),
            fontSize = 18.sp,
            fontWeight =
                if (dayInfo.isSelected ||
                    dayInfo.isToday
                ) {
                    FontWeight.Bold
                } else {
                    FontWeight.Normal
                },
            color =
                if (dayInfo.isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
        )
        Box(
            modifier =
                Modifier.size(5.dp).clip(CircleShape).background(
                    when {
                        dayInfo.isSelected ->
                            MaterialTheme.colorScheme.onPrimary.copy(
                                alpha = if (dayInfo.hasItems) 1f else 0f,
                            )
                        dayInfo.hasItems -> MaterialTheme.colorScheme.primary
                        else -> Color.Transparent
                    },
                ),
        )
    }
}

// ── Column layout helpers ──────────────────────────────────────────────────────

// Cascade is safe only when event B's top edge clears event A's title zone.
//
// Day view  (HOUR_ROW_HEIGHT = 64 dp, title area ≈ 20 dp):
//   ceil(20 × 60 / 64) = 19 min → round up to 20.
// Week view (HOUR_ROW_HEIGHT = 64 dp, title area ≈ 15 dp):
//   ceil(15 × 60 / 64) = 14 min → round up to 15.
private const val CONCURRENT_THRESHOLD_DAY = 20
private const val CONCURRENT_THRESHOLD_WEEK = 15

/** useCascade = true  → Apple Calendar-style cascade (staggered starts)
 *              false → equal-width side-by-side columns (concurrent/similar starts) */
private data class ItemColumnInfo(
    val columnIndex: Int,
    val totalColumns: Int,
    val useCascade: Boolean = false,
)

private fun computeColumnLayouts(
    items: List<AgendaItem>,
    concurrentThresholdMinutes: Int = CONCURRENT_THRESHOLD_DAY,
): Map<AgendaItem, ItemColumnInfo> {
    data class Entry(
        val item: AgendaItem,
        val startMin: Int,
        val endMin: Int,
    )
    val entries =
        items
            .map { item ->
                val (s, e) =
                    when (item) {
                        is AgendaItem.Event ->
                            Pair(
                                item.startHour * 60 + item.startMinute,
                                maxOf(
                                    item.endHour * 60 + item.endMinute,
                                    item.startHour * 60 + item.startMinute + 30,
                                ),
                            )
                        is AgendaItem.Todo ->
                            item.dueHour * 60 + item.dueMinute to
                                item.dueHour * 60 + item.dueMinute + 30
                    }
                Entry(item, s, e)
            }.sortedBy { it.startMin }

    val clusters = mutableListOf<MutableList<Entry>>()
    for (entry in entries) {
        val cluster = clusters.firstOrNull { c -> c.any { it.endMin > entry.startMin } }
        if (cluster != null) cluster.add(entry) else clusters.add(mutableListOf(entry))
    }

    val result = mutableMapOf<AgendaItem, ItemColumnInfo>()
    for (cluster in clusters) {
        // Step 1: greedy column assignment.
        val colEnds = mutableListOf<Int>()
        val assigns = mutableMapOf<AgendaItem, Int>()
        for (entry in cluster.sortedBy { it.startMin }) {
            val col = colEnds.indexOfFirst { it <= entry.startMin }
            val assigned =
                if (col ==
                    -1
                ) {
                    colEnds.add(entry.endMin)
                    colEnds.size - 1
                } else {
                    colEnds[col] = entry.endMin
                    col
                }
            assigns[entry.item] = assigned
        }
        val total = colEnds.size

        // Step 2: cascade only if every adjacent depth pair is spread far enough
        // that the upper card's top clears the lower card's title zone.
        var useCascade = true
        if (total > 1) {
            val startsByCol = mutableMapOf<Int, MutableList<Int>>()
            for (entry in cluster) {
                startsByCol
                    .getOrPut(
                        assigns[entry.item] ?: 0,
                    ) { mutableListOf() }
                    .add(entry.startMin)
            }
            loop@ for (d in 0 until total - 1) {
                val startsD = startsByCol[d] ?: emptyList()
                val startsD1 = startsByCol[d + 1] ?: emptyList()
                for (s1 in startsD1) {
                    for (s0 in startsD) {
                        if ((s1 - s0) < concurrentThresholdMinutes) {
                            useCascade = false
                            break@loop
                        }
                    }
                }
            }
        }

        for ((item, col) in assigns) result[item] = ItemColumnInfo(col, total, useCascade)
    }
    return result
}

// ── Day timeline ───────────────────────────────────────────────────────────────

@Composable
private fun DayTimeline(
    agendaItems: List<AgendaItem>,
    overdueItems: List<AgendaItem.Todo> = emptyList(),
    selectedYear: Int,
    selectedMonth: Int,
    selectedDay: Int,
    onCompleteTodo: (AgendaItem.Todo) -> Unit = {},
) {
    val allDayItems = agendaItems.filterIsInstance<AgendaItem.Todo>().filter { it.isAllDay }
    val timedItems =
        agendaItems.filter { item ->
            when (item) {
                is AgendaItem.Event -> true
                is AgendaItem.Todo -> !item.isAllDay
            }
        }
    val scrollState = rememberScrollState()
    val nowHour = remember { ZonedDateTime.now(ZoneId.systemDefault()).hour }
    LaunchedEffect(selectedYear, selectedMonth, selectedDay) {
        scrollState.animateScrollTo((nowHour * 64 * 3).coerceAtLeast(0))
    }
    val columnLayouts = remember(timedItems) { computeColumnLayouts(timedItems) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (overdueItems.isNotEmpty() || allDayItems.isNotEmpty()) {
            DayTopBanner(overdueItems = overdueItems, allDayItems = allDayItems, onCompleteTodo = onCompleteTodo)
            HorizontalDivider()
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
            val cardAreaWidth = maxWidth - TIME_COLUMN_WIDTH - 12.dp
            Column {
                for (hour in 0..23) HourRow(hour = hour)
                Spacer(modifier = Modifier.height(HOUR_ROW_HEIGHT))
            }
            val cascadeStep = 10.dp
            val maxCascadeLevels = 3
            timedItems.forEach { item ->
                val layout = columnLayouts[item] ?: ItemColumnInfo(0, 1)
                val depth = layout.columnIndex
                val total = layout.totalColumns
                val cascadeX: Dp
                val cardWidth: Dp
                if (!layout.useCascade) {
                    // Concurrent events: equal-width side-by-side columns.
                    val colW = (cardAreaWidth - 4.dp) / total
                    cascadeX = colW * depth
                    cardWidth = colW - 2.dp
                } else {
                    val cascadeLevels = minOf(total - 1, maxCascadeLevels)
                    val totalCascadeOffset = cascadeStep * cascadeLevels
                    if (total <= maxCascadeLevels + 1) {
                        cascadeX = cascadeStep * depth
                        cardWidth = cardAreaWidth - totalCascadeOffset - 4.dp
                    } else {
                        val extraEvents = total - maxCascadeLevels
                        val sharedWidth = (cardAreaWidth - totalCascadeOffset - 4.dp) / extraEvents
                        if (depth < maxCascadeLevels) {
                            cascadeX = cascadeStep * depth
                            cardWidth = cardAreaWidth - totalCascadeOffset - 4.dp
                        } else {
                            cascadeX = totalCascadeOffset + sharedWidth * (depth - maxCascadeLevels)
                            cardWidth = sharedWidth
                        }
                    }
                }
                val xOffset = TIME_COLUMN_WIDTH + 4.dp + cascadeX
                TimedItemCard(
                    item = item,
                    xOffset = xOffset,
                    cardWidth = cardWidth,
                    zDepth = if (layout.useCascade) depth else 0,
                    onCompleteTodo = onCompleteTodo,
                )
            }
        }
    }
}

// ── Combined day-top banner (overdue + all-day, max 2 visible) ─────────────────

private enum class DayTopItemKind { OVERDUE, ALL_DAY }

private data class DayTopItem(
    val todo: AgendaItem.Todo,
    val kind: DayTopItemKind,
)

@Composable
private fun DayTopBanner(
    overdueItems: List<AgendaItem.Todo>,
    allDayItems: List<AgendaItem.Todo>,
    onCompleteTodo: (AgendaItem.Todo) -> Unit,
) {
    val combined =
        remember(overdueItems, allDayItems) {
            overdueItems.map { DayTopItem(it, DayTopItemKind.OVERDUE) } +
                allDayItems.map { DayTopItem(it, DayTopItemKind.ALL_DAY) }
        }
    var expanded by remember { mutableStateOf(false) }
    val collapsed = combined.size > 2
    val visible = if (collapsed && !expanded) combined.take(2) else combined
    val hasOverdue = overdueItems.isNotEmpty()

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(
                    if (hasOverdue) {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        visible.forEach { (todo, kind) ->
            val isOverdue = kind == DayTopItemKind.OVERDUE
            val accent = if (isOverdue) MaterialTheme.colorScheme.error else parseHexColor(todo.colorHex)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (todo.isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = null,
                    tint = accent,
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clickable(enabled = !todo.isCompleted) { onCompleteTodo(todo) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = todo.title,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                        color =
                            if (todo.isCompleted) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    )
                    if (isOverdue && !todo.isAllDay) {
                        Text(
                            "%02d:%02d".format(todo.dueHour, todo.dueMinute),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        )
                    }
                }
                if (isOverdue) {
                    Text(
                        "overdue",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f),
                    )
                }
            }
        }
        if (collapsed) {
            Text(
                text = if (expanded) "Show less" else "+ ${combined.size - 2} more",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { expanded = !expanded }.padding(top = 2.dp),
            )
        }
    }
}

@Composable
private fun HourRow(hour: Int) {
    Row(modifier = Modifier.fillMaxWidth().height(HOUR_ROW_HEIGHT), verticalAlignment = Alignment.Top) {
        Text(
            "%02d:00".format(hour),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(TIME_COLUMN_WIDTH).padding(top = 4.dp, start = 8.dp),
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(
                        0.5.dp,
                    ).padding(top = 10.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

@Composable
private fun TimedItemCard(
    item: AgendaItem,
    xOffset: Dp,
    cardWidth: Dp,
    zDepth: Int = 0,
    onCompleteTodo: (AgendaItem.Todo) -> Unit = {},
) {
    val startHour: Int
    val startMinute: Int
    val durationMinutes: Int
    val isEvent: Boolean
    val isCompleted: Boolean
    val colorHex: String
    val title: String
    val description: String
    when (item) {
        is AgendaItem.Event -> {
            startHour = item.startHour
            startMinute = item.startMinute
            durationMinutes =
                ((item.endHour - item.startHour) * 60 + (item.endMinute - item.startMinute)).coerceAtLeast(30)
            isEvent =
                true
            isCompleted = false
            colorHex = item.colorHex
            title = item.title
            description = item.description
        }
        is AgendaItem.Todo -> {
            startHour = item.dueHour
            startMinute = item.dueMinute
            durationMinutes = 30
            isEvent =
                false
            isCompleted = item.isCompleted
            colorHex = item.colorHex
            title = item.title
            description =
                item.description
        }
    }
    val topOffset = (startHour * HOUR_ROW_HEIGHT.value + startMinute * HOUR_ROW_HEIGHT.value / 60f).dp
    val cardHeight = (durationMinutes * HOUR_ROW_HEIGHT.value / 60f).coerceAtLeast(32f).dp
    val accent = parseHexColor(colorHex)
    Box(
        modifier =
            Modifier
                .zIndex(
                    zDepth.toFloat(),
                ).offset(x = xOffset, y = topOffset)
                .width(cardWidth)
                .height(cardHeight)
                .clip(RoundedCornerShape(6.dp))
                // Opaque background so cascaded cards fully occlude the one beneath —
                // prevents titles of lower-depth events bleeding through.
                .background(MaterialTheme.colorScheme.surface)
                .background(accent.copy(alpha = 0.15f))
                .startAccentBorder(width = 3.dp, color = accent)
                .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!isEvent) {
                Icon(
                    if (isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    null,
                    tint = accent,
                    modifier =
                        Modifier
                            .size(
                                14.dp,
                            ).padding(top = 1.dp)
                            .clickable(enabled = !isCompleted) {
                                (item as? AgendaItem.Todo)?.let { onCompleteTodo(it) }
                            },
                )
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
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
                if (description.isNotBlank() &&
                    cardHeight >= 50.dp
                ) {
                    Text(
                        description,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ── Utility ────────────────────────────────────────────────────────────────────

private fun Modifier.startAccentBorder(
    width: Dp,
    color: Color,
): Modifier =
    this
        .drawBehind {
            drawRect(
                color = color,
                size =
                    androidx.compose.ui.geometry
                        .Size(width.toPx(), size.height),
            )
        }.padding(start = width)

// Extension to add border on specific sides
private fun Modifier.border(
    start: Dp = 0.dp,
    end: Dp = 0.dp,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
    color: Color,
): Modifier =
    this.drawBehind {
        if (start > 0.dp) {
            drawRect(
                color = color,
                size =
                    androidx.compose.ui.geometry
                        .Size(start.toPx(), size.height),
            )
        }
        if (end >
            0.dp
        ) {
            drawRect(
                color = color,
                topLeft =
                    androidx.compose.ui.geometry
                        .Offset(size.width - end.toPx(), 0f),
                size =
                    androidx.compose.ui.geometry
                        .Size(end.toPx(), size.height),
            )
        }
        if (top > 0.dp) {
            drawRect(
                color = color,
                size =
                    androidx.compose.ui.geometry
                        .Size(size.width, top.toPx()),
            )
        }
        if (bottom >
            0.dp
        ) {
            drawRect(
                color = color,
                topLeft =
                    androidx.compose.ui.geometry
                        .Offset(0f, size.height - bottom.toPx()),
                size =
                    androidx.compose.ui.geometry
                        .Size(size.width, bottom.toPx()),
            )
        }
    }

private fun parseHexColor(hex: String): Color =
    try {
        val cleaned = hex.trimStart('#')
        val value = cleaned.toLong(16)
        if (cleaned.length == 6) Color(color = (0xFF000000L or value).toInt()) else Color(color = value.toInt())
    } catch (_: Exception) {
        Color(0xFF4A90D9)
    }

// ── Calendar picker bottom sheet ───────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarPickerSheet(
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
