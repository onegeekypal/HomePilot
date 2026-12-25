package pl.onegeekypal.homepurser.android

import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDateRange
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDateRangeKind
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaDay
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class AgendaAndroidLogicTest {
    // English skeletons as the platform would resolve them, so the test needs no device.
    private val patterns =
        mapOf(
            "EEEdMMM" to "EEE d MMM",
            "d" to "d",
            "dMMM" to "d MMM",
            "MMMy" to "MMM yyyy",
            "y" to "yyyy",
        )

    private fun label(range: AgendaDateRange) = agendaDateLabel(range, Locale.UK) { patterns.getValue(it) }

    private val first = AgendaDay(2026, 12, 1)

    @Test
    fun labelsFollowTheSharedRange() {
        assertEquals("Tue 1 Dec", label(AgendaDateRange(AgendaDateRangeKind.DAY, first, first)))
        assertEquals("1 – 3 Dec", label(AgendaDateRange(AgendaDateRangeKind.DAYS, first, AgendaDay(2026, 12, 3))))
        assertEquals(
            "28 Dec – 3 Jan",
            label(AgendaDateRange(AgendaDateRangeKind.DAYS, AgendaDay(2026, 12, 28), AgendaDay(2027, 1, 3))),
        )
        assertEquals("Dec 2026", label(AgendaDateRange(AgendaDateRangeKind.MONTH, first, AgendaDay(2026, 12, 31))))
        assertEquals("2026", label(AgendaDateRange(AgendaDateRangeKind.YEAR, first, AgendaDay(2026, 12, 31))))
        assertEquals("Upcoming", label(AgendaDateRange(AgendaDateRangeKind.UPCOMING, first, first)))
    }

    @Test
    fun calendarEntityIdsReadAsNames() {
        assertEquals("Family Calendar", calendarDisplayName("calendar.family_calendar"))
        assertEquals("Shopping", calendarDisplayName("todo.shopping"))
    }

    // ── Device events ────────────────────────────────────────────────────────

    private val warsaw = ZoneId.of("Europe/Warsaw")

    private fun millis(
        day: Int,
        hour: Int,
        minute: Int = 0,
        zone: ZoneId = warsaw,
    ) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private fun split(
        begin: Long,
        end: Long,
        allDay: Boolean = false,
    ) = DeviceCalendarReader.splitByDay("e", "Event", "", begin, end, allDay, "android-calendar-1", "#FF0000", warsaw)

    @Test
    fun aTimedEventKeepsItsLocalTimesAndCalendar() {
        val event = split(millis(1, 9, 30), millis(1, 11)).single()
        assertEquals(Triple(2026, 12, 1), Triple(event.year, event.month, event.day))
        assertEquals(listOf(9, 30, 11, 0), listOf(event.startHour, event.startMinute, event.endHour, event.endMinute))
        assertEquals("android-calendar-1", event.entityId)
        assertEquals("#FF0000", event.colorHex)
    }

    @Test
    fun aMultiDayEventAppearsOnEachDay() {
        val days = split(millis(1, 22), millis(3, 2))
        assertEquals(listOf(1, 2, 3), days.map { it.day })
        val secondDayId = "e-${LocalDate.of(2026, 12, 2).toEpochDay()}"
        assertEquals(listOf("e", secondDayId), days.take(2).map { it.id })
        assertEquals(22, days[0].startHour)
        assertEquals(0, days[1].startHour)
        assertEquals(23, days[1].endHour)
        assertEquals(2, days[2].endHour)
    }

    @Test
    fun anEventEndingAtMidnightStaysOnItsDay() {
        assertEquals(listOf(1), split(millis(1, 20), millis(2, 0)).map { it.day })
    }

    @Test
    fun allDayEventsUseTheirUtcDates() {
        val day = split(millis(5, 0, zone = ZoneOffset.UTC), millis(6, 0, zone = ZoneOffset.UTC), allDay = true)
        assertEquals(listOf(5), day.map { it.day })
        assertEquals(true, day.single().isAllDay)
    }
}
