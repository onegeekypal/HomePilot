package pl.onegeekypal.homepurser.dashboard

import pl.onegeekypal.homepurser.homeassistant.LiveEntitySnapshot
import pl.onegeekypal.homepurser.homeassistant.OverviewSessionOwner
import pl.onegeekypal.homepurser.homeassistant.RegistrySnapshot

/**
 * How far the dashboard can trust the current Home Assistant snapshots.
 *
 * [displayReady]: live states and a complete registry batch belong to the current connection, so
 * the dashboard can render live. [RegistrySnapshot] is published only as a complete batch and keeps
 * its last good payload through a refresh or a failed refresh, so a routine registry update does
 * not make the dashboard stale.
 *
 * [commandsReady]: additionally no registry refresh is running or failed. The repository's
 * overview command gates (`overviewSnapshotsReady`) require this, so controls follow it.
 */
internal data class DashboardSnapshotReadiness(
    val sameOwner: Boolean,
    val displayReady: Boolean,
    val commandsReady: Boolean,
    val isLoading: Boolean,
    val hasBlockingFailure: Boolean,
    val refreshNotice: String?,
)

internal const val DASHBOARD_REGISTRY_REFRESH_NOTICE =
    "Could not refresh rooms and devices. Showing the last available information."

internal fun dashboardSnapshotReadiness(
    live: LiveEntitySnapshot,
    registry: RegistrySnapshot,
    owner: OverviewSessionOwner?,
): DashboardSnapshotReadiness {
    val sameOwner =
        live.instanceId == registry.instanceId && live.generation == registry.generation &&
            live.connectionEpoch == registry.connectionEpoch
    val liveReady =
        sameOwner && live.hasCompleted && !live.isRefreshing && live.error == null && owner != null &&
            owner.instanceId == live.instanceId &&
            owner.generation == live.generation && owner.websocketEpoch == live.connectionEpoch
    val displayReady = liveReady && registry.hasCompleted
    return DashboardSnapshotReadiness(
        sameOwner = sameOwner,
        displayReady = displayReady,
        commandsReady = displayReady && !registry.isRefreshing && registry.error == null,
        isLoading = !displayReady,
        hasBlockingFailure = !displayReady && (registry.error != null || live.error != null),
        refreshNotice = DASHBOARD_REGISTRY_REFRESH_NOTICE.takeIf { displayReady && registry.error != null },
    )
}
