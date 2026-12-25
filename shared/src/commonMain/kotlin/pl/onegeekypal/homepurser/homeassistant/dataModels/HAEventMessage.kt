package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Sealed class hierarchy for Home Assistant events.
 *
 * The JSON for events is expected to be wrapped in an object with an "event" field.
 * The actual event object must have an "event_type" property (used as the discriminator).
 */
@Serializable
sealed class HAEventMessage {
    @Serializable
    @SerialName("state_changed")
    data class StateChanged(
        val data: StateChangedData,
    ) : HAEventMessage()
}

/**
 * Wrapper class to match the expected JSON structure:
 * {
 *   "event": { "event_type": "state_changed", "data": { ... } }
 * }
 */
@Serializable
data class HAEventWrapper(
    val event: HAEventMessage,
)
