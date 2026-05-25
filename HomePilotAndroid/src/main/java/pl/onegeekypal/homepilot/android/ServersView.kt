package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.auth.HAOAuthToken
import pl.onegeekypal.homepilot.discovery.DiscoveredServer
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServersView(discoveryViewModel: DiscoveryViewModel) {
    val uiState by discoveryViewModel.uiState.collectAsState()
    var oauthUrl by remember { mutableStateOf<String?>(null) }
    var showAuthInfoSheet by remember { mutableStateOf(false) }

    val oauthSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val authInfoSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Auto-open auth-info sheet when a token arrives (mirrors iOS onChange(of: authToken))
    LaunchedEffect(uiState.authToken) {
        if (uiState.authToken != null) {
            showAuthInfoSheet = true
        }
    }

    // ── OAuth WebView bottom sheet ────────────────────────────────────────────
    if (oauthUrl != null) {
        ModalBottomSheet(
            onDismissRequest = {
                discoveryViewModel.cancelOAuth()
                oauthUrl = null
            },
            sheetState = oauthSheetState,
        ) {
            HAOAuthWebView(
                url = oauthUrl!!,
                redirectUrl = discoveryViewModel.oAuthRedirectUri,
                onCode = { code, state ->
                    discoveryViewModel.onOAuthCodeReceived(code, state)
                    oauthUrl = null
                },
                onDismiss = {
                    discoveryViewModel.cancelOAuth()
                    oauthUrl = null
                },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f),
            )
        }
    }

    // ── Auth-info debug bottom sheet (auto-opens after successful login) ──────
    if (showAuthInfoSheet) {
        uiState.authToken?.let { token ->
            ModalBottomSheet(
                onDismissRequest = { showAuthInfoSheet = false },
                sheetState = authInfoSheetState,
            ) {
                AuthInfoSheet(
                    token = token,
                    server = uiState.authenticatedServer,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 32.dp),
                )
            }
        }
    }

    // ── Main content ─────────────────────────────────────────────────────────
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { discoveryViewModel.startScan() },
                enabled = !uiState.isScanning,
            ) {
                Text("Discover")
            }
            TextButton(onClick = { discoveryViewModel.stopScan() }) {
                Text("Stop")
            }
        }

        if (uiState.isScanning) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        // Tappable banner when authenticated (mirrors iOS green banner)
        if (uiState.authToken != null) {
            Button(
                onClick = { showAuthInfoSheet = true },
                modifier = Modifier.fillMaxWidth(),
                colors =
                    androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
            ) {
                Text("✅ Authenticated — tap to view details")
            }
        }

        if (uiState.servers.isEmpty() && !uiState.isScanning) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text("No servers found", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(uiState.servers) { server ->
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    oauthUrl = discoveryViewModel.buildAuthorizationUrl(server)
                                },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = server.name ?: "Unknown Server",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(server.host, style = MaterialTheme.typography.bodyMedium)
                            Text("Port ${server.port}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        uiState.error?.let { error ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

// ── Auth-info sheet content ───────────────────────────────────────────────────

@Composable
private fun AuthInfoSheet(
    token: HAOAuthToken,
    server: DiscoveredServer?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Auth Info",
            style = MaterialTheme.typography.titleLarge,
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

        if (server != null) {
            Text(
                "Connected Server",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            InfoRow(label = "Name", value = server.name ?: "Unknown")
            InfoRow(label = "Host", value = server.host)
            InfoRow(label = "Port", value = "${server.port}")
            InfoRow(label = "Secure", value = if (server.isSecure) "Yes" else "No")
            Spacer(modifier = Modifier.height(8.dp))
        }

        Text(
            "Token",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        InfoRow(label = "Type", value = token.tokenType)
        token.expiresIn?.let { InfoRow(label = "Expires in", value = "$it s") }
        token.haAuthProviderType?.let { InfoRow(label = "Provider type", value = it) }
        token.haAuthProviderId?.let { InfoRow(label = "Provider ID", value = it) }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Access token (first 20 chars):",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "${token.accessToken.take(20)}…",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        )
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
