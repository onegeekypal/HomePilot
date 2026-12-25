package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CalendarViewModeTest {
    // 2026-03-30 is a Monday.
    private val monday = LocalDate(2026, 3, 30)
    private val unusedAgendaWindow = LocalDate(2000, 1, 1) to LocalDate(2000, 1, 2)

    private fun window(
        centre: LocalDate,
        mode: CalendarViewMode,
    ) = calendarFetchWindow(centre, mode, unusedAgendaWindow)

    @Test
    fun modeNamesAreStableBecauseTheyArePersistedAsPreferenceKeys() {
        assertEquals(
            listOf("SINGLE_DAY", "WEEK", "MONTH", "YEAR", "AGENDA"),
            CalendarViewMode.entries.map { it.name },
        )
    }

    @Test
    fun singleDayFetchesThreeDaysEitherSideAcrossMonthBoundaries() {
        assertEquals(LocalDate(2026, 3, 27) to LocalDate(2026, 4, 2), window(monday, CalendarViewMode.SINGLE_DAY))
        assertEquals(
            LocalDate(2026, 12, 29) to LocalDate(2027, 1, 4),
            window(LocalDate(2027, 1, 1), CalendarViewMode.SINGLE_DAY),
        )
    }

    @Test
    fun weekCoversItsMondayAndTheSevenDaysFromTheSelectedDay() {
        // The day strip shows Monday–Sunday; the grid shows up to 7 days from the selection.
        for (offset in 0..6) {
            val day = monday.plus(offset, DateTimeUnit.DAY)
            val (start, end) = window(day, CalendarViewMode.WEEK)
            assertEquals(monday, start, "for $day")
            assertEquals(day.plus(6, DateTimeUnit.DAY), end, "for $day")
        }
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
    }

    @Test
    fun weekSpanningNewYearKeepsBothYears() {
        // 2026-12-31 is a Thursday.
        assertEquals(
            LocalDate(2026, 12, 28) to LocalDate(2027, 1, 6),
            window(LocalDate(2026, 12, 31), CalendarViewMode.WEEK),
        )
    }

    @Test
    fun monthCoversFirstToLastDayIncludingLeapFebruary() {
        val cases =
            listOf(
                LocalDate(2026, 2, 14) to (LocalDate(2026, 2, 1) to LocalDate(2026, 2, 28)),
                LocalDate(2028, 2, 29) to (LocalDate(2028, 2, 1) to LocalDate(2028, 2, 29)),
                LocalDate(2026, 12, 1) to (LocalDate(2026, 12, 1) to LocalDate(2026, 12, 31)),
                LocalDate(2026, 1, 31) to (LocalDate(2026, 1, 1) to LocalDate(2026, 1, 31)),
            )
        for ((centre, expected) in cases) {
            assertEquals(expected, window(centre, CalendarViewMode.MONTH), "for $centre")
        }
    }

    @Test
    fun yearCoversTheWholeCalendarYear() {
        assertEquals(
            LocalDate(2028, 1, 1) to LocalDate(2028, 12, 31),
            window(LocalDate(2028, 7, 4), CalendarViewMode.YEAR),
        )
    }

    @Test
    fun agendaUsesTheCallersDynamicWindow() {
        val dynamic = LocalDate(2026, 1, 1) to LocalDate(2026, 9, 1)
        assertEquals(dynamic, calendarFetchWindow(monday, CalendarViewMode.AGENDA, dynamic))
    }

    @Test
    fun initialAgendaWindowIsThirtyDaysBackAndNinetyForward() {
        val (start, end) = agendaWindowAround(monday)
        assertEquals(LocalDate(2026, 2, 28), start)
        assertEquals(LocalDate(2026, 6, 28), end)
        assertEquals(30, start.daysUntil(monday))
        assertEquals(90, monday.daysUntil(end))
    }

    @Test
    fun everyFixedWindowContainsItsCentreAndStartsBeforeItEnds() {
        var day = LocalDate(2026, 1, 1)
        val last = LocalDate(2028, 12, 31)
        val modes = CalendarViewMode.entries - CalendarViewMode.AGENDA
        while (day <= last) {
            for (mode in modes) {
                val (start, end) = window(day, mode)
                assertTrue(start <= day && day <= end, "$mode window $start..$end must contain $day")
            }
            day = day.plus(1, DateTimeUnit.DAY)
        }
    }

    @Test
    fun adjacentWeekWindowAddsOneWeekOnEachSide() {
        // Wednesday 2026-04-01 belongs to the week 2026-03-30..2026-04-05.
        val (start, end) = adjacentWeekWindow(LocalDate(2026, 4, 1))
        assertEquals(LocalDate(2026, 3, 23), start)
        assertEquals(LocalDate(2026, 4, 12), end)
        assertEquals(DayOfWeek.MONDAY, start.dayOfWeek)
        assertEquals(20, start.daysUntil(end))
    }

    @Test
    fun pageStepMovesByOnePageOfEachMode() {
        val start = LocalDate(2026, 1, 31)
        assertEquals(LocalDate(2026, 2, 1), pageStep(start, CalendarViewMode.SINGLE_DAY, forward = true))
        assertEquals(LocalDate(2026, 1, 30), pageStep(start, CalendarViewMode.SINGLE_DAY, forward = false))
        assertEquals(LocalDate(2026, 2, 7), pageStep(start, CalendarViewMode.WEEK, forward = true))
        assertEquals(LocalDate(2026, 1, 24), pageStep(start, CalendarViewMode.WEEK, forward = false))
        // Month steps clamp to the last day of a shorter month.
        assertEquals(LocalDate(2026, 2, 28), pageStep(start, CalendarViewMode.MONTH, forward = true))
        assertEquals(LocalDate(2025, 12, 31), pageStep(start, CalendarViewMode.MONTH, forward = false))
        assertEquals(LocalDate(2029, 2, 28), pageStep(LocalDate(2028, 2, 29), CalendarViewMode.YEAR, forward = true))
        assertEquals(LocalDate(2025, 1, 31), pageStep(start, CalendarViewMode.YEAR, forward = false))
        assertEquals(LocalDate(2026, 3, 2), pageStep(start, CalendarViewMode.AGENDA, forward = true))
        assertEquals(LocalDate(2026, 1, 1), pageStep(start, CalendarViewMode.AGENDA, forward = false))
    }
}
