package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DashboardOverviewProjectorTest {
    private val room = AreaInfo("room", "Room")

    private fun entity(
        id: String,
        state: String,
        attrs: String,
        area: AreaInfo? = room,
    ) = ResolvedEntity(EntityState(id, state, Json.parseToJsonElement(attrs).jsonObject), null, null, area)

    @Test
    fun distinguishesPartialAndStaleFromClear() {
        val light = entity("light.lamp", "on", "{}")
        val safety = entity("binary_sensor.smoke", "off", """{"device_class":"smoke"}""")
        val battery = entity("sensor.battery", "unknown", """{"device_class":"battery","unit_of_measurement":"%"}""")
        val projection =
            projectDashboardOverview(listOf(light, safety, battery), DashboardOverviewPreferences(), false, false)
        assertEquals(1, projection.lights.count)
        assertTrue(projection.attentionIncomplete)
        assertFalse(projection.hideAttention)
        val clear = projectDashboardOverview(listOf(safety), DashboardOverviewPreferences(), false, false)
        assertTrue(clear.hideAttention)
        assertFalse(clear.copy(stale = true).hideAttention)
        assertFalse(projectDashboardOverview(emptyList(), DashboardOverviewPreferences(), false, false).hideAttention)
    }

    @Test
    fun temperaturesPreferStableSensorAndPreserveMissingOverride() {
        val first = entity("sensor.a", "20", """{"device_class":"temperature","unit_of_measurement":"°C"}""")
        val second = entity("sensor.b", "21", """{"device_class":"temperature","unit_of_measurement":"°C"}""")
        val climate = entity("climate.room", "heat", """{"current_temperature":19}""")
        val normal =
            projectDashboardOverview(listOf(second, climate, first), DashboardOverviewPreferences(), false, false)
        assertEquals("20", normal.temperatures.single().value)
        val missing = DashboardOverviewEntityRef("entity:sensor.gone", "sensor.gone")
        val prefs =
            DashboardOverviewPreferences(
                glance =
                    DashboardGlancePreferences(
                        temperatureSourcesByArea =
                            mapOf("room" to missing),
                    ),
            )
        val override = projectDashboardOverview(listOf(first, climate), prefs, false, false)
        assertEquals(null, override.temperatures.single().value)
        assertEquals("sensor.gone", override.temperatures.single().sourceEntityId)
    }

    @Test
    fun manuallyPairedOpeningsAreConservative() {
        val contact = entity("binary_sensor.door", "unknown", """{"device_class":"door"}""")
        val cover = entity("cover.garage", "closed", """{"device_class":"garage"}""")
        val pair =
            DashboardOpeningPair(
                "pair",
                DashboardOverviewEntityRef(contact.dynamicIdentity(), contact.state.entityId),
                DashboardOverviewEntityRef(cover.dynamicIdentity(), cover.state.entityId),
            )
        val prefs = DashboardOverviewPreferences(glance = DashboardGlancePreferences(openingPairs = listOf(pair)))
        val result = projectDashboardOverview(listOf(contact, cover), prefs, false, false)
        assertEquals(0, result.openings.count)
        assertTrue(result.openings.incomplete)
        val moving =
            projectDashboardOverview(
                listOf(contact, cover.copy(state = cover.state.copy(state = "opening"))),
                prefs,
                false,
                false,
            )
        assertEquals(1, moving.openings.count)
        assertFalse(moving.openings.incomplete)
    }

    @Test
    fun excludesGroupsAndShowsPersistentSafetyExclusionWarning() {
        val group = entity("light.group", "on", """{"entity_id":["light.one"]}""")
        val light = entity("light.one", "off", "{}")
        val smoke = entity("binary_sensor.smoke", "off", """{"device_class":"smoke"}""")
        val prefs =
            DashboardOverviewPreferences(
                attention =
                    DashboardAttentionPreferences(
                        excludedCategories = listOf(DashboardAttentionCategory.Smoke),
                    ),
            )
        val result = projectDashboardOverview(listOf(group, light, smoke), prefs, false, false)
        assertEquals(0, result.lights.count)
        assertTrue(result.lights.supported)
        assertTrue(result.alertsExcluded)
        assertFalse(result.hideAttention)
    }

    @Test
    fun registryIdentitySurvivesRenameButNotEntityIdReuse() {
        val old = entity("light.old", "on", "{}").copy(registry = EntityRegistryEntry("light.old", "serial", "demo"))
        val renamed =
            entity(
                "light.new",
                "on",
                "{}",
            ).copy(registry = EntityRegistryEntry("light.new", "serial", "demo"))
        val replacement =
            entity(
                "light.old",
                "on",
                "{}",
            ).copy(registry = EntityRegistryEntry("light.old", "different", "demo"))
        val prefs =
            DashboardOverviewPreferences(
                glance =
                    DashboardGlancePreferences(
                        excludedEntities =
                            listOf(
                                DashboardOverviewEntityRef(old.dynamicIdentity(), old.state.entityId),
                            ),
                    ),
            )
        val result = projectDashboardOverview(listOf(renamed, replacement), prefs, false, false)
        assertEquals(1, result.lights.count)
    }

    @Test
    fun outOfScopePairsDoNotCreatePhantomOpeningsAndMissingOverrideRemains() {
        val outside = AreaInfo("other", "Other")
        val contact = entity("binary_sensor.door", "on", """{"device_class":"door"}""", outside)
        val cover = entity("cover.garage", "closed", """{"device_class":"garage"}""", outside)
        val pair =
            DashboardOpeningPair(
                "pair",
                DashboardOverviewEntityRef(contact.dynamicIdentity(), contact.state.entityId),
                DashboardOverviewEntityRef(cover.dynamicIdentity(), cover.state.entityId),
            )
        val missing = DashboardOverviewEntityRef("entity:sensor.gone", "sensor.gone")
        val prefs =
            DashboardOverviewPreferences(
                glance =
                    DashboardGlancePreferences(
                        openingPairs = listOf(pair),
                        temperatureSourcesByArea = mapOf(room.id to missing),
                    ),
            )
        val result =
            projectDashboardOverview(emptyList(), prefs, false, false, listOf(contact, cover), listOf(room), true)
        assertFalse(result.openings.supported)
        assertEquals("sensor.gone", result.temperatures.single().sourceEntityId)
        assertEquals(null, result.temperatures.single().value)
    }

    @Test
    fun thermostatFallbackUsesOnlyCurrentTemperatureAndAuthoritativeUnits() {
        val climate = entity("climate.room", "heat", """{"current_temperature":19,"temperature":25}""")
        val noUnit = projectDashboardOverview(listOf(climate), DashboardOverviewPreferences(), false, false)
        assertEquals(null, noUnit.temperatures.single().value)
        val system =
            projectDashboardOverview(
                listOf(climate),
                DashboardOverviewPreferences(),
                false,
                false,
                systemTemperatureUnit = "°C",
            )
        assertEquals("19", system.temperatures.single().value)
        assertEquals("°C", system.temperatures.single().unit)
        val invalid =
            climate.copy(
                state =
                    climate.state.copy(
                        attributes =
                            Json
                                .parseToJsonElement(
                                    """{"current_temperature":19,"temperature_unit":"invalid"}""",
                                ).jsonObject,
                    ),
            )
        assertEquals(
            null,
            projectDashboardOverview(
                listOf(invalid),
                DashboardOverviewPreferences(),
                false,
                false,
                systemTemperatureUnit = "°C",
            ).temperatures.single().value,
        )
        val wrongSensor = entity("sensor.invalid", "20", """{"device_class":"temperature","unit_of_measurement":"V"}""")
        val fallback =
            projectDashboardOverview(
                listOf(wrongSensor, climate),
                DashboardOverviewPreferences(),
                false,
                false,
                systemTemperatureUnit = "°C",
            )
        assertEquals("climate.room", fallback.temperatures.single().sourceEntityId)
        val manual =
            DashboardOverviewPreferences(
                glance =
                    DashboardGlancePreferences(
                        temperatureSourcesByArea =
                            mapOf(
                                room.id to
                                    DashboardOverviewEntityRef(
                                        wrongSensor.dynamicIdentity(),
                                        wrongSensor.state.entityId,
                                    ),
                            ),
                    ),
            )
        assertEquals(
            null,
            projectDashboardOverview(
                listOf(wrongSensor, climate),
                manual,
                false,
                false,
                systemTemperatureUnit = "°C",
            ).temperatures.single().value,
        )
    }
}
