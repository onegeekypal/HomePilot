package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepilot.BuildKonfig
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantClient
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow


open class HomeViewModel() : ViewModel() {
    open val homeAssistantClient: HomeAssistantClient = HomeAssistantClient(
//        "192.168.0.150",
        "127.0.0.1",
        8123,
        BuildKonfig.homeAssistantToken,
        viewModelScope
    )

    // All devices are owned by the WebSocket API now; expose a list view for UI.
    // Rest api integration
    private val _allDevices: MutableStateFlow<List<DeviceState>> =
        KmpMutableStateFlow(viewModelScope, emptyList())


    @NativeCoroutinesState
    open val allDevices: StateFlow<List<DeviceState>> = _allDevices.asStateFlow()


    // WebSocket integration
    @NativeCoroutinesState
    open val connectionState: StateFlow<ConnectionState> = homeAssistantClient.connectionState

    open val favouritesHandler = HomeFavouritesHandler(allDevices, viewModelScope)

    @NativeCoroutinesState
    open val favouriteDevices: StateFlow<List<DeviceState>> = favouritesHandler.favouriteDevices

    @NativeCoroutines
    suspend fun startDashboard() {
        viewModelScope.launch {
            homeAssistantClient.ws.allDevices.collect { devices ->
                _allDevices.value = devices
            }
        }

        homeAssistantClient.ws.connectAndSubscribe()

        // Notify dependent handlers of the change (they may also listen to websocket directly).
        homeAssistantClient.ws.deviceStateUpdates.collect { updated ->
            updated?.let { updatedDevice ->
                val current = _allDevices.value
                val idx = current.indexOfFirst { it.entityId == updatedDevice.entityId }
                if (idx >= 0) {
                    val newList = current.toMutableList()
                    newList[idx] = updatedDevice
                    _allDevices.value = newList
                } else {
                    // If unknown entity, append it.
                    _allDevices.value = current + updatedDevice
                }
                favouritesHandler.recalculateFavourites()
            }
        }

    }

    @NativeCoroutines
    suspend fun removeFavourite(entityId: String) {
        favouritesHandler.removeFavourite(entityId)
    }

    @NativeCoroutines
    suspend fun addFavourite(entityId: String) {

        favouritesHandler.addFavourite(entityId)
    }

    @NativeCoroutines
    suspend fun getFavourites(): List<String> {
        return favouritesHandler.getFavourites()
    }


    open fun reconnect() {
        homeAssistantClient.ws.connectAndSubscribe()
    }
}
