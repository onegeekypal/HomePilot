package pl.onegeekypal.homepurser.android

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaItem
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepurser.mainTabs.agenda.DeviceCalendar
import pl.onegeekypal.homepurser.mainTabs.agenda.DeviceEventWindow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Whether the device's calendars can be read, and how to ask. */
internal class DeviceCalendarAccess(
    val granted: Boolean,
    val request: () -> Unit,
)

/**
 * Feeds the device's calendars (Calendar Provider) into the shared view model, which merges
 * them with Home Assistant's, applies show/hide and sorting, and says which days to load
 * next. Re-reads when the window moves, when calendars change on the device (a
 * [ContentObserver], like EventKit's change notification on iOS) and on resume.
 */
@Composable
internal fun rememberDeviceCalendarFeed(
    viewModel: AgendaViewModel,
    window: DeviceEventWindow?,
): DeviceCalendarAccess {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(DeviceCalendarReader.hasAccess(context)) }
    var changes by remember { mutableIntStateOf(0) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
            granted = allowed
        }

    LifecycleResumeEffect(Unit) {
        // Access may have changed in Settings while away; calendars may have synced.
        granted = DeviceCalendarReader.hasAccess(context)
        changes += 1
        onPauseOrDispose {}
    }

    DisposableEffect(granted) {
        if (!granted) return@DisposableEffect onDispose {}
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    changes += 1
                }
            }
        context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }

    LaunchedEffect(granted, window, changes) {
        if (!granted) {
            viewModel.clearDeviceCalendars()
            return@LaunchedEffect
        }
        val resolver = context.contentResolver
        val calendars = withContext(Dispatchers.IO) { DeviceCalendarReader.calendars(resolver) }
        viewModel.setDeviceCalendars(calendars)
        val shown = window ?: return@LaunchedEffect
        val colours = calendars.associate { it.id to it.colorHex }
        val events = withContext(Dispatchers.IO) { DeviceCalendarReader.events(resolver, shown, colours) }
        viewModel.setDeviceEvents(shown.start, shown.end, events)
    }

    return DeviceCalendarAccess(granted) { launcher.launch(Manifest.permission.READ_CALENDAR) }
}

/** Calendar Provider queries, off the main thread. */
internal object DeviceCalendarReader {
    fun hasAccess(context: Context): Boolean {
        val status = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR)
        return status == PackageManager.PERMISSION_GRANTED
    }

    fun calendars(resolver: ContentResolver): List<DeviceCalendar> {
        val projection =
            arrayOf(
                CalendarContract.Calendars._ID,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                CalendarContract.Calendars.CALENDAR_COLOR,
            )
        val calendars = mutableListOf<DeviceCalendar>()
        resolver
            .query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.VISIBLE} = 1",
                null,
                "${CalendarContract.Calendars.CALENDAR_DISPLAY_NAME} ASC",
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    calendars +=
                        DeviceCalendar(
                            id = deviceCalendarId(cursor.getLong(0)),
                            title = cursor.getString(1) ?: "Calendar",
                            colorHex = hex(cursor.getInt(2)),
                        )
                }
            }
        return calendars
    }

    /**
     * Event occurrences in [window], one [AgendaItem.Event] per day they touch (a multi-day
     * event appears on each day), as the iOS reader does.
     */
    fun events(
        resolver: ContentResolver,
        window: DeviceEventWindow,
        colours: Map<String, String>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<AgendaItem.Event> {
        val begin =
            window.start
                .toLocalDate()
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val end =
            window.end
                .toLocalDate()
                .plusDays(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()
        val uri =
            CalendarContract.Instances.CONTENT_URI
                .buildUpon()
                .also {
                    ContentUris.appendId(it, begin)
                    ContentUris.appendId(it, end)
                }.build()
        val projection =
            arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.DISPLAY_COLOR,
                CalendarContract.Instances.DESCRIPTION,
            )
        val events = mutableListOf<AgendaItem.Event>()
        // Only calendars shown in the system Calendar app, the same ones calendars() lists,
        // so every event shown belongs to a calendar the menu can hide.
        val visibleOnly = "${CalendarContract.Instances.VISIBLE} = 1"
        resolver.query(uri, projection, visibleOnly, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { cursor ->
            while (cursor.moveToNext()) {
                val calendarId = deviceCalendarId(cursor.getLong(5))
                events +=
                    splitByDay(
                        id = "android-${cursor.getLong(0)}-${cursor.getLong(1)}",
                        title = cursor.getString(3).orEmpty(),
                        description = cursor.getString(7).orEmpty(),
                        beginMs = cursor.getLong(1),
                        endMs = cursor.getLong(2),
                        allDay = cursor.getInt(4) == 1,
                        calendarId = calendarId,
                        colorHex = colours[calendarId] ?: hex(cursor.getInt(6)),
                        zone = zone,
                    )
            }
        }
        return events
    }

    /** One event per day it touches. All-day events are stored in UTC by the provider. */
    internal fun splitByDay(
        id: String,
        title: String,
        description: String,
        beginMs: Long,
        endMs: Long,
        allDay: Boolean,
        calendarId: String,
        colorHex: String,
        zone: ZoneId,
    ): List<AgendaItem.Event> {
        val dayZone = if (allDay) ZoneOffset.UTC else zone
        val start = Instant.ofEpochMilli(beginMs).atZone(dayZone).toLocalDateTime()
        val endTime = Instant.ofEpochMilli(maxOf(endMs, beginMs)).atZone(dayZone).toLocalDateTime()
        // An end at midnight belongs to the day before.
        val lastDay: LocalDate =
            if (endTime.toLocalTime().toSecondOfDay() == 0 && endTime.toLocalDate() > start.toLocalDate()) {
                endTime.toLocalDate().minusDays(1)
            } else {
                endTime.toLocalDate()
            }
        val events = mutableListOf<AgendaItem.Event>()
        var day = start.toLocalDate()
        while (day <= lastDay) {
            val first = day == start.toLocalDate()
            val last = day == lastDay && endTime.toLocalTime().toSecondOfDay() != 0
            events +=
                AgendaItem.Event(
                    id = if (first) id else "$id-${day.toEpochDay()}",
                    title = title,
                    description = description,
                    year = day.year,
                    month = day.monthValue,
                    day = day.dayOfMonth,
                    startHour = if (first && !allDay) start.hour else 0,
                    startMinute = if (first && !allDay) start.minute else 0,
                    endHour = if (last && !allDay) endTime.hour else 23,
                    endMinute = if (last && !allDay) endTime.minute else 59,
                    isAllDay = allDay,
                    colorHex = colorHex,
                    entityId = calendarId,
                )
            day = day.plusDays(1)
        }
        return events
    }

    /** Prefixed so a device calendar can never be mistaken for a Home Assistant entity. */
    private fun deviceCalendarId(id: Long) = "android-calendar-$id"

    private fun hex(argb: Int) = "#%06X".format(argb and 0xFFFFFF)
}
