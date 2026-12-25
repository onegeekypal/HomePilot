package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.json.*
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Runtime-only capabilities. No dashboard document migration is needed. */
data class DashboardLightState(
    val supportsBrightness: Boolean = false,
    val supportsColor: Boolean = false,
    val supportsTemperature: Boolean = false,
    val colorMode: String? = null,
    val hue: Double? = null,
    val saturation: Double? = null,
    val kelvin: Double? = null,
    val minimumKelvin: Double? = null,
    val maximumKelvin: Double? = null,
)

data class DashboardClimateState(
    val current: Double? = null,
    val target: Double? = null,
    val low: Double? = null,
    val high: Double? = null,
    val minimum: Double? = null,
    val maximum: Double? = null,
    val step: Double = 0.5,
    val supportsTarget: Boolean = false,
    val supportsRange: Boolean = false,
    val activity: String? = null,
)

enum class DashboardCommandPhase { Idle, Sending, AwaitingDevice, Failed, Unconfirmed }

internal fun Map<String, JsonElement>.number(key: String): Double? =
    (get(key) as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() }

internal fun Map<String, JsonElement>.text(key: String): String? = (get(key) as? JsonPrimitive)?.contentOrNull

internal fun Map<String, JsonElement>.strings(key: String): List<String> =
    (get(key) as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()

internal fun ResolvedEntity.lightState(): DashboardLightState {
    val a = state.attributes
    val modes = a.strings("supported_color_modes")
    val hs =
        (a["hs_color"] as? JsonArray)?.mapNotNull {
            (it as? JsonPrimitive)?.doubleOrNull?.takeIf(
                Double::isFinite,
            )
        }
    val rgb =
        (a["rgb_color"] as? JsonArray)?.mapNotNull {
            (it as? JsonPrimitive)?.doubleOrNull?.takeIf(
                Double::isFinite,
            )
        }
    val normalized =
        hs?.takeIf { it.size == 2 && it[0] in 0.0..360.0 && it[1] in 0.0..100.0 }
            ?: rgb?.takeIf { it.size == 3 && it.all { channel -> channel in 0.0..255.0 } }?.let { c ->
                val r = c[0] / 255
                val g = c[1] / 255
                val b = c[2] / 255
                val top = max(r, max(g, b))
                val delta = top - min(r, min(g, b))
                val hue =
                    when {
                        delta == 0.0 -> {
                            0.0
                        }

                        top == r -> {
                            60 * ((g - b) / delta % 6)
                        }

                        top == g -> {
                            60 *
                                ((b - r) / delta + 2)
                        }

                        else -> {
                            60 * ((r - g) / delta + 4)
                        }
                    }
                listOf((hue + 360) % 360, if (top == 0.0) 0.0 else delta / top * 100)
            }
    val minimum = a.number("min_color_temp_kelvin")?.takeIf { it > 0 }
    val maximum = a.number("max_color_temp_kelvin")?.takeIf { it > 0 }
    return DashboardLightState(
        supportsBrightness = modes.any { it !in setOf("onoff", "unknown") } || a.number("brightness") != null,
        supportsColor = modes.any { it in setOf("hs", "xy", "rgb", "rgbw", "rgbww") },
        supportsTemperature = "color_temp" in modes && minimum != null && maximum != null && minimum < maximum,
        colorMode = a.text("color_mode"),
        hue = normalized?.get(0),
        saturation = normalized?.get(1),
        kelvin = a.number("color_temp_kelvin"),
        minimumKelvin = minimum,
        maximumKelvin = maximum,
    )
}

internal fun ResolvedEntity.climateState(): DashboardClimateState {
    val a = state.attributes
    val features = a.number("supported_features")?.toInt() ?: 0
    return DashboardClimateState(
        current = a.number("current_temperature"),
        target = a.number("temperature"),
        low = a.number("target_temp_low"),
        high = a.number("target_temp_high"),
        minimum = a.number("min_temp"),
        maximum = a.number("max_temp"),
        step = a.number("target_temp_step")?.takeIf { it > 0 } ?: if (a.text("temperature_unit") == "°F") 1.0 else 0.5,
        supportsTarget = features and 1 != 0 || a.number("temperature") != null,
        supportsRange =
            features and 2 != 0 || (a.number("target_temp_low") != null && a.number("target_temp_high") != null),
        activity = a.text("hvac_action"),
    )
}

internal fun DashboardAction.explicit(entity: ResolvedEntity): DashboardAction =
    when (this) {
        DashboardAction.Primary -> {
            when (entity.state.entityId.substringBefore('.')) {
                "lock" -> {
                    require(entity.state.state in setOf("locked", "unlocked")) { "Choose Lock or Unlock explicitly" }
                    DashboardAction.SetPower(entity.state.state != "locked")
                }

                "cover" -> {
                    if (entity.state.state in setOf("open", "opening")) DashboardAction.Close else DashboardAction.Open
                }

                else -> {
                    require(entity.state.state in setOf("on", "off")) { "Power state is unknown" }
                    DashboardAction.SetPower(entity.state.state != "on")
                }
            }
        }

        else -> {
            this
        }
    }

internal fun DashboardAction.confirmedBy(entity: ResolvedEntity): Boolean {
    val s = entity.state
    val a = s.attributes

    fun near(
        actual: Double?,
        desired: Double,
        tolerance: Double,
    ) = actual != null && abs(actual - desired) <= tolerance
    return when (this) {
        is DashboardAction.SetPower -> {
            s.state ==
                if (s.entityId.startsWith("lock.")) {
                    if (on) "locked" else "unlocked"
                } else {
                    if (on) "on" else "off"
                }
        }

        is DashboardAction.SetPercentage -> {
            when (s.entityId.substringBefore('.')) {
                "light" -> {
                    if (value ==
                        0
                    ) {
                        s.state == "off"
                    } else {
                        s.state == "on" &&
                            near(a.number("brightness")?.times(100.0 / 255), value.toDouble(), 1.0)
                    }
                }

                "fan" -> {
                    near(
                        a.number("percentage"),
                        value.toDouble(),
                        (a.number("percentage_step")?.takeIf { it > 0 } ?: 1.0) / 2,
                    )
                }

                else -> {
                    near(a.number("current_position"), value.toDouble(), 1.0) && s.state !in setOf("opening", "closing")
                }
            }
        }

        is DashboardAction.SetTemperature -> {
            near(a.number("temperature"), value, entity.climateState().step / 2)
        }

        is DashboardAction.SetTemperatureRange -> {
            near(a.number("target_temp_low"), low, entity.climateState().step / 2) &&
                near(a.number("target_temp_high"), high, entity.climateState().step / 2)
        }

        is DashboardAction.SetHvacMode -> {
            s.state == mode
        }

        is DashboardAction.SetLightColor -> {
            val light = entity.lightState()
            val delta = light.hue?.let { abs(it - hue) }
            s.state == "on" && light.colorMode in setOf("hs", "xy", "rgb", "rgbw", "rgbww") &&
                (saturation <= 5 || (delta != null && min(delta, 360 - delta) <= 5)) &&
                near(light.saturation, saturation, 5.0)
        }

        is DashboardAction.SetLightTemperature -> {
            s.state == "on" && a.text("color_mode") == "color_temp" &&
                near(a.number("color_temp_kelvin"), kelvin, max(50.0, kelvin * .01))
        }

        DashboardAction.Open -> {
            s.state == "open" && (a.number("current_position")?.let { it >= 99 } ?: true)
        }

        DashboardAction.Close -> {
            s.state == "closed"
        }

        DashboardAction.Stop -> {
            s.state !in setOf("opening", "closing", "unknown", "unavailable")
        }

        DashboardAction.Primary -> {
            false
        }
    }
}
