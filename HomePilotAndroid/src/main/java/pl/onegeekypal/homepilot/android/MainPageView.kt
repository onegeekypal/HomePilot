package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Textsms
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.android.viewmodel.AndroidSharedViewModels
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel
import pl.onegeekypal.homepilot.profile.ProfileViewModel

@FlowPreview
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPageView() {
    val sharedViewModels: AndroidSharedViewModels = viewModel()
    val appViewModel: AuthViewModel = sharedViewModels.appViewModel
    val homeViewModel: HomeViewModel = sharedViewModels.homeViewModel
    val discoveryViewModel: DiscoveryViewModel = sharedViewModels.discoveryViewModel
    val profileViewModel: ProfileViewModel = sharedViewModels.profileViewModel
    val agendaViewModel: AgendaViewModel = sharedViewModels.agendaViewModel

    val connectionState by homeViewModel.connectionState.collectAsState()
    val isConfigured by homeViewModel.isConfigured.collectAsState()
    val reauthRequired by appViewModel.reauthRequired.collectAsState()
    val currentUser by profileViewModel.currentUser.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedAreaId by remember { mutableStateOf<String?>(null) }
    var showAddDeviceSheet by remember { mutableStateOf(false) }
    var showReauthDiscovery by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }

    val areas by homeViewModel.areas.collectAsState()
    val favouriteDevices by homeViewModel.favouriteDevices.collectAsState()
    val devices by homeViewModel.devices.collectAsState()

    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionState.Disconnected) {
            homeViewModel.startDashboard()
        }
    }

    // Load profile once the WebSocket session is connected so that
    // fetchCurrentUser() has a live client. The TTL cache prevents redundant
    // network calls on subsequent reconnects within the 15-minute window.
    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionState.Connected) {
            profileViewModel.loadProfile()
        }
    }

    // ── Session-expired dialog ─────────────────────────────────────────────
    if (reauthRequired) {
        AlertDialog(
            onDismissRequest = { appViewModel.clearReauthRequired() },
            title = { Text("Session Expired") },
            text = {
                Text(
                    "Your session has expired or was revoked. " +
                        "Please log in again to continue controlling your home.",
                )
            },
            confirmButton = {
                Button(onClick = {
                    appViewModel.clearReauthRequired()
                    showReauthDiscovery = true
                }) { Text("Log In Again") }
            },
            dismissButton = {
                TextButton(onClick = { appViewModel.clearReauthRequired() }) { Text("Dismiss") }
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

    // ── Profile bottom sheet ───────────────────────────────────────────────
    if (showProfileSheet) {
        ProfileBottomSheet(
            profileViewModel = profileViewModel,
            homeViewModel = homeViewModel,
            discoveryViewModel = discoveryViewModel,
            appViewModel = appViewModel,
            onDismiss = { showProfileSheet = false },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("HomePilot") },
                actions = {
                    IconButton(onClick = { showProfileSheet = true }) {
                        UserAvatarView(
                            name = currentUser?.name,
                            imageUrl = profileViewModel.avatarUrl,
                            size = 32.dp,
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { androidx.compose.material3.Icon(Icons.Default.ViewModule, contentDescription = null) },
                    label = { Text("Home") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { androidx.compose.material3.Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text("Agenda") },
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { androidx.compose.material3.Icon(Icons.Default.ViewModule, contentDescription = null) },
                    label = { Text("Registries") },
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { androidx.compose.material3.Icon(Icons.Default.Warning, contentDescription = null) },
                    label = { Text("Servers") },
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { androidx.compose.material3.Icon(Icons.Default.Textsms, contentDescription = null) },
                    label = { Text("Messages") },
                )
            }
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (selectedTab) {
                0 ->
                    if (isConfigured) {
                        HomeContent(
                            areas = areas,
                            selectedAreaId = selectedAreaId,
                            onSelectArea = { selectedAreaId = it },
                            favouriteDevices = favouriteDevices,
                            devices = devices,
                            homeViewModel = homeViewModel,
                            showAddDeviceSheet = showAddDeviceSheet,
                            onShowAddDeviceSheetChange = { showAddDeviceSheet = it },
                        )
                    } else {
                        NotConfiguredContent()
                    }

                1 -> AgendaContent(viewModel = agendaViewModel)
                2 -> RegistriesPlaceholder()
                3 ->
                    if (isConfigured) {
                        ServersView(discoveryViewModel = discoveryViewModel)
                    } else {
                        NotConfiguredContent()
                    }

                4 -> MessagesPlaceholder()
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
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "Registries")
    }
}
