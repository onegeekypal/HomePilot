package pl.onegeekypal.homepilot.android

import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.KeyboardShortcutInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDates
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDay
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaSyncState
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepilot.mainTabs.agenda.CalendarViewMode
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * The Agenda's keyboard shortcuts for the system Keyboard Shortcuts Helper; the keys are
 * handled in [AgendaScreen]'s `onPreviewKeyEvent`. Mirrors the iOS ⌘ command menu.
 */
internal fun agendaKeyboardShortcuts(): KeyboardShortcutGroup {
    fun ctrl(
        label: String,
        keyCode: Int,
    ) = KeyboardShortcutInfo(label, keyCode, KeyEvent.META_CTRL_ON)
    val views =
        listOf(KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_5)
    return KeyboardShortcutGroup(
        "Agenda",
        listOf(
            ctrl("New event", KeyEvent.KEYCODE_N),
            ctrl("Go to today", KeyEvent.KEYCODE_T),
            ctrl("Refresh", KeyEvent.KEYCODE_R),
        ) + agendaViewOptions.mapIndexed { index, (_, title) -> ctrl("$title view", views[index]) },
    )
}

/** How often the agenda checks Home Assistant for outside changes while it's on screen. */
private const val STALE_CHECK_MS = 5 * 60_000L

/**
 * The Agenda tab: the same design as iOS, in Material 3.
 *
 * Phones: date in the top bar with calendars and the avatar; the view picker full width
 * under it; Today and + float at the bottom. Tablets (840 dp and wider): the date, a
 * centred view picker, calendars and Today in one row under the top bar; only + floats.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(
    viewModel: AgendaViewModel,
    avatar: @Composable () -> Unit,
) {
    val mode by viewModel.viewMode.collectAsState()
    val year by viewModel.selectedYear.collectAsState()
    val month by viewModel.selectedMonth.collectAsState()
    val dayOfMonth by viewModel.selectedDay.collectAsState()
    val dayItems by viewModel.agendaItems.collectAsState()
    val windowItems by viewModel.agendaListItems.collectAsState()
    val overdue by viewModel.overdueItems.collectAsState()
    val calendarIds by viewModel.calendarEntityIds.collectAsState()
    val todoIds by viewModel.todoEntityIds.collectAsState()
    val hiddenIds by viewModel.hiddenCalendarIds.collectAsState()
    val showTodos by viewModel.showTodosOnCalendar.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val syncError by viewModel.syncError.collectAsState()
    val createError by viewModel.createError.collectAsState()
    val deviceCalendars by viewModel.deviceCalendars.collectAsState()
    val deviceWindow by viewModel.deviceEventWindow.collectAsState()

    val selected = AgendaDay(year, month, dayOfMonth)
    var now by remember { mutableStateOf(LocalTime.now()) }
    var today by remember { mutableStateOf(AgendaDates.today()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var createTab by remember { mutableStateOf<Int?>(null) }
    var detailItem by remember { mutableStateOf<AgendaItem?>(null) }
    var paneItemId by remember { mutableStateOf<String?>(null) }
    var listToTodayToken by remember { mutableIntStateOf(0) }
    val isSyncing = syncState == AgendaSyncState.LOADING_CACHE || syncState == AgendaSyncState.REFRESHING
    val deviceAccess = rememberDeviceCalendarFeed(viewModel, deviceWindow)

    // The clock (now line, Today's date) and the stale check while the agenda is shown.
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            today = AgendaDates.today()
            delay(30_000)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(STALE_CHECK_MS)
            viewModel.refreshIfStale()
        }
    }
    LifecycleResumeEffect(Unit) {
        viewModel.refreshIfStale()
        onPauseOrDispose {}
    }
    // The tablet details pane shows only what was tapped; a new day clears it.
    LaunchedEffect(selected, mode) { paneItemId = null }

    fun selectMode(newMode: CalendarViewMode) {
        viewModel.setViewMode(newMode)
        if (newMode == CalendarViewMode.AGENDA) listToTodayToken += 1
    }

    fun goToToday() {
        if (mode == CalendarViewMode.AGENDA) listToTodayToken += 1
        viewModel.selectDate(today.year, today.month, today.day)
    }

    fun refreshAll() {
        viewModel.refresh()
    }

    fun openDay(day: AgendaDay) {
        viewModel.setViewMode(CalendarViewMode.SINGLE_DAY)
        viewModel.selectDate(day.year, day.month, day.day)
    }

    fun calendarName(item: AgendaItem): String? {
        val id = item.calendarId.ifEmpty { return null }
        return deviceCalendars.firstOrNull { it.id == id }?.title ?: calendarDisplayName(id)
    }

    val calendarsState =
        AgendaCalendarsState(
            showTodos = showTodos,
            homeAssistant =
                calendarIds.map { id ->
                    val colour = windowItems.firstOrNull { it.calendarId == id }?.hueHex
                    AgendaCalendarOption(id, calendarDisplayName(id), colour)
                },
            device = deviceCalendars.map { AgendaCalendarOption(it.id, it.title, it.colorHex) },
            hasDeviceAccess = deviceAccess.granted,
            hiddenIds = hiddenIds,
            onToggleTodos = viewModel::toggleShowTodos,
            onToggleCalendar = viewModel::toggleCalendarVisibility,
            onRequestDeviceAccess = deviceAccess.request,
            onRefresh = ::refreshAll,
        )
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                // Ctrl (or ⌘ on a Mac keyboard): N new event, T today, R refresh, 1–5 views.
                if (event.type != KeyEventType.KeyDown || !(event.isCtrlPressed || event.isMetaPressed)) {
                    return@onPreviewKeyEvent false
                }
                val viewKeys = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five)
                when (val key = event.key) {
                    Key.N -> createTab = 0
                    Key.T -> goToToday()
                    Key.R -> refreshAll()
                    in viewKeys -> selectMode(agendaViewOptions[viewKeys.indexOf(key)].first)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }.testTag("agendaScreen"),
    ) {
        val expanded = maxWidth >= AgendaUi.expandedWidth
        val visibleDays =
            when (mode) {
                CalendarViewMode.SINGLE_DAY -> 1
                CalendarViewMode.WEEK -> if (expanded) 7 else 3
                else -> 1
            }
        val dateLabel = agendaDateLabel(AgendaDates.headerRange(mode, selected, visibleDays))
        val floatingInset = AgendaUi.floatingInset

        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    if (!expanded) AgendaDateButton(dateLabel, isSyncing, onClick = { showDatePicker = true })
                },
                actions = {
                    if (!expanded) AgendaCalendarsMenu(calendarsState)
                    avatar()
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
            if (expanded) {
                AgendaControlRow(
                    mode = mode,
                    dateLabel = dateLabel,
                    isSyncing = isSyncing,
                    onOpenDatePicker = { showDatePicker = true },
                    onSelectMode = ::selectMode,
                    onGoToToday = ::goToToday,
                    calendars = { AgendaCalendarsMenu(calendarsState) },
                )
            } else {
                AgendaViewPicker(
                    mode,
                    ::selectMode,
                    Modifier.fillMaxWidth().padding(horizontal = DashboardDesign.spaceM),
                )
            }
            if (syncState == AgendaSyncState.REFRESH_FAILED) {
                SyncFailed(syncError, onRetry = viewModel::retryRefresh)
            }

            Box(Modifier.weight(1f).padding(top = DashboardDesign.spaceS)) {
                when (mode) {
                    CalendarViewMode.SINGLE_DAY, CalendarViewMode.WEEK -> {
                        val grid: @Composable (Modifier) -> Unit = { gridModifier ->
                            AgendaCard(gridModifier) {
                                if (!(expanded && mode == CalendarViewMode.WEEK)) {
                                    AgendaDayStrip(
                                        selected = selected,
                                        today = today,
                                        daysWithItems = windowItems.mapTo(HashSet()) { it.agendaDay },
                                        bandDays = visibleDays,
                                        onSelect = { viewModel.selectDate(it.year, it.month, it.day) },
                                        modifier = Modifier.padding(horizontal = 8.dp),
                                    )
                                    HorizontalDivider(thickness = 0.5.dp)
                                }
                                AgendaTimeGrid(
                                    items = windowItems,
                                    start = selected,
                                    dayCount = visibleDays,
                                    showsDayHeaders = expanded && mode == CalendarViewMode.WEEK,
                                    today = today,
                                    nowMinutes = now.hour * 60 + now.minute,
                                    overdue = overdue,
                                    selectedItemId = paneItemId.takeIf { expanded },
                                    onSelectItem = { item ->
                                        // Tablet Day view shows details in the pane; elsewhere a sheet.
                                        if (expanded && mode == CalendarViewMode.SINGLE_DAY) {
                                            paneItemId = item.id
                                        } else {
                                            detailItem = item
                                        }
                                    },
                                    onCompleteTodo = { viewModel.completeTodo(it.entityId, it.uid ?: it.title) },
                                    onShiftDays = { days ->
                                        val shifted = AgendaDates.shifted(selected, days)
                                        viewModel.selectDate(shifted.year, shifted.month, shifted.day)
                                    },
                                    onSelectDay = ::openDay,
                                    modifier = Modifier.padding(bottom = if (expanded) 0.dp else floatingInset),
                                )
                            }
                        }
                        if (expanded && mode == CalendarViewMode.SINGLE_DAY) {
                            // Tablets: the day and the selected item's details side by side.
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = DashboardDesign.spaceM),
                                horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceM),
                            ) {
                                grid(Modifier.weight(1f))
                                val paneItem = (dayItems + overdue).firstOrNull { it.id == paneItemId }
                                AgendaCard(Modifier.width(380.dp).fillMaxHeight()) {
                                    AgendaDayDetailPane(
                                        item = paneItem,
                                        dayHasItems = dayItems.isNotEmpty() || isSyncing,
                                        calendarName = paneItem?.let(::calendarName),
                                        onCompleteTodo = { viewModel.completeTodo(it.entityId, it.uid ?: it.title) },
                                        onAddItem = { createTab = 0 },
                                    )
                                }
                            }
                        } else {
                            grid(Modifier.padding(horizontal = DashboardDesign.spaceM))
                        }
                    }
                    CalendarViewMode.MONTH ->
                        AgendaCard(
                            Modifier.padding(horizontal = DashboardDesign.spaceM).padding(bottom = floatingInset),
                        ) {
                            AgendaMonthPager(
                                items = windowItems,
                                selected = selected,
                                today = today,
                                compact = !expanded,
                                onShowMonth = { viewModel.selectDate(it.year, it.month, 1) },
                                onSelectDay = ::openDay,
                                onSelectItem = { detailItem = it },
                            )
                        }
                    CalendarViewMode.YEAR ->
                        Box(Modifier.padding(bottom = AgendaUi.floatingInset)) {
                            AgendaYearPager(
                                items = windowItems,
                                selectedYear = selected.year,
                                today = today,
                                onShowYear = { viewModel.selectDate(it, selected.month, 1) },
                                onSelectMonth = { y, m ->
                                    viewModel.selectDate(y, m, 1)
                                    viewModel.setViewMode(CalendarViewMode.MONTH)
                                },
                            )
                        }
                    CalendarViewMode.AGENDA ->
                        AgendaListView(
                            items = windowItems,
                            today = today,
                            scrollToTodayToken = listToTodayToken,
                            onSelectDay = ::openDay,
                            onSelectItem = { detailItem = it },
                            onCompleteTodo = { viewModel.completeTodo(it.entityId, it.uid ?: it.title) },
                            onLoadMorePast = viewModel::loadMoreAgendaPast,
                            onLoadMoreFuture = viewModel::loadMoreAgendaFuture,
                        )
                }
            }
        }

        AgendaFloatingActions(
            showsToday = !expanded,
            today = today,
            onGoToToday = ::goToToday,
            onNewEvent = { createTab = 0 },
            onNewTodo = { createTab = 1 },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    // ── Sheets and dialogs ─────────────────────────────────────────────────────
    if (showDatePicker) {
        val utcMillis =
            selected
                .toLocalDate()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = utcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val date = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.selectDate(date.year, date.monthValue, date.dayOfMonth)
                    }
                    showDatePicker = false
                }) { Text("Go") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
    createTab?.let { tab ->
        CreateItemSheet(
            defaultYear = selected.year,
            defaultMonth = selected.month,
            defaultDay = selected.day,
            calendarEntityIds = calendarIds,
            todoEntityIds = todoIds,
            initialTab = tab,
            onCreateEvent = { entityId, title, desc, yr, mo, dy, sh, sm, eh, em ->
                viewModel.createEvent(entityId, title, desc, yr, mo, dy, sh, sm, eh, em)
                createTab = null
            },
            onCreateTodo = { entityId, title, desc, yr, mo, dy, dh, dm ->
                viewModel.createTodo(entityId, title, desc, yr, mo, dy, dh, dm)
                createTab = null
            },
            onDismiss = { createTab = null },
        )
    }
    detailItem?.let { item ->
        AgendaEventDetailSheet(
            item = item,
            calendarName = calendarName(item),
            onCompleteTodo = {
                viewModel.completeTodo(it.entityId, it.uid ?: it.title)
                detailItem = null
            },
            onDismiss = { detailItem = null },
        )
    }
    createError?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::clearCreateError,
            title = { Text("Could not complete action") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = viewModel::clearCreateError) { Text("OK") } },
        )
    }
}

/** The rounded surface the grids sit in, like dashboard cards. */
@Composable
private fun AgendaCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(AgendaUi.cardRadius)
    Column(
        modifier
            .fillMaxSize()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, shape),
    ) { content() }
}

/** Shown only when a refresh failed; otherwise the date's spinner says enough. */
@Composable
private fun SyncFailed(
    error: String?,
    onRetry: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = DashboardDesign.spaceM, vertical = 4.dp)
            .background(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                RoundedCornerShape(AgendaUi.radiusMd),
            ).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            error ?: "Could not update the agenda",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
            maxLines = 2,
        )
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}
