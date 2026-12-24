package pl.onegeekypal.homepurser.android

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import pl.onegeekypal.homepurser.android.components.EmptyStateSize
import pl.onegeekypal.homepurser.android.components.EmptyStateView
import pl.onegeekypal.homepurser.android.components.HPButton
import pl.onegeekypal.homepurser.android.components.HPButtonVariant
import pl.onegeekypal.homepurser.android.components.ListRow
import pl.onegeekypal.homepurser.android.components.SectionHeader
import pl.onegeekypal.homepurser.auth.AuthViewModel
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import pl.onegeekypal.homepurser.discovery.DiscoveryViewModel

@Composable
fun DiscoverySheetContent(
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
    onAuthenticated: () -> Unit,
) {
    val discovery by discoveryViewModel.uiState.collectAsState()
    val auth by appViewModel.authorization.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callbackHost = stringResource(R.string.oauth_callback_host)
    val clientId = stringResource(R.string.oauth_client_id)
    var manual by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingHttp by remember { mutableStateOf<DiscoveredServer?>(null) }
    var observedAttempt by remember { mutableStateOf(auth.stage != "complete") }

    LaunchedEffect(auth.stage) {
        if (auth.stage != "complete") observedAttempt = true
        if (auth.stage == "complete" && observedAttempt) onAuthenticated()
    }

    fun start(
        server: DiscoveredServer,
        approvedHttp: String?,
        callbackHost: String,
        clientId: String,
    ) {
        val clientUri =
            try {
                Uri.parse(clientId)
            } catch (_: Exception) {
                null
            }
        if (callbackHost.isBlank() ||
            callbackHost == "oauth.invalid" ||
            clientUri == null ||
            clientUri.scheme != "https" ||
            clientUri.host != callbackHost ||
            clientUri.port !in listOf(-1, 443) ||
            clientUri.userInfo != null
        ) {
            message =
                "Secure sign-in is unavailable. Configure an HTTPS OAuth client ID and the same owned callback host in the Android build."
            return
        }
        message = null
        scope.launch {
            val launch =
                appViewModel.beginAuthorization(server, clientId, "https://$callbackHost", "android", approvedHttp)
                    ?: return@launch
            try {
                CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(launch.url))
            } catch (_: Exception) {
                appViewModel.cancelAuthorization()
                message = "No browser is available for secure sign-in. Install or enable a browser and try again."
            }
        }
    }

    fun select(server: DiscoveredServer) {
        if (server.isSecure) start(server, null, callbackHost, clientId) else pendingHttp = server
    }

    pendingHttp?.let { server ->
        val destination = endpointFor(server)
        AlertDialog(
            onDismissRequest = { pendingHttp = null },
            title = { Text("Use an unencrypted connection?") },
            text = {
                Text(
                    "$destination uses HTTP. Your sign-in, tokens, home data and commands can be read or changed by others on the network. Continue only if you trust this exact destination.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingHttp = null
                    start(server, destination, callbackHost, clientId)
                }) { Text("Trust and continue") }
            },
            dismissButton = { TextButton(onClick = { pendingHttp = null }) { Text("Cancel") } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(Space.x16),
        verticalArrangement = Arrangement.spacedBy(Space.x12),
    ) {
        item {
            SectionHeader("Connect Home Assistant")
        }
        item {
            OutlinedTextField(
                value = manual,
                onValueChange = { manual = it },
                label = { Text("Home Assistant URL") },
                placeholder = { Text("https://home.example:8123") },
                shape = Radius.mdShape,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            HPButton(
                text = "Continue",
                onClick = {
                    val server = parseManualServer(manual)
                    if (server == null) {
                        message = "Enter an HTTP or HTTPS server origin without a path, credentials, query or fragment."
                    } else {
                        message = null
                        select(server)
                    }
                },
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                HPButton(
                    text = "Discover",
                    variant = HPButtonVariant.Secondary,
                    onClick = discoveryViewModel::startScan,
                    enabled = !discovery.isScanning,
                )
                if (discovery.isScanning) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.x8),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator()
                        TextButton(onClick = discoveryViewModel::stopScan) { Text("Stop") }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Space.x8)) {
                listOfNotNull(discovery.error, message, auth.error).forEach { error ->
                    Text(error, style = HomePurserType.footnote, color = HomePurserTheme.colors.attentionText)
                }
                when (auth.stage) {
                    "validating", "verifying" -> Text("Checking the server and account…", style = HomePurserType.body)
                    "browser" -> {
                        Text(
                            "Complete sign-in in your browser, then return to HomePurser.",
                            style = HomePurserType.body,
                        )
                        TextButton(onClick = { scope.launch { appViewModel.cancelAuthorization() } }) {
                            Text("Cancel sign-in")
                        }
                    }
                    "confirm" ->
                        auth.candidate?.let { candidate ->
                            Text(
                                "Signed in as ${candidate.accountName} on ${candidate.serverName}.",
                                style = HomePurserType.headline,
                            )
                            Text(
                                "The existing connection remains active until you confirm.",
                                style = HomePurserType.body,
                            )
                            HPButton(
                                text = "Save connection",
                                onClick = { scope.launch { appViewModel.confirmAuthorization(candidate.id) } },
                            )
                            TextButton(onClick = { scope.launch { appViewModel.cancelAuthorization() } }) {
                                Text("Cancel")
                            }
                        }
                }
            }
        }
        if (discovery.servers.isNotEmpty()) {
            item { SectionHeader("Discovered servers") }
            items(discovery.servers, key = { it.id }) { server ->
                ListRow(
                    title = server.name ?: "Home Assistant",
                    subtitle = endpointFor(server),
                    modifier = Modifier.clickable(role = Role.Button) { select(server) }.padding(horizontal = Space.x8),
                )
            }
        } else if (!discovery.isScanning) {
            item {
                EmptyStateView(
                    icon = Icons.Default.Router,
                    title = "No servers found",
                    message = "Try discovery or enter your Home Assistant URL above.",
                    size = EmptyStateSize.Section,
                )
            }
        }
    }
}

private fun endpointFor(server: DiscoveredServer): String {
    val host = server.host.removeSurrounding("[", "]")
    val authority = if (':' in host) "[${host.replace("%", "%25")}]" else host
    return "${if (server.isSecure) "https" else "http"}://$authority:${server.port}"
}

private fun parseManualServer(value: String): DiscoveredServer? {
    val uri =
        try {
            val entered = value.trim()
            Uri.parse(if ("://" in entered) entered else "https://$entered")
        } catch (_: Exception) {
            return null
        }
    val scheme = uri.scheme?.lowercase() ?: return null
    val host = uri.host ?: return null
    val authority = uri.encodedAuthority ?: return null
    if (scheme !in listOf("http", "https") ||
        host.isBlank() ||
        uri.userInfo != null ||
        uri.query != null ||
        uri.fragment != null ||
        uri.path !in listOf(null, "", "/") ||
        !authority.matches(Regex("(?:\\[[A-Za-z0-9:._%~-]+]|[A-Za-z0-9.-]+)(?::[0-9]{1,5})?"))
    ) {
        return null
    }
    val port =
        if (uri.port == -1) {
            if (scheme == "https") {
                443
            } else {
                80
            }
        } else {
            uri.port
        }
    if (port !in 1..65535) return null
    return DiscoveredServer("$host:$port", "Manual server", host, port, emptyList(), scheme == "https", null)
}
