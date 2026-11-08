package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState

/** Local preview fixtures use the production capability projection; they never send commands. */
object DashboardDevicePreviewFixtures {
    /** Synthetic room metadata projected through the same composer as production. */
    fun roomBlock(
        design: DashboardRoomDesign,
        summary: Boolean,
    ): DashboardDynamicBlockUiState {
        val bedroom = AreaInfo("fixture-bedroom", "Bedroom")
        val kitchen = AreaInfo("fixture-kitchen", "Kitchen")
        val living = AreaInfo("fixture-living", "Living Room")

        fun entity(
            id: String,
            title: String,
            state: String,
            area: AreaInfo,
            attributes: String,
        ): ResolvedEntity {
            val values =
                Json.parseToJsonElement(attributes).jsonObject +
                    ("friendly_name" to kotlinx.serialization.json.JsonPrimitive(title))
            return ResolvedEntity(
                EntityState(id, state, kotlinx.serialization.json.JsonObject(values)),
                null,
                null,
                area,
            )
        }
        val entities =
            listOf(
                entity("light.desk", "Govee desk lamp", "off", bedroom, """{"supported_color_modes":["onoff"]}"""),
                entity(
                    "fan.bedroom",
                    "Bedroom fan",
                    "on",
                    bedroom,
                    """{"percentage":40,"percentage_step":20,"supported_features":1}""",
                ),
                entity(
                    "sensor.temperature",
                    "Temperature",
                    "22.5",
                    bedroom,
                    """{"unit_of_measurement":"°C","device_class":"temperature"}""",
                ),
                entity("media_player.monitor", "32″ Smart Monitor M9", "idle", living, "{}"),
                entity(
                    "light.pendant",
                    "Pendant",
                    "on",
                    living,
                    """{"brightness":184,"supported_color_modes":["brightness"]}""",
                ),
            ).associateBy { it.state.entityId }
        val factory = DashboardEntityCardFactory(DashboardEntityResolver())
        val composer = DashboardDynamicComposer(factory, DashboardEntityResolver())
        composer.update(entities, listOf(bedroom, kitchen, living), false)
        val definition =
            DashboardDynamicBlockDefinition(
                source = DashboardDynamicSource(DashboardDynamicSourceKind.Rooms),
                presentation =
                    if (summary) {
                        DashboardDynamicPresentation.RoomSummaries
                    } else {
                        DashboardDynamicPresentation.ExpandedRooms
                    },
                roomPresentation = DashboardDynamicPresentation.Compact,
                roomDesign = design,
                roomsCollapsible = true,
                roomLayout =
                    DashboardResponsiveLayout(
                        phone = DashboardBreakpointLayout(DashboardLayoutFlow.Stack, 1),
                        smallTablet = DashboardBreakpointOverride(DashboardLayoutFlow.Wrap, 2),
                    ),
                deviceLayout = dynamicLayout(DashboardDynamicLayout.List),
            ).withFavorite("sensor.temperature", true)
        val structure = composer.compose("fixture-rooms", definition)
        val cards =
            DashboardCardProjector(
                factory,
            ).project(structure.items, entities, emptyMap()).associateBy { it.itemId }
        return composer.present(structure, cards, entities, false, DashboardCardSize.Small)
    }

    fun cards(phase: DashboardCommandPhase): List<DashboardCard> {
        val factory = DashboardEntityCardFactory(DashboardEntityResolver())

        fun card(
            id: String,
            title: String,
            state: String,
            variant: CardVariant,
            attributes: String,
        ): DashboardCard {
            val entity =
                ResolvedEntity(EntityState(id, state, Json.parseToJsonElement(attributes).jsonObject), null, null, null)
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
}
