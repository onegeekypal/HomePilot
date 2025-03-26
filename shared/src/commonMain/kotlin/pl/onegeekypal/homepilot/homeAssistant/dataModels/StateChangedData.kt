package pl.onegeekypal.homepilot.homeAssistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data class representing the data for a state_changed event.
 */
@Serializable
data class StateChangedData(
    @SerialName("entity_id")
    val entityId: String,
    @SerialName("new_state")
    val newState: DeviceState
)