package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Represents the `start` or `end` field of a Home Assistant calendar event.
 *
 * HA returns either a `dateTime` (ISO-8601 string with offset, for timed events)
 * or a `date` (ISO-8601 date-only string, for all-day events) — never both.
 */
@Serializable
data class HACalendarDateTimeValue(
    @SerialName("dateTime") val dateTime: String? = null,
    @SerialName("date") val date: String? = null,
)

/**
 * A single event returned by `GET /api/calendars/{entity_id}?start=...&end=...`.
 *
 * See: https://developers.home-assistant.io/docs/api/rest/#get-apicalendarscalendar_entity_id
 */
@Serializable
data class HACalendarEvent(
    @SerialName("summary") val summary: String,
    @SerialName("description") val description: String? = null,
    @SerialName("uid") val uid: String? = null,
    @SerialName("start") val start: HACalendarDateTimeValue,
    @SerialName("end") val end: HACalendarDateTimeValue,
)
