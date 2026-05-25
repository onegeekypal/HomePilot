package pl.onegeekypal.homepilot.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data class representing the data for a state_changed event.
 *
 * [newState] is nullable because Home Assistant sends `"new_state": null` when an entity
 * transitions to an unavailable or unknown state (e.g., a device goes offline). Attempting
 * to decode a non-nullable [EntityState] in that situation causes a
 * StreamingJsonDecoder#decodeSerializableValue exception at runtime.
 */
@Serializable
data class StateChangedData(
    @SerialName("entity_id")
    val entityId: String,
    @SerialName("new_state")
    val newState: EntityState?,
)
