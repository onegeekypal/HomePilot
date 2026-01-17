package pl.onegeekypal.homepilot.homeassistant

import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class RegistrySerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun testAreaInfoSerialization() {
        val areaJson = """
            {
                "id": "living_room",
                "name": "Living Room",
                "icon": "mdi:sofa",
                "aliases": ["lounge"]
            }
        """.trimIndent()

        val area = json.decodeFromString<AreaInfo>(areaJson)
        
        assertEquals("living_room", area.id)
        assertEquals("Living Room", area.name)
        assertEquals("mdi:sofa", area.icon)
        assertEquals(1, area.aliases.size)
        assertEquals("lounge", area.aliases[0])
    }

    @Test
    fun testDeviceRegistryEntrySerialization() {
        val deviceJson = """
            {
                "id": "device123",
                "area_id": "living_room",
                "config_entries": ["entry1"],
                "connections": [],
                "identifiers": [],
                "manufacturer": "TestManufacturer",
                "model": "TestModel",
                "name": "Test Device"
            }
        """.trimIndent()

        val device = json.decodeFromString<DeviceRegistryEntry>(deviceJson)
        
        assertEquals("device123", device.id)
        assertEquals("living_room", device.areaId)
        assertEquals("TestManufacturer", device.manufacturer)
        assertEquals("TestModel", device.model)
        assertEquals("Test Device", device.name)
    }

    @Test
    fun testEntityRegistryEntrySerialization() {
        val entityJson = """
            {
                "entity_id": "light.living_room",
                "unique_id": "unique123",
                "platform": "mqtt",
                "area_id": "living_room",
                "device_id": "device123",
                "name": "Living Room Light"
            }
        """.trimIndent()

        val entity = json.decodeFromString<EntityRegistryEntry>(entityJson)
        
        assertEquals("light.living_room", entity.entityId)
        assertEquals("unique123", entity.uniqueId)
        assertEquals("mqtt", entity.platform)
        assertEquals("living_room", entity.areaId)
        assertEquals("device123", entity.deviceId)
        assertEquals("Living Room Light", entity.name)
    }

    @Test
    fun testDeviceRegistryEntryWithMinimalData() {
        val deviceJson = """
            {
                "id": "device456",
                "config_entries": [],
                "connections": [],
                "identifiers": []
            }
        """.trimIndent()

        val device = json.decodeFromString<DeviceRegistryEntry>(deviceJson)
        
        assertEquals("device456", device.id)
        // areaId is nullable and should be null when not provided
        assertEquals(null, device.areaId)
    }

    @Test
    fun testEntityRegistryEntryWithMinimalData() {
        val entityJson = """
            {
                "entity_id": "sensor.test",
                "unique_id": "unique456",
                "platform": "test_platform"
            }
        """.trimIndent()

        val entity = json.decodeFromString<EntityRegistryEntry>(entityJson)
        
        assertEquals("sensor.test", entity.entityId)
        assertEquals("unique456", entity.uniqueId)
        assertEquals("test_platform", entity.platform)
    }
}
