package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgendaWindowMergeTest {
    private val windowStart = LocalDate(2026, 12, 7)
    private val windowEnd = LocalDate(2026, 12, 13)
    private val centre = LocalDate(2026, 12, 10)

    private fun event(
        id: String,
        day: Int,
        entity: String = "calendar.home",
        month: Int = 12,
        year: Int = 2026,
    ) = AgendaItem.Event(
        id = id,
        title = id,
        description = "",
        year = year,
        month = month,
        day = day,
        startHour = 9,
        startMinute = 0,
        endHour = 10,
        endMinute = 0,
        entityId = entity,
    )

    private fun todo(
        id: String,
        entity: String = "todo.shopping",
    ) = AgendaItem.Todo(id = id, title = id, description = "", year = 2026, month = 12, day = 10, entityId = entity)

    private fun merge(
        existing: List<AgendaItem>,
        fetched: List<AgendaItem>,
        calendars: Set<String> = setOf("calendar.home"),
        todos: Set<String> = emptySet(),
    ) = mergeFetchedWindow(existing, fetched, windowStart, windowEnd, calendars, todos, centre).map { it.id }.toSet()

    @Test
    fun fetchedWindowReplacesThatCalendarsEventsInsideTheWindow() {
        val result = merge(existing = listOf(event("deleted", 9)), fetched = listOf(event("new", 9)))
        assertEquals(setOf("new"), result)
    }

    @Test
    fun eventsOutsideTheWindowStaySoNeighbouringDaysDoNotBlink() {
        val result = merge(existing = listOf(event("last-week", 2), event("next-week", 15)), fetched = emptyList())
        assertEquals(setOf("last-week", "next-week"), result)
    }

    @Test
    fun calendarsWhoseRequestFailedKeepTheirEvents() {
        val result =
            merge(
                existing = listOf(event("work-meeting", 9, entity = "calendar.work")),
                fetched = listOf(event("home", 9)),
                calendars = setOf("calendar.home"),
            )
        assertEquals(setOf("work-meeting", "home"), result)
    }

    @Test
    fun refreshedTodoListsAreReplacedWholeOthersKept() {
        val result =
            merge(
                existing = listOf(todo("done-elsewhere"), todo("chores", entity = "todo.chores")),
                fetched = listOf(todo("milk")),
                todos = setOf("todo.shopping"),
            )
        assertEquals(setOf("chores", "milk"), result)
    }

    @Test
    fun fetchedItemWinsWhenIdsCollide() {
        val stale = event("same", 2).copy(title = "old title")
        val fresh = event("same", 2).copy(title = "new title")
        val result =
            mergeFetchedWindow(listOf(stale), listOf(fresh), windowStart, windowEnd, emptySet(), emptySet(), centre)
        assertEquals(listOf("new title"), result.map { it.title })
    }

    @Test
    fun repeatingEventKeepsItsOccurrencesOutsideTheWindow() {
        // Every occurrence shares one id; fetching this week must not delete last week's.
        val lastWeek = event("weekly", 2)
        val thisWeek = event("weekly", 9)
        val result =
            mergeFetchedWindow(
                listOf(lastWeek),
                listOf(thisWeek),
                windowStart,
                windowEnd,
                setOf("calendar.home"),
                emptySet(),
                centre,
            )
        assertEquals(listOf(2, 9), result.map { (it as AgendaItem.Event).day }.sorted())
    }

    @Test
    fun calendarsAndListsRemovedInHomeAssistantLoseTheirItems() {
        val items = listOf(event("meeting", 9, entity = "calendar.work"), event("dinner", 9), todo("milk"))
        val result = withoutRemovedEntities(items, listOf("calendar.home", "todo.shopping")).map { it.id }
        assertEquals(listOf("dinner", "milk"), result)
    }

    @Test
    fun eventsFarFromTheCentreAreDropped() {
        val result =
            merge(
                existing =
                    listOf(
                        event("long-ago", 1, month = 1, year = 2024),
                        event("soon", 1, month = 1, year = 2027),
                    ),
                fetched = emptyList(),
            )
        assertEquals(setOf("soon"), result)
    }

    @Test
    fun windowEdgesAreInsideTheWindow() {
        val result =
            merge(
                existing = listOf(event("first-day", 7), event("last-day", 13), event("day-after", 14)),
                fetched = emptyList(),
            )
        assertEquals(setOf("day-after"), result)
    }

    @Test
    fun eventsWithImpossibleDatesAreDropped() {
        val result =
            merge(existing = listOf(event("broken", 31, month = 2)), fetched = emptyList(), calendars = emptySet())
        assertEquals(emptySet(), result)
    }

    @Test
    fun aFetchForOtherCalendarsLeavesThisCalendarAlone() {
        val result =
            merge(
                existing = listOf(event("home-meeting", 9)),
                fetched = listOf(event("work-meeting", 9, entity = "calendar.work")),
                calendars = setOf("calendar.work"),
            )
        assertEquals(setOf("home-meeting", "work-meeting"), result)
    }

    @Test
    fun loadedRangesCoverOnlyWindowsInsideThem() {
        val ranges = listOf(LocalDate(2026, 12, 1)..LocalDate(2026, 12, 31))
        assertTrue(isWindowLoaded(ranges, LocalDate(2026, 12, 7), LocalDate(2026, 12, 13)))
        assertFalse(isWindowLoaded(ranges, LocalDate(2026, 11, 30), LocalDate(2026, 12, 6)))
        assertFalse(isWindowLoaded(emptyList(), centre, centre))
    }

    @Test
    fun aWindowSpanningTwoLoadedRangesIsNotLoaded() {
        // Ranges aren't joined, so a window straddling two of them is fetched again.
        val ranges =
            listOf(
                LocalDate(2026, 11, 1)..LocalDate(2026, 11, 30),
                LocalDate(2026, 12, 1)..LocalDate(2026, 12, 31),
            )
        assertFalse(isWindowLoaded(ranges, LocalDate(2026, 11, 28), LocalDate(2026, 12, 4)))
    }

    // ── Staleness ────────────────────────────────────────────────────────────

    @Test
    fun neverFetchedIsStale() {
        assertTrue(isAgendaDataStale(nowMs = 5_000, lastFetchedAtMs = 0))
    }

    @Test
    fun dataYoungerThanTheThresholdIsFresh() {
        val fetchedAt = 1_000_000L
        assertFalse(isAgendaDataStale(nowMs = fetchedAt, lastFetchedAtMs = fetchedAt))
        assertFalse(isAgendaDataStale(nowMs = fetchedAt + AGENDA_STALE_AFTER_MS - 1, lastFetchedAtMs = fetchedAt))
    }

    @Test
    fun dataAtOrPastTheThresholdIsStale() {
        val fetchedAt = 1_000_000L
        assertTrue(isAgendaDataStale(nowMs = fetchedAt + AGENDA_STALE_AFTER_MS, lastFetchedAtMs = fetchedAt))
        assertTrue(isAgendaDataStale(nowMs = fetchedAt + 60 * 60_000L, lastFetchedAtMs = fetchedAt))
    }

    @Test
    fun refreshWaitsForTheFirstEntitySnapshot() {
        // Cold start: never fetched, but no calendars are known yet.
        assertFalse(
            shouldRefreshIfStale(hasEntitySnapshot = false, fetchRunning = false, nowMs = 5_000, lastFetchedAtMs = 0),
        )
        assertTrue(
            shouldRefreshIfStale(hasEntitySnapshot = true, fetchRunning = false, nowMs = 5_000, lastFetchedAtMs = 0),
        )
    }

    @Test
    fun aRunningFetchIsLeftToFinish() {
        assertFalse(
            shouldRefreshIfStale(hasEntitySnapshot = true, fetchRunning = true, nowMs = 5_000, lastFetchedAtMs = 0),
        )
    }

    @Test
    fun freshDataNeedsNoRefreshAndStaleDataDoes() {
        val fetchedAt = 1_000_000L
        val fresh = fetchedAt + AGENDA_STALE_AFTER_MS - 1
        val stale = fetchedAt + AGENDA_STALE_AFTER_MS
        assertFalse(
            shouldRefreshIfStale(
                hasEntitySnapshot = true,
                fetchRunning = false,
                nowMs = fresh,
                lastFetchedAtMs = fetchedAt,
            ),
        )
        assertTrue(
            shouldRefreshIfStale(
                hasEntitySnapshot = true,
                fetchRunning = false,
                nowMs = stale,
                lastFetchedAtMs = fetchedAt,
            ),
        )
    }

    @Test
    fun aCustomThresholdIsHonoured() {
        assertTrue(isAgendaDataStale(nowMs = 1_500, lastFetchedAtMs = 1_000, staleAfterMs = 500))
        assertFalse(isAgendaDataStale(nowMs = 1_499, lastFetchedAtMs = 1_000, staleAfterMs = 500))
    }
}
