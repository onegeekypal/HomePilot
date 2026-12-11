package pl.onegeekypal.homepilot.android

import android.text.format.DateFormat
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDateRange
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDateRangeKind
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaDay
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaHueColors
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaHuePalette
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Agenda look, matching iOS in Material terms. Colours come from the theme's colour scheme
 * (DESIGN.md roles) apart from the calendars' own colours, which go through [agendaHue].
 */
internal object AgendaUi {
    // DESIGN.md radius scale: sm 8, md 12, lg 18. Swap for the Android theme's shape
    // tokens once HP-33 lands; until then these are the only radii the Agenda uses.
    val radiusSm = 8.dp
    val radiusMd = 12.dp
    val radiusLg = 18.dp

    /** Calendar grids and list day cards: the card radius (lg). */
    val cardRadius = radiusLg
    val eventRadius = radiusSm
    val chipRadius = radiusSm
    val timeColumnWidth = 52.dp
    val hourHeight = 56.dp

    /** Pinch-zoom range for the hour grid. */
    val minHourHeight = 32.dp
    val maxHourHeight = 140.dp
    val minimumBlockHeight = 22.dp

    /** Gap between back-to-back events, so they read as two blocks. */
    val seam = 2.dp
    val nestStep = 8.dp
    val titleRowHeight = 18.dp

    /** Window width from which the tablet layout (iPad's) is used. */
    val expandedWidth = 840.dp

    /** Room scrolling content leaves under the floating Today and + buttons. */
    val floatingInset = 88.dp

    /** The now line, the time badge and today's marker: attention red (DESIGN.md, Red). */
    val nowLine: Color
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.error

    /** Overdue to-dos are attention red too. */
    val overdue: Color
        @Composable @ReadOnlyComposable
        get() = MaterialTheme.colorScheme.error

    /**
     * Year heat map, quiet to busy: the primary blue in three strengths (as iOS). Capped so
     * body text on the busiest step keeps 4.5:1 with the DESIGN.md accent in both themes.
     */
    val heat: List<Color>
        @Composable @ReadOnlyComposable
        get() = listOf(0.16f, 0.30f, 0.48f).map { MaterialTheme.colorScheme.primary.copy(alpha = it) }
}

/** The overdue colour as a hex, so overdue to-dos get a readable fill through [agendaHue]. */
@Composable
internal fun agendaOverdueHex(): String = "#%06X".format(AgendaUi.overdue.toArgb() and 0xFFFFFF)

/** The device's locale, read so that a language change recomposes the agenda. */
@Composable
internal fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** The calendar colour mixed for the current theme (shared with iOS, WCAG-checked). */
@Composable
internal fun agendaHue(hex: String): AgendaHueColors {
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return remember(hex, surface, dark) {
        AgendaHuePalette.colors(hex, surface.toArgb().toLong() and 0xFFFFFFFFL, dark)
    }
}

/** An opaque 0xAARRGGBB colour from the shared palette. */
internal fun Long.agendaColor(): Color = Color(toInt())

internal val AgendaItem.hueHex: String
    get() =
        when (this) {
            is AgendaItem.Event -> colorHex
            is AgendaItem.Todo -> colorHex
        }

internal val AgendaItem.agendaDay: AgendaDay
    get() =
        when (this) {
            is AgendaItem.Event -> AgendaDay(year, month, day)
            is AgendaItem.Todo -> AgendaDay(year, month, day)
        }

internal val AgendaItem.allDay: Boolean
    get() =
        when (this) {
            is AgendaItem.Event -> isAllDay
            is AgendaItem.Todo -> isAllDay
        }

internal val AgendaItem.calendarId: String
    get() =
        when (this) {
            is AgendaItem.Event -> entityId
            is AgendaItem.Todo -> entityId
        }

internal fun AgendaDay.toLocalDate(): LocalDate = LocalDate.of(year, month, day)

internal fun LocalDate.toAgendaDay(): AgendaDay = AgendaDay(year, monthValue, dayOfMonth)

internal fun agendaTime(
    hour: Int,
    minute: Int,
): String = "%02d:%02d".format(hour, minute)

/** "10:00 – 10:15", "Due 10:00" or "All day". */
internal fun AgendaItem.timeLabel(): String =
    when {
        allDay -> "All day"
        this is AgendaItem.Event -> "${agendaTime(startHour, startMinute)} – ${agendaTime(endHour, endMinute)}"
        this is AgendaItem.Todo -> "Due ${agendaTime(dueHour, dueMinute)}"
        else -> ""
    }

/** "Family" from "calendar.family_calendar"-style entity ids. */
internal fun calendarDisplayName(entityId: String): String =
    entityId
        .substringAfter('.')
        .split('_')
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercaseChar() } }

/**
 * The header label for a shared [AgendaDateRange], worded for [locale]: "Tue 1 Dec",
 * "1 – 3 Dec", "Dec 2026", "2026" or "Upcoming". [pattern] turns a skeleton into the
 * locale's pattern; tests pass a fixed one.
 */
internal fun agendaDateLabel(
    range: AgendaDateRange,
    locale: Locale = Locale.getDefault(),
    pattern: (String) -> String = { DateFormat.getBestDateTimePattern(locale, it) },
): String {
    fun format(
        day: AgendaDay,
        skeleton: String,
    ) = day.toLocalDate().format(DateTimeFormatter.ofPattern(pattern(skeleton), locale))
    return when (range.kind) {
        AgendaDateRangeKind.DAY -> format(range.start, "EEEdMMM")
        AgendaDateRangeKind.DAYS -> {
            val from = if (range.isWithinOneMonth) format(range.start, "d") else format(range.start, "dMMM")
            "$from – ${format(range.end, "dMMM")}"
        }
        AgendaDateRangeKind.MONTH -> format(range.start, "MMMy")
        AgendaDateRangeKind.YEAR -> format(range.start, "y")
        AgendaDateRangeKind.UPCOMING -> "Upcoming"
    }
}
