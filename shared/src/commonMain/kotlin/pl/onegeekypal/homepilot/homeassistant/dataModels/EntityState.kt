@file:UseSerializers(InstantIso8601Serializer::class)
@file:OptIn(ExperimentalTime::class)

package pl.onegeekypal.homepilot.homeassistant.dataModels

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Data class representing an entity state as reported by Home Assistant.
 * An entity is a representation of a device's state (e.g., light.bedroom_light, sensor.temperature).
 */
@Serializable
data class EntityState(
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

    /**
     * Extracts the area ID from the entity attributes.
     * Returns "Unassigned" if no area is found.
     */
    fun getArea(): String {
        return try {
            attributes["area_id"]?.jsonPrimitive?.contentOrNull ?: "Unassigned"
        } catch (_: Exception) {
            "Unassigned"
        }
    }
}

/**
 * ISO-8601 serializer for kotlin.time.Instant (works with nullable Instant as well).
 */
object InstantIso8601Serializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("pl.onegeekypal.homepilot.InstantIso8601", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Instant {
        return Instant.parse(decoder.decodeString())
    }
}
