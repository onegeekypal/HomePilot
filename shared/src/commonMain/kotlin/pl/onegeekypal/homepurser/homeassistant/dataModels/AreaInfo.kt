package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data class representing an Area in Home Assistant.
 * Retrieved from /api/config/area_registry endpoint.
 */
@Serializable
data class AreaInfo(
    @SerialName("area_id") val id: String,
    val name: String,
    val icon: String? = null,
    val picture: String? = null,
    @SerialName("aliases")
    val aliases: List<String> = emptyList(),
)
