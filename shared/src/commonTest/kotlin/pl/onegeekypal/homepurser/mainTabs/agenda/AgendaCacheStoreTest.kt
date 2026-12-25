package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import pl.onegeekypal.homepurser.store.FastTextFileStore
import pl.onegeekypal.homepurser.store.cache
import pl.onegeekypal.homepurser.store.files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgendaCacheStoreTest {
    @BeforeTest
    fun setUp() {
        AgendaTestStorage.install()
    }

    @AfterTest
    fun tearDown() {
        AgendaTestStorage.restore()
    }

    @Test
    fun savedWindowRoundTripsWithItsItems() =
        runTest {
            val id = uniqueConnectionId()
            val saved = window(id, anchor = "2026-03-30", items = listOf(event.toCachedAgendaItem()))
            AgendaCacheStore.saveWindow(saved)

            assertEquals(AgendaCache(listOf(saved)), AgendaCacheStore.load(id))
        }

    @Test
    fun connectionsAreStoredInSeparateFilesAndNeverSeeEachOthersWindows() =
        runTest {
            val a = uniqueConnectionId("a")
            val b = uniqueConnectionId("b")
            val windowA = window(a, anchor = "2026-03-30")
            val windowB = window(b, anchor = "2026-03-30")
            AgendaCacheStore.saveWindow(windowA)
            AgendaCacheStore.saveWindow(windowB)

            assertEquals(listOf(windowA), AgendaCacheStore.load(a).entries)
            assertEquals(listOf(windowB), AgendaCacheStore.load(b).entries)
            assertNotNull(FastTextFileStore.readText(AgendaTestStorage.path("agenda_cache_$a.json")))
            assertNotNull(FastTextFileStore.readText(AgendaTestStorage.path("agenda_cache_$b.json")))
        }

    @Test
    fun sameModeAndAnchorIsReplacedAndNewestWindowComesFirst() =
        runTest {
            val id = uniqueConnectionId()
            val first = window(id, anchor = "2026-03-30", fetchedAt = 1)
            val otherAnchor = window(id, anchor = "2026-03-31", fetchedAt = 2)
            val otherMode = window(id, anchor = "2026-03-30", mode = CalendarViewMode.WEEK, fetchedAt = 3)
            val replacement = window(id, anchor = "2026-03-30", fetchedAt = 4)
            for (w in listOf(first, otherAnchor, otherMode, replacement)) AgendaCacheStore.saveWindow(w)

            assertEquals(listOf(replacement, otherMode, otherAnchor), AgendaCacheStore.load(id).entries)
        }

    @Test
    fun onlyTheTwelveNewestWindowsAreKept() =
        runTest {
            val id = uniqueConnectionId()
            val start = LocalDate(2026, 3, 1)
            val anchors = (0 until 14).map { start.plus(it, DateTimeUnit.DAY).toString() }
            for (anchor in anchors) AgendaCacheStore.saveWindow(window(id, anchor = anchor))

            val kept = AgendaCacheStore.load(id).entries.map { it.anchorDate }
            assertEquals(anchors.reversed().take(12), kept)
        }

    @Test
    fun unreadableCacheFileLoadsAsEmptyAndIsReplacedOnNextSave() =
        runTest {
            val id = uniqueConnectionId()
            FastTextFileStore.writeText(AgendaTestStorage.path("agenda_cache_$id.json"), "{not json")

            assertEquals(AgendaCache(), AgendaCacheStore.load(id))
            val saved = window(id, anchor = "2026-03-30")
            AgendaCacheStore.saveWindow(saved)
            assertEquals(listOf(saved), AgendaCacheStore.load(id).entries)
        }

    @Test
    fun clearingOneConnectionLeavesOthersIntact() =
        runTest {
            val a = uniqueConnectionId("a")
            val b = uniqueConnectionId("b")
            AgendaCacheStore.saveWindow(window(a, anchor = "2026-03-30"))
            val windowB = window(b, anchor = "2026-03-30")
            AgendaCacheStore.saveWindow(windowB)

            AgendaCacheStore.clearConnection(a)

            assertEquals(AgendaCache(), AgendaCacheStore.load(a))
            assertNull(FastTextFileStore.readText(AgendaTestStorage.path("agenda_cache_$a.json")))
            assertEquals(listOf(windowB), AgendaCacheStore.load(b).entries)
            // Clearing an absent cache is a verified no-op.
            AgendaCacheStore.clearConnection(a)
        }

    @Test
    fun connectionIdsThatCouldEscapeTheCacheDirectoryAreRejected() =
        runTest {
            for (bad in listOf("../other", "a/b", "", "conn.json", "conn id")) {
                assertFailsWith<IllegalArgumentException>("load($bad)") { AgendaCacheStore.load(bad) }
                assertFailsWith<IllegalArgumentException>("clear($bad)") { AgendaCacheStore.clearConnection(bad) }
            }
        }

    @Test
    fun withoutStorageLoadIsEmptySaveIsSkippedAndClearFailsClosed() =
        runTest {
            files = null
            cache = null
            val id = uniqueConnectionId()

            AgendaCacheStore.saveWindow(window(id, anchor = "2026-03-30"))
            assertEquals(AgendaCache(), AgendaCacheStore.load(id))
            assertFailsWith<IllegalStateException> { AgendaCacheStore.clearConnection(id) }
        }

    @Test
    fun eventsAndTodosSurviveTheCacheMapping() {
        assertEquals(event, event.toCachedAgendaItem().toAgendaItem())
        assertEquals(todo, todo.toCachedAgendaItem().toAgendaItem())
        val cachedTodo = todo.toCachedAgendaItem()
        assertEquals("todo", cachedTodo.kind)
        assertEquals("event", event.toCachedAgendaItem().kind)
        assertEquals(todo.uid, cachedTodo.uid)
    }

    @Test
    fun unknownCachedKindIsDropped() {
        assertNull(event.toCachedAgendaItem().copy(kind = "reminder").toAgendaItem())
        val restored =
            listOf(
                event.toCachedAgendaItem(),
                todo.toCachedAgendaItem().copy(kind = "future-kind"),
            ).mapNotNull { it.toAgendaItem() }
        assertEquals(listOf<AgendaItem>(event), restored)
        assertTrue(restored.none { it is AgendaItem.Todo })
    }

    private val event =
        AgendaItem.Event(
            id = "event-1",
            title = "Dentist",
            description = "Bring card",
            year = 2026,
            month = 3,
            day = 30,
            startHour = 9,
            startMinute = 15,
            endHour = 10,
            endMinute = 0,
            colorHex = "#112233",
            entityId = "calendar.family",
        )

    private val todo =
        AgendaItem.Todo(
            id = "todo-1",
            title = "Buy milk",
            description = "",
            year = 2026,
            month = 3,
            day = 29,
            dueHour = 18,
            dueMinute = 30,
            isAllDay = false,
            hasDueDate = true,
            isCompleted = false,
            isOverdue = true,
            colorHex = "#445566",
            entityId = "todo.shopping",
            uid = "uid-1",
        )

    private fun window(
        connectionId: String,
        anchor: String,
        mode: CalendarViewMode = CalendarViewMode.SINGLE_DAY,
        fetchedAt: Long = 0,
        items: List<CachedAgendaItem> = emptyList(),
    ) = CachedAgendaWindow(
        connectionId = connectionId,
        modeKey = mode.name,
        anchorDate = anchor,
        windowStart = anchor,
        windowEnd = anchor,
        fetchedAtEpochMillis = fetchedAt,
        calendarEntityIds = listOf("calendar.family"),
        todoEntityIds = listOf("todo.shopping"),
        items = items,
    )
}
