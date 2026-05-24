package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Textsms
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.android.viewmodel.AndroidSharedViewModels
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel

@FlowPreview
@Composable
fun MainPageView() {
    val sharedViewModels: AndroidSharedViewModels = viewModel()
    val appViewModel: AuthViewModel = sharedViewModels.appViewModel
    val homeViewModel: HomeViewModel = sharedViewModels.homeViewModel
    val discoveryViewModel: DiscoveryViewModel = sharedViewModels.discoveryViewModel
    val connectionState by homeViewModel.connectionState.collectAsState()
    val isConfigured by homeViewModel.isConfigured.collectAsState()
    val reauthRequired by appViewModel.reauthRequired.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedAreaId by remember { mutableStateOf<String?>(null) }
    var showAddDeviceSheet by remember { mutableStateOf(false) }
    var showReauthDiscovery by remember { mutableStateOf(false) }
    val areas by homeViewModel.areas.collectAsState()
    val favouriteDevices by homeViewModel.favouriteDevices.collectAsState()
    val devices by homeViewModel.devices.collectAsState()

    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionState.Disconnected) {
            homeViewModel.startDashboard()
        }
    }

    // ── Session-expired dialog ─────────────────────────────────────────────
    // Shown whenever the stored refresh token is invalid/revoked/expired and
    // the repository cannot silently obtain a new access token.
    if (reauthRequired) {
        AlertDialog(
            onDismissRequest = { appViewModel.clearReauthRequired() },
            title = { Text("Session Expired") },
            text = {
                Text(
                    "Your session has expired or was revoked. " +
                        "Please log in again to continue controlling your home."
                )
            },
            confirmButton = {
                Button(onClick = {
                    appViewModel.clearReauthRequired()
                    showReauthDiscovery = true
                }) {
                    Text("Log In Again")
                }
            },
            dismissButton = {
                TextButton(onClick = { appViewModel.clearReauthRequired() }) {
                    Text("Dismiss")
                }
            },
        )
    }

    // ── Re-auth discovery sheet ────────────────────────────────────────────
    if (showReauthDiscovery) {
        DiscoveryBottomSheet(
            discoveryViewModel = discoveryViewModel,
            appViewModel = appViewModel,
            onDismiss = { showReauthDiscovery = false },
        )
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.ViewModule, contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.ViewModule, contentDescription = null) },
                    label = { Text("Registries") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Warning, contentDescription = null) },
                    label = { Text("Servers") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Textsms, contentDescription = null) },
                    label = { Text("Messages") }
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("Profile") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (selectedTab) {
                0 -> if (isConfigured) HomeContent(
                    areas = areas,
                    selectedAreaId = selectedAreaId,
                    onSelectArea = { selectedAreaId = it },
                    favouriteDevices = favouriteDevices,
                    devices = devices,
                    homeViewModel = homeViewModel,
                    showAddDeviceSheet = showAddDeviceSheet,
                    onShowAddDeviceSheetChange = { showAddDeviceSheet = it }
                ) else NotConfiguredContent()

                1 -> RegistriesPlaceholder()
                2 -> if (isConfigured) ServersView(discoveryViewModel = discoveryViewModel)
                     else NotConfiguredContent()
                3 -> MessagesPlaceholder()
                4 -> HAProfileView(
                    homeViewModel = homeViewModel,
                    discoveryViewModel = discoveryViewModel,
                    appViewModel = appViewModel,
                )
                else -> {}
            }
        }
    }
}

@Composable
fun RegistriesPlaceholder() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "Registries")
    }
}
