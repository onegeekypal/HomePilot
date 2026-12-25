package pl.onegeekypal.homepurser.homeassistant

import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState

internal fun overviewConnectionReady(
    state: ConnectionState,
    epoch: Long,
    connectedEpoch: Long,
): Boolean = state is ConnectionState.Connected && epoch != 0L && epoch == connectedEpoch

internal fun overviewSnapshotsReady(
    owner: OverviewSessionOwner,
    live: LiveEntitySnapshot,
    registry: RegistrySnapshot,
    websocketEpoch: Long,
    connectedEpoch: Long,
    configRevision: Long,
): Boolean =
    websocketEpoch == owner.websocketEpoch && connectedEpoch == owner.websocketEpoch &&
        live.connectionEpoch == owner.websocketEpoch && registry.connectionEpoch == owner.websocketEpoch &&
        live.instanceId == owner.instanceId && registry.instanceId == owner.instanceId &&
        live.generation == owner.generation && registry.generation == owner.generation &&
        live.hasCompleted && !live.isRefreshing && live.error == null && live.configRevision == configRevision &&
        registry.hasCompleted && !registry.isRefreshing && registry.error == null
