package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A single item returned inside a `todo/get_todos` WebSocket result.
 *
 * See: https://developers.home-assistant.io/docs/core/entity/todo/
 */
@Serializable
data class HATodoItem(
    /**
     * Unique ID assigned by HA. Nullable because some integrations (e.g. older shopping_list
     * versions) may omit it. Use [summary] as a fallback when null.
     */
    @SerialName("uid") val uid: String? = null,
    @SerialName("summary") val summary: String,
    /** `"needs_action"` or `"completed"`. */
    @SerialName("status") val status: String? = null,
    /**
     * Date-only due field, e.g. `"2026-05-30"`. Some integrations may also return a full
     * datetime string here (e.g. `"2026-05-30T14:00:00+00:00"`). Prefer [dueDatetime] when
     * both are present.
     */
    @SerialName("due") val due: String? = null,
    /**
     * Datetime-aware due field returned by integrations that support time-specific tasks,
     * e.g. `"2026-05-30T14:00:00+00:00"`. Mutually exclusive with [due] per the HA spec, but
     * we accept both and prefer this one when present.
     */
    @SerialName("due_datetime") val dueDatetime: String? = null,
    @SerialName("description") val description: String? = null,
)
