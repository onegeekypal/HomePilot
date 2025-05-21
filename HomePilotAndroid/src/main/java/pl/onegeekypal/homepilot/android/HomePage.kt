package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import pl.onegeekypal.homepilot.homeAssistant.dataModels.ConnectionState
import pl.onegeekypal.homepilot.mainTabs.home.HomeViewModel
import pl.onegeekypal.homepilot.userAuth.login.LoginViewModel

@FlowPreview
@Composable
fun HomePage(
    loginViewModel: LoginViewModel,
) {
    val homeViewModel: HomeViewModel = viewModel(
    )
    val connectionState by homeViewModel.connectionState.collectAsState()
    val devices by homeViewModel.deviceStates.collectAsState()

    when (connectionState) {
        is ConnectionState.Connected -> {
            Column {
                Text("Connected")
                Text("Device count: ${devices.size}")
                TextButton(
                    onClick = {
                        loginViewModel.signOut()
                    }) {
                    Text("Log out")
                }

                LazyColumn {
                    items(devices.toList()) { (entityId, deviceState) ->
                        Column {
                            Text("Entity ID: $entityId")
                            Text("State: ${deviceState.state}")
                            Text("Attributes: ${deviceState.attributes}")
                            Text("Last Changed: ${deviceState.lastChanged}")
                            Text("Last Updated: ${deviceState.lastUpdated}")
                            HorizontalDivider()


                        }
                    }
                }
            }
        }

        is ConnectionState.Disconnected, is ConnectionState.Error -> {
            Text("Disconnected")
            Button(
                onClick = {
                    homeViewModel.reconnect()
                }) {
                Text("retry")
            }
        }

        is ConnectionState.DataLoading, is ConnectionState.Connecting -> {
            Text("Loading")
        }
    }
}