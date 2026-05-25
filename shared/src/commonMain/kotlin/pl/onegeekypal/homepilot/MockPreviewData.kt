package pl.onegeekypal.homepilot

import pl.onegeekypal.homepilot.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepilot.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepilot.homeassistant.dataModels.EntityRegistryEntry

/**
 * Static sample data objects for use in SwiftUI previews.
 * Access in Swift as `MockPreviewData.shared.sampleArea` etc.
 */
object MockPreviewData {
    val sampleArea =
        AreaInfo(
            id = "living_room",
            name = "Living Room",
            icon = "mdi:sofa",
            aliases = listOf("Lounge"),
        )

    val sampleDevice =
        DeviceRegistryEntry(
            id = "device_hue_bridge",
            name = "Hue Bridge",
            manufacturer = "Philips",
            model = "Hue Bridge v2",
            areaId = "living_room",
            swVersion = "1.60.1",
        )

    val sampleEntity =
        EntityRegistryEntry(
            entityId = "light.living_room",
            uniqueId = "preview_light_1",
            platform = "hue",
            deviceId = "device_hue_bridge",
            areaId = "living_room",
            name = "Living Room Light",
            originalName = "Hue Bulb 1",
        )
}
