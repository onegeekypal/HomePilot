package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepilot.homeAssistant.HomeAssistantWebSocketRepository
import pl.onegeekypal.homepilot.homeAssistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeAssistant.dataModels.DeviceState


open class HomeViewModel : ViewModel() {
    private var homeAssistantWebSocketRepository: HomeAssistantWebSocketRepository

    private val _connectionState =
        MutableStateFlow<ConnectionState>(viewModelScope, ConnectionState.Disconnected)

    @NativeCoroutinesState
    open val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    // Use a map for device states keyed by entityId.
    private val _deviceStates =
        MutableStateFlow<Map<String, DeviceState>>(viewModelScope, emptyMap())

    @NativeCoroutinesState
    open val deviceStates: StateFlow<Map<String, DeviceState>> get() = _deviceStates

    open fun reconnect() {
        homeAssistantWebSocketRepository.connectAndSubscribe()
    }

    init {
        homeAssistantWebSocketRepository = HomeAssistantWebSocketRepository(
            _scope = viewModelScope.coroutineScope,
            "homeassistant.local",
            8123,
            _deviceStates = _deviceStates,
            _connectionState = _connectionState
        )

        homeAssistantWebSocketRepository.connectAndSubscribe()
    }

}

