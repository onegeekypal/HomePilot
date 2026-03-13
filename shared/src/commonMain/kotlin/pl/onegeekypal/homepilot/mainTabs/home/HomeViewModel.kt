package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.coroutineScope
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.onegeekypal.homepilot.BuildKonfig
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantClient
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow


open class HomeViewModel internal constructor(
    client: HomeAssistantClient? = null,
) : ViewModel() {
    constructor() : this(client = null)

    private val homeAssistantClient: HomeAssistantClient = client ?: HomeAssistantClient(
        host = "192.168.0.150",
        port = 8123,
        token = BuildKonfig.homeAssistantToken,
        scope = viewModelScope.coroutineScope,
    )


    // All entities are owned by the WebSocket API now; expose a list view for UI.
    // Rest api integration
    private val _allEntities: MutableStateFlow<List<EntityState>> =
        KmpMutableStateFlow(viewModelScope, emptyList())


    @NativeCoroutinesState
    open val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()


    // WebSocket integration
    @NativeCoroutinesState
    open val connectionState: StateFlow<ConnectionState> = homeAssistantClient.connectionState

    open val favouritesHandler = HomeFavouritesHandler(homeAssistantClient.ws.devices, viewModelScope)

    @NativeCoroutinesState
    open val favouriteDevices: StateFlow<List<DeviceRegistryEntry>> = favouritesHandler.favouriteDevices

    // Expose registry StateFlows from WebSocket API
    @NativeCoroutinesState
    open val areas: StateFlow<List<AreaInfo>> = homeAssistantClient.ws.areas

    @NativeCoroutinesState
    open val devices: StateFlow<List<DeviceRegistryEntry>> = homeAssistantClient.ws.devices

    @NativeCoroutinesState
    open val entities: StateFlow<List<EntityRegistryEntry>> = homeAssistantClient.ws.entities

    @NativeCoroutines
    suspend fun fetchRegistries() {
        homeAssistantClient.ws.fetchAreaRegistry()
        homeAssistantClient.ws.fetchDeviceRegistry()
        homeAssistantClient.ws.fetchEntityRegistry()
    }

    @NativeCoroutines
    suspend fun startDashboard() {
        viewModelScope.launch {
            homeAssistantClient.ws.allEntities.collect { entities ->
                _allEntities.value = entities
            }
        }

        viewModelScope.launch {
            homeAssistantClient.ws.devices.collect { devices ->
                favouritesHandler.recalculateFavourites()
            }
        }

        viewModelScope.launch {
            // Connect and fetch initial registries once connected
            homeAssistantClient.ws.connectAndSubscribe()
            fetchRegistries()
        }

        // Notify dependent handlers of the change (they may also listen to websocket directly).
        viewModelScope.launch {
            homeAssistantClient.ws.entityStateUpdates.collect { updated ->
                updated?.let { updatedEntity ->
                    val current = _allEntities.value
                    val idx = current.indexOfFirst { it.entityId == updatedEntity.entityId }
                    if (idx >= 0) {
                        val newList = current.toMutableList()
                        newList[idx] = updatedEntity
                        _allEntities.value = newList
                    } else {
                        // If unknown entity, append it.
                        _allEntities.value = current + updatedEntity
                    }
                }
            }
        }

    }

    @NativeCoroutines
    suspend fun removeFavourite(deviceId: String) {
        favouritesHandler.removeFavourite(deviceId)
    }

    @NativeCoroutines
    suspend fun addFavourite(deviceId: String) {

        favouritesHandler.addFavourite(deviceId)
    }

    @NativeCoroutines
    suspend fun getFavourites(): List<String> {
        return favouritesHandler.getFavourites()
    }

    /**
     * Gets the area ID for an entity state by looking it up through entity and device registries.
     * Returns null if no area is found.
     */
    fun getAreaForEntityState(entityState: EntityState): String? {
        // First try to get area from entity state attributes
        val areaFromAttributes = entityState.getArea()
        if (areaFromAttributes != "Unassigned") {
            return areaFromAttributes
        }

        // Look up the entity in the entity registry
        val entity = entities.value.find { it.entityId == entityState.entityId }

        // If entity has area_id directly, use that
        entity?.areaId?.let { return it }

        // Otherwise, look up the device and get its area
        entity?.deviceId?.let { deviceId ->
            val device = devices.value.find { it.id == deviceId }
            return device?.areaId
        }

        return null
    }

    /**
     * Gets all entity states for a given device.
     * Matches entities in the entity registry by device_id and returns their current states.
     */
    fun getEntityStatesForDevice(device: DeviceRegistryEntry): List<EntityState> {
        // Find all entities that belong to this device
        val deviceEntities = entities.value.filter { it.deviceId == device.id }

        // Map to entity states
        return deviceEntities.mapNotNull { registryEntry ->
            allEntities.value.find { state -> state.entityId == registryEntry.entityId }
        }
    }


    open fun reconnect() {
        homeAssistantClient.ws.connectAndSubscribe()
    }
}
