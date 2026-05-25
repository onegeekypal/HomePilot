package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

class MockHomeViewModel : HomeViewModel(skipSessionRestore = true) {
    private val mockAreasList =
        listOf(
            AreaInfo(id = "living_room", name = "Living Room", icon = "mdi:sofa"),
            AreaInfo(id = "bedroom", name = "Bedroom", icon = "mdi:bed"),
            AreaInfo(id = "kitchen", name = "Kitchen", icon = "mdi:silverware-fork-knife"),
        )

    private val mockDevicesList =
        listOf(
            DeviceRegistryEntry(
                id = "device_hue_bridge",
                name = "Hue Bridge",
                manufacturer = "Philips",
                model = "Hue Bridge v2",
                areaId = "living_room",
                swVersion = "1.60.1",
            ),
            DeviceRegistryEntry(
                id = "device_nest_thermostat",
                name = "Thermostat",
                manufacturer = "Google",
                model = "Nest Learning Thermostat",
                areaId = "bedroom",
            ),
            DeviceRegistryEntry(
                id = "device_ikea_dimmer",
                name = "IKEA Dimmer",
                manufacturer = "IKEA",
                model = "TRADFRI on/off switch",
                areaId = "kitchen",
            ),
        )

    private val mockEntitiesList =
        listOf(
            EntityRegistryEntry(
                entityId = "light.living_room",
                uniqueId = "preview_light_1",
                platform = "hue",
                deviceId = "device_hue_bridge",
                areaId = "living_room",
                name = "Living Room Light",
                originalName = "Hue Bulb 1",
            ),
            EntityRegistryEntry(
                entityId = "climate.bedroom",
                uniqueId = "preview_climate_1",
                platform = "nest",
                deviceId = "device_nest_thermostat",
                areaId = "bedroom",
                name = "Bedroom Thermostat",
            ),
            EntityRegistryEntry(
                entityId = "sensor.temperature",
                uniqueId = "preview_sensor_1",
                platform = "nest",
                deviceId = "device_nest_thermostat",
                areaId = "bedroom",
                name = "Temperature",
            ),
        )

    @OptIn(ExperimentalTime::class)
    private val mockAllEntitiesList =
        listOf(
            EntityState(
                entityId = "light.living_room",
                state = "on",
                attributes = JsonObject(emptyMap()),
                lastChanged = Instant.parse("2023-01-01T00:00:00Z"),
                lastUpdated = Instant.parse("2023-01-01T00:00:00Z"),
            ),
            EntityState(
                entityId = "sensor.temperature",
                state = "22.5",
                attributes = JsonObject(emptyMap()),
                lastChanged = Instant.parse("2023-01-01T00:00:00Z"),
                lastUpdated = Instant.parse("2023-01-01T00:00:00Z"),
            ),
            EntityState(
                entityId = "climate.bedroom",
                state = "heat",
                attributes = JsonObject(emptyMap()),
                lastChanged = Instant.parse("2023-01-01T00:00:00Z"),
                lastUpdated = Instant.parse("2023-01-01T00:00:00Z"),
            ),
        )

    private val _connectionState = KmpMutableStateFlow<ConnectionState>(viewModelScope, ConnectionState.Connected)

    @NativeCoroutinesState
    override val isConfigured: StateFlow<Boolean> =
        KmpMutableStateFlow<Boolean>(viewModelScope, true).asStateFlow()

    @NativeCoroutinesState
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _areas = KmpMutableStateFlow(viewModelScope, mockAreasList)

    @NativeCoroutinesState
    override val areas: StateFlow<List<AreaInfo>> = _areas.asStateFlow()

    private val _devices = KmpMutableStateFlow(viewModelScope, mockDevicesList)

    @NativeCoroutinesState
    override val devices: StateFlow<List<DeviceRegistryEntry>> = _devices.asStateFlow()

    private val _entities = KmpMutableStateFlow(viewModelScope, mockEntitiesList)

    @NativeCoroutinesState
    override val entities: StateFlow<List<EntityRegistryEntry>> = _entities.asStateFlow()

    private val _allEntities = KmpMutableStateFlow(viewModelScope, mockAllEntitiesList)

    @NativeCoroutinesState
    override val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()

    // Expose the first device as a favourite for preview purposes
    private val _favouriteDevices = KmpMutableStateFlow(viewModelScope, listOf(mockDevicesList.first()))

    @NativeCoroutinesState
    override val favouriteDevices: StateFlow<List<DeviceRegistryEntry>> = _favouriteDevices.asStateFlow()

    override fun reconnect() {
        // No-op for mock
    }
}
