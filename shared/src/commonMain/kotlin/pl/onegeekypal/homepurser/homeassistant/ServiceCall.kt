package pl.onegeekypal.homepurser.homeassistant

import kotlinx.serialization.json.JsonObject

internal data class ServiceCall(
    val domain: String,
    val service: String,
    val payload: JsonObject,
)
