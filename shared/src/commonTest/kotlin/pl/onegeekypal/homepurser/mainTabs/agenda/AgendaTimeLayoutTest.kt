package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlin.test.Test
import kotlin.test.assertEquals

class AgendaTimeLayoutTest {
    private fun event(
        id: String,
        start: String,
        end: String,
    ): AgendaItem.Event {
        val (sh, sm) = start.split(":").map { it.toInt() }
        val (eh, em) = end.split(":").map { it.toInt() }
        return AgendaItem.Event(
            id = id,
            title = id,
            description = "",
            year = 2026,
            month = 12,
            day = 1,
            startHour = sh,
            startMinute = sm,
            endHour = eh,
            endMinute = em,
        )
    }

    private fun todo(
        id: String,
        hour: Int,
    ) = AgendaItem.Todo(id = id, title = id, description = "", year = 2026, month = 12, day = 1, dueHour = hour)

    // ── Durations ────────────────────────────────────────────────────────────

    @Test
    fun eventsUseTheirRealTimes() {
        val meeting = event("m", "09:30", "11:00")
        assertEquals(570, meeting.startMinutes)
        assertEquals(660, meeting.endMinutes)
    }

    @Test
    fun zeroLengthEventsLastFifteenMinutesAndTodosTwenty() {
        assertEquals(615, event("e", "10:00", "10:00").endMinutes)
        assertEquals(15 * 60 + 20, todo("t", 15).endMinutes)
    }

    // ── Overlaps ─────────────────────────────────────────────────────────────

    @Test
    fun separateEventsAreFullWidth() {
        val slots = AgendaOverlapLayout.slots(listOf(event("a", "09:00", "10:00"), event("b", "11:00", "12:00")), 30)
        assertEquals(AgendaOverlapSlot(0, 0, 1), slots["a"])
        assertEquals(AgendaOverlapSlot(0, 0, 1), slots["b"])
    }

    @Test
    fun anEventStartingWellInsideALongerOneNestsInsideIt() {
        val items = listOf(event("day", "09:00", "17:00"), event("call", "11:00", "11:30"))
        val slots = AgendaOverlapLayout.slots(items, 30)
        assertEquals(AgendaOverlapSlot(0, 0, 1), slots["day"])
        assertEquals(AgendaOverlapSlot(1, 0, 1), slots["call"])
    }

    @Test
    fun eventsStartingTogetherShareTheWidthLongestFirst() {
        val items = listOf(event("short", "09:00", "09:30"), event("long", "09:10", "11:00"))
        val slots = AgendaOverlapLayout.slots(items, 30)
        assertEquals(AgendaOverlapSlot(0, 0, 2), slots["short"])
        assertEquals(AgendaOverlapSlot(0, 1, 2), slots["long"])

        val tiedItems = listOf(event("short", "09:00", "09:30"), event("long", "09:00", "11:00"))
        val tied = AgendaOverlapLayout.slots(tiedItems, 30)
        assertEquals(0, tied["long"]?.index)
    }

    @Test
    fun touchingEventsDontOverlap() {
        val slots = AgendaOverlapLayout.slots(listOf(event("a", "09:00", "10:00"), event("b", "10:00", "11:00")), 30)
        assertEquals(0, slots["b"]?.depth)
    }

    @Test
    fun theMinimumDrawnLengthCountsAsOverlap() {
        // A 15-minute event drawn 45 minutes tall covers the one starting 30 minutes later.
        val items = listOf(event("a", "09:00", "09:15"), event("b", "09:30", "10:00"))
        assertEquals(0, AgendaOverlapLayout.slots(items, 10)["b"]?.depth)
        assertEquals(1, AgendaOverlapLayout.slots(items, 10, minimumMinutes = 45)["b"]?.depth)
    }

    @Test
    fun nestingGoesDeeperForEachStillRunningGroup() {
        val slots =
            AgendaOverlapLayout.slots(
                listOf(event("a", "08:00", "18:00"), event("b", "10:00", "14:00"), event("c", "12:00", "13:00")),
                30,
            )
        assertEquals(listOf(0, 1, 2), listOf("a", "b", "c").map { slots[it]?.depth })
    }

    // ── Frames ───────────────────────────────────────────────────────────────

    @Test
    fun framesIndentPerDepthAndSplitSharedWidth() {
        assertEquals(AgendaOverlapFrame(0.0, 100.0), AgendaOverlapLayout.frame(AgendaOverlapSlot(0, 0, 1), 100.0, 10.0))
        assertEquals(AgendaOverlapFrame(20.0, 80.0), AgendaOverlapLayout.frame(AgendaOverlapSlot(2, 0, 1), 100.0, 10.0))
        assertEquals(AgendaOverlapFrame(50.0, 48.0), AgendaOverlapLayout.frame(AgendaOverlapSlot(0, 1, 2), 100.0, 10.0))
        // Indentation stops at maxDepth.
        assertEquals(40.0, AgendaOverlapLayout.frame(AgendaOverlapSlot(9, 0, 1), 100.0, 10.0, maxDepth = 4).x)
    }

    @Test
    fun thresholdIsTheTitleHeightInMinutesRoundedUp() {
        assertEquals(20, AgendaOverlapLayout.threshold(hourHeight = 60.0, titleHeight = 20.0))
        assertEquals(11, AgendaOverlapLayout.threshold(hourHeight = 110.0, titleHeight = 20.0))
    }
}
