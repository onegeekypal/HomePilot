package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data class representing the data for a state_changed event.
 *
 * [newState] is nullable because Home Assistant sends `"new_state": null` when an entity
 * is removed from Home Assistant. Attempting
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
