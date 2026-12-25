package pl.onegeekypal.homepurser.android

import android.Manifest
import android.content.ContentValues
import android.net.Uri
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import pl.onegeekypal.homepurser.mainTabs.agenda.DeviceEventWindow
import pl.onegeekypal.homepurser.mainTabs.agenda.MockAgendaViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

// Calendars are written as the local sync adapter, which the provider requires.
private const val CALENDARS_URI =
    "content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=homepurser-test&account_type=LOCAL"

/**
 * The Agenda on a repository-less view model (no network). Covers the controls, the phone and
 * tablet layouts, and device calendars: the same cases as the iOS UI tests, plus the
 * permission and calendar-sync paths that only Android has to read from the system.
 */
class AgendaScreenTest {
    @get:Rule
    val compose = createComposeRule()

    // Built once per test, outside the composition.
    private val viewModel = MockAgendaViewModel()
    private val packageName = InstrumentationRegistry.getInstrumentation().targetContext.packageName
    private val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val testCalendarIds = mutableListOf<Long>()

    @After
    fun cleanUp() {
        // Only the test calendars are removed. Permissions are left alone: changing one kills
        // the app process, which is also the test runner.
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        testCalendarIds.forEach { id ->
            resolver.delete(Uri.parse(CALENDARS_URI), "${CalendarContract.Calendars._ID} = ?", arrayOf("$id"))
        }
    }

    /** Shows the agenda in a window of [width]: the layout follows the width, as on a tablet. */
    private fun showAgenda(width: Dp = 400.dp) {
        compose.setContent {
            MaterialTheme {
                // requiredWidth ignores the emulator window's limit, so the layout gets this width.
                Box(Modifier.requiredWidth(width).fillMaxHeight()) { AgendaScreen(viewModel, avatar = {}) }
            }
        }
    }

    private fun select(view: String) {
        compose.onNodeWithTag("agendaView_$view").performClick()
        compose.waitForIdle()
    }

    // Granting changes the permission without restarting the app; revoking would kill the test.
    private fun grant(permission: String) {
        uiAutomation.grantRuntimePermission(packageName, permission)
    }

    // ── Controls ─────────────────────────────────────────────────────────────

    @Test
    fun viewPickerSwitchesViewsAndTheDateFollows() {
        showAgenda()
        select("List")
        compose.onNodeWithContentDescription("Upcoming").assertExists()

        select("Year")
        compose.onNodeWithContentDescription("${LocalDate.now().year}").assertExists()
    }

    @Test
    fun todayReturnsToTheCurrentYearAfterPaging() {
        showAgenda()
        select("List")
        select("Year")
        val thisYear = LocalDate.now().year
        compose.onNodeWithTag("agendaYearPager").performTouchInput { swipeLeft() }
        compose.waitUntil(3_000) { viewModel.selectedYear.value == thisYear + 1 }

        compose.onNodeWithTag("agendaTodayButton").performClick()
        compose.waitUntil(3_000) { viewModel.selectedYear.value == thisYear }
    }

    @Test
    fun dateButtonOpensTheDatePicker() {
        showAgenda()
        compose.onNodeWithTag("agendaDateButton").performClick()
        compose.onNodeWithText("Go").assertExists()
    }

    @Test
    fun createButtonStartsANewItem() {
        showAgenda()
        compose.onNodeWithTag("agendaCreateButton").performClick()
        compose.onNodeWithText("New item").assertExists()
    }

    @Test
    fun calendarsMenuOffersRefreshAndManageCalendars() {
        showAgenda()
        compose.onNodeWithTag("agendaCalendarsMenu").performClick()
        compose.onNodeWithText("Refresh").assertExists()

        compose.onNodeWithText("Manage Calendars…").performClick()
        compose.onNodeWithTag("agendaManageCalendars").assertExists()
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("agendaManageCalendars").assertDoesNotExist()
    }

    // ── Layouts ──────────────────────────────────────────────────────────────

    @Test
    fun phoneWidthPutsTodayFloatingAtTheBottom() {
        showAgenda(width = 400.dp)
        // The floating button reads as today's date; the tablet row has the word "Today".
        compose.onNodeWithContentDescription("Today, ", substring = true).assertExists()
        compose.onNodeWithText("Today").assertDoesNotExist()
    }

    @Test
    fun tabletWidthPutsTodayInTheControlRow() {
        showAgenda(width = 900.dp)
        compose.onNodeWithText("Today").assertExists()
        compose.onNodeWithTag("agendaDateButton").assertExists()
        compose.onNodeWithTag("agendaViewPicker").assertExists()
    }

    // ── Device calendars ─────────────────────────────────────────────────────

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun deviceEventAppearsOnceCalendarAccessIsGranted() {
        grant(Manifest.permission.READ_CALENDAR)
        grant(Manifest.permission.WRITE_CALENDAR)
        val calendarName = "HomePurser test calendar"
        insertDeviceEvent(calendarName, title = "Team sync", hour = 9)

        showAgenda()
        select("List")
        // The Calendar Provider query runs on Dispatchers.IO, outside Compose's idle tracking.
        compose.waitUntilExactlyOneExists(hasContentDescription("Team sync, 09:00 – 10:00"), 5_000)

        compose.onNodeWithTag("agendaCalendarsMenu").performClick()
        compose.onNodeWithText(calendarName).assertExists()
    }

    /**
     * Calendars switched off in the system Calendar app (VISIBLE = 0) show neither in the
     * menu nor as events: otherwise they'd be events the menu can't hide.
     */
    @Test
    fun calendarsHiddenInTheSystemAppHaveNoEvents() {
        grant(Manifest.permission.READ_CALENDAR)
        grant(Manifest.permission.WRITE_CALENDAR)
        insertDeviceEvent("Shown calendar", title = "Shown event", hour = 9, account = "homepurser-test-shown")
        insertDeviceEvent(
            "Hidden calendar",
            title = "Hidden event",
            hour = 10,
            account = "homepurser-test-hidden",
            visible = false,
        )

        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val today = LocalDate.now().toAgendaDay()
        val calendars = DeviceCalendarReader.calendars(resolver)
        val titles = DeviceCalendarReader.events(resolver, DeviceEventWindow(today, today), emptyMap()).map { it.title }

        assertTrue("Shown calendar" in calendars.map { it.title })
        assertFalse("Hidden calendar" in calendars.map { it.title })
        assertTrue("Shown event" in titles)
        assertFalse("Hidden event" in titles)
    }

    /** Without access the menu offers to show device calendars; with it, the device's own list. */
    @Test
    fun calendarsMenuOffersDeviceCalendarsOnlyWhenAccessIsNotGranted() {
        val state = { access: Boolean ->
            AgendaCalendarsState(
                showTodos = true,
                homeAssistant = emptyList(),
                device = listOf(AgendaCalendarOption("device-1", "Work", "#007AFF")),
                hasDeviceAccess = access,
                hiddenIds = emptySet(),
                onToggleTodos = {},
                onToggleCalendar = {},
                onRequestDeviceAccess = {},
                onRefresh = {},
            )
        }
        var access by mutableStateOf(false)
        compose.setContent { MaterialTheme { AgendaCalendarsMenu(state(access)) } }
        compose.onNodeWithTag("agendaCalendarsMenu").performClick()
        compose.onNodeWithText("Show device calendars…").assertExists()
        compose.onNodeWithText("Work").assertDoesNotExist()

        access = true
        compose.waitForIdle()
        compose.onNodeWithText("Work").assertExists()
        compose.onNodeWithText("Show device calendars…").assertDoesNotExist()
    }

    /** Creates a local calendar and one event for today; both are removed in [cleanUp]. */
    private fun insertDeviceEvent(
        calendarName: String,
        title: String,
        hour: Int,
        account: String = "homepurser-test",
        visible: Boolean = true,
    ) {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val zone = ZoneId.systemDefault()
        val calendar =
            ContentValues().apply {
                put(CalendarContract.Calendars.ACCOUNT_NAME, account)
                put(CalendarContract.Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
                put(CalendarContract.Calendars.OWNER_ACCOUNT, account)
                put(CalendarContract.Calendars.NAME, account)
                put(CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, calendarName)
                put(CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL, CalendarContract.Calendars.CAL_ACCESS_OWNER)
                put(CalendarContract.Calendars.VISIBLE, if (visible) 1 else 0)
                put(CalendarContract.Calendars.SYNC_EVENTS, 1)
                put(CalendarContract.Calendars.CALENDAR_TIME_ZONE, zone.id)
            }
        val createdUri =
            requireNotNull(
                resolver.insert(Uri.parse(CALENDARS_URI.replace("homepurser-test", account)), calendar),
            ) { "Calendar was not created" }
        val calendarId = createdUri.lastPathSegment!!.toLong()
        testCalendarIds += calendarId

        val start = ZonedDateTime.of(LocalDate.now(), LocalTime.of(hour, 0), zone).toInstant().toEpochMilli()
        val event =
            ContentValues().apply {
                put(CalendarContract.Events.CALENDAR_ID, calendarId)
                put(CalendarContract.Events.TITLE, title)
                put(CalendarContract.Events.DTSTART, start)
                put(CalendarContract.Events.DTEND, start + 60 * 60_000L)
                put(CalendarContract.Events.EVENT_TIMEZONE, zone.id)
            }
        resolver.insert(CalendarContract.Events.CONTENT_URI, event)
    }
}
