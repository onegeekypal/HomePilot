package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Data class representing Home Assistant authentication messages.
 */
@Serializable
data class HAAuthMessage(
    val type: String,
    @SerialName("ha_version")
    val haVersion: String? = null,
)
