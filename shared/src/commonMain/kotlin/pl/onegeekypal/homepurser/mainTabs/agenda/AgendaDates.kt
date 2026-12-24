package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** A calendar day as plain numbers, so Swift and Compose can use it without kotlinx-datetime. */
data class AgendaDay(
    val year: Int,
    val month: Int,
    val day: Int,
) : Comparable<AgendaDay> {
    /** Sortable key: 2026-12-01 → 20261201. */
    val key: Int get() = year * 10000 + month * 100 + day

    override fun compareTo(other: AgendaDay): Int = key.compareTo(other.key)

    internal fun toLocalDate(): LocalDate = LocalDate(year, month, day)

    companion object {
        internal fun of(date: LocalDate) = AgendaDay(date.year, date.month.number, date.day)
    }
}

/** What the agenda's short header label covers; each platform formats it in its locale. */
enum class AgendaDateRangeKind {
    /** One day: "Tue 1 Dec". */
    DAY,

    /** A run of days (the rolling week window): "1 – 3 Dec", "28 Nov – 4 Dec". */
    DAYS,

    /** A month: "Dec 2026". */
    MONTH,

    /** A year: "2026". */
    YEAR,

    /** The scrolling list: "Upcoming". */
    UPCOMING,
}

data class AgendaDateRange(
    val kind: AgendaDateRangeKind,
    val start: AgendaDay,
    val end: AgendaDay,
) {
    /** For [AgendaDateRangeKind.DAYS]: both ends in one month, so the month is named once. */
    val isWithinOneMonth: Boolean get() = start.year == end.year && start.month == end.month
}

/** Date arithmetic and header ranges shared by the iOS and Android agenda screens. */
object AgendaDates {
    fun today(): AgendaDay = AgendaDay.of(todayDate())

    fun isToday(day: AgendaDay): Boolean = day == today()

    fun isBeforeToday(day: AgendaDay): Boolean = day < today()

    /** The day [days] away (negative for earlier). */
    fun shifted(
        day: AgendaDay,
        days: Int,
    ): AgendaDay = AgendaDay.of(day.toLocalDate().plus(days, DateTimeUnit.DAY))

    /** The first of the month [by] months away from [year]-[month]. */
    fun shiftedMonth(
        year: Int,
        month: Int,
        by: Int,
    ): AgendaDay {
        val index = year * 12 + (month - 1) + by
        return AgendaDay(index.floorDiv(12), index.mod(12) + 1, 1)
    }

    /**
     * The dates the header label covers in [mode] around [selected]. The week grid is a
     * rolling window of [visibleDays] starting at the selected day (3 on phones, 7 on
     * tablets), so the range describes that window rather than the ISO week.
     */
    fun headerRange(
        mode: CalendarViewMode,
        selected: AgendaDay,
        visibleDays: Int,
    ): AgendaDateRange =
        when (mode) {
            CalendarViewMode.SINGLE_DAY -> {
                AgendaDateRange(AgendaDateRangeKind.DAY, selected, selected)
            }

            CalendarViewMode.WEEK -> {
                AgendaDateRange(AgendaDateRangeKind.DAYS, selected, shifted(selected, maxOf(visibleDays, 1) - 1))
            }

            CalendarViewMode.MONTH -> {
                val first = AgendaDay(selected.year, selected.month, 1)
                val last = shifted(shiftedMonth(selected.year, selected.month, 1), -1)
                AgendaDateRange(AgendaDateRangeKind.MONTH, first, last)
            }

            CalendarViewMode.YEAR -> {
                val first = AgendaDay(selected.year, 1, 1)
                AgendaDateRange(AgendaDateRangeKind.YEAR, first, AgendaDay(selected.year, 12, 31))
            }

            CalendarViewMode.AGENDA -> {
                AgendaDateRange(AgendaDateRangeKind.UPCOMING, selected, selected)
            }
        }

    private fun todayDate(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())
}
