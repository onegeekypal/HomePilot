package pl.onegeekypal.homepurser.homeassistant.dataModels

import kotlinx.serialization.Serializable

/**
 * Presence and avatar data extracted from a `person.*` entity in Home Assistant.
 * The [entityPictureUrl] is a relative path (e.g. `/local/photo.jpg`) and must be
 * resolved against the HA base URL before use as an image source.
 */
@Serializable
data class PersonState(
    /** Relative URL path to the person's avatar, or null if not set. */
    val entityPictureUrl: String?,
    /** Presence state: "home", "not_home", or a zone name. */
    val presenceState: String,
)
