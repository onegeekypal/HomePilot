package pl.onegeekypal.homepilot.homeAssistant.dataModels

import kotlinx.datetime.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Data class representing a device state as reported by Home Assistant.
 */
@Serializable
data class DeviceState(
    @SerialName("entity_id") val entityId: String,
    val state: String,
    val attributes: JsonObject = JsonObject(emptyMap()),
    @SerialName("last_changed") val lastChanged: Instant? = null,
    @SerialName("last_updated") val lastUpdated: Instant? = null
) {
    fun getAttributes(): Map<String, String> {

        return attributes.mapValues { entry ->
            val value = entry.value
            if (value is JsonObject) {
                value.jsonPrimitive.contentOrNull ?: ""
            } else {
                value.toString()
            }
        }
    }
}