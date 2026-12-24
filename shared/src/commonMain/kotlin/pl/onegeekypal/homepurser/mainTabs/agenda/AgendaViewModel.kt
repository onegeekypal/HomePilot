package pl.onegeekypal.homepurser.mainTabs.agenda

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepurser.Logger
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import kotlin.time.Clock
import kotlin.time.Instant
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * Metadata about a single calendar day, used to populate the week-strip header.
 */
data class AgendaDayInfo(
    val year: Int,
    val month: Int,
    val day: Int,
    /** Abbreviated weekday name, e.g. "Mon" */
    val dayOfWeekShort: String,
    val isToday: Boolean,
    val isSelected: Boolean,
    /** True when there is at least one item on this day in the current data set. */
    val hasItems: Boolean,
)

/**
 * Cache/network refresh status for the Agenda screen.
 */
enum class AgendaSyncState {
    IDLE,
    LOADING_CACHE,
    SHOWING_CACHED_DATA,
    REFRESHING,
    REFRESH_FAILED,
    REFRESHED,
}

private const val INITIAL_ENTITY_SNAPSHOT_TIMEOUT_MS = 5_000L
private const val ENTITY_REFRESH_TIMEOUT_MS = 5_500L

private data class AgendaEntityFetchResult(
    val entityId: String,
    val items: List<AgendaItem>,
    val errorMessage: String? = null,
)

/**
 * Shared ViewModel for the Agenda screen.
 *
 * Fetches calendar events and to-do items directly from Home Assistant via
 * [HomeAssistantRepository] and maps them to [AgendaItem] instances.
 *
 * Supports five display modes via [CalendarViewMode]:
 *  - [CalendarViewMode.SINGLE_DAY] — 24-hour timeline (default)
 *  - [CalendarViewMode.WEEK]       — 7-column × 24-row grid
 *  - [CalendarViewMode.MONTH]      — month grid with chips per day
 *  - [CalendarViewMode.YEAR]       — 12 mini-month overview
 *  - [CalendarViewMode.AGENDA]     — rolling chronological list
 *
 * The [showTodosOnCalendar] flag controls whether to-do items are included in
 * **all** view modes. When false only [AgendaItem.Event]s are exposed.
 *
 * @param repository  The shared HA repository. Supply `null` in preview/test scenarios
 *                    to skip all network calls and show an empty agenda.
 */
open class AgendaViewModel internal constructor(
    private val repository: HomeAssistantRepository?,
) : ViewModel() {
    /** No-arg constructor used by iOS SwiftUI and Android `viewModel()`. */
    constructor() : this(repository = KoinPlatform.getKoin().get())

    // ── Selected date ─────────────────────────────────────────────────────────

    private var selectedLocalDate: LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    private val _selectedYear = KmpMutableStateFlow(viewModelScope, selectedLocalDate.year)
    private val _selectedMonth = KmpMutableStateFlow(viewModelScope, selectedLocalDate.month.number)
    private val _selectedDay = KmpMutableStateFlow(viewModelScope, selectedLocalDate.day)
    private val _selectedDateFormatted = KmpMutableStateFlow(viewModelScope, formatDate(selectedLocalDate))

    @NativeCoroutinesState
    open val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    @NativeCoroutinesState
    open val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    @NativeCoroutinesState
    open val selectedDay: StateFlow<Int> = _selectedDay.asStateFlow()

    /** Human-readable date string, e.g. "Monday, 30 May 2026". */
    @NativeCoroutinesState
    open val selectedDateFormatted: StateFlow<String> = _selectedDateFormatted.asStateFlow()

    // ── View mode + display options ───────────────────────────────────────────

    private val _viewMode = KmpMutableStateFlow(viewModelScope, CalendarViewMode.SINGLE_DAY)

    /**
     * The currently active calendar display mode.
     * Change with [setViewMode]; triggers a data re-fetch for the new window.
     */
    @NativeCoroutinesState
    open val viewMode: StateFlow<CalendarViewMode> = _viewMode.asStateFlow()

    private val _showTodosOnCalendar = KmpMutableStateFlow(viewModelScope, true)

    /**
     * When `true`, to-do items are included alongside events in every view mode.
     * When `false`, only [AgendaItem.Event]s are exposed. Toggle with [toggleShowTodos].
     */
    @NativeCoroutinesState
    open val showTodosOnCalendar: StateFlow<Boolean> = _showTodosOnCalendar.asStateFlow()

    private val _viewModeHeader = KmpMutableStateFlow(viewModelScope, formatDate(selectedLocalDate))

    /**
     * Adaptive header label for the current view mode:
     *  - SINGLE_DAY → "Monday, 30 May 2026"
     *  - WEEK       → "26 May – 1 Jun 2026"
     *  - MONTH      → "May 2026"
     *  - YEAR       → "2026"
     *  - AGENDA     → "Agenda"
     */
    @NativeCoroutinesState
    open val viewModeHeader: StateFlow<String> = _viewModeHeader.asStateFlow()

    // ── Week strip ────────────────────────────────────────────────────────────

    private val _weekDays = KmpMutableStateFlow(viewModelScope, buildWeekDays(selectedLocalDate, emptyList()))

    /**
     * Seven consecutive days centred on the selected date, used to render the week strip.
     * Only meaningful in [CalendarViewMode.SINGLE_DAY] and [CalendarViewMode.WEEK] modes.
     */
    @NativeCoroutinesState
    open val weekDays: StateFlow<List<AgendaDayInfo>> = _weekDays.asStateFlow()

    // ── Agenda items for the selected date (SINGLE_DAY mode) ──────────────────

    private val _agendaItems = KmpMutableStateFlow(viewModelScope, emptyList<AgendaItem>())

    /**
     * Items for the **selected single day**, sorted for day-timeline rendering.
     * Filtered by [showTodosOnCalendar].
     * Primarily used in [CalendarViewMode.SINGLE_DAY].
     */
    @NativeCoroutinesState
    open val agendaItems: StateFlow<List<AgendaItem>> = _agendaItems.asStateFlow()

    // ── Agenda items for the full fetch window (all other modes) ─────────────

    private val _agendaListItems = KmpMutableStateFlow(viewModelScope, emptyList<AgendaItem>())

    /**
     * All items for the current fetch window, sorted by date then time.
     * Filtered by [showTodosOnCalendar].
     * Used by WEEK, MONTH, YEAR, and AGENDA view modes.
     */
    @NativeCoroutinesState
    open val agendaListItems: StateFlow<List<AgendaItem>> = _agendaListItems.asStateFlow()

    // ── Available entity IDs for create forms ─────────────────────────────────

    private val _calendarEntityIds = KmpMutableStateFlow(viewModelScope, emptyList<String>())

    @NativeCoroutinesState
    open val calendarEntityIds: StateFlow<List<String>> = _calendarEntityIds.asStateFlow()

    private val _todoEntityIds = KmpMutableStateFlow(viewModelScope, emptyList<String>())

    @NativeCoroutinesState
    open val todoEntityIds: StateFlow<List<String>> = _todoEntityIds.asStateFlow()

    // ── Per-calendar visibility ───────────────────────────────────────────────

    private val _hiddenCalendarIds = KmpMutableStateFlow(viewModelScope, emptySet<String>())

    /**
     * Set of calendar IDs hidden by the user. Contains both HA entity IDs
     * (e.g. "calendar.personal") and iOS EKCalendar identifiers. Persisted
     * via [AgendaPreferencesStore]. Toggle membership with [toggleCalendarVisibility].
     */
    @NativeCoroutinesState
    open val hiddenCalendarIds: StateFlow<Set<String>> = _hiddenCalendarIds.asStateFlow()

    // ── Device calendars (EventKit / Calendar Provider) ───────────────────────

    private val _deviceCalendars = KmpMutableStateFlow(viewModelScope, emptyList<DeviceCalendar>())

    /** The device's own calendars, as last handed over by [setDeviceCalendars]. */
    @NativeCoroutinesState
    open val deviceCalendars: StateFlow<List<DeviceCalendar>> = _deviceCalendars.asStateFlow()

    private val _deviceEventWindow =
        KmpMutableStateFlow(viewModelScope, null as DeviceEventWindow?)

    /**
     * The days the platform should read device events for. Changes with the view and the
     * selected date; the platform loads them and calls [setDeviceEvents].
     */
    @NativeCoroutinesState
    open val deviceEventWindow: StateFlow<DeviceEventWindow?> = _deviceEventWindow.asStateFlow()

    /** Device events loaded so far, merged window by window like Home Assistant's. */
    private var deviceItems: List<AgendaItem> = emptyList()

    // ── Loading / error state ─────────────────────────────────────────────────

    private val _isLoading = KmpMutableStateFlow(viewModelScope, false)

    @NativeCoroutinesState
    open val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = KmpMutableStateFlow(viewModelScope, null as String?)

    @NativeCoroutinesState
    open val error: StateFlow<String?> = _error.asStateFlow()

    private val _createError = KmpMutableStateFlow(viewModelScope, null as String?)

    @NativeCoroutinesState
    open val createError: StateFlow<String?> = _createError.asStateFlow()

    private val _syncState = KmpMutableStateFlow(viewModelScope, AgendaSyncState.IDLE)

    @NativeCoroutinesState
    open val syncState: StateFlow<AgendaSyncState> = _syncState.asStateFlow()

    private val _syncError = KmpMutableStateFlow(viewModelScope, null as String?)

    @NativeCoroutinesState
    open val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _lastSyncedAtFormatted = KmpMutableStateFlow(viewModelScope, null as String?)

    @NativeCoroutinesState
    open val lastSyncedAtFormatted: StateFlow<String?> = _lastSyncedAtFormatted.asStateFlow()

    fun clearCreateError() {
        _createError.value = null
    }

    private val _overdueItems = KmpMutableStateFlow(viewModelScope, emptyList<AgendaItem.Todo>())

    /**
     * Uncompleted to-do items whose due date is before today.
     * Only populated when the selected date is today; cleared when browsing other dates.
     * Respects [showTodosOnCalendar] — empty when todos are hidden.
     */
    @NativeCoroutinesState
    open val overdueItems: StateFlow<List<AgendaItem.Todo>> = _overdueItems.asStateFlow()

    // ── Agenda mode dynamic window ────────────────────────────────────────────

    private val todayDate: LocalDate
        get() = Clock.System.todayIn(TimeZone.currentSystemDefault())

    /** Start of the currently loaded Agenda window. Extends backward via [loadMoreAgendaPast]. */
    private var agendaWindowStart: LocalDate =
        agendaWindowAround(Clock.System.todayIn(TimeZone.currentSystemDefault())).first

    /** End of the currently loaded Agenda window. Extends forward via [loadMoreAgendaFuture]. */
    private var agendaWindowEnd: LocalDate =
        agendaWindowAround(Clock.System.todayIn(TimeZone.currentSystemDefault())).second

    private val _isLoadingMorePast = KmpMutableStateFlow(viewModelScope, false)

    /** True while a [loadMoreAgendaPast] fetch is in progress. */
    @NativeCoroutinesState
    open val isLoadingMorePast: StateFlow<Boolean> = _isLoadingMorePast.asStateFlow()

    private val _isLoadingMoreFuture = KmpMutableStateFlow(viewModelScope, false)

    /** True while a [loadMoreAgendaFuture] fetch is in progress. */
    @NativeCoroutinesState
    open val isLoadingMoreFuture: StateFlow<Boolean> = _isLoadingMoreFuture.asStateFlow()

    // ── In-memory cache ───────────────────────────────────────────────────────

    /** All items fetched for the current window. */
    private var cachedItems: List<AgendaItem> = emptyList()

    /** Date windows fetched from Home Assistant this session (see [mergeFetchedWindow]). */
    private val loadedRanges = mutableListOf<ClosedRange<LocalDate>>()

    /** When the last successful fetch finished, for [refreshIfStale]. */
    private var lastFetchedAtMs = 0L

    /**
     * Whether the entity lists come from Home Assistant this session (not just the disk
     * cache): only then can a fetch trust them, and drop calendars that are gone.
     */
    private var hasEntitySnapshot = false

    /** Background load of the months either side of Month view. */
    private var neighbourJob: Job? = null

    /** Tracks the currently active fetch coroutine so it can be cancelled on navigation. */
    private var fetchJob: Job? = null

    // ── Init ──────────────────────────────────────────────────────────────────

    init {
        val initStartedAt = nowMs()
        Logger.d("AgendaViewModel", "[TIMING] init start repository=${repository != null}")
        // ── Load persisted preferences and apply effective defaults ──────────
        viewModelScope.launch {
            val prefsStartedAt = nowMs()
            Logger.d(
                "AgendaViewModel",
                "[TIMING] init preferences/cache task start +${prefsStartedAt - initStartedAt}ms",
            )
            _syncState.value = AgendaSyncState.LOADING_CACHE
            val prefs = AgendaPreferencesStore.load()
            Logger.d("AgendaViewModel", "[TIMING] preferences loaded in ${elapsedMs(prefsStartedAt)}ms")
            // Apply effective view mode
            val effectiveMode =
                CalendarViewMode.entries
                    .firstOrNull { it.name == prefs.effectiveViewModeKey }
                    ?: CalendarViewMode.SINGLE_DAY
            if (effectiveMode != CalendarViewMode.SINGLE_DAY) {
                _viewMode.value = effectiveMode
                _viewModeHeader.value = computeHeader(selectedLocalDate, effectiveMode)
            }
            // Apply effective show-todos
            _showTodosOnCalendar.value = prefs.effectiveShowTodos
            // Restore hidden calendar IDs
            val owner = repository?.activeConnectionOwner?.value
            val hidden = AgendaVisibilityStore.load(owner?.connectionId)
            if (repository?.activeConnectionOwner?.value == owner) _hiddenCalendarIds.value = hidden
            publishDeviceEventWindow()
            restoreCachedWindow(selectedLocalDate)
            Logger.d("AgendaViewModel", "[TIMING] init preferences/cache task done in ${elapsedMs(prefsStartedAt)}ms")
        }

        if (repository != null) {
            viewModelScope.launch {
                repository.activeConnectionOwner.collect { owner ->
                    clearDisplayedSessionData()
                    val hidden = AgendaVisibilityStore.load(owner?.connectionId)
                    if (repository.activeConnectionOwner.value != owner) return@collect
                    _hiddenCalendarIds.value = hidden
                    if (owner != null) restoreCachedWindow(selectedLocalDate)
                }
            }

            viewModelScope.launch {
                val entityObserverStartedAt = nowMs()
                Logger.d(
                    "AgendaViewModel",
                    "[TIMING] init entity observer start +${entityObserverStartedAt - initStartedAt}ms",
                )
                var initialFetchDone = false

                withTimeoutOrNull(INITIAL_ENTITY_SNAPSHOT_TIMEOUT_MS) {
                    repository.allEntities.collect { entities ->
                        Logger.d(
                            "AgendaViewModel",
                            "[TIMING] allEntities emission size=${entities.size} +${elapsedMs(
                                entityObserverStartedAt,
                            )}ms",
                        )
                        applyEntitySnapshot(entities.map { it.entityId })

                        if (!initialFetchDone && entities.isNotEmpty()) {
                            initialFetchDone = true
                            Logger.d(
                                "AgendaViewModel",
                                "[TIMING] first non-empty entity snapshot after ${elapsedMs(
                                    entityObserverStartedAt,
                                )}ms",
                            )
                            startRefreshFor(selectedLocalDate)
                        }
                    }
                }

                if (!initialFetchDone) {
                    Logger.d(
                        "AgendaViewModel",
                        "[TIMING] init: WebSocket entity snapshot timed out after ${elapsedMs(
                            entityObserverStartedAt,
                        )}ms — falling back to REST /api/states",
                    )
                    try {
                        val fallbackStartedAt = nowMs()
                        val states = repository.fetchEntityIdsViaRest()
                        val calIds = states.filter { it.startsWith("calendar.") }
                        val todoIds = states.filter { it.startsWith("todo.") }
                        val elapsed = elapsedMs(fallbackStartedAt)
                        Logger.d(
                            "AgendaViewModel",
                            "[TIMING] init: REST fallback found ${calIds.size} calendars, ${todoIds.size} todos in ${elapsed}ms",
                        )
                        applyEntitySnapshot(states)
                        if (calIds.isNotEmpty() || todoIds.isNotEmpty()) {
                            startRefreshFor(selectedLocalDate)
                        } else {
                            Logger.e("AgendaViewModel", "init: no calendar or todo entities found via REST fallback")
                        }
                    } catch (e: Exception) {
                        Logger.e("AgendaViewModel", "init: REST fallback failed: ${e.message}")
                    }
                }

                repository.allEntities.collect { entities ->
                    Logger.d(
                        "AgendaViewModel",
                        "[TIMING] steady allEntities emission size=${entities.size} +${elapsedMs(
                            entityObserverStartedAt,
                        )}ms",
                    )
                    applyEntitySnapshot(entities.map { it.entityId })
                }
            }
        }
    }

    /**
     * The calendars and to-do lists Home Assistant has now. An empty list is the stream's
     * start, not "everything was removed", so it doesn't count as a snapshot.
     */
    private fun applyEntitySnapshot(entityIds: List<String>) {
        _calendarEntityIds.value = entityIds.filter { it.startsWith("calendar.") }
        _todoEntityIds.value = entityIds.filter { it.startsWith("todo.") }
        if (entityIds.isNotEmpty()) hasEntitySnapshot = true
    }

    // ── View mode commands ────────────────────────────────────────────────────

    /**
     * Switches to the given [mode] and immediately re-fetches data for the
     * appropriate window. The selected anchor date is preserved, except that the
     * scrolling list ([CalendarViewMode.AGENDA]) always opens at today.
     */
    fun setViewMode(mode: CalendarViewMode) {
        fetchJob?.cancel()
        fetchJob =
            viewModelScope.launch {
                _viewMode.value = mode
                // Reset agenda window when entering Agenda mode
                if (mode == CalendarViewMode.AGENDA) {
                    if (selectedLocalDate != todayDate) showSelectedDate(todayDate)
                    val (start, end) = agendaWindowAround(selectedLocalDate)
                    agendaWindowStart = start
                    agendaWindowEnd = end
                }
                _viewModeHeader.value = computeHeader(selectedLocalDate, mode)
                publishDeviceEventWindow()
                // Persist last-used mode if the preference asks for it
                val prefs = AgendaPreferencesStore.load()
                if (prefs.persistViewMode) {
                    AgendaPreferencesStore.update { it.copy(lastViewModeKey = mode.name) }
                }
                restoreCachedWindow(selectedLocalDate)
                if (repository != null) {
                    fetchForWindow(selectedLocalDate)
                } else {
                    updateDerivedState(selectedLocalDate, cachedItems)
                }
            }
    }

    /**
     * Toggles whether to-do items are shown in all view modes.
     * Re-derives the current display lists without a network round-trip.
     */
    fun toggleShowTodos() {
        val newValue = !_showTodosOnCalendar.value
        _showTodosOnCalendar.value = newValue
        updateDerivedState(selectedLocalDate, cachedItems)
        // Persist last-used todos state if the preference asks for it
        viewModelScope.launch {
            val prefs = AgendaPreferencesStore.load()
            if (prefs.persistShowTodos) {
                AgendaPreferencesStore.update { it.copy(lastShowTodos = newValue) }
            }
        }
    }

    /**
     * Toggles a calendar ID's visibility. If [id] is already in [hiddenCalendarIds] it is
     * removed (calendar becomes visible); otherwise it is added (calendar is hidden).
     * The change is persisted immediately and derived UI state is refreshed without a
     * network round-trip.
     */
    fun toggleCalendarVisibility(id: String) {
        val owner = repository?.activeConnectionOwner?.value
        val current = _hiddenCalendarIds.value.toMutableSet()
        if (!current.add(id)) current.remove(id) // add returns false when already present
        _hiddenCalendarIds.value = current
        updateDerivedState(selectedLocalDate, cachedItems)
        viewModelScope.launch {
            if (owner != null) {
                repository.withActiveConnectionOwner(owner) {
                    AgendaVisibilityStore.save(owner.connectionId, current)
                }
            } else {
                AgendaVisibilityStore.save(null, current)
            }
        }
    }

    // ── Device calendars ──────────────────────────────────────────────────────

    /** The device's calendars (names and colours for menus and the details sheet). */
    fun setDeviceCalendars(calendars: List<DeviceCalendar>) {
        _deviceCalendars.value = calendars
    }

    /**
     * Device events for [start]..[end] (inclusive), read for [deviceEventWindow]. They
     * replace what was loaded for those days; days outside stay, so moving the window
     * doesn't blank neighbouring days. Hidden calendars are filtered like HA calendars.
     */
    fun setDeviceEvents(
        start: AgendaDay,
        end: AgendaDay,
        events: List<AgendaItem.Event>,
    ) {
        val refreshed =
            buildSet {
                _deviceCalendars.value.mapTo(this) { it.id }
                deviceItems.mapNotNullTo(this) { (it as? AgendaItem.Event)?.entityId }
                events.mapTo(this) { it.entityId }
            }
        deviceItems =
            mergeFetchedWindow(
                existing = deviceItems,
                fetched = events,
                windowStart = start.toLocalDate(),
                windowEnd = end.toLocalDate(),
                refreshedCalendarIds = refreshed,
                refreshedTodoIds = emptySet(),
                keepAround = selectedLocalDate,
            )
        updateDerivedState(selectedLocalDate, cachedItems)
    }

    /** Device calendar access was lost: forget device calendars and their events. */
    fun clearDeviceCalendars() {
        _deviceCalendars.value = emptyList()
        deviceItems = emptyList()
        updateDerivedState(selectedLocalDate, cachedItems)
    }

    private fun publishDeviceEventWindow() {
        val (start, end) = windowFor(selectedLocalDate, _viewMode.value)
        _deviceEventWindow.value = DeviceEventWindow(AgendaDay.of(start), AgendaDay.of(end))
    }

    // ── Page navigation (mode-aware) ──────────────────────────────────────────

    // Navigates backward by one page in the current view mode.
    fun goToPreviousPage() {
        applyDate(pageStep(selectedLocalDate, _viewMode.value, forward = false))
    }

    // Navigates forward by one page in the current view mode.
    fun goToNextPage() {
        applyDate(pageStep(selectedLocalDate, _viewMode.value, forward = true))
    }

    // ── Date selection and single-day timeline navigation ─────────────────────

    // Navigate to a specific date.
    fun selectDate(
        year: Int,
        month: Int,
        day: Int,
    ) {
        val date = LocalDate(year, month, day)
        applyDate(date)
    }

    fun goToPreviousDay() {
        applyDate(selectedLocalDate.minus(1, DateTimeUnit.DAY))
    }

    fun goToNextDay() {
        applyDate(selectedLocalDate.plus(1, DateTimeUnit.DAY))
    }

    // Minimum milliseconds between load-more calls to prevent rapid re-triggering.
    private val loadMoreCooldownMs = 3_000L
    private var lastLoadMorePastMs = 0L
    private var lastLoadMoreFutureMs = 0L

    fun loadMoreAgendaPast() {
        if (_viewMode.value == CalendarViewMode.WEEK) {
            prefetchAdjacentWeeks()
            return
        }
        if (_viewMode.value != CalendarViewMode.AGENDA) return
        if (_isLoading.value || _isLoadingMorePast.value || _isLoadingMoreFuture.value) return
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - lastLoadMorePastMs < loadMoreCooldownMs) return
        lastLoadMorePastMs = now
        agendaWindowStart = agendaWindowStart.minus(30, DateTimeUnit.DAY)
        publishDeviceEventWindow()
        viewModelScope.launch {
            _isLoadingMorePast.value = true
            try {
                fetchForWindow(selectedLocalDate)
            } finally {
                _isLoadingMorePast.value = false
            }
        }
    }

    /**
     * Extends the Agenda view window 30 days further into the future and re-fetches.
     * Has no effect in other view modes.
     */
    fun loadMoreAgendaFuture() {
        if (_viewMode.value == CalendarViewMode.WEEK) {
            prefetchAdjacentWeeks()
            return
        }
        if (_viewMode.value != CalendarViewMode.AGENDA) return
        if (_isLoading.value || _isLoadingMorePast.value || _isLoadingMoreFuture.value) return
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - lastLoadMoreFutureMs < loadMoreCooldownMs) return
        lastLoadMoreFutureMs = now
        agendaWindowEnd = agendaWindowEnd.plus(30, DateTimeUnit.DAY)
        publishDeviceEventWindow()
        viewModelScope.launch {
            _isLoadingMoreFuture.value = true
            try {
                fetchForWindow(selectedLocalDate)
            } finally {
                _isLoadingMoreFuture.value = false
            }
        }
    }

    /** Refreshes data from Home Assistant for the current window. */
    fun refresh() {
        if (repository != null) {
            fetchJob?.cancel()
            fetchJob =
                viewModelScope.launch {
                    fetchForWindow(selectedLocalDate)
                }
        }
    }

    fun retryRefresh() {
        refresh()
    }

    /**
     * Refreshes the shown window when the last fetch is stale ([isAgendaDataStale]), e.g.
     * when the app returns to the foreground, so changes made elsewhere appear. Cached data
     * stays on screen meanwhile. Neighbouring months are reloaded too.
     */
    fun refreshIfStale() {
        if (repository == null) return
        val due =
            shouldRefreshIfStale(
                hasEntitySnapshot = hasEntitySnapshot,
                fetchRunning = fetchJob?.isActive == true,
                nowMs = nowMs(),
                lastFetchedAtMs = lastFetchedAtMs,
            )
        if (!due) return
        loadedRanges.clear()
        refresh()
    }

    private fun startRefreshFor(date: LocalDate) {
        if (repository == null) return
        fetchJob?.cancel()
        fetchJob =
            viewModelScope.launch {
                fetchForWindow(date)
            }
    }

    // ── Create commands ───────────────────────────────────────────────────────

    fun createEvent(
        calendarEntityId: String,
        title: String,
        description: String,
        year: Int,
        month: Int,
        day: Int,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ) {
        if (repository == null || title.isBlank()) return
        val owner = repository.activeConnectionOwner.value ?: return
        val endTotalMinutes = endHour * 60 + endMinute
        val startTotalMinutes = startHour * 60 + startMinute
        if (endTotalMinutes <= startTotalMinutes) return
        viewModelScope.launch {
            if (repository.activeConnectionOwner.value != owner) return@launch
            _isLoading.value = true
            _error.value = null
            try {
                repository.createCalendarEvent(
                    entityId = calendarEntityId,
                    title = title,
                    description = description,
                    year = year,
                    month = month,
                    day = day,
                    startHour = startHour,
                    startMinute = startMinute,
                    endHour = endHour,
                    endMinute = endMinute,
                )
                if (repository.activeConnectionOwner.value == owner) fetchForWindow(selectedLocalDate)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (repository.activeConnectionOwner.value != owner) return@launch
                Logger.e("AgendaViewModel", "createEvent failed: ${e.message}")
                _createError.value = e.message ?: "Failed to create event"
                _isLoading.value = false
            }
        }
    }

    fun createTodo(
        todoEntityId: String,
        title: String,
        description: String,
        dueYear: Int,
        dueMonth: Int,
        dueDay: Int,
        dueHour: Int = -1,
        dueMinute: Int = -1,
    ) {
        if (repository == null || title.isBlank()) return
        val owner = repository.activeConnectionOwner.value ?: return
        viewModelScope.launch {
            if (repository.activeConnectionOwner.value != owner) return@launch
            _isLoading.value = true
            _error.value = null
            try {
                repository.createTodoItem(
                    entityId = todoEntityId,
                    title = title,
                    description = description,
                    dueYear = dueYear,
                    dueMonth = dueMonth,
                    dueDay = dueDay,
                    dueHour = dueHour,
                    dueMinute = dueMinute,
                )
                if (repository.activeConnectionOwner.value == owner) fetchForWindow(selectedLocalDate)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (repository.activeConnectionOwner.value != owner) return@launch
                Logger.e("AgendaViewModel", "createTodo failed: ${e.message}")
                _createError.value = e.message ?: "Failed to create to-do"
                _isLoading.value = false
            }
        }
    }

    fun completeTodo(
        entityId: String,
        itemUid: String,
    ) {
        if (repository == null) return
        val owner = repository.activeConnectionOwner.value ?: return
        viewModelScope.launch {
            if (repository.activeConnectionOwner.value != owner) return@launch
            try {
                repository.completeTodoItem(entityId, itemUid)
                if (repository.activeConnectionOwner.value == owner) fetchForWindow(selectedLocalDate)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (repository.activeConnectionOwner.value != owner) return@launch
                Logger.e("AgendaViewModel", "completeTodo failed: ${e.message}")
                _createError.value = e.message ?: "Failed to complete to-do"
            }
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private fun applyDate(date: LocalDate) {
        fetchJob?.cancel()
        fetchJob =
            viewModelScope.launch {
                showSelectedDate(date)
                // Reset agenda window bounds when navigating to a new date in Agenda mode
                if (_viewMode.value == CalendarViewMode.AGENDA) {
                    val (start, end) = agendaWindowAround(date)
                    agendaWindowStart = start
                    agendaWindowEnd = end
                }
                publishDeviceEventWindow()

                restoreCachedWindow(date)
                if (repository != null) {
                    fetchForWindow(date)
                } else {
                    // No Home Assistant: device events (if any) are still shown.
                    updateDerivedState(date, cachedItems)
                }
            }
    }

    /** Points the selection (and its published parts) at [date]. */
    private fun showSelectedDate(date: LocalDate) {
        selectedLocalDate = date
        _selectedYear.value = date.year
        _selectedMonth.value = date.month.number
        _selectedDay.value = date.day
        _selectedDateFormatted.value = formatDate(date)
        _viewModeHeader.value = computeHeader(date, _viewMode.value)
    }

    private fun prefetchAdjacentWeeks() {
        if (_isLoading.value || _isLoadingMorePast.value || _isLoadingMoreFuture.value) return
        val now = Clock.System.now().toEpochMilliseconds()
        if (now - lastLoadMorePastMs < loadMoreCooldownMs || now - lastLoadMoreFutureMs < loadMoreCooldownMs) return
        lastLoadMorePastMs = now
        lastLoadMoreFutureMs = now
        val weekWindow = adjacentWeekWindow(selectedLocalDate)
        viewModelScope.launch {
            _isLoadingMorePast.value = true
            _isLoadingMoreFuture.value = true
            try {
                fetchForWindow(selectedLocalDate, weekWindow)
            } finally {
                _isLoadingMorePast.value = false
                _isLoadingMoreFuture.value = false
            }
        }
    }

    // Fetches calendar events and to-do items for the current window.
    private suspend fun fetchForWindow(
        centre: LocalDate,
        explicitWindow: Pair<LocalDate, LocalDate>? = null,
    ) {
        if (repository == null) return
        val owner = repository.activeConnectionOwner.value
        if (owner == null) {
            clearDisplayedSessionData()
            return
        }
        val startedAt = nowMs()
        val showBlockingLoading =
            cachedItems.isEmpty() &&
                _agendaItems.value.isEmpty() &&
                _agendaListItems.value.isEmpty()
        val cacheSize = cachedItems.size
        Logger.d(
            "AgendaViewModel",
            "[TIMING] fetchForWindow start mode=${_viewMode.value} centre=$centre blocking=$showBlockingLoading cachedItems=$cacheSize",
        )
        _isLoading.value = showBlockingLoading
        _error.value = null
        _syncError.value = null
        _syncState.value = AgendaSyncState.REFRESHING

        try {
            val (windowStart, windowEnd) = explicitWindow ?: windowFor(centre, _viewMode.value)

            val calendarIds = _calendarEntityIds.value
            val todoIds = _todoEntityIds.value

            val elapsed = elapsedMs(startedAt)
            Logger.d(
                "AgendaViewModel",
                "[TIMING] fetchForWindow window=$windowStart..$windowEnd calendars=${calendarIds.size} todos=${todoIds.size} +${elapsed}ms",
            )

            val results =
                supervisorScope {
                    val calendarJobs =
                        calendarIds.map { entityId ->
                            async { fetchCalendarEntity(entityId, windowStart, windowEnd, owner) }
                        }
                    val todoJobs =
                        todoIds.map { entityId ->
                            async { fetchTodoEntity(entityId, owner) }
                        }
                    (calendarJobs + todoJobs).awaitAll()
                }
            Logger.d(
                "AgendaViewModel",
                "[TIMING] fetchForWindow network complete results=${results.size} +${elapsedMs(startedAt)}ms",
            )
            if (repository.activeConnectionOwner.value != owner) return

            val failures =
                results.mapNotNull { result ->
                    result.errorMessage?.let { "${result.entityId}: $it" }
                }
            val requestCount = calendarIds.size + todoIds.size
            if (requestCount > 0 && failures.size == requestCount) {
                throw Exception(failures.joinToString("; "))
            }
            if (failures.isNotEmpty()) {
                Logger.e("AgendaViewModel", "fetchForWindow partial failures: ${failures.joinToString("; ")}")
            }

            val allItems = results.flatMap { it.items }
            val refreshed = results.filter { it.errorMessage == null }.mapTo(HashSet()) { it.entityId }

            repository.withActiveConnectionOwner(owner) {
                // Calendars and lists removed in Home Assistant take their items with them.
                val current =
                    if (hasEntitySnapshot) withoutRemovedEntities(cachedItems, calendarIds + todoIds) else cachedItems
                // Merge rather than replace, so days and months already loaded stay put
                // while the window moves (no blinking neighbours).
                cachedItems =
                    mergeFetchedWindow(
                        existing = current,
                        fetched = allItems,
                        windowStart = windowStart,
                        windowEnd = windowEnd,
                        refreshedCalendarIds = calendarIds.filterTo(HashSet()) { it in refreshed },
                        refreshedTodoIds = todoIds.filterTo(HashSet()) { it in refreshed },
                        keepAround = centre,
                    )
                if (failures.isEmpty() && requestCount > 0) loadedRanges += windowStart..windowEnd
                lastFetchedAtMs = nowMs()
                updateDerivedState(centre, cachedItems)
                Logger.d(
                    "AgendaViewModel",
                    "[TIMING] fetchForWindow derived state updated items=${allItems.size} +${elapsedMs(startedAt)}ms",
                )
                val fetchedAt = Clock.System.now().toEpochMilliseconds()
                val cacheSaveStartedAt = nowMs()
                repository.privateCaches?.saveAgenda(
                    CachedAgendaWindow(
                        connectionId = owner.connectionId,
                        modeKey = _viewMode.value.name,
                        anchorDate = centre.toString(),
                        windowStart = windowStart.toString(),
                        windowEnd = windowEnd.toString(),
                        fetchedAtEpochMillis = fetchedAt,
                        calendarEntityIds = calendarIds,
                        todoEntityIds = todoIds,
                        items = allItems.map { it.toCachedAgendaItem() },
                    ),
                )
                Logger.d(
                    "AgendaViewModel",
                    "[TIMING] fetchForWindow cache save took ${elapsedMs(cacheSaveStartedAt)}ms",
                )
                _lastSyncedAtFormatted.value = formatSyncedAt(fetchedAt)
                _syncState.value = AgendaSyncState.REFRESHED
                if (_viewMode.value == CalendarViewMode.MONTH) prefetchNeighbourMonths(centre, owner)
                Logger.d(
                    "AgendaViewModel",
                    "[TIMING] fetchForWindow done total=${elapsedMs(
                        startedAt,
                    )}ms agendaItems=${_agendaItems.value.size} list=${_agendaListItems.value.size}",
                )
            }
        } catch (e: CancellationException) {
            Logger.d("AgendaViewModel", "[TIMING] fetchForWindow cancelled after ${elapsedMs(startedAt)}ms")
            throw e
        } catch (e: Exception) {
            if (repository.activeConnectionOwner.value != owner) return
            Logger.e("AgendaViewModel", "[TIMING] fetchForWindow failed after ${elapsedMs(startedAt)}ms: ${e.message}")
            _error.value = e.message ?: "Failed to load agenda"
            _syncError.value = e.message ?: "Failed to refresh agenda"
            _syncState.value = AgendaSyncState.REFRESH_FAILED
        } finally {
            if (repository.activeConnectionOwner.value == owner) _isLoading.value = false
        }
    }

    private suspend fun fetchCalendarEntity(
        entityId: String,
        windowStart: LocalDate,
        windowEnd: LocalDate,
        owner: ActiveConnectionOwner,
    ): AgendaEntityFetchResult {
        val startedAt = nowMs()
        Logger.d("AgendaViewModel", "[TIMING] fetchCalendarEntity($entityId) start")
        return try {
            val events =
                withTimeoutOrNull(ENTITY_REFRESH_TIMEOUT_MS) {
                    repository?.fetchCalendarEvents(entityId, windowStart, windowEnd, owner)
                }
            when (events) {
                null -> {
                    Logger.e(
                        "AgendaViewModel",
                        "[TIMING] fetchCalendarEntity($entityId) timed out after ${elapsedMs(startedAt)}ms",
                    )
                    AgendaEntityFetchResult(entityId = entityId, items = emptyList(), errorMessage = "Timed out")
                }

                else -> {
                    Logger.d(
                        "AgendaViewModel",
                        "[TIMING] fetchCalendarEntity($entityId) done items=${events.size} in ${elapsedMs(
                            startedAt,
                        )}ms",
                    )
                    AgendaEntityFetchResult(entityId = entityId, items = events)
                }
            }
        } catch (e: CancellationException) {
            Logger.d(
                "AgendaViewModel",
                "[TIMING] fetchCalendarEntity($entityId) cancelled after ${elapsedMs(startedAt)}ms",
            )
            throw e
        } catch (e: Exception) {
            val message = e.message ?: "Failed to refresh calendar"
            Logger.e(
                "AgendaViewModel",
                "[TIMING] fetchCalendarEntity($entityId) failed after ${elapsedMs(startedAt)}ms: $message",
            )
            AgendaEntityFetchResult(entityId = entityId, items = emptyList(), errorMessage = message)
        }
    }

    private suspend fun fetchTodoEntity(
        entityId: String,
        owner: ActiveConnectionOwner,
    ): AgendaEntityFetchResult {
        val startedAt = nowMs()
        Logger.d("AgendaViewModel", "[TIMING] fetchTodoEntity($entityId) start")
        return try {
            val todos =
                withTimeoutOrNull(ENTITY_REFRESH_TIMEOUT_MS) {
                    repository?.fetchTodoItems(entityId, owner)
                }
            when (todos) {
                null -> {
                    Logger.e(
                        "AgendaViewModel",
                        "[TIMING] fetchTodoEntity($entityId) timed out after ${elapsedMs(startedAt)}ms",
                    )
                    AgendaEntityFetchResult(entityId = entityId, items = emptyList(), errorMessage = "Timed out")
                }

                else -> {
                    Logger.d(
                        "AgendaViewModel",
                        "[TIMING] fetchTodoEntity($entityId) done items=${todos.size} in ${elapsedMs(startedAt)}ms",
                    )
                    AgendaEntityFetchResult(entityId = entityId, items = todos)
                }
            }
        } catch (e: CancellationException) {
            Logger.d(
                "AgendaViewModel",
                "[TIMING] fetchTodoEntity($entityId) cancelled after ${elapsedMs(startedAt)}ms",
            )
            throw e
        } catch (e: Exception) {
            val message = e.message ?: "Failed to refresh to-do list"
            Logger.e(
                "AgendaViewModel",
                "[TIMING] fetchTodoEntity($entityId) failed after ${elapsedMs(startedAt)}ms: $message",
            )
            AgendaEntityFetchResult(entityId = entityId, items = emptyList(), errorMessage = message)
        }
    }

    private suspend fun restoreCachedWindow(centre: LocalDate) {
        val repo = repository
        val owner = repo?.activeConnectionOwner?.value
        if (repo == null || owner == null) {
            // No connection (signed out, previews): there is no cache to load, so don't
            // keep looking busy.
            if (_syncState.value == AgendaSyncState.LOADING_CACHE) _syncState.value = AgendaSyncState.IDLE
            return
        }
        repo.withActiveConnectionOwner(owner) {
            val startedAt = nowMs()
            // Fresher than anything on disk: keep showing it while the fetch runs.
            if (cachedItems.isNotEmpty() && isWindowLoaded(loadedRanges, centre, centre)) {
                if (_syncState.value == AgendaSyncState.LOADING_CACHE) _syncState.value = AgendaSyncState.IDLE
                return@withActiveConnectionOwner
            }
            val cache = repo.privateCaches?.loadAgenda(owner.connectionId) ?: AgendaCache()
            val modeKey = _viewMode.value.name
            val anchorKey = centre.toString()

            val exact =
                cache.entries.firstOrNull {
                    it.connectionId == owner.connectionId &&
                        it.modeKey == modeKey &&
                        it.anchorDate == anchorKey
                }

            val overlapping =
                exact ?: cache.entries
                    .filter { it.connectionId == owner.connectionId }
                    .firstOrNull { entry ->
                        val start = runCatching { LocalDate.parse(entry.windowStart) }.getOrNull()
                        val end = runCatching { LocalDate.parse(entry.windowEnd) }.getOrNull()
                        start != null && end != null && centre >= start && centre <= end
                    }

            if (overlapping == null) {
                if (_syncState.value == AgendaSyncState.LOADING_CACHE) {
                    _syncState.value = AgendaSyncState.IDLE
                }
                val elapsed = elapsedMs(startedAt)
                Logger.d(
                    "AgendaViewModel",
                    "[TIMING] restoreCachedWindow miss mode=$modeKey anchor=$anchorKey entries=${cache.entries.size} in ${elapsed}ms",
                )
                return@withActiveConnectionOwner
            }

            _calendarEntityIds.value = overlapping.calendarEntityIds
            _todoEntityIds.value = overlapping.todoEntityIds
            val entryStart = runCatching { LocalDate.parse(overlapping.windowStart) }.getOrNull() ?: centre
            val entryEnd = runCatching { LocalDate.parse(overlapping.windowEnd) }.getOrNull() ?: centre
            cachedItems =
                mergeFetchedWindow(
                    existing = cachedItems,
                    fetched = overlapping.items.mapNotNull { it.toAgendaItem() },
                    windowStart = entryStart,
                    windowEnd = entryEnd,
                    refreshedCalendarIds = overlapping.calendarEntityIds.toSet(),
                    refreshedTodoIds = overlapping.todoEntityIds.toSet(),
                    keepAround = centre,
                )
            _lastSyncedAtFormatted.value = formatSyncedAt(overlapping.fetchedAtEpochMillis)
            _syncError.value = null
            updateDerivedState(centre, cachedItems)
            _syncState.value = AgendaSyncState.SHOWING_CACHED_DATA
            val elapsed = elapsedMs(startedAt)
            Logger.d(
                "AgendaViewModel",
                "[TIMING] restoreCachedWindow hit mode=${overlapping.modeKey} anchor=${overlapping.anchorDate} items=${cachedItems.size} in ${elapsed}ms",
            )
        }
    }

    private fun clearDisplayedSessionData() {
        fetchJob?.cancel()
        neighbourJob?.cancel()
        cachedItems = emptyList()
        loadedRanges.clear()
        lastFetchedAtMs = 0L
        hasEntitySnapshot = false
        _calendarEntityIds.value = emptyList()
        _todoEntityIds.value = emptyList()
        _agendaItems.value = emptyList()
        _agendaListItems.value = emptyList()
        _overdueItems.value = emptyList()
        _weekDays.value = buildWeekDays(selectedLocalDate, emptyList())
        _lastSyncedAtFormatted.value = null
        _syncError.value = null
        _error.value = null
        _isLoading.value = false
        _isLoadingMorePast.value = false
        _isLoadingMoreFuture.value = false
        _syncState.value = AgendaSyncState.IDLE
    }

    private fun formatSyncedAt(epochMillis: Long): String {
        val local =
            Instant
                .fromEpochMilliseconds(epochMillis)
                .toLocalDateTime(TimeZone.currentSystemDefault())
        val hour = local.hour.toString().padStart(2, '0')
        val minute = local.minute.toString().padStart(2, '0')
        return "Updated $hour:$minute"
    }

    /**
     * Re-derives all display-ready StateFlows from [items] without hitting the network.
     * Called after fetch and also when [showTodosOnCalendar] or [viewMode] changes.
     */
    private fun updateDerivedState(
        centre: LocalDate,
        items: List<AgendaItem>,
    ) {
        val startedAt = nowMs()
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        val hidden = _hiddenCalendarIds.value
        val allItems = if (deviceItems.isEmpty()) items else items + deviceItems

        val visibleItems =
            if (hidden.isEmpty()) {
                allItems
            } else {
                allItems.filter { item ->
                    when (item) {
                        is AgendaItem.Event -> item.entityId.isEmpty() || item.entityId !in hidden
                        is AgendaItem.Todo -> item.entityId.isEmpty() || item.entityId !in hidden
                    }
                }
            }

        _agendaItems.value = sortedItemsForDate(centre, visibleItems, today)
        _agendaListItems.value =
            if (_viewMode.value == CalendarViewMode.WEEK) {
                sortedItemsForCalendarWindow(visibleItems, today)
            } else {
                sortedItemsForWindow(visibleItems)
            }
        _weekDays.value = buildWeekDays(centre, visibleItems)

        _overdueItems.value =
            if (centre == today && _showTodosOnCalendar.value) {
                visibleItems
                    .filterIsInstance<AgendaItem.Todo>()
                    .filter { it.isOverdue && !it.isCompleted }
                    .sortedWith(
                        compareBy({ it.year * 10000 + it.month * 100 + it.day }, { it.dueHour * 60 + it.dueMinute }),
                    )
            } else {
                emptyList()
            }
        val elapsed = elapsedMs(startedAt)
        Logger.d(
            "AgendaViewModel",
            "[TIMING] updateDerivedState items=${items.size} visible=${visibleItems.size} agenda=${_agendaItems.value.size} list=${_agendaListItems.value.size} week=${_weekDays.value.size} overdue=${_overdueItems.value.size} in ${elapsed}ms",
        )
    }

    // ── Window sizing ─────────────────────────────────────────────────────────

    /**
     * Loads the months either side of the one shown, so swiping Month view shows events
     * straight away. Calendars only (to-do lists are fetched whole with every window),
     * skipped when already loaded this session, and quiet: no sync state changes.
     */
    private fun prefetchNeighbourMonths(
        centre: LocalDate,
        owner: ActiveConnectionOwner,
    ) {
        val repo = repository ?: return
        neighbourJob?.cancel()
        neighbourJob =
            viewModelScope.launch {
                for (offset in listOf(1, -1)) {
                    val (start, end) =
                        calendarFetchWindow(
                            centre.plus(offset, DateTimeUnit.MONTH),
                            CalendarViewMode.MONTH,
                            agendaWindowStart to agendaWindowEnd,
                        )
                    if (isWindowLoaded(loadedRanges, start, end)) continue
                    val calendarIds = _calendarEntityIds.value
                    val results =
                        supervisorScope {
                            calendarIds.map { id -> async { fetchCalendarEntity(id, start, end, owner) } }.awaitAll()
                        }
                    if (repo.activeConnectionOwner.value != owner) return@launch
                    val refreshed = results.filter { it.errorMessage == null }.mapTo(HashSet()) { it.entityId }
                    repo.withActiveConnectionOwner(owner) {
                        cachedItems =
                            mergeFetchedWindow(
                                existing = cachedItems,
                                fetched = results.flatMap { it.items },
                                windowStart = start,
                                windowEnd = end,
                                refreshedCalendarIds = refreshed,
                                refreshedTodoIds = emptySet(),
                                keepAround = selectedLocalDate,
                            )
                        if (refreshed.size == calendarIds.size) loadedRanges += start..end
                        updateDerivedState(selectedLocalDate, cachedItems)
                    }
                }
            }
    }

    private fun windowFor(
        centre: LocalDate,
        mode: CalendarViewMode,
    ): Pair<LocalDate, LocalDate> = calendarFetchWindow(centre, mode, agendaWindowStart to agendaWindowEnd)

    // ── Item filtering + sorting ──────────────────────────────────────────────

    private fun sortedItemsForDate(
        date: LocalDate,
        items: List<AgendaItem>,
        today: LocalDate,
    ): List<AgendaItem> =
        items
            .filter { item ->
                when (item) {
                    is AgendaItem.Event -> {
                        item.year == date.year && item.month == date.month.number &&
                            item.day == date.day
                    }

                    is AgendaItem.Todo -> {
                        isTodoVisibleOnCalendar(item, date, today) &&
                            item.year == date.year && item.month == date.month.number &&
                            item.day == date.day &&
                            (date >= today || !item.isCompleted)
                    }
                }
            }.let { filtered ->
                if (!_showTodosOnCalendar.value) {
                    filtered.filterIsInstance<AgendaItem.Event>()
                } else {
                    filtered
                }
            }.sortedWith(
                compareBy(
                    { if (it is AgendaItem.Todo && it.isAllDay) 0 else 1 },
                    {
                        when (it) {
                            is AgendaItem.Event -> it.startHour * 60 + it.startMinute
                            is AgendaItem.Todo -> if (it.isAllDay) 0 else it.dueHour * 60 + it.dueMinute
                        }
                    },
                ),
            )

    private fun sortedItemsForCalendarWindow(
        items: List<AgendaItem>,
        today: LocalDate,
    ): List<AgendaItem> =
        sortedItemsForWindow(
            items.filter { item ->
                when (item) {
                    is AgendaItem.Event -> true
                    is AgendaItem.Todo -> isTodoVisibleOnCalendar(item, item.localDate(), today)
                }
            },
        )

    private fun isTodoVisibleOnCalendar(
        item: AgendaItem.Todo,
        date: LocalDate,
        today: LocalDate,
    ): Boolean = item.hasDueDate && (date >= today || !item.isCompleted)

    private fun AgendaItem.Todo.localDate(): LocalDate = LocalDate(year, month, day)

    /** All items in the fetch window, sorted by date → time. Filtered by [showTodosOnCalendar]. */
    private fun sortedItemsForWindow(items: List<AgendaItem>): List<AgendaItem> =
        items
            .let { all ->
                if (!_showTodosOnCalendar.value) {
                    all.filterIsInstance<AgendaItem.Event>()
                } else {
                    all
                }
            }.sortedWith(
                compareBy(
                    { dateKey(it) },
                    { if (it is AgendaItem.Todo && it.isAllDay) 0 else 1 },
                    { timeKey(it) },
                ),
            )

    private fun dateKey(item: AgendaItem): Int =
        when (item) {
            is AgendaItem.Event -> item.year * 10000 + item.month * 100 + item.day
            is AgendaItem.Todo -> item.year * 10000 + item.month * 100 + item.day
        }

    private fun timeKey(item: AgendaItem): Int =
        when (item) {
            is AgendaItem.Event -> item.startHour * 60 + item.startMinute
            is AgendaItem.Todo -> if (item.isAllDay) 0 else item.dueHour * 60 + item.dueMinute
        }

    // ── Week-strip builder ────────────────────────────────────────────────────

    private fun buildWeekDays(
        centre: LocalDate,
        items: List<AgendaItem>,
    ): List<AgendaDayInfo> {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        return (-3..3).map { offset ->
            val d = centre.plus(offset, DateTimeUnit.DAY)
            AgendaDayInfo(
                year = d.year,
                month = d.month.number,
                day = d.day,
                dayOfWeekShort =
                    d.dayOfWeek.name
                        .take(3)
                        .lowercase()
                        .replaceFirstChar { it.uppercaseChar() },
                isToday = d == today,
                isSelected = d == centre,
                hasItems =
                    items.any { item ->
                        when (item) {
                            is AgendaItem.Event -> {
                                item.year == d.year && item.month == d.month.number &&
                                    item.day == d.day
                            }

                            is AgendaItem.Todo -> {
                                item.year == d.year && item.month == d.month.number &&
                                    item.day == d.day
                            }
                        }
                    },
            )
        }
    }

    // ── Header formatting ─────────────────────────────────────────────────────

    private fun computeHeader(
        date: LocalDate,
        mode: CalendarViewMode,
    ): String =
        when (mode) {
            CalendarViewMode.SINGLE_DAY -> {
                formatDate(date)
            }

            CalendarViewMode.WEEK -> {
                val dowIndex = date.dayOfWeek.ordinal // Mon=0 … Sun=6
                val weekStart = date.minus(dowIndex, DateTimeUnit.DAY)
                val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
                if (weekStart.month == weekEnd.month) {
                    "${weekStart.day}–${weekEnd.day} ${monthName(weekStart.month)} ${weekStart.year}"
                } else if (weekStart.year == weekEnd.year) {
                    "${weekStart.day} ${monthName(
                        weekStart.month,
                    )} – ${weekEnd.day} ${monthName(weekEnd.month)} ${weekEnd.year}"
                } else {
                    "${weekStart.day} ${monthName(
                        weekStart.month,
                    )} ${weekStart.year} – ${weekEnd.day} ${monthName(weekEnd.month)} ${weekEnd.year}"
                }
            }

            CalendarViewMode.MONTH -> {
                "${monthName(date.month)} ${date.year}"
            }

            CalendarViewMode.YEAR -> {
                "${date.year}"
            }

            CalendarViewMode.AGENDA -> {
                "Agenda"
            }
        }

    private fun formatDate(date: LocalDate): String {
        val dayName =
            date.dayOfWeek.name
                .lowercase()
                .replaceFirstChar { it.uppercaseChar() }
        val monthName =
            date.month.name
                .lowercase()
                .replaceFirstChar { it.uppercaseChar() }
        return "$dayName, ${date.day} $monthName ${date.year}"
    }

    private fun monthName(month: Month): String = month.name.lowercase().replaceFirstChar { it.uppercaseChar() }
}

// ── Window sizing and page steps (pure; internal for tests) ──────────────────

/** Initial AGENDA-mode window around [anchor]: 30 days back, 90 days forward. */
internal fun agendaWindowAround(anchor: LocalDate): Pair<LocalDate, LocalDate> =
    Pair(anchor.minus(30, DateTimeUnit.DAY), anchor.plus(90, DateTimeUnit.DAY))

/**
 * Inclusive fetch window for [mode] around [centre]. AGENDA uses the caller's dynamic
 * [agendaWindow], which grows as the user scrolls.
 */
internal fun calendarFetchWindow(
    centre: LocalDate,
    mode: CalendarViewMode,
    agendaWindow: Pair<LocalDate, LocalDate>,
): Pair<LocalDate, LocalDate> =
    when (mode) {
        CalendarViewMode.SINGLE_DAY -> {
            Pair(centre.minus(3, DateTimeUnit.DAY), centre.plus(3, DateTimeUnit.DAY))
        }

        CalendarViewMode.WEEK -> {
            // The Monday–Sunday week (the day strip) plus the grid, which shows up to seven
            // days starting at the selected one (AgendaDates.headerRange).
            val dowIndex = centre.dayOfWeek.ordinal // Mon=0 … Sun=6
            val weekStart = centre.minus(dowIndex, DateTimeUnit.DAY)
            Pair(weekStart, centre.plus(6, DateTimeUnit.DAY))
        }

        CalendarViewMode.MONTH -> {
            val start = LocalDate(centre.year, centre.month.number, 1)
            val end = start.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
            Pair(start, end)
        }

        CalendarViewMode.YEAR -> {
            Pair(LocalDate(centre.year, 1, 1), LocalDate(centre.year, 12, 31))
        }

        CalendarViewMode.AGENDA -> {
            // Use dynamic window that expands as the user scrolls past/future
            agendaWindow
        }
    }

/** The Monday–Sunday week containing [centre], widened by one week on each side. */
internal fun adjacentWeekWindow(centre: LocalDate): Pair<LocalDate, LocalDate> {
    val dowIndex = centre.dayOfWeek.ordinal
    val weekStart = centre.minus(dowIndex, DateTimeUnit.DAY)
    val weekEnd = weekStart.plus(6, DateTimeUnit.DAY)
    return Pair(weekStart.minus(7, DateTimeUnit.DAY), weekEnd.plus(7, DateTimeUnit.DAY))
}

/** The anchor date one page backward or forward in [mode]. */
internal fun pageStep(
    current: LocalDate,
    mode: CalendarViewMode,
    forward: Boolean,
): LocalDate {
    val sign = if (forward) 1 else -1
    return when (mode) {
        CalendarViewMode.SINGLE_DAY -> current.plus(sign, DateTimeUnit.DAY)
        CalendarViewMode.WEEK -> current.plus(sign * 7, DateTimeUnit.DAY)
        CalendarViewMode.MONTH -> current.plus(sign, DateTimeUnit.MONTH)
        CalendarViewMode.YEAR -> current.plus(sign, DateTimeUnit.YEAR)
        CalendarViewMode.AGENDA -> current.plus(sign * 30, DateTimeUnit.DAY)
    }
}

private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

private fun elapsedMs(startedAt: Long): Long = nowMs() - startedAt
