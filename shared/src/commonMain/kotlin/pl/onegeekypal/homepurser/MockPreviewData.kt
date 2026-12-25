package pl.onegeekypal.homepurser

import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry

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
        )

    val sampleDevice =
        DeviceRegistryEntry(
            id = "living_room_light",
            areaId = sampleArea.id,
            manufacturer = "HomePurser",
            model = "Smart Light",
            name = "Living Room Light",
            swVersion = "1.0",
        )

    val sampleEntity =
        EntityRegistryEntry(
            entityId = "light.living_room_light",
            uniqueId = "living_room_light",
            platform = "demo",
            areaId = sampleArea.id,
            deviceId = sampleDevice.id,
            name = "Living Room Light",
            icon = "mdi:lightbulb",
            originalName = "Living Room Light",
        )
}
