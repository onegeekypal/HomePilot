package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Data class representing an Entity Registry entry in Home Assistant.
 * Retrieved from config/entity_registry/list websocket command.
 */
@Serializable
data class EntityRegistryEntry(
    @SerialName("entity_id") val entityId: String,
    @SerialName("unique_id") val uniqueId: String,
    val platform: String,
    @SerialName("area_id") val areaId: String? = null,
    @SerialName("config_entry_id") val configEntryId: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    val name: String? = null,
    val icon: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("original_icon") val originalIcon: String? = null,
    val disabled: Boolean = false,
    @SerialName("disabled_by") val disabledBy: String? = null,
    @SerialName("hidden_by") val hiddenBy: String? = null,
    @SerialName("entity_category") val entityCategory: String? = null,
    @SerialName("device_class") val deviceClass: String? = null,
    @SerialName("original_device_class") val originalDeviceClass: String? = null,
    @SerialName("has_entity_name") val hasEntityName: Boolean = false,
    val options: JsonObject = JsonObject(emptyMap()),
    val capabilities: JsonObject = JsonObject(emptyMap()),
)
