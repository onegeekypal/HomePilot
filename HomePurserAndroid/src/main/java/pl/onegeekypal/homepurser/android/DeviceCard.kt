package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry

@Composable
fun DeviceCard(device: DeviceRegistryEntry) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = Radius.mdShape,
    ) {
        Column(modifier = Modifier.padding(Space.x12), verticalArrangement = Arrangement.spacedBy(Space.x4)) {
            Text(
                device.name ?: "Unknown Device",
                style = HomePurserType.headline,
            )
            device.areaId?.let { areaId ->
                Text("Area: $areaId", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("ID: ${device.id}", style = MaterialTheme.typography.bodySmall)
                Text("Model: ${device.model ?: "Unknown"}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
