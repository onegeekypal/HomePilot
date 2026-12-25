package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

internal val groupDomains = setOf("light", "switch", "input_boolean", "fan")

internal fun ResolvedEntity.available(): Boolean =
    (state.state != "unavailable" && (state.state != "unknown" || state.entityId.startsWith("lock."))) &&
        registry?.disabled != true &&
        registry?.disabledBy == null &&
        device?.disabledBy == null &&
        device?.disabled != true

internal fun ResolvedEntity.discoverable(): Boolean =
    registry?.disabled != true && registry?.disabledBy == null && registry?.hiddenBy == null &&
        device?.disabledBy == null &&
        device?.disabled != true

internal fun ResolvedEntity.advanced(): Boolean = registry?.entityCategory in setOf("config", "diagnostic")

internal fun ResolvedEntity.groupMembers(): List<String>? =
    (state.attributes["entity_id"] as? JsonArray)?.mapNotNull {
        (it as? JsonPrimitive)?.contentOrNull
    }

internal fun DashboardEntityCardFactory.richestVariant(
    id: String,
    entity: ResolvedEntity?,
): CardVariant = capabilityVariants(id, entity).lastOrNull() ?: CardVariant.Status

internal fun DashboardEntityCardFactory.capabilityVariants(
    id: String,
    entity: ResolvedEntity?,
): List<CardVariant> {
    val attributes = entity?.state?.attributes.orEmpty()
    val features = (attributes["supported_features"] as? JsonPrimitive)?.intOrNull ?: 0

    fun feature(mask: Int) = features and mask != 0
    return supportedVariants(id).filter { variant ->
        when (variant) {
            CardVariant.Brightness -> {
                attributes.strings("supported_color_modes").any { it !in setOf("onoff", "unknown") } ||
                    attributes.number("brightness") != null
            }

            CardVariant.Speed -> {
                feature(1) || attributes["percentage"] != null
            }

            CardVariant.Position -> {
                feature(4) || attributes["current_position"] != null
            }

            CardVariant.Thermostat -> {
                feature(1) || feature(2) || attributes["temperature"] != null || attributes["target_temp_low"] != null
            }

            else -> {
                true
            }
        }
    }
}

internal fun DashboardEntityCardFactory.requireActionSupported(
    id: String,
    entity: ResolvedEntity?,
    action: DashboardAction,
) {
    require(entity?.available() == true) { "Entity is unavailable" }
    val domain = id.substringBefore('.')
    val variants = capabilityVariants(id, entity)
    val features =
        (entity.state.attributes["supported_features"] as? JsonPrimitive)?.intOrNull
    when (action) {
        is DashboardAction.SetPower -> {
            require(domain in groupDomains || domain == "lock") { "Power action is unsupported" }
        }

        is DashboardAction.SetLightColor -> {
            require(
                domain == "light" && entity.lightState().supportsColor && action.hue.isFinite() &&
                    action.hue in 0.0..360.0 &&
                    action.saturation.isFinite() &&
                    action.saturation in 0.0..100.0,
            ) { "Color is unsupported or invalid" }
        }

        is DashboardAction.SetLightTemperature -> {
            val light = entity.lightState()
            require(
                domain == "light" && light.supportsTemperature && action.kelvin.isFinite() &&
                    action.kelvin >= light.minimumKelvin!! &&
                    action.kelvin <= light.maximumKelvin!!,
            ) { "White temperature is unsupported or out of range" }
        }

        is DashboardAction.SetTemperatureRange -> {
            val climate = entity.climateState()
            require(
                domain == "climate" && climate.supportsRange && action.low.isFinite() && action.high.isFinite() &&
                    action.low < action.high &&
                    (climate.minimum == null || action.low >= climate.minimum) &&
                    (climate.maximum == null || action.high <= climate.maximum),
            ) { "Temperature range is unsupported or invalid" }
        }

        DashboardAction.Primary -> {
            require(domain in groupDomains || domain == "lock" || domain == "cover") { "No primary control" }
            if (domain == "cover") {
                val mask = if (entity.state.state in setOf("open", "opening")) 2 else 1
                require(features == null || features and mask != 0) { "Cover command is unsupported" }
            }
        }

        is DashboardAction.SetPercentage -> {
            require(
                variants.any { it in setOf(CardVariant.Brightness, CardVariant.Speed, CardVariant.Position) } &&
                    action.value in 0..100,
            ) { "Percentage control is unsupported" }
        }

        is DashboardAction.SetTemperature -> {
            require(
                domain == "climate" && entity.climateState().supportsTarget && action.value.isFinite(),
            ) { "Temperature control is unsupported" }
            val min =
                entity.state.attributes["min_temp"]
                    ?.jsonPrimitive
                    ?.doubleOrNull
            val max =
                entity.state.attributes["max_temp"]
                    ?.jsonPrimitive
                    ?.doubleOrNull
            require((min == null || action.value >= min) && (max == null || action.value <= max)) {
                "Temperature outside supported range"
            }
        }

        is DashboardAction.SetHvacMode -> {
            require(
                (entity.state.attributes["hvac_modes"] as? JsonArray)?.any {
                    (it as? JsonPrimitive)?.contentOrNull == action.mode
                } ==
                    true,
            ) { "HVAC mode is unsupported" }
        }

        DashboardAction.Open, DashboardAction.Close, DashboardAction.Stop -> {
            val mask =
                when (action) {
                    DashboardAction.Open -> 1
                    DashboardAction.Close -> 2
                    else -> 8
                }
            require(
                domain == "cover" && (features == null || features and mask != 0),
            ) { "Cover command is unsupported" }
        }
    }
}
