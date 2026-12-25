package pl.onegeekypal.homepurser.homeassistant.presentation

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

class MockHomeAssistantViewModel : HomeAssistantViewModel(skipSessionRestore = true) {
    private val mockAreas =
        listOf(
            AreaInfo(id = "living_room", name = "Living Room", icon = "mdi:sofa"),
            AreaInfo(id = "bedroom", name = "Bedroom", icon = "mdi:bed"),
            AreaInfo(id = "kitchen", name = "Kitchen", icon = "mdi:silverware-fork-knife"),
        )
    private val mockDevices =
        listOf(
            DeviceRegistryEntry(id = "device_hue_bridge", name = "Hue Bridge", areaId = "living_room"),
            DeviceRegistryEntry(id = "device_thermostat", name = "Thermostat", areaId = "bedroom"),
        )
    private val mockEntities =
        listOf(
            EntityRegistryEntry(
                entityId = "light.living_room",
                uniqueId = "preview_light_1",
                platform = "hue",
                deviceId = "device_hue_bridge",
                name = "Living Room Light",
            ),
            EntityRegistryEntry(
                entityId = "climate.bedroom",
                uniqueId = "preview_climate_1",
                platform = "mock",
                deviceId = "device_thermostat",
                name = "Bedroom Thermostat",
            ),
        )

    @NativeCoroutinesState
    override val isConfigured: StateFlow<Boolean> =
        KmpMutableStateFlow(viewModelScope, true).asStateFlow()

    @NativeCoroutinesState
    override val connectionState: StateFlow<ConnectionState> =
        KmpMutableStateFlow<ConnectionState>(viewModelScope, ConnectionState.Connected).asStateFlow()

    @NativeCoroutinesState
    override val areas: StateFlow<List<AreaInfo>> =
        KmpMutableStateFlow(viewModelScope, mockAreas).asStateFlow()

    @NativeCoroutinesState
    override val devices: StateFlow<List<DeviceRegistryEntry>> =
        KmpMutableStateFlow(viewModelScope, mockDevices).asStateFlow()

    @NativeCoroutinesState
    override val entities: StateFlow<List<EntityRegistryEntry>> =
        KmpMutableStateFlow(viewModelScope, mockEntities).asStateFlow()

    override fun reconnect() = Unit

    override fun restartSession() = Unit

    override fun startSessionRestore() = Unit
}
