package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgendaDatesTest {
    private val day = AgendaDay(2026, 12, 1)

    @Test
    fun shiftingCrossesMonthsAndYears() {
        assertEquals(AgendaDay(2027, 1, 2), AgendaDates.shifted(AgendaDay(2026, 12, 31), 2))
        assertEquals(AgendaDay(2026, 2, 28), AgendaDates.shifted(AgendaDay(2026, 3, 1), -1))
        assertEquals(AgendaDay(2028, 2, 29), AgendaDates.shifted(AgendaDay(2028, 2, 28), 1))
    }

    @Test
    fun shiftingMonthsCrossesYearsBothWays() {
        assertEquals(AgendaDay(2027, 1, 1), AgendaDates.shiftedMonth(2026, 12, 1))
        assertEquals(AgendaDay(2025, 12, 1), AgendaDates.shiftedMonth(2026, 1, -1))
        assertEquals(AgendaDay(2024, 11, 1), AgendaDates.shiftedMonth(2026, 1, -14))
    }

    @Test
    fun todayIsToday() {
        val today = AgendaDates.today()
        assertTrue(AgendaDates.isToday(today))
        assertFalse(AgendaDates.isBeforeToday(today))
        assertTrue(AgendaDates.isBeforeToday(AgendaDates.shifted(today, -1)))
    }

    @Test
    fun dayKeysSortChronologically() {
        assertEquals(20261201, day.key)
        assertTrue(AgendaDay(2026, 11, 30) < day)
    }

    @Test
    fun headerRangeForEachView() {
        assertEquals(
            AgendaDateRange(AgendaDateRangeKind.DAY, day, day),
            AgendaDates.headerRange(CalendarViewMode.SINGLE_DAY, day, 3),
        )
        assertEquals(
            AgendaDateRange(AgendaDateRangeKind.MONTH, AgendaDay(2026, 12, 1), AgendaDay(2026, 12, 31)),
            AgendaDates.headerRange(CalendarViewMode.MONTH, AgendaDay(2026, 12, 17), 3),
        )
        assertEquals(
            AgendaDateRange(AgendaDateRangeKind.YEAR, AgendaDay(2026, 1, 1), AgendaDay(2026, 12, 31)),
            AgendaDates.headerRange(CalendarViewMode.YEAR, day, 3),
        )
        assertEquals(AgendaDateRangeKind.UPCOMING, AgendaDates.headerRange(CalendarViewMode.AGENDA, day, 3).kind)
    }

    @Test
    fun weekRangeIsTheRollingWindowFromTheSelectedDay() {
        val phone = AgendaDates.headerRange(CalendarViewMode.WEEK, day, 3)
        assertEquals(AgendaDateRange(AgendaDateRangeKind.DAYS, day, AgendaDay(2026, 12, 3)), phone)
        assertTrue(phone.isWithinOneMonth)

        val tablet = AgendaDates.headerRange(CalendarViewMode.WEEK, AgendaDay(2026, 12, 28), 7)
        assertEquals(AgendaDay(2027, 1, 3), tablet.end)
        assertFalse(tablet.isWithinOneMonth)
    }

    @Test
    fun februaryMonthRangeEndsOnItsLastDay() {
        val leapFebruary = AgendaDates.headerRange(CalendarViewMode.MONTH, AgendaDay(2028, 2, 10), 3)
        assertEquals(AgendaDay(2028, 2, 29), leapFebruary.end)
    }
}
