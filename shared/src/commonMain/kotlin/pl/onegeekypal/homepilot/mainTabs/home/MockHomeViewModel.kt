package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Instant
import kotlinx.serialization.json.JsonObject
import pl.onegeekypal.homepilot.homeAssistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeAssistant.dataModels.DeviceState

class MockHomeViewModel : HomeViewModel() {
    private val _connectionState =
        MutableStateFlow<ConnectionState>(viewModelScope, ConnectionState.Disconnected)

    @NativeCoroutinesState
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _deviceStates =
        MutableStateFlow(viewModelScope, mockDeviceStates())

    @NativeCoroutinesState
    override val deviceStates: StateFlow<Map<String, DeviceState>> get() = _deviceStates

    init {
        _connectionState.value = ConnectionState.Connected
    }
    
    override fun reconnect() {
        // No-op for mock
    }

    private fun mockDeviceStates(): Map<String, DeviceState> {
        return mapOf(
            "light.living_room" to DeviceState(
                entityId = "light.living_room",
                state = "on",
                attributes = JsonObject(emptyMap()),
                lastChanged = Instant.parse("2023-01-01T00:00:00Z"),
                lastUpdated = Instant.parse("2023-01-01T00:00:00Z")
            ),
            "sensor.temperature" to DeviceState(
                entityId = "sensor.temperature",
                state = "22.5",
                attributes = JsonObject(emptyMap()),
                lastChanged = Instant.parse("2023-01-01T00:00:00Z"),
                lastUpdated = Instant.parse("2023-01-01T00:00:00Z")
            )
        )
    }
}