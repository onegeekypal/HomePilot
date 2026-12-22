package pl.onegeekypal.homepilot.android

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import pl.onegeekypal.homepilot.homeassistant.dataModels.ConnectionState

/** Shown at the bottom of the dashboard while Home Assistant is offline or reconnecting. */
@Composable
internal fun DashboardConnectionBanner(
    connectionState: ConnectionState,
    onReconnect: () -> Unit,
) {
    if (connectionState is ConnectionState.Connected) return
    val offline = connectionState is ConnectionState.Disconnected || connectionState is ConnectionState.Error
    Card(
        modifier = Modifier.fillMaxWidth().semantics { testTag = "dashboardConnectionBanner" },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(DashboardDesign.spaceM),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DashboardDesign.spaceS),
        ) {
            if (offline) {
                // Offline is a quiet warning (DESIGN.md): no colour of its own.
                Icon(
                    Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                CircularProgressIndicator(Modifier.width(20.dp), strokeWidth = 2.dp)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    when (connectionState) {
                        is ConnectionState.Connecting -> "Connecting to Home Assistant…"
                        is ConnectionState.DataLoading -> "Connected — syncing data…"
                        else -> "Offline"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
                if (offline) {
                    Text(
                        "Showing saved dashboard. Controls unavailable.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
            if (offline) {
                OutlinedButton(
                    onClick = onReconnect,
                    modifier = Modifier.semantics { testTag = "dashboardReconnect" },
                ) {
                    Text("Retry now")
                }
            }
        }
    }
}
