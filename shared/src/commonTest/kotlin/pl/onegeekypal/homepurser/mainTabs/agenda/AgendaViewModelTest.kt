package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock

/**
 * Covers the repository-less path of [AgendaViewModel] (previews and signed-out state):
 * preference-driven cold start, persistence of user toggles, mode-aware navigation and
 * headers. Network fetches and per-connection cache restore need an active
 * [pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository] owner and are covered at
 * the store level in [AgendaCacheStoreTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AgendaViewModelTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        AgendaTestStorage.install()
    }

    @AfterTest
    fun tearDown() {
        AgendaTestStorage.restore()
        Dispatchers.resetMain()
    }

    // ── Cold start ───────────────────────────────────────────────────────────

    @Test
    fun coldStartAppliesFixedDefaultsAndIgnoresLastUsedValues() =
        agendaTest {
            val viewModel =
                startedViewModel(
                    AgendaPreferences(
                        defaultViewModeKey = "MONTH",
                        lastViewModeKey = "YEAR",
                        defaultShowTodos = false,
                        lastShowTodos = true,
                    ),
                )

            assertEquals(CalendarViewMode.MONTH, viewModel.viewMode.value)
            assertFalse(viewModel.showTodosOnCalendar.value)
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            assertEquals("${today.month.name.titleCase()} ${today.year}", viewModel.viewModeHeader.value)
        }

    @Test
    fun coldStartRestoresLastUsedValuesWhenRememberLastIsOn() =
        agendaTest {
            val viewModel =
                startedViewModel(
                    AgendaPreferences(
                        defaultViewModeKey = "MONTH",
                        persistViewMode = true,
                        lastViewModeKey = "WEEK",
                        defaultShowTodos = true,
                        persistShowTodos = true,
                        lastShowTodos = false,
                    ),
                )

            assertEquals(CalendarViewMode.WEEK, viewModel.viewMode.value)
            assertFalse(viewModel.showTodosOnCalendar.value)
        }

    @Test
    fun unknownStoredModeFallsBackToSingleDay() =
        agendaTest {
            val viewModel = startedViewModel(AgendaPreferences(defaultViewModeKey = "FORTNIGHT"))

            assertEquals(CalendarViewMode.SINGLE_DAY, viewModel.viewMode.value)
            assertTrue(viewModel.showTodosOnCalendar.value)
        }

    @Test
    fun coldStartRestoresDeviceHiddenCalendarsButNoAccountCalendars() =
        agendaTest {
            val account = uniqueConnectionId()
            AgendaVisibilityStore.save(account, setOf("calendar.private"))

            val viewModel = startedViewModel(deviceHidden = setOf(SENTINEL, "ek-holidays"))

            assertEquals(setOf(SENTINEL, "ek-holidays"), viewModel.hiddenCalendarIds.value)
        }

    // ── Persisting user choices ──────────────────────────────────────────────

    @Test
    fun changingViewModeIsRememberedWhenRememberLastIsOn() =
        agendaTest {
            val viewModel = startedViewModel(AgendaPreferences(persistViewMode = true))

            viewModel.setViewMode(CalendarViewMode.YEAR)
            runCurrent()

            assertEquals(CalendarViewMode.YEAR, viewModel.viewMode.value)
            eventually { AgendaPreferencesStore.load().lastViewModeKey == "YEAR" }
            val stored = AgendaPreferencesStore.load()
            assertEquals("SINGLE_DAY", stored.defaultViewModeKey)
            assertEquals("YEAR", stored.effectiveViewModeKey)
        }

    @Test
    fun togglingTodosUpdatesStateImmediatelyAndIsRememberedWhenRememberLastIsOn() =
        agendaTest {
            val viewModel = startedViewModel(AgendaPreferences(persistShowTodos = true, lastShowTodos = true))

            viewModel.toggleShowTodos()
            assertFalse(viewModel.showTodosOnCalendar.value)
            eventually { !AgendaPreferencesStore.load().lastShowTodos }

            viewModel.toggleShowTodos()
            assertTrue(viewModel.showTodosOnCalendar.value)
            eventually { AgendaPreferencesStore.load().lastShowTodos }
            assertTrue(AgendaPreferencesStore.load().defaultShowTodos)
        }

    @Test
    fun togglingCalendarVisibilityAddsThenRemovesAndPersistsDeviceCalendars() =
        agendaTest {
            val viewModel = startedViewModel()

            viewModel.toggleCalendarVisibility("ek-birthdays")
            assertEquals(setOf(SENTINEL, "ek-birthdays"), viewModel.hiddenCalendarIds.value)
            eventually { "ek-birthdays" in AgendaVisibilityStore.load(null) }

            viewModel.toggleCalendarVisibility("ek-birthdays")
            assertEquals(setOf(SENTINEL), viewModel.hiddenCalendarIds.value)
            eventually { "ek-birthdays" !in AgendaVisibilityStore.load(null) }
        }

    @Test
    fun withoutAConnectionAccountCalendarsAreHiddenOnlyInMemory() =
        agendaTest {
            val viewModel = startedViewModel()

            viewModel.toggleCalendarVisibility("calendar.family")
            viewModel.toggleCalendarVisibility("ek-marker")

            assertEquals(setOf(SENTINEL, "calendar.family", "ek-marker"), viewModel.hiddenCalendarIds.value)
            // Saves run in order on one mutex; once the second lands, the first has too.
            eventually { "ek-marker" in AgendaVisibilityStore.load(null) }
            assertFalse("calendar.family" in AgendaVisibilityStore.load(null))
            assertFalse("calendar.family" in AgendaVisibilityStore.load(uniqueConnectionId()))
        }

    // ── Navigation and headers ───────────────────────────────────────────────

    @Test
    fun selectingADateUpdatesSelectionHeaderAndWeekStrip() =
        agendaTest {
            val viewModel = startedViewModel()

            viewModel.selectDate(2026, 3, 30)
            runCurrent()

            assertEquals(2026, viewModel.selectedYear.value)
            assertEquals(3, viewModel.selectedMonth.value)
            assertEquals(30, viewModel.selectedDay.value)
            assertEquals("Monday, 30 March 2026", viewModel.selectedDateFormatted.value)
            assertEquals("Monday, 30 March 2026", viewModel.viewModeHeader.value)
            val strip = viewModel.weekDays.value
            assertEquals(listOf(27, 28, 29, 30, 31, 1, 2), strip.map { it.day })
            assertEquals(listOf("Fri", "Sat", "Sun", "Mon", "Tue", "Wed", "Thu"), strip.map { it.dayOfWeekShort })
            assertEquals(listOf(false, false, false, true, false, false, false), strip.map { it.isSelected })
            assertTrue(strip.none { it.hasItems })
            assertTrue(viewModel.agendaItems.value.isEmpty())
        }

    @Test
    fun dayNavigationMovesOneDayRegardlessOfMode() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 2, 28)
            viewModel.setViewMode(CalendarViewMode.MONTH)
            runCurrent()

            viewModel.goToNextDay()
            runCurrent()
            assertEquals(Triple(2026, 3, 1), viewModel.selection())

            viewModel.goToPreviousDay()
            viewModel.goToPreviousDay()
            runCurrent()
            assertEquals(Triple(2026, 2, 27), viewModel.selection())
        }

    @Test
    fun pagesAndHeadersFollowEachViewMode() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 3, 30)
            runCurrent()

            viewModel.setViewMode(CalendarViewMode.WEEK)
            runCurrent()
            assertEquals("30 March – 5 April 2026", viewModel.viewModeHeader.value)
            viewModel.goToNextPage()
            runCurrent()
            assertEquals(Triple(2026, 4, 6), viewModel.selection())
            assertEquals("6–12 April 2026", viewModel.viewModeHeader.value)

            viewModel.setViewMode(CalendarViewMode.MONTH)
            runCurrent()
            assertEquals("April 2026", viewModel.viewModeHeader.value)
            viewModel.goToNextPage()
            runCurrent()
            assertEquals(Triple(2026, 5, 6), viewModel.selection())
            assertEquals("May 2026", viewModel.viewModeHeader.value)

            viewModel.setViewMode(CalendarViewMode.YEAR)
            runCurrent()
            viewModel.goToPreviousPage()
            runCurrent()
            assertEquals(Triple(2025, 5, 6), viewModel.selection())
            assertEquals("2025", viewModel.viewModeHeader.value)

            // The list always opens at today; its pages are 30 days.
            viewModel.setViewMode(CalendarViewMode.AGENDA)
            runCurrent()
            assertEquals("Agenda", viewModel.viewModeHeader.value)
            val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
            assertEquals(Triple(today.year, today.month.number, today.day), viewModel.selection())
            viewModel.goToNextPage()
            runCurrent()
            val inAMonth = today.plus(30, DateTimeUnit.DAY)
            assertEquals(Triple(inAMonth.year, inAMonth.month.number, inAMonth.day), viewModel.selection())

            viewModel.setViewMode(CalendarViewMode.SINGLE_DAY)
            runCurrent()
            viewModel.goToPreviousPage()
            runCurrent()
            val dayBefore = inAMonth.minus(1, DateTimeUnit.DAY)
            assertEquals(Triple(dayBefore.year, dayBefore.month.number, dayBefore.day), viewModel.selection())
        }

    @Test
    fun weekHeaderSpanningNewYearNamesBothYears() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 12, 31)
            viewModel.setViewMode(CalendarViewMode.WEEK)
            runCurrent()

            assertEquals("28 December 2026 – 3 January 2027", viewModel.viewModeHeader.value)
        }

    @Test
    fun withoutARepositoryNothingIsLoadedOrRefreshed() =
        agendaTest {
            val viewModel = startedViewModel()

            viewModel.refresh()
            viewModel.refreshIfStale()
            viewModel.createEvent("calendar.family", "Dentist", "", 2026, 3, 30, 9, 0, 10, 0)
            viewModel.createTodo("todo.shopping", "Milk", "", 2026, 3, 30)
            viewModel.completeTodo("todo.shopping", "uid-1")
            runCurrent()

            assertFalse(viewModel.isLoading.value)
            // Nothing to load without a connection, so it doesn't keep showing as loading.
            assertEquals(AgendaSyncState.IDLE, viewModel.syncState.value)
            assertEquals(null, viewModel.error.value)
            assertEquals(null, viewModel.createError.value)
            assertTrue(viewModel.agendaListItems.value.isEmpty())
            assertTrue(viewModel.calendarEntityIds.value.isEmpty())
            assertTrue(viewModel.todoEntityIds.value.isEmpty())
            assertEquals(null, viewModel.lastSyncedAtFormatted.value)
        }

    // ── Device calendars ─────────────────────────────────────────────────────

    @Test
    fun deviceEventsShowWithoutAConnectionSortedByTime() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 12, 1)
            runCurrent()

            viewModel.setDeviceCalendars(listOf(DeviceCalendar("ek-home", "Home", "#FF3B30")))
            viewModel.setDeviceEvents(
                AgendaDay(2026, 11, 28),
                AgendaDay(2026, 12, 4),
                listOf(deviceEvent("lunch", 1, 12), deviceEvent("standup", 1, 9), deviceEvent("dentist", 3, 10)),
            )

            assertEquals(listOf("standup", "lunch"), viewModel.agendaItems.value.map { it.id })
            assertEquals(listOf("standup", "lunch", "dentist"), viewModel.agendaListItems.value.map { it.id })
            assertEquals(
                "Home",
                viewModel.deviceCalendars.value
                    .single()
                    .title,
            )
            assertTrue(
                viewModel.weekDays.value
                    .first { it.day == 3 }
                    .hasItems,
            )
        }

    @Test
    fun hidingADeviceCalendarHidesItsEvents() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 12, 1)
            runCurrent()
            viewModel.setDeviceEvents(
                AgendaDay(2026, 11, 28),
                AgendaDay(2026, 12, 4),
                listOf(deviceEvent("standup", 1, 9), deviceEvent("gym", 1, 18, calendar = "ek-sport")),
            )

            viewModel.toggleCalendarVisibility("ek-sport")
            assertEquals(listOf("standup"), viewModel.agendaItems.value.map { it.id })
            viewModel.toggleCalendarVisibility("ek-sport")
            assertEquals(listOf("standup", "gym"), viewModel.agendaItems.value.map { it.id })
        }

    @Test
    fun aNewDeviceWindowReplacesOnlyItsOwnDays() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 12, 1)
            runCurrent()
            viewModel.setDeviceEvents(
                AgendaDay(2026, 11, 28),
                AgendaDay(2026, 12, 4),
                listOf(deviceEvent("deleted-elsewhere", 1, 9), deviceEvent("dentist", 3, 10)),
            )

            // A later read of just the 1st no longer has that event.
            viewModel.setDeviceEvents(AgendaDay(2026, 12, 1), AgendaDay(2026, 12, 1), emptyList())

            assertEquals(listOf("dentist"), viewModel.agendaListItems.value.map { it.id })
        }

    @Test
    fun losingDeviceAccessClearsDeviceEvents() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 12, 1)
            runCurrent()
            viewModel.setDeviceCalendars(listOf(DeviceCalendar("ek-home", "Home", "#FF3B30")))
            val firstOfDecember = AgendaDay(2026, 12, 1)
            viewModel.setDeviceEvents(firstOfDecember, firstOfDecember, listOf(deviceEvent("standup", 1, 9)))

            viewModel.clearDeviceCalendars()

            assertTrue(viewModel.agendaItems.value.isEmpty())
            assertTrue(viewModel.deviceCalendars.value.isEmpty())
        }

    @Test
    fun theDeviceWindowFollowsTheViewAndDate() =
        agendaTest {
            val viewModel = startedViewModel()
            viewModel.selectDate(2026, 12, 1)
            runCurrent()
            assertEquals(
                DeviceEventWindow(AgendaDay(2026, 11, 28), AgendaDay(2026, 12, 4)),
                viewModel.deviceEventWindow.value,
            )

            viewModel.setViewMode(CalendarViewMode.MONTH)
            runCurrent()
            assertEquals(
                DeviceEventWindow(AgendaDay(2026, 12, 1), AgendaDay(2026, 12, 31)),
                viewModel.deviceEventWindow.value,
            )

            viewModel.goToNextPage()
            runCurrent()
            assertEquals(AgendaDay(2027, 1, 1), viewModel.deviceEventWindow.value?.start)

            // Week: a Sunday's grid runs into the next week, so its days are loaded too.
            viewModel.setViewMode(CalendarViewMode.WEEK)
            viewModel.selectDate(2026, 12, 6)
            runCurrent()
            assertEquals(
                DeviceEventWindow(AgendaDay(2026, 11, 30), AgendaDay(2026, 12, 12)),
                viewModel.deviceEventWindow.value,
            )
        }

    private fun deviceEvent(
        id: String,
        day: Int,
        hour: Int,
        calendar: String = "ek-home",
    ) = AgendaItem.Event(
        id = id,
        title = id,
        description = "",
        year = 2026,
        month = 12,
        day = day,
        startHour = hour,
        startMinute = 0,
        endHour = hour + 1,
        endMinute = 0,
        colorHex = "#FF3B30",
        entityId = calendar,
    )

    // ── Fixture ──────────────────────────────────────────────────────────────

    private val viewModels = mutableListOf<AgendaViewModel>()

    /** [runTest] that lets every ViewModel the test created finish its store IO before tearDown resets Main. */
    private fun agendaTest(body: suspend TestScope.() -> Unit) =
        runTest {
            try {
                body()
            } finally {
                viewModels.forEach { it.awaitIdle() }
                viewModels.clear()
            }
        }

    /**
     * Seeds the stores, creates the ViewModel and waits for its asynchronous init to finish.
     * Loading the visibility set is the last observable step of init on the repository-less
     * path, so [SENTINEL] (a device-scoped id) appearing in [AgendaViewModel.hiddenCalendarIds]
     * marks that preferences have been applied too.
     */
    private suspend fun TestScope.startedViewModel(
        preferences: AgendaPreferences = AgendaPreferences(),
        deviceHidden: Set<String> = setOf(SENTINEL),
    ): AgendaViewModel {
        require(SENTINEL in deviceHidden)
        AgendaPreferencesStore.save(preferences)
        AgendaVisibilityStore.save(null, deviceHidden)
        val viewModel = AgendaViewModel(repository = null).also(viewModels::add)
        viewModel.hiddenCalendarIds.awaitValue { it == deviceHidden }
        runCurrent()
        return viewModel
    }

    private fun AgendaViewModel.selection() = Triple(selectedYear.value, selectedMonth.value, selectedDay.value)

    private fun String.titleCase() = lowercase().replaceFirstChar { it.uppercaseChar() }

    private companion object {
        const val SENTINEL = "ek-init-sentinel"
    }
}
