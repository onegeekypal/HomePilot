package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.JsonPrimitive
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

/** Unknown is distinct from off: a missing reading must never become an all-clear. */
internal enum class OverviewReading { Active, Clear, Unknown }

internal enum class OverviewOpeningKind { Contact, Cover }

internal fun overviewOpeningKind(entity: EntityState): OverviewOpeningKind? {
    val deviceClass = entity.attributes.overviewText("device_class")
    return when (entity.entityId.substringBefore('.')) {
        "binary_sensor" -> {
            if (deviceClass in
                setOf("door", "window", "garage_door")
            ) {
                OverviewOpeningKind.Contact
            } else {
                null
            }
        }

        "cover" -> {
            if (deviceClass in setOf("door", "window", "garage")) OverviewOpeningKind.Cover else null
        }

        else -> {
            null
        }
    }
}

internal fun overviewOpeningReading(entity: EntityState): OverviewReading =
    when (overviewOpeningKind(entity)) {
        OverviewOpeningKind.Contact -> {
            when (entity.state) {
                "on" -> OverviewReading.Active
                "off" -> OverviewReading.Clear
                else -> OverviewReading.Unknown
            }
        }

        OverviewOpeningKind.Cover -> {
            when (entity.state) {
                "open", "opening", "closing" -> {
                    OverviewReading.Active
                }

                "closed" -> {
                    if (entity.attributes.overviewNumber("current_position")?.let { it > 0.0 && it <= 100.0 } ==
                        true
                    ) {
                        OverviewReading.Active
                    } else {
                        OverviewReading.Clear
                    }
                }

                else -> {
                    val position = entity.attributes.overviewNumber("current_position")
                    if (position != null && position in 0.0..100.0 && position > 0.0) {
                        OverviewReading.Active
                    } else {
                        OverviewReading.Unknown
                    }
                }
            }
        }

        null -> {
            OverviewReading.Unknown
        }
    }

internal fun overviewPairedReading(
    first: OverviewReading,
    second: OverviewReading,
): OverviewReading =
    when {
        first == OverviewReading.Active || second == OverviewReading.Active -> OverviewReading.Active
        first == OverviewReading.Unknown || second == OverviewReading.Unknown -> OverviewReading.Unknown
        else -> OverviewReading.Clear
    }

internal fun overviewBatteryReading(
    entity: EntityState,
    threshold: Double,
): OverviewReading? {
    require(threshold.isFinite() && threshold in 0.0..100.0)
    if (entity.attributes.overviewText("device_class") != "battery") return null
    return when (entity.entityId.substringBefore('.')) {
        "binary_sensor" -> {
            when (entity.state) {
                "on" -> OverviewReading.Active
                "off" -> OverviewReading.Clear
                else -> OverviewReading.Unknown
            }
        }

        "sensor" -> {
            val unit = entity.attributes.overviewText("unit_of_measurement")
            if (unit == null || unit == "null") return OverviewReading.Unknown
            if (unit != "%") return null
            val value = entity.state.toDoubleOrNull()
            when {
                value == null || !value.isFinite() || value !in 0.0..100.0 -> OverviewReading.Unknown
                value <= threshold -> OverviewReading.Active
                else -> OverviewReading.Clear
            }
        }

        else -> {
            null
        }
    }
}

internal fun overviewSafetyReading(entity: EntityState): OverviewReading? {
    if (entity.entityId.substringBefore('.') != "binary_sensor" ||
        entity.attributes.overviewText("device_class") !in setOf("smoke", "gas", "moisture", "safety")
    ) {
        return null
    }
    return when (entity.state) {
        "on" -> OverviewReading.Active
        "off" -> OverviewReading.Clear
        else -> OverviewReading.Unknown
    }
}

private fun kotlinx.serialization.json.JsonObject.overviewText(key: String): String? =
    (this[key] as? JsonPrimitive)?.content

private fun kotlinx.serialization.json.JsonObject.overviewNumber(key: String): Double? =
    overviewText(key)?.toDoubleOrNull()?.takeIf { it.isFinite() }
