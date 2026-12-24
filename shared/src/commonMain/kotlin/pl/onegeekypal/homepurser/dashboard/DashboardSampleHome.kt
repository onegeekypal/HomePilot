@file:OptIn(ExperimentalTime::class)

package pl.onegeekypal.homepurser.dashboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState
import kotlin.math.PI
import kotlin.math.round
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime

/**
 * A small synthetic home for previews, UI tests and screenshots. It goes through the production
 * page composer, so what it shows is what a new user gets.
 * It is sample data: it is never connected to Home Assistant and never issues commands.
 */
internal object DashboardSampleHome {
    const val CONNECTION_ID = "sample-home"

    private val living = AreaInfo("living_room", "Living Room", icon = "mdi:sofa")
    private val kitchen = AreaInfo("kitchen", "Kitchen", icon = "mdi:fridge")
    private val bedroom = AreaInfo("bedroom", "Bedroom", icon = "mdi:bed")
    private val hallway = AreaInfo("hallway", "Hallway", icon = "mdi:door")
    private val bathroom = AreaInfo("bathroom", "Bathroom", icon = "mdi:shower")
    private val garage = AreaInfo("garage", "Garage")

    private class Sample(
        val entityId: String,
        val name: String,
        val state: String,
        val area: AreaInfo?,
        val attributes: String = "{}",
    )

    private val samples =
        listOf(
            Sample(
                "light.living_pendant",
                "Pendant",
                "on",
                living,
                """{"brightness":184,"supported_color_modes":["brightness"]}""",
            ),
            Sample(
                "light.living_floor_lamp",
                "Floor lamp",
                "off",
                living,
                """{"supported_color_modes":["color_temp"]}""",
            ),
            Sample(
                "cover.living_blinds",
                "Window blinds",
                "open",
                living,
                """{"current_position":100,"supported_features":15,"device_class":"blind"}""",
            ),
            Sample(
                "sensor.living_temperature",
                "Temperature",
                "21.4",
                living,
                """{"unit_of_measurement":"°C","device_class":"temperature","state_class":"measurement"}""",
            ),
            Sample(
                "sensor.living_humidity",
                "Humidity",
                "47",
                living,
                """{"unit_of_measurement":"%","device_class":"humidity","state_class":"measurement"}""",
            ),
            Sample("binary_sensor.living_window", "Window", "on", living, """{"device_class":"window"}"""),
            Sample(
                "light.kitchen_ceiling",
                "Ceiling light",
                "off",
                kitchen,
                """{"supported_color_modes":["brightness"]}""",
            ),
            Sample("switch.coffee_machine", "Coffee machine", "on", kitchen),
            Sample(
                "sensor.kitchen_temperature",
                "Temperature",
                "22.1",
                kitchen,
                """{"unit_of_measurement":"°C","device_class":"temperature","state_class":"measurement"}""",
            ),
            Sample("light.bedroom_desk_lamp", "Desk lamp", "off", bedroom, """{"supported_color_modes":["onoff"]}"""),
            Sample(
                "fan.bedroom",
                "Ceiling fan",
                "on",
                bedroom,
                """{"percentage":40,"percentage_step":20,"supported_features":1}""",
            ),
            Sample(
                "climate.bedroom",
                "Thermostat",
                "heat",
                bedroom,
                """{"current_temperature":20.5,"temperature":21,"hvac_modes":["off","heat","auto"],""" +
                    """"min_temp":7,"max_temp":30,"target_temp_step":0.5,"supported_features":1,"hvac_action":"heating"}""",
            ),
            Sample("lock.front_door", "Front door", "locked", hallway, """{"supported_features":0}"""),
            Sample("binary_sensor.front_door_contact", "Door", "off", hallway, """{"device_class":"door"}"""),
            Sample(
                "light.hallway",
                "Hallway light",
                "on",
                hallway,
                """{"brightness":120,"supported_color_modes":["brightness"]}""",
            ),
            Sample(
                "sensor.hallway_motion_battery",
                "Motion sensor battery",
                "12",
                hallway,
                """{"unit_of_measurement":"%","device_class":"battery","state_class":"measurement"}""",
            ),
            Sample("light.bathroom", "Mirror light", "off", bathroom, """{"supported_color_modes":["onoff"]}"""),
            Sample("binary_sensor.bathroom_leak", "Leak sensor", "off", bathroom, """{"device_class":"moisture"}"""),
            Sample(
                "sensor.bathroom_humidity",
                "Humidity",
                "64",
                bathroom,
                """{"unit_of_measurement":"%","device_class":"humidity","state_class":"measurement"}""",
            ),
            Sample("scene.movie_night", "Movie night", "2026-11-28T20:00:00+00:00", null),
            Sample("scene.good_night", "Good night", "2026-11-28T23:00:00+00:00", null),
            Sample("scene.morning", "Morning", "2026-11-29T07:00:00+00:00", null),
            Sample("script.leaving_home", "Leaving home", "off", null),
            Sample(
                "sensor.outdoor_temperature",
                "Outdoor temperature",
                "8.5",
                null,
                """{"unit_of_measurement":"°C","device_class":"temperature","state_class":"measurement"}""",
            ),
        )

    private val areas = listOf(living, kitchen, bedroom, hallway, bathroom, garage)

    val states: List<EntityState> =
        Clock.System.now().let { now ->
            samples.mapIndexed { index, sample ->
                val attributes =
                    Json.parseToJsonElement(sample.attributes).jsonObject +
                        ("friendly_name" to JsonPrimitive(sample.name))
                // Spread "last changed" over the past hours so "On for 2 h" style lines vary.
                val changed = now - (7 + index * 23 % 190).minutes
                EntityState(sample.entityId, sample.state, JsonObject(attributes), changed, changed)
            }
        }

    /** Fixed 24-hour histories, so graphs in previews and UI tests look like a lived-in home. */
    fun histories(): Map<String, WidgetHistory> {
        fun wave(
            base: Double,
            amplitude: Double,
            phase: Double,
        ): WidgetHistory {
            val points =
                (0 until HistoryShaping.BUCKETS).map { i ->
                    val t = i.toDouble() / HistoryShaping.BUCKETS
                    round((base + amplitude * sin(2 * PI * t + phase) + 0.3 * sin(9 * PI * t)) * 10) / 10
                }
            return WidgetHistory(points, points.min(), points.max(), emptyList())
        }

        fun spans(vararg ranges: Pair<Double, Double>) =
            WidgetHistory(emptyList(), null, null, ranges.map { HistorySpan(it.first, it.second) })
        val battery = (0 until HistoryShaping.BUCKETS).map { 14.0 - it / 24.0 }
        return mapOf(
            "sensor.living_temperature" to wave(20.8, 0.9, 0.4),
            "sensor.kitchen_temperature" to wave(21.6, 1.2, 1.1),
            "sensor.outdoor_temperature" to wave(6.5, 3.0, -1.2),
            "sensor.bathroom_humidity" to wave(58.0, 7.0, 2.0),
            "sensor.hallway_motion_battery" to WidgetHistory(battery, battery.min(), battery.max(), emptyList()),
            "climate.bedroom" to wave(20.2, 0.7, 0.2),
            "binary_sensor.living_window" to spans(0.30 to 0.36, 0.55 to 0.62, 0.93 to 1.0),
            "binary_sensor.front_door_contact" to spans(0.33 to 0.335, 0.70 to 0.71, 0.86 to 0.87),
            "binary_sensor.bathroom_leak" to spans(),
        )
    }

    private val registry: List<EntityRegistryEntry> =
        samples.map { sample ->
            EntityRegistryEntry(
                entityId = sample.entityId,
                uniqueId = "sample-${sample.entityId}",
                platform = "sample",
                areaId = sample.area?.id,
                name = sample.name,
            )
        }

    /** The sample home as a page source for [MockDashboardViewModel]. */
    fun pageSource(): DashboardPageSource =
        DashboardPageSource(
            connectionId = CONNECTION_ID,
            resolved = DashboardEntityResolver().resolve(states, registry, emptyList(), areas),
            areas = areas,
            isLoading = false,
            isConnected = true,
        )
}
