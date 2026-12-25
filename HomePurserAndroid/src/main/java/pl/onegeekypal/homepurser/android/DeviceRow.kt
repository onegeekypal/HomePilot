package pl.onegeekypal.homepurser.android

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry

@Composable
fun DeviceRow(
    device: DeviceRegistryEntry,
    isFavourite: Boolean,
    onToggleFavourite: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable { onToggleFavourite(!isFavourite) }
                .padding(vertical = Space.x8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(device.name ?: "Unknown Device", style = MaterialTheme.typography.titleMedium)
            device.areaId?.let { area ->
                Text("Area: $area", style = MaterialTheme.typography.bodySmall)
            }
        }
        Checkbox(
            checked = isFavourite,
            onCheckedChange = { onToggleFavourite(it) },
        )
    }
}
