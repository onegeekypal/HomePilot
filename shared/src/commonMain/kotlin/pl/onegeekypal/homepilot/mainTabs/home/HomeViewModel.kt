package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModel
import com.rickclephas.kmp.observableviewmodel.ViewModelScope
import com.rickclephas.kmp.observableviewmodel.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform
import pl.onegeekypal.homepilot.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

/**
 * Shared ViewModel for the Home screen.
 *
 * Delegates all session management, client lifecycle, and data flows to
 * [HomeAssistantRepository], which is provided as a Koin singleton and therefore
 * shared across all ViewModels — ensuring a single WebSocket connection.
 *
 * @param repository              Injected by Koin in production; supply a custom instance in tests.
 * @param favouritesHandlerFactory  Factory lambda used to create [HomeFavouritesHandler].
 *                                In production the no-arg constructor resolves it via Koin;
 *                                in the mock/test constructor the default creates it directly,
 *                                so Koin is never required for previews or unit tests.
 */
open class HomeViewModel internal constructor(
    private val repository: HomeAssistantRepository,
    private val favouritesHandlerFactory: (
        StateFlow<List<DeviceRegistryEntry>>,
        ViewModelScope,
    ) -> HomeFavouritesHandler =
        { flow, scope -> HomeFavouritesHandler(flow, scope) },
) : ViewModel() {
    /**
     * No-arg constructor for platform callers (iOS SwiftUI, Android `viewModel()`).
     * Resolves [HomeAssistantRepository] and [HomeFavouritesHandler] from the Koin context,
     * which must be started before the first ViewModel is created.
     */
    constructor() : this(
        repository = KoinPlatform.getKoin().get(),
        favouritesHandlerFactory = { flow, scope ->
            KoinPlatform.getKoin().get { parametersOf(flow, scope) }
        },
    )

    /**
     * Backward-compat constructor used by [MockHomeViewModel].
     * Creates an isolated, non-restoring repository backed by a standalone scope.
     * Disables persisted-session storage so Koin is not required for previews or tests.
     *
     * NOTE: The [CoroutineScope] created here has no owner and is never explicitly cancelled.
     * This is intentional and acceptable for the preview/test use-case: the scope is
     * short-lived and the process (or the preview session) terminates before any meaningful
     * leak occurs. Do not use this constructor in production code.
     */
    internal constructor(skipSessionRestore: Boolean) : this(
        repository =
            HomeAssistantRepository(
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                skipSessionRestore = skipSessionRestore,
            ),
    )

    // ── Internal KMP state flows (observable from SwiftUI) ───────────────────

    private val _isConfigured = KmpMutableStateFlow<Boolean>(viewModelScope, false)
    private val _connectionState =
        KmpMutableStateFlow<ConnectionState>(
            viewModelScope,
            ConnectionState.Disconnected,
        )
    private val _areas = KmpMutableStateFlow<List<AreaInfo>>(viewModelScope, emptyList())
    private val _devices = KmpMutableStateFlow<List<DeviceRegistryEntry>>(viewModelScope, emptyList())
    private val _entities = KmpMutableStateFlow<List<EntityRegistryEntry>>(viewModelScope, emptyList())
    private val _allEntities = KmpMutableStateFlow<List<EntityState>>(viewModelScope, emptyList())

    // ── Public state ─────────────────────────────────────────────────────────

    @NativeCoroutinesState
    open val isConfigured: StateFlow<Boolean> = _isConfigured.asStateFlow()

    @NativeCoroutinesState
    open val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    @NativeCoroutinesState
    open val allEntities: StateFlow<List<EntityState>> = _allEntities.asStateFlow()

    @NativeCoroutinesState
    open val areas: StateFlow<List<AreaInfo>> = _areas.asStateFlow()

    @NativeCoroutinesState
    open val devices: StateFlow<List<DeviceRegistryEntry>> = _devices.asStateFlow()

    @NativeCoroutinesState
    open val entities: StateFlow<List<EntityRegistryEntry>> = _entities.asStateFlow()

    open val favouritesHandler: HomeFavouritesHandler = favouritesHandlerFactory(_devices, viewModelScope)

    @NativeCoroutinesState
    open val favouriteDevices: StateFlow<List<DeviceRegistryEntry>> = favouritesHandler.favouriteDevices

    // ── Collect repository flows into ViewModel-scoped flows ─────────────────

    init {
        viewModelScope.launch { repository.isConfigured.collect { _isConfigured.value = it } }
        viewModelScope.launch { repository.connectionState.collect { _connectionState.value = it } }
        viewModelScope.launch { repository.areas.collect { _areas.value = it } }
        viewModelScope.launch {
            repository.devices.collect { devices ->
                _devices.value = devices
                favouritesHandler.recalculateFavourites()
            }
        }
        viewModelScope.launch { repository.entities.collect { _entities.value = it } }
        viewModelScope.launch { repository.allEntities.collect { _allEntities.value = it } }
    }

    // ── Dashboard / registry helpers ──────────────────────────────────────────

    @NativeCoroutines
    suspend fun startDashboard() {
        repository.startSessionRestore()
        repository.reconnect()
    }

    @NativeCoroutines
    suspend fun fetchRegistries() {
        repository.fetchRegistries()
    }

    // ── Favourites ───────────────────────────────────────────────────────────

    @NativeCoroutines
    suspend fun removeFavourite(deviceId: String) {
        favouritesHandler.removeFavourite(deviceId)
    }

    @NativeCoroutines
    suspend fun addFavourite(deviceId: String) {
        favouritesHandler.addFavourite(deviceId)
    }

    @NativeCoroutines
    suspend fun getFavourites(): List<String> = favouritesHandler.getFavourites()

    // ── Registry helpers ──────────────────────────────────────────────────────

    fun getAreaForEntityState(entityState: EntityState): String? {
        val areaFromAttributes = entityState.getArea()
        if (areaFromAttributes != "Unassigned") return areaFromAttributes

        val entity = entities.value.find { it.entityId == entityState.entityId }
        entity?.areaId?.let { return it }
        entity?.deviceId?.let { deviceId ->
            return devices.value.find { it.id == deviceId }?.areaId
        }
        return null
    }

    fun getEntityStatesForDevice(device: DeviceRegistryEntry): List<EntityState> {
        val deviceEntities = entities.value.filter { it.deviceId == device.id }
        return deviceEntities.mapNotNull { registryEntry ->
            allEntities.value.find { state -> state.entityId == registryEntry.entityId }
        }
    }

    // ── Connection ────────────────────────────────────────────────────────────

    open fun restartSession() {
        repository.restartSession()
    }

    open fun startSessionRestore() {
        repository.startSessionRestore()
    }

    open fun reconnect() {
        repository.reconnect()
    }
}
