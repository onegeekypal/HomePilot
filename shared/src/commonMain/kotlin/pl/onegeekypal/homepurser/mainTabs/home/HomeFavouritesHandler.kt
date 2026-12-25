package pl.onegeekypal.homepurser.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModelScope
import com.rickclephas.kmp.observableviewmodel.launch
import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.extensions.getOrEmpty
import io.github.xxfast.kstore.extensions.minus
import io.github.xxfast.kstore.extensions.plus
import io.github.xxfast.kstore.file.extensions.listStoreOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.files.Path
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.store.files
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

class HomeFavouritesHandler internal constructor(
    private val allDevicesFlow: StateFlow<List<DeviceRegistryEntry>>,
    private val scope: ViewModelScope,
    private val repository: HomeAssistantRepository,
) {
    private val _favouriteDevices: MutableStateFlow<List<DeviceRegistryEntry>> =
        KmpMutableStateFlow(scope, emptyList())

    @NativeCoroutinesState
    val favouriteDevices: StateFlow<List<DeviceRegistryEntry>> = _favouriteDevices.asStateFlow()

    private val stores = mutableMapOf<String, KStore<List<String>>>()
    private val mutex = Mutex()

    private fun store(connectionId: String): KStore<List<String>>? {
        require(connectionId.matches(Regex("[A-Za-z0-9_-]+")))
        val root = files ?: return null
        return stores.getOrPut(connectionId) { listStoreOf(file = Path("$root/favourite_devices_$connectionId.json")) }
    }

    init {
        scope.launch {
            repository.activeConnectionOwner.collect {
                _favouriteDevices.value = emptyList()
                if (it != null) recalculateFavourites()
            }
        }
    }

    @NativeCoroutines
    suspend fun recalculateFavourites() {
        val owner = repository.activeConnectionOwner.value ?: return
        val favouriteDevicesList = mutex.withLock { store(owner.connectionId)?.get() ?: emptyList() }
        if (repository.activeConnectionOwner.value != owner) return
        val filteredDevices =
            allDevicesFlow.value.filter { device ->
                favouriteDevicesList.contains(device.id)
            }
        _favouriteDevices.value = filteredDevices
    }

    @NativeCoroutines
    suspend fun addFavourite(deviceId: String) {
        val owner = repository.activeConnectionOwner.value ?: return
        mutex.withLock {
            if (repository.activeConnectionOwner.value == owner) store(owner.connectionId)?.plus(deviceId)
        }
        recalculateFavourites()
    }

    @NativeCoroutines
    suspend fun removeFavourite(deviceId: String) {
        val owner = repository.activeConnectionOwner.value ?: return
        mutex.withLock {
            if (repository.activeConnectionOwner.value == owner) store(owner.connectionId)?.minus(deviceId)
        }
        recalculateFavourites()
    }

    @NativeCoroutines
    suspend fun getFavourites(): List<String> {
        val owner = repository.activeConnectionOwner.value ?: return emptyList()
        val result = mutex.withLock { store(owner.connectionId)?.getOrEmpty() ?: emptyList() }
        return if (repository.activeConnectionOwner.value == owner) result else emptyList()
    }
}
