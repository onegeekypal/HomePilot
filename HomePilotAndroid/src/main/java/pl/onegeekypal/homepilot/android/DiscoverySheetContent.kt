package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.auth.AuthViewModel
import pl.onegeekypal.homepilot.discovery.DiscoveryViewModel

/**
 * The scrollable content rendered inside [DiscoveryBottomSheet].
 *
 * Handles scanning, server selection and OAuth redirect.
 * On successful authentication it calls [AuthViewModel.configure] then invokes [onAuthenticated].
 */
@Composable
fun DiscoverySheetContent(
    discoveryViewModel: DiscoveryViewModel,
    appViewModel: AuthViewModel,
    onOAuthStarted: (url: String) -> Unit,
    onAuthenticated: () -> Unit,
) {
    val uiState by discoveryViewModel.uiState.collectAsState()

    // Guard against calling configure + onAuthenticated more than once (e.g. recomposition).
    val configured = remember { mutableStateOf(false) }

    // When auth succeeds, configure and close — at most once per composable instance.
    LaunchedEffect(uiState.authToken) {
        if (configured.value) return@LaunchedEffect
        val token = uiState.authToken ?: return@LaunchedEffect
        val server = uiState.authenticatedServer ?: return@LaunchedEffect
        configured.value = true
        appViewModel.configure(server = server, token = token)
        onAuthenticated()
    }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Discover Home Assistant", style = MaterialTheme.typography.titleLarge)

        HorizontalDivider()

        // ── Scan controls ──────────────────────────────────────────────────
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
            if (uiState.isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                    Text("Scanning…", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { discoveryViewModel.stopScan() }) {
                    Text("Stop")
                }
            }
        }

        // ── Error ──────────────────────────────────────────────────────────
        uiState.error?.let { error ->
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        // ── Auth success banner ────────────────────────────────────────────
        if (uiState.authToken != null) {
            Button(
                onClick = {},
                modifier = Modifier.fillMaxWidth(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            ) {
                Text("✅ Authenticated — connecting…")
            }
        }

        // ── Server list ────────────────────────────────────────────────────
        if (uiState.servers.isEmpty() && !uiState.isScanning) {
            Text(
                "No servers found. Tap Discover to start scanning.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Spacer(Modifier.height(0.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.servers) { server ->
                    Card(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val url = discoveryViewModel.buildAuthorizationUrl(server)
                                    onOAuthStarted(url)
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
    }
}
