package pl.onegeekypal.homepilot.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

/**
 * Data class representing a Device Registry entry in Home Assistant.
 * Retrieved from config/device_registry/list websocket command.
 */
@Serializable
data class DeviceRegistryEntry(
    val id: String,
    @SerialName("area_id") val areaId: String? = null,
    @SerialName("config_entries") val configEntries: List<String> = emptyList(),
    val connections: JsonArray = JsonArray(emptyList()),
    val identifiers: JsonArray = JsonArray(emptyList()),
    val manufacturer: String? = null,
    val model: String? = null,
    val name: String? = null,
    @SerialName("name_by_user") val nameByUser: String? = null,
    @SerialName("sw_version") val swVersion: String? = null,
    @SerialName("hw_version") val hwVersion: String? = null,
    @SerialName("via_device_id") val viaDeviceId: String? = null,
    @SerialName("entry_type") val entryType: String? = null,
    val disabled: Boolean = false,
    @SerialName("disabled_by") val disabledBy: String? = null,
    @SerialName("configuration_url") val configurationUrl: String? = null
)
