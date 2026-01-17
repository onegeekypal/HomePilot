package pl.onegeekypal.homepilot.mainTabs.home

import com.rickclephas.kmp.nativecoroutines.NativeCoroutines
import com.rickclephas.kmp.nativecoroutines.NativeCoroutinesState
import com.rickclephas.kmp.observableviewmodel.ViewModelScope
import io.github.xxfast.kstore.KStore
import io.github.xxfast.kstore.extensions.getOrEmpty
import io.github.xxfast.kstore.extensions.minus
import io.github.xxfast.kstore.extensions.plus
import io.github.xxfast.kstore.file.extensions.listStoreOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.io.files.Path
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.store.files
import com.rickclephas.kmp.observableviewmodel.MutableStateFlow as KmpMutableStateFlow

class HomeFavouritesHandler(
    private val allDevicesFlow: StateFlow<List<DeviceRegistryEntry>>,
    private val scope: ViewModelScope,
) {


    private val _favouriteDevices: MutableStateFlow<List<DeviceRegistryEntry>> =
        KmpMutableStateFlow(scope, emptyList())

    @NativeCoroutinesState
    val favouriteDevices: StateFlow<List<DeviceRegistryEntry>> = _favouriteDevices.asStateFlow()


    private val favouriteLayoutStore: KStore<List<String>> = files?.let {
        listStoreOf(file = Path("$it/favourite_devices.json"))
    } ?: error("files path must not be null")

    @NativeCoroutines
    suspend fun recalculateFavourites() {
        val favouriteDevicesList = favouriteLayoutStore.get() ?: emptyList()
        val filteredDevices = allDevicesFlow.value.filter { device ->
            favouriteDevicesList.contains(device.id)
        }
        _favouriteDevices.value = filteredDevices
    }

    @NativeCoroutines
    suspend fun addFavourite(deviceId: String) {
        favouriteLayoutStore.plus(deviceId)
        recalculateFavourites()
    }

    @NativeCoroutines
    suspend fun removeFavourite(deviceId: String) {
        favouriteLayoutStore.minus(deviceId)
        recalculateFavourites()
    }

    @NativeCoroutines
    suspend fun getFavourites(): List<String> {
        return favouriteLayoutStore.getOrEmpty()
    }
}
