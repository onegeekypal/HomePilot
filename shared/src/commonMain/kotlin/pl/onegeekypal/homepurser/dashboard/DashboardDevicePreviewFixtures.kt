@file:OptIn(kotlin.time.ExperimentalTime::class)

package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState

/** Local preview fixtures use the production capability projection; they never send commands. */
object DashboardDevicePreviewFixtures {
    fun cards(phase: DashboardCommandPhase): List<DashboardCard> {
        val factory = DashboardEntityCardFactory(DashboardEntityResolver())
        val changedAt =
            kotlin.time.Clock.System
                .now() - kotlin.time.Duration.parse("2h 14m")

        fun card(
            id: String,
            title: String,
            state: String,
            variant: CardVariant,
            attributes: String,
        ): DashboardCard {
            val entity =
                ResolvedEntity(
                    EntityState(
                        id,
                        state,
                        Json.parseToJsonElement(attributes).jsonObject,
                        changedAt,
                        changedAt,
                    ),
                    null,
                    null,
                    null,
                )
            val status =
                when (phase) {
                    DashboardCommandPhase.Idle -> CardActionStatus.Idle
                    DashboardCommandPhase.Sending, DashboardCommandPhase.AwaitingDevice -> CardActionStatus.Pending
                    else -> CardActionStatus.Failed
                }
            return factory
                .create(
                    DashboardItem(id, id, variant, 0),
                    entity,
                    CardActionState(
                        status,
                        if (phase ==
                            DashboardCommandPhase.Unconfirmed
                        ) {
                            "Outcome unknown. Check the device."
                        } else if (phase ==
                            DashboardCommandPhase.Failed
                        ) {
                            "Command rejected."
                        } else {
                            null
                        },
                        phase = phase,
                        canRetry =
                            phase == DashboardCommandPhase.Failed && !id.startsWith("lock."),
                    ),
                ).copy(title = title, semanticTitle = title)
        }
        return listOf(
            card(
                "light.pendant",
                "Pendant",
                "on",
                CardVariant.Brightness,
                """{"brightness":184,"supported_color_modes":["hs","color_temp"],"color_mode":"hs","hs_color":[32,65],"color_temp_kelvin":3000,"min_color_temp_kelvin":2000,"max_color_temp_kelvin":6500}""",
            ),
            card(
                "light.desk",
                "Desk lamp",
                "off",
                CardVariant.Brightness,
                """{"brightness":0,"supported_color_modes":["color_temp"],"min_color_temp_kelvin":2200,"max_color_temp_kelvin":6000}""",
            ),
            card("switch.coffee", "Coffee machine", "on", CardVariant.Toggle, "{}"),
            card(
                "fan.bedroom",
                "Bedroom fan",
                "on",
                CardVariant.Speed,
                """{"percentage":40,"percentage_step":20,"supported_features":1}""",
            ),
            card(
                "climate.living",
                "Living room",
                "heat",
                CardVariant.Thermostat,
                """{"temperature":21.5,"current_temperature":19.2,"temperature_unit":"°C","min_temp":7,"max_temp":30,"target_temp_step":0.5,"supported_features":1,"hvac_action":"heating","hvac_modes":["heat","cool","off"]}""",
            ),
            card(
                "cover.window",
                "Window blinds",
                "opening",
                CardVariant.Position,
                """{"current_position":65,"supported_features":15}""",
            ),
            card(
                "sensor.temperature",
                "Temperature",
                "22.5",
                CardVariant.Value,
                """{"unit_of_measurement":"°C","device_class":"temperature"}""",
            ),
            card("lock.front", "Front door", "locked", CardVariant.Security, "{}"),
            card("binary_sensor.motion", "Motion", "off", CardVariant.Status, """{"device_class":"motion"}"""),
            card("light.garage", "Garage", "unavailable", CardVariant.Toggle, "{}"),
            card(
                "climate.range",
                "Heat / cool",
                "heat_cool",
                CardVariant.Thermostat,
                """{"target_temp_low":19,"target_temp_high":24,"current_temperature":22,"temperature_unit":"°C","min_temp":7,"max_temp":30,"supported_features":2,"hvac_modes":["heat_cool","off"]}""",
            ),
            card(
                "climate.fahrenheit",
                "Fahrenheit",
                "heat",
                CardVariant.Thermostat,
                """{"temperature":72,"current_temperature":69,"temperature_unit":"°F","min_temp":45,"max_temp":86,"supported_features":1}""",
            ),
            card("lock.jammed", "Side door", "jammed", CardVariant.Security, "{}"),
            card(
                "climate.missing",
                "Missing target",
                "off",
                CardVariant.Thermostat,
                """{"supported_features":1,"hvac_modes":["heat","off"]}""",
            ),
            card(
                "light.toggle",
                "A light with a very long descriptive name",
                "off",
                CardVariant.Toggle,
                """{"supported_color_modes":["onoff"]}""",
            ),
            card("binary_sensor.door", "Patio contact", "on", CardVariant.Status, """{"device_class":"door"}"""),
        )
    }

    /** A plausible 24-hour history for a preview card, so graphs show in the gallery. */
    fun history(card: DashboardCard): WidgetHistory? {
        val buckets = HistoryShaping.BUCKETS
        return when (card.kind) {
            DashboardCardKind.Sensor, DashboardCardKind.Climate -> {
                val base = card.value ?: card.entityCard?.climate?.current ?: return null
                val points =
                    (0 until buckets).map { i ->
                        val t = i.toDouble() / buckets
                        kotlin.math.round((base - 1.2 + 1.6 * kotlin.math.sin(2 * kotlin.math.PI * t + 0.6)) * 10) / 10
                    } + base
                WidgetHistory(points.drop(1), points.min(), points.max(), emptyList())
            }

            DashboardCardKind.BinarySensor -> {
                WidgetHistory(
                    emptyList(),
                    null,
                    null,
                    listOf(HistorySpan(0.18, 0.21), HistorySpan(0.52, 0.6), HistorySpan(0.81, 0.83)) +
                        if (card.isOn == true) listOf(HistorySpan(0.97, 1.0)) else emptyList(),
                )
            }

            else -> {
                null
            }
        }
    }
}
