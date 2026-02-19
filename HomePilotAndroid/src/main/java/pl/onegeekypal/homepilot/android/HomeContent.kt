package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    areas: List<AreaInfo>,
    selectedAreaId: String?,
    onSelectArea: (String?) -> Unit,
    favouriteDevices: List<DeviceRegistryEntry>,
    devices: List<DeviceRegistryEntry>,
    homeViewModel: HomeViewModel,
    loginViewModel: LoginViewModel,
    showAddDeviceSheet: Boolean,
    onShowAddDeviceSheetChange: (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val displayedDevices =
        if (selectedAreaId != null) devices.filter { it.areaId == selectedAreaId } else favouriteDevices

    Column(modifier = Modifier.fillMaxSize()) {
        // Top actions
        Button(onClick = { onShowAddDeviceSheetChange(true) }, modifier = Modifier.padding(16.dp)) {
            Text("Add Favourite")
        }

        Button(onClick = { loginViewModel.signOut() }, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text("Logout")
        }

        // Area chips
        if (areas.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedAreaId == null,
                        onClick = { onSelectArea(null) },
                        label = { Text("Favourites") }
                    )
                }
                items(areas) { area ->
                    FilterChip(
                        selected = selectedAreaId == area.id,
                        onClick = { onSelectArea(area.id) },
                        label = { Text(area.name) }
                    )
                }
            }
        }

        // Devices list
        if (displayedDevices.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(displayedDevices) { device ->
                    DeviceCard(device = device)
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (selectedAreaId != null) {
                        "No devices in this area"
                    } else {
                        "No favourite devices"
                    }
                )
            }
        }

        if (showAddDeviceSheet) {
            ModalBottomSheet(onDismissRequest = { onShowAddDeviceSheetChange(false) }) {
                LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                    items(devices) { device ->
                        val isFavourite = favouriteDevices.any { it.id == device.id }
                        DeviceRow(
                            device = device,
                            isFavourite = isFavourite,
                            onToggleFavourite = { fav: Boolean ->
                                scope.launch {
                                    if (fav) {
                                        homeViewModel.addFavourite(device.id)
                                    } else {
                                        homeViewModel.removeFavourite(device.id)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
