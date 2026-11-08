package pl.onegeekypal.homepilot.dashboard

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DashboardOverviewClassificationTest {
    private fun entity(
        id: String,
        state: String,
        attributes: String,
    ) = EntityState(id, state, Json.parseToJsonElement(attributes).jsonObject)

    @Test
    fun batteryThresholdsAndUnits() {
        fun battery(
            state: String,
            unit: String = "%",
        ) = entity(
            "sensor.battery",
            state,
            """{"device_class":"battery","unit_of_measurement":"$unit"}""",
        )
        assertEquals(OverviewReading.Active, overviewBatteryReading(battery("20"), 20.0))
        assertEquals(OverviewReading.Clear, overviewBatteryReading(battery("20.1"), 20.0))
        assertEquals(OverviewReading.Active, overviewBatteryReading(battery("20.1"), 21.0))
        assertEquals(OverviewReading.Unknown, overviewBatteryReading(battery("NaN"), 20.0))
        assertEquals(OverviewReading.Unknown, overviewBatteryReading(battery("101"), 20.0))
        assertNull(overviewBatteryReading(battery("3.2", "V"), 20.0))
        assertFailsWith<IllegalArgumentException> { overviewBatteryReading(battery("20"), Double.NaN) }
        assertEquals(
            OverviewReading.Active,
            overviewBatteryReading(
                entity("binary_sensor.low", "on", """{"device_class":"battery"}"""),
                20.0,
            ),
        )
    }

    @Test
    fun openingTypesAndConservativePairs() {
        val contact = entity("binary_sensor.door", "off", """{"device_class":"door"}""")
        val cover = entity("cover.garage", "closing", """{"device_class":"garage"}""")
        val blind = entity("cover.blind", "open", """{"device_class":"blind"}""")
        assertEquals(OverviewReading.Clear, overviewOpeningReading(contact))
        assertEquals(OverviewReading.Active, overviewOpeningReading(cover))
        assertNull(overviewOpeningKind(blind))
        assertEquals(OverviewReading.Unknown, overviewPairedReading(OverviewReading.Clear, OverviewReading.Unknown))
        assertEquals(OverviewReading.Active, overviewPairedReading(OverviewReading.Unknown, OverviewReading.Active))
    }

    @Test
    fun safetyRequiresSupportedClassAndKnownState() {
        val smoke = entity("binary_sensor.smoke", "unavailable", """{"device_class":"smoke"}""")
        assertEquals(OverviewReading.Unknown, overviewSafetyReading(smoke))
        assertEquals(OverviewReading.Active, overviewSafetyReading(smoke.copy(state = "on")))
        assertNull(overviewSafetyReading(smoke.copy(entityId = "sensor.smoke")))
    }
}
