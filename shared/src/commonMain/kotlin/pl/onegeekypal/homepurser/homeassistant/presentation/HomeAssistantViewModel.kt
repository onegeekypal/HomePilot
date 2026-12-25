package pl.onegeekypal.homepurser.homeassistant.presentation

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/** UI-facing state for the active Home Assistant session and registries. */
open class HomeAssistantViewModel internal constructor(
    private val repository: HomeAssistantRepository,
) : ViewModel() {
    constructor() : this(KoinPlatform.getKoin().get<HomeAssistantRepository>())

    internal constructor(skipSessionRestore: Boolean) : this(
        HomeAssistantRepository(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            skipSessionRestore = skipSessionRestore,
        ),
    )

    private val _isConfigured = KmpMutableStateFlow(viewModelScope, false)
    private val _hasCompletedSessionRestore =
        KmpMutableStateFlow(viewModelScope, repository.hasCompletedSessionRestore.value)
    private val _connectionState =
        KmpMutableStateFlow<ConnectionState>(viewModelScope, ConnectionState.Disconnected)
    private val _areas = KmpMutableStateFlow<List<AreaInfo>>(viewModelScope, emptyList())
    private val _devices = KmpMutableStateFlow<List<DeviceRegistryEntry>>(viewModelScope, emptyList())
    private val _entities = KmpMutableStateFlow<List<EntityRegistryEntry>>(viewModelScope, emptyList())

    @NativeCoroutinesState
    open val isConfigured: StateFlow<Boolean> = _isConfigured.asStateFlow()

    @NativeCoroutinesState
    open val hasCompletedSessionRestore: StateFlow<Boolean> =
        _hasCompletedSessionRestore.asStateFlow()

    @NativeCoroutinesState
    open val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    @NativeCoroutinesState
    open val areas: StateFlow<List<AreaInfo>> = _areas.asStateFlow()

    @NativeCoroutinesState
    open val devices: StateFlow<List<DeviceRegistryEntry>> = _devices.asStateFlow()

    @NativeCoroutinesState
    open val entities: StateFlow<List<EntityRegistryEntry>> = _entities.asStateFlow()

    init {
        viewModelScope.launch { repository.isConfigured.collect { _isConfigured.value = it } }
        viewModelScope.launch {
            repository.hasCompletedSessionRestore.collect { _hasCompletedSessionRestore.value = it }
        }
        viewModelScope.launch { repository.connectionState.collect { _connectionState.value = it } }
        viewModelScope.launch { repository.areas.collect { _areas.value = it } }
        viewModelScope.launch { repository.devices.collect { _devices.value = it } }
        viewModelScope.launch { repository.entities.collect { _entities.value = it } }
    }

    @NativeCoroutines
    suspend fun fetchRegistries(): Unit = repository.fetchRegistries()

    open fun restartSession() = repository.restartSession()

    open fun startSessionRestore() = repository.startSessionRestore()

    open fun reconnect() = repository.reconnect()
}
