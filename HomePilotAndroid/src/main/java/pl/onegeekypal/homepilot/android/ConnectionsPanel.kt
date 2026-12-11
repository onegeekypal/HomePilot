package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.connection.ConnectionRecord

@Composable
fun ConnectionsPanel(
    viewModel: AuthViewModel,
    requestChange: (() -> Unit) -> Unit,
    onAddConnection: () -> Unit,
) {
    val connections by viewModel.connections.collectAsState()
    val selected by viewModel.selectedConnectionId.collectAsState()
    val busy by viewModel.managingConnection.collectAsState()
    val message by viewModel.connectionMessage.collectAsState()
    val cleanupPending by viewModel.credentialCleanupPending.collectAsState()
    val cacheCleanupPending by viewModel.cacheCleanupPending.collectAsState()
    var editing by remember { mutableStateOf<ConnectionRecord?>(null) }
    var adding by remember { mutableStateOf<ConnectionRecord?>(null) }
    var removing by remember { mutableStateOf<ConnectionRecord?>(null) }
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var local by remember { mutableStateOf(true) }
    var approved by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.refreshConnections() }
    val colors = HomePilotTheme.colors
    // Destructive actions are attention red (DESIGN.md), as on iOS.
    val destructive = ButtonDefaults.textButtonColors(contentColor = colors.attentionText)
    Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
        Text("CONNECTIONS", style = HomePilotType.caption, color = colors.textSecondary)
        if (cacheCleanupPending) {
            Text(
                "Cached data cleanup pending. Profile or agenda data may remain on this device. Unlock it and retry.",
                style = HomePilotType.callout,
            )
            TextButton(
                enabled = !busy,
                onClick = viewModel::retryCacheCleanup,
            ) { Text("Retry cached data cleanup") }
        }
        if (cleanupPending) {
            Text(
                "Credential cleanup pending. Protected credentials may remain on this device. Unlock it and retry.",
                style = HomePilotType.callout,
            )
            TextButton(
                enabled = !busy,
                onClick = viewModel::retryCredentialCleanup,
            ) { Text("Retry credential cleanup") }
        }
        message?.let {
            Text(it, style = HomePilotType.callout)
            TextButton(onClick = viewModel::clearConnectionMessage) { Text("Dismiss") }
        }
        for (connection in connections) {
            val current = selected == connection.id.value
            Text(connection.displayName + if (current) " — Current" else "", style = HomePilotType.headline)
            Text(connection.accountName, style = HomePilotType.footnote, color = colors.textSecondary)
            val status =
                when {
                    connection.grant == null -> "Sign-in needed"
                    !current -> "Not checked"
                    else -> "Selected connection"
                }
            Text(status, style = HomePilotType.footnote, color = colors.textSecondary)
            for (route in connection.routes) {
                Text(
                    route.endpoint + if (route.endpoint.startsWith("http://")) " — Unencrypted" else "",
                    style = HomePilotType.body,
                )
                Row {
                    TextButton(enabled = !busy && connection.grant != null, onClick = {
                        requestChange {
                            if (!route.permitsCredentials()) {
                                adding = connection
                                address = route.endpoint
                                local = true
                                approved = false
                            } else {
                                viewModel.selectConnection(connection.id.value, route.id.value)
                            }
                        }
                    }) { Text(if (current && connection.selectedRouteId == route.id) "Reconnect" else "Use address") }
                    TextButton(enabled = !busy, colors = destructive, onClick = {
                        requestChange { viewModel.removeRoute(connection.id.value, route.id.value) }
                    }) { Text("Remove address") }
                }
            }
            Row {
                TextButton(enabled = !busy, onClick = {
                    editing = connection
                    name = connection.displayName
                }) { Text("Rename") }
                TextButton(enabled = !busy && connection.grant != null, onClick = {
                    adding = connection
                    address = ""
                    approved = false
                }) { Text("Add address") }
                TextButton(enabled = !busy, colors = destructive, onClick = { removing = connection }) { Text("Remove") }
            }
            if (connection.grant != null) {
                TextButton(enabled = !busy, colors = destructive, onClick = {
                    requestChange { viewModel.signOutConnection(connection.id.value) }
                }) { Text("Sign out") }
            }
            HorizontalDivider()
        }
        TextButton(enabled = !busy, onClick = { requestChange(onAddConnection) }) { Text("Add connection / sign in") }
    }
    editing?.let { connection ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Connection name") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    viewModel.renameConnection(connection.id.value, name)
                    editing = null
                }) { Text("Save name") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
        )
    }
    adding?.let { connection ->
        AlertDialog(onDismissRequest = { adding = null }, title = { Text("Approve an address") }, text = {
            Column {
                OutlinedTextField(value = address, onValueChange = {
                    address = it
                    approved = false
                }, label = { Text("Home Assistant address") })
                Row {
                    Checkbox(local, { local = it })
                    Text("Local address")
                }
                Text(
                    "This address will receive your existing sign-in. HTTP exposes tokens, data and commands to others on the network. Only approve an address you trust for this same account.",
                )
                Row {
                    Checkbox(approved, { approved = it })
                    Text("I approve this exact destination")
                }
            }
        }, confirmButton = {
            TextButton(enabled = approved && address.isNotBlank(), onClick = {
                val existing = connection.routes.firstOrNull { it.endpoint == address }
                requestChange {
                    if (existing != null) {
                        viewModel.approveRoute(connection.id.value, existing.id.value, true)
                    } else {
                        viewModel.addRoute(connection.id.value, address, local, true)
                    }
                }
                adding = null
            }) { Text("Approve address") }
        }, dismissButton = { TextButton(onClick = { adding = null }) { Text("Cancel") } })
    }
    removing?.let { connection ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${connection.displayName}?") },
            text = {
                Text(
                    "Removes this sign-in and addresses from this device. Local layouts are retained; nothing in Home Assistant is deleted. Server revocation may fail offline.",
                )
            },
            confirmButton = {
                TextButton(colors = destructive, onClick = {
                    requestChange { viewModel.removeConnection(connection.id.value) }
                    removing =
                        null
                }) { Text("Remove connection") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}
