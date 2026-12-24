package pl.onegeekypal.homepurser.android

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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepurser.android.components.EmptyStateView
import pl.onegeekypal.homepurser.android.viewmodel.AndroidSharedViewModels
import pl.onegeekypal.homepurser.auth.AuthViewModel
import pl.onegeekypal.homepurser.dashboard.DashboardViewModel
import pl.onegeekypal.homepurser.discovery.DiscoveryViewModel
import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepurser.homeassistant.presentation.HomeAssistantViewModel
import pl.onegeekypal.homepurser.mainTabs.agenda.AgendaViewModel
import pl.onegeekypal.homepurser.profile.ProfileViewModel

@FlowPreview
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPageView(
    callbackUrl: String? = null,
    onCallbackConsumed: () -> Unit = {},
) {
    val sharedViewModels: AndroidSharedViewModels = viewModel()
    val appViewModel: AuthViewModel = sharedViewModels.appViewModel
    val homeAssistantViewModel: HomeAssistantViewModel = sharedViewModels.homeAssistantViewModel
    val dashboardViewModel: DashboardViewModel = sharedViewModels.dashboardViewModel
    val discoveryViewModel: DiscoveryViewModel = sharedViewModels.discoveryViewModel
    val profileViewModel: ProfileViewModel = sharedViewModels.profileViewModel
    val agendaViewModel: AgendaViewModel = sharedViewModels.agendaViewModel
    val backgroundViewModel = sharedViewModels.backgroundViewModel
    DisposableEffect(Unit) { onDispose { discoveryViewModel.stopScan() } }

    val connectionState by homeAssistantViewModel.connectionState.collectAsState()
    val isConfigured by homeAssistantViewModel.isConfigured.collectAsState()
    val reauthRequired by appViewModel.reauthRequired.collectAsState()
    val currentUser by profileViewModel.currentUser.collectAsState()
    val dashboardPage by dashboardViewModel.pageState.collectAsState()
    val scope = rememberCoroutineScope()
    var confirmReauthEdits by remember { mutableStateOf(false) }

    LaunchedEffect(callbackUrl) {
        val callback = callbackUrl ?: return@LaunchedEffect
        try {
            appViewModel.acceptAuthorizationCallback(callback)
        } finally {
            onCallbackConsumed()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showReauthDiscovery by remember { mutableStateOf(false) }
    var showProfileSheet by remember { mutableStateOf(false) }

    fun openReauthDiscovery() {
        appViewModel.clearReauthRequired()
        showReauthDiscovery = true
    }

    LaunchedEffect(connectionState) {
        if (connectionState is ConnectionState.Disconnected) {
            homeAssistantViewModel.startSessionRestore()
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
                    // Unfinished layout edits are saved or discarded first, as on iOS.
                    if (dashboardViewModel.pageState.value.isEditing) {
                        confirmReauthEdits = true
                    } else {
                        openReauthDiscovery()
                    }
                }) { Text("Log In Again") }
            },
            dismissButton = {
                TextButton(onClick = { appViewModel.clearReauthRequired() }) { Text("Dismiss") }
            },
        )
    }

    if (confirmReauthEdits) {
        DashboardEditExitDialog(
            viewModel = dashboardViewModel,
            message = "Finish dashboard editing before logging in again.",
            onContinue = {
                confirmReauthEdits = false
                openReauthDiscovery()
            },
            onDismiss = { confirmReauthEdits = false },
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
            homeAssistantViewModel = homeAssistantViewModel,
            discoveryViewModel = discoveryViewModel,
            appViewModel = appViewModel,
            dashboardViewModel = dashboardViewModel,
            backgroundViewModel = backgroundViewModel,
            onDismiss = { showProfileSheet = false },
        )
    }

    // The avatar opens the profile sheet, which also holds the connections.
    val avatarButton: @Composable () -> Unit = {
        IconButton(
            onClick = { showProfileSheet = true },
            modifier = Modifier.testTag("accountToolbarButton").semantics { contentDescription = "Profile" },
        ) {
            UserAvatarView(
                name = currentUser?.name,
                imageUrl = profileViewModel.avatarUrl,
                size = 32.dp,
            )
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (selectedTab == 1) {
                // The Agenda draws its own top bar (date, calendars, avatar).
            } else if (selectedTab == 0 && isConfigured) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {},
                    actions = {
                        if (!dashboardPage.isEditing && !dashboardPage.isLoading) {
                            TextButton(
                                onClick = dashboardViewModel::beginPageEditing,
                                modifier = Modifier.testTag("pageEditToggle"),
                            ) { Text("Edit") }
                        }
                        avatarButton()
                    },
                )
            } else {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = { avatarButton() },
                )
            }
        },
        bottomBar = {
            if (!dashboardPage.isEditing) {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { androidx.compose.material3.Icon(Icons.Default.ViewModule, contentDescription = null) },
                        label = { Text("Dashboard") },
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            androidx.compose.material3.Icon(
                                Icons.Default.CalendarMonth,
                                contentDescription = null,
                            )
                        },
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
                        DashboardPagesScreen(
                            viewModel = dashboardViewModel,
                            connectionState = connectionState,
                            onReconnect = homeAssistantViewModel::reconnect,
                        )
                    } else {
                        NotConfiguredContent()
                    }

                1 -> AgendaScreen(viewModel = agendaViewModel, avatar = avatarButton)
                2 -> RegistriesPlaceholder()
                3 -> ServersView(discoveryViewModel = discoveryViewModel, appViewModel = appViewModel)

                4 -> MessagesPlaceholder()
                else -> {}
            }
        }
    }
}

@Composable
fun RegistriesPlaceholder() {
    EmptyStateView(
        icon = Icons.Default.ViewModule,
        title = "Registries",
        message = "Registries coming soon",
    )
}
