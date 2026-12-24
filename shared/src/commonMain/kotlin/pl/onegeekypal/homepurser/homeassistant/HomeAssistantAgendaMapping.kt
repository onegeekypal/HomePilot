package pl.onegeekypal.homepurser.homeassistant

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import pl.onegeekypal.homepurser.Logger
import pl.onegeekypal.homepurser.homeassistant.dataModels.HACalendarEvent
import pl.onegeekypal.homepurser.homeassistant.dataModels.HATodoItem
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaItem
import kotlin.time.Clock
import kotlin.time.Instant

// ── Datetime formatting helpers ───────────────────────────────────────────────

/** Maps an HTTP status code to a short, user-readable error string for create operations. */
internal fun friendlyHttpError(
    itemType: String,
    httpStatus: Int,
): String =
    when (httpStatus) {
        400 -> "Could not create $itemType: invalid data sent to Home Assistant."
        401 -> "Could not create $itemType: not authorised. Try reconnecting."
        403 -> "Could not create $itemType: permission denied by Home Assistant."
        404 -> "Could not create $itemType: Home Assistant service not found. Check your HA version and integration."
        405 -> "Could not create $itemType: this calendar integration does not support creating items."
        500, 502, 503 -> "Could not create $itemType: Home Assistant returned a server error ($httpStatus)."
        else -> "Could not create $itemType: unexpected error ($httpStatus)."
    }

/** Formats year/month/day/hour/minute as `"YYYY-MM-DD HH:MM:00"` (naive local datetime for HA services). */
internal fun formatLocalDateTime(
    year: Int,
    month: Int,
    day: Int,
    hour: Int,
    minute: Int,
): String {
    val y = year.toString().padStart(4, '0')
    val mo = month.toString().padStart(2, '0')
    val d = day.toString().padStart(2, '0')
    val h = hour.toString().padStart(2, '0')
    val mi = minute.toString().padStart(2, '0')
    return "$y-$mo-$d $h:$mi:00"
}

/** Formats year/month/day as `"YYYY-MM-DD"`. */
internal fun formatLocalDate(
    year: Int,
    month: Int,
    day: Int,
): String {
    val y = year.toString().padStart(4, '0')
    val mo = month.toString().padStart(2, '0')
    val d = day.toString().padStart(2, '0')
    return "$y-$mo-$d"
}

// ── HA model → AgendaItem conversion helpers ─────────────────────────────────

/**
 * Converts a raw [HACalendarEvent] to one or more [AgendaItem.Event] instances.
 *
 * - **Timed events** produce one item per touched local calendar day.
 * - **Single all-day events** produce one item for that day.
 * - **Multi-day all-day events** produce one item per day in the range
 *   [start.date, end.date) — HA's end date is exclusive, matching the iCal spec.
 *
 * Returns an empty list when the event cannot be parsed.
 */
internal fun HACalendarEvent.toAgendaItems(entityId: String): List<AgendaItem.Event> {
    val tz = TimeZone.currentSystemDefault()
    val id = uid ?: "${summary}_${start.dateTime ?: start.date}".hashCode().toString()

    val dateStr = start.date
    val startDateTimeStr = start.dateTime
    val endDateTimeStr = end.dateTime

    return if (dateStr != null) {
        // All-day event — HA provides date-only strings; end.date is exclusive.
        val startDate = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return emptyList()
        // end.date may be absent for single-day events; default to start + 1 day (exclusive).
        val endDateRaw =
            end.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: startDate.plus(1, DateTimeUnit.DAY)

        // Expand into one AgendaItem.Event per calendar day in [startDate, endDate).
        val days = mutableListOf<AgendaItem.Event>()
        var current = startDate
        while (current < endDateRaw) {
            days.add(
                AgendaItem.Event(
                    // Append the day index so IDs are unique across expanded days.
                    id = if (current == startDate) id else "${id}_$current",
                    title = summary,
                    description = description ?: "",
                    year = current.year,
                    month = current.month.number,
                    day = current.day,
                    startHour = 0,
                    startMinute = 0,
                    endHour = 23,
                    endMinute = 59,
                    isAllDay = true,
                    entityId = entityId,
                ),
            )
            current = current.plus(1, DateTimeUnit.DAY)
        }
        days
    } else if (startDateTimeStr != null && endDateTimeStr != null) {
        val startLdt =
            runCatching { Instant.parse(startDateTimeStr).toLocalDateTime(tz) }.getOrNull() ?: return emptyList()
        val endLdt =
            runCatching { Instant.parse(endDateTimeStr).toLocalDateTime(tz) }.getOrNull() ?: return emptyList()

        if (endLdt <= startLdt) return emptyList()

        val startDate = LocalDate(startLdt.year, startLdt.month.number, startLdt.day)
        val rawEndDate = LocalDate(endLdt.year, endLdt.month.number, endLdt.day)
        val endsAtStartOfDay = endLdt.hour == 0 && endLdt.minute == 0 && rawEndDate > startDate
        val endDate = if (endsAtStartOfDay) rawEndDate.plus(-1, DateTimeUnit.DAY) else rawEndDate
        val days = mutableListOf<AgendaItem.Event>()
        var current = startDate

        while (current <= endDate) {
            val isFirstDay = current == startDate
            val isLastDay = current == endDate
            days.add(
                AgendaItem.Event(
                    id = if (isFirstDay) id else "${id}_$current",
                    title = summary,
                    description = description ?: "",
                    year = current.year,
                    month = current.month.number,
                    day = current.day,
                    startHour = if (isFirstDay) startLdt.hour else 0,
                    startMinute = if (isFirstDay) startLdt.minute else 0,
                    endHour = if (isLastDay && !endsAtStartOfDay) endLdt.hour else 23,
                    endMinute = if (isLastDay && !endsAtStartOfDay) endLdt.minute else 59,
                    isAllDay = false,
                    entityId = entityId,
                ),
            )
            current = current.plus(1, DateTimeUnit.DAY)
        }

        days
    } else {
        emptyList()
    }
}

/**
 * Converts a raw [HATodoItem] to an [AgendaItem.Todo].
 *
 * Priority for due date/time resolution:
 * 1. `due_datetime` — a timezone-aware ISO-8601 instant; converted to device local time.
 *    Produces a **timed** todo (`isAllDay = false`) with hour/minute set.
 * 2. `due` containing a datetime string (e.g. `"2026-06-01T14:00:00+00:00"` or
 *    `"2026-06-01 14:00:00"`). Some integrations put a datetime in the date-only field.
 *    Attempted first as an Instant, then as a LocalDateTime; produces a timed todo.
 * 3. `due` as a pure date string (`"2026-06-01"`). Produces an all-day todo.
 * 4. Neither field present → pinned to today for storage, but marked as undated.
 *
 * Never returns null — a todo is always placed somewhere rather than silently dropped.
 */
internal fun HATodoItem.toAgendaItem(entityId: String): AgendaItem.Todo {
    val tz = TimeZone.currentSystemDefault()
    val today = Clock.System.todayIn(tz)
    val isCompleted = status == "completed"
    // Fall back to a stable hash-based synthetic ID when uid is absent (some older
    // HA integrations omit it). Using summary + due ensures the same item always
    // gets the same synthetic ID within a session.
    val itemId = uid ?: "${summary}_${due ?: dueDatetime ?: "nodue"}".hashCode().toString()
    // For HA API calls (update/complete), prefer the raw uid; fall back to summary.
    val itemUid = uid ?: summary

    // Helper: try to parse a string as a timezone-aware instant.
    fun parseInstant(s: String): kotlinx.datetime.LocalDateTime? =
        runCatching { Instant.parse(s).toLocalDateTime(tz) }.getOrNull()

    // Helper: try to parse a string as a local datetime (no timezone offset),
    // handling both "T" and space separators.
    fun parseLocalDateTime(s: String): kotlinx.datetime.LocalDateTime? =
        runCatching { kotlinx.datetime.LocalDateTime.parse(s) }.getOrNull()
            ?: runCatching { kotlinx.datetime.LocalDateTime.parse(s.replace(' ', 'T')) }.getOrNull()

    // 1. due_datetime (preferred for timed todos)
    val dtFromDueDatetime = dueDatetime?.let { parseInstant(it) ?: parseLocalDateTime(it) }
    if (dtFromDueDatetime != null) {
        val dueDate = LocalDate(dtFromDueDatetime.year, dtFromDueDatetime.month.number, dtFromDueDatetime.day)
        return AgendaItem.Todo(
            id = itemId,
            title = summary,
            description = description ?: "",
            year = dtFromDueDatetime.year,
            month = dtFromDueDatetime.month.number,
            day = dtFromDueDatetime.day,
            dueHour = dtFromDueDatetime.hour,
            dueMinute = dtFromDueDatetime.minute,
            isAllDay = false,
            hasDueDate = true,
            isCompleted = isCompleted,
            isOverdue = !isCompleted && dueDate < today,
            entityId = entityId,
            uid = itemUid,
        )
    }

    // 2. due field — try datetime parse first (some integrations store datetime here)
    val dueStr = due
    if (dueStr != null) {
        val dtFromDue = parseInstant(dueStr) ?: parseLocalDateTime(dueStr)
        if (dtFromDue != null) {
            val dueDate = LocalDate(dtFromDue.year, dtFromDue.month.number, dtFromDue.day)
            return AgendaItem.Todo(
                id = itemId,
                title = summary,
                description = description ?: "",
                year = dtFromDue.year,
                month = dtFromDue.month.number,
                day = dtFromDue.day,
                dueHour = dtFromDue.hour,
                dueMinute = dtFromDue.minute,
                isAllDay = false,
                hasDueDate = true,
                isCompleted = isCompleted,
                isOverdue = !isCompleted && dueDate < today,
                entityId = entityId,
                uid = itemUid,
            )
        }

        // 3. due field as date-only
        val dateFromDue = runCatching { LocalDate.parse(dueStr) }.getOrNull()
        if (dateFromDue != null) {
            return AgendaItem.Todo(
                id = itemId,
                title = summary,
                description = description ?: "",
                year = dateFromDue.year,
                month = dateFromDue.month.number,
                day = dateFromDue.day,
                isAllDay = true,
                hasDueDate = true,
                isCompleted = isCompleted,
                isOverdue = !isCompleted && dateFromDue < today,
                entityId = entityId,
                uid = itemUid,
            )
        }

        // due string present but unparseable — log and fall through to today
        Logger.e("HomeAssistantRepository", "To-do due date is invalid")
    }

    // 4. No due date (or unparseable) — pin to today for storage, but keep it out of calendar views.
    return AgendaItem.Todo(
        id = itemId,
        title = summary,
        description = description ?: "",
        year = today.year,
        month = today.month.number,
        day = today.day,
        isAllDay = true,
        hasDueDate = false,
        isCompleted = isCompleted,
        isOverdue = false,
        entityId = entityId,
        uid = itemUid,
    )
}
