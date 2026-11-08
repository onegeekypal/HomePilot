package pl.onegeekypal.homepilot.homeassistant

import kotlinx.serialization.json.JsonObject

internal data class ServiceCall(
    val domain: String,
    val service: String,
    val payload: JsonObject,
)
