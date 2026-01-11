package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantClient
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceState
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class MockHomeViewModel : HomeViewModel() {
    override val homeAssistantClient: HomeAssistantClient
        get() = TODO("Not yet implemented")

    private val _connectionState: MutableStateFlow<ConnectionState> =
        com.rickclephas.kmp.observableviewmodel.MutableStateFlow(
            viewModelScope,
            ConnectionState.Connected
        )

    @NativeCoroutinesState
    override var connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()


    // Matches HomeViewModel API
    override fun reconnect() {
        // No-op for mock
    }

    @OptIn(ExperimentalTime::class)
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
