package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityState
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel
import java.util.Locale
import kotlin.time.ExperimentalTime

// Constants for device card layout
private const val ENTITY_CARD_HEIGHT_DP = 80
private const val ENTITY_CARD_SPACING_DP = 8
private const val GRID_COLUMNS = 2

/**
 * Extension function to get a user-friendly display name from an entity ID.
 * Converts "light.bedroom_lamp" to "Bedroom lamp"
 */
fun String.toDisplayName(): String {
    return this.split(".").lastOrNull()
        ?.replace("_", " ")
        ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        ?: this
}

@OptIn(ExperimentalTime::class, ExperimentalMaterial3Api::class)
@FlowPreview
@Composable
fun HomePage(
    loginViewModel: LoginViewModel,
) {
    val homeViewModel: HomeViewModel = viewModel()
    val connectionState by homeViewModel.connectionState.collectAsState()
    val favouriteDevices by homeViewModel.favouriteDevices.collectAsState()
    val devices by homeViewModel.devices.collectAsState()
    val areas by homeViewModel.areas.collectAsState()
    val scope = rememberCoroutineScope()

    // Controls visibility of the "Add device" sheet
    var showAddDeviceSheet by remember { mutableStateOf(false) }

    // Selected area filter
    var selectedAreaId by remember { mutableStateOf<String?>(null) }

    // Display devices based on selected area:
    // - If no area selected (null): show favourite devices
    // - If area selected: show ALL devices in that area (not just favourites)
    val displayedDevices = if (selectedAreaId != null) {
        devices.filter { it.areaId == selectedAreaId }
    } else {
        favouriteDevices
    }

    // Fetch registries on first load
    LaunchedEffect(Unit) {
        if (areas.isEmpty()) {
            homeViewModel.fetchRegistries()
        }
    }

    when (connectionState) {
        is ConnectionState.Connected -> {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar with actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showAddDeviceSheet = true }
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Favourite")
                    }

                    TextButton(
                        onClick = { loginViewModel.signOut() }
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Logout")
                    }
                }

                // Area filter chips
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
                                onClick = { selectedAreaId = null },
                                label = { Text("Favourites") }
                            )
                        }
                        items(areas) { area ->
                            FilterChip(
                                selected = selectedAreaId == area.id,
                                onClick = { selectedAreaId = area.id },
                                label = { Text(area.name) }
                            )
                        }
                    }
                }

                // Devices list (favourites or all devices in selected area)
                if (displayedDevices.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(displayedDevices) { device ->
                            DeviceCard(
                                device = device,
                                homeViewModel = homeViewModel
                            )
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
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Modal bottom sheet: shows when showAddDeviceSheet == true
                if (showAddDeviceSheet) {
                    ModalBottomSheet(onDismissRequest = { showAddDeviceSheet = false }) {
                        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                            item {
                                Text(
                                    text = "Choose a device to add to favourites",
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(bottom = 16.dp)
                                )
                            }
                            items(devices) { device ->
                                val isFavourite = favouriteDevices.any { it.id == device.id }
                                DeviceListItem(
                                    device = device,
                                    isFavourite = isFavourite,
                                    onToggleFavourite = {
                                        scope.launch {
                                            if (isFavourite) {
                                                homeViewModel.removeFavourite(device.id)
                                            } else {
                                                homeViewModel.addFavourite(device.id)
                                                showAddDeviceSheet = false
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

        is ConnectionState.Error -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(text = "Connection error occurred")
                Button(onClick = { homeViewModel.reconnect() }) {
                    Text(text = "Retry")
                }
            }
        }

        is ConnectionState.Disconnected -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Disconnected")
                Button(
                    onClick = {
                        scope.launch { homeViewModel.startDashboard() }
                    }) {
                    Text("Connect")
                }
            }
        }

        is ConnectionState.Connecting -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Connecting...")
            }
        }

        is ConnectionState.DataLoading -> {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Loading data...")
            }
        }
    }
}

@Composable
fun DeviceCard(
    device: DeviceRegistryEntry,
    homeViewModel: HomeViewModel
) {
    val deviceEntities = homeViewModel.getEntityStatesForDevice(device)
    val deviceName = device.nameByUser ?: device.name ?: "Unnamed Device"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Device header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = deviceName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (device.manufacturer != null && device.model != null) {
                        Text(
                            text = "${device.manufacturer} ${device.model}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (device.disabled) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Disabled",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            if (deviceEntities.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                // Entities grid - calculate height based on number of rows
                val numRows = (deviceEntities.size + GRID_COLUMNS - 1) / GRID_COLUMNS // Round up division
                // Multiply Dp by Float (numRows converted to Float) to avoid Int * Dp operator mismatch
                val gridHeight =
                    (ENTITY_CARD_HEIGHT_DP.dp * numRows.toFloat()) + (ENTITY_CARD_SPACING_DP.dp * (numRows - 1).coerceAtLeast(
                        0
                    ).toFloat())

                LazyVerticalGrid(
                    columns = GridCells.Fixed(GRID_COLUMNS),
                    modifier = Modifier.height(gridHeight),
                    horizontalArrangement = Arrangement.spacedBy(ENTITY_CARD_SPACING_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(ENTITY_CARD_SPACING_DP.dp),
                    userScrollEnabled = false  // Disable scrolling since parent scrolls
                ) {
                    items(deviceEntities) { entityState ->
                        EntityCard(entityState = entityState)
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "No entities available",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EntityCard(entityState: EntityState) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(ENTITY_CARD_HEIGHT_DP.dp),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = entityState.entityId.toDisplayName(),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = entityState.state,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun DeviceListItem(
    device: DeviceRegistryEntry,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit
) {
    val deviceName = device.nameByUser ?: device.name ?: "Unnamed Device"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleFavourite)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = deviceName,
                style = MaterialTheme.typography.bodyLarge
            )
            if (device.manufacturer != null && device.model != null) {
                Text(
                    text = "${device.manufacturer} ${device.model}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        TextButton(
            onClick = onToggleFavourite
        ) {
            Text(if (isFavourite) "Remove" else "Add")
        }
    }
    HorizontalDivider()
}
