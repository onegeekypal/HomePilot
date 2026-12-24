package pl.onegeekypal.homepurser.homeassistant

import pl.onegeekypal.homepurser.homeassistant.dataModels.AreaInfo
import pl.onegeekypal.homepurser.homeassistant.dataModels.DeviceRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityRegistryEntry
import pl.onegeekypal.homepurser.homeassistant.dataModels.EntityState

/** Live values remain independent of registry refreshes, with explicit initial-snapshot evidence. */
internal data class LiveEntitySnapshot(
    val states: List<EntityState> = emptyList(),
    val hasCompleted: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val instanceId: String? = null,
    val generation: Long = 0,
    val connectionEpoch: Long = 0,
    val configRevision: Long = 0,
)

/** Published only after a complete registry batch. Failed refreshes retain the last good payload. */
internal data class RegistrySnapshot(
    val areas: List<AreaInfo> = emptyList(),
    val devices: List<DeviceRegistryEntry> = emptyList(),
    val entities: List<EntityRegistryEntry> = emptyList(),
    val hasCompleted: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val instanceId: String? = null,
    val generation: Long = 0,
    val connectionEpoch: Long = 0,
)

/** Registry failures keep the last successful registry snapshot available. */
data class RegistrySyncState(
    val pending: Set<String> = emptySet(),
    val failures: Set<String> = emptySet(),
) {
    val isLoading: Boolean get() = pending.isNotEmpty()
    val error: String? get() =
        failures
            .takeIf {
                it.isNotEmpty()
            }?.let { "Could not refresh ${it.sorted().joinToString()} registry. Showing last available data." }
}
