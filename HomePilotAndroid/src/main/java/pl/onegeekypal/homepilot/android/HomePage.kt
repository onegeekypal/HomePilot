package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.launch
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class, ExperimentalMaterial3Api::class)
@FlowPreview
@Composable
fun HomePage(
    loginViewModel: LoginViewModel,
) {
    val homeViewModel: HomeViewModel = viewModel()
    val connectionState by homeViewModel.connectionState.collectAsState()
    val allDevices by homeViewModel.allDevices.collectAsState()
    val favouriteDevices by homeViewModel.favouriteDevices.collectAsState()
    val scope = rememberCoroutineScope()

    // Controls visibility of the "Add entity" sheet
    var showAddEntitySheet by remember { mutableStateOf(false) }

    when (connectionState) {
        is ConnectionState.Connected -> {
            Column {
                Text("Connected")
                Text("All devices count: ${allDevices.size}")
                Text("Favourite devices count: ${favouriteDevices.size}")
                TextButton(
                    onClick = {
                        loginViewModel.signOut()
                    }) {
                    Text("Log out")
                }
                TextButton(
                    onClick = {
                        showAddEntitySheet = true
                    }) {
                    Text("Add to favourites")
                }

                // Favourite devices list
                LazyColumn {
                    items(favouriteDevices) { device ->
                        Column {
                            Text("Entity ID: ${device.entityId}")
                            Text("State: ${device.state}")
                            Text("Attributes: ${device.attributes}")
                            Text("Last Changed: ${device.lastChanged}")
                            Text("Last Updated: ${device.lastUpdated}")
                            Row {
                                TextButton(onClick = {
                                    scope.launch {
                                        homeViewModel.removeFavourite(device.entityId)
                                    }
                                }) {
                                    Text("Remove from favourites")
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }

                // Modal bottom sheet: shows when showAddEntitySheet == true
                if (showAddEntitySheet) {
                    ModalBottomSheet(onDismissRequest = { showAddEntitySheet = false }) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(text = "Choose an entity to add to favourites", modifier = Modifier.padding(8.dp))
                            LazyColumn {
                                items(allDevices) { device ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showAddEntitySheet = false
                                                scope.launch {
                                                    homeViewModel.addFavourite(device.entityId)
                                                }
                                            }
                                            .padding(12.dp)
                                    ) {
                                        Text(text = device.entityId)
                                    }
                                }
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