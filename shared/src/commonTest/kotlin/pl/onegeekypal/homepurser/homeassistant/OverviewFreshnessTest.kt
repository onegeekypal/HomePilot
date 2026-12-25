package pl.onegeekypal.homepurser.homeassistant

import pl.onegeekypal.homepurser.homeassistant.dataModels.ConnectionState
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverviewFreshnessTest {
    private val owner = OverviewSessionOwner("server", 7, 4, 3)
    private val live =
        LiveEntitySnapshot(
            hasCompleted = true,
            instanceId = "server",
            generation = 7,
            connectionEpoch = 3,
            configRevision = 2,
        )
    private val registry =
        RegistrySnapshot(hasCompleted = true, instanceId = "server", generation = 7, connectionEpoch = 3)

    @Test
    fun reconnectRequiresMatchingAuthenticatedEpochEvenIfConnectedIsConflated() {
        assertTrue(overviewConnectionReady(ConnectionState.Connected, 3, 3))
        assertFalse(overviewConnectionReady(ConnectionState.Connected, 4, 3))
        assertFalse(overviewConnectionReady(ConnectionState.Disconnected, 4, 4))
        assertTrue(overviewConnectionReady(ConnectionState.Connected, 4, 4))
    }

    @Test
    fun staleOrRefreshingSnapshotsCannotAuthorizeOrConfirm() {
        fun ready(
            l: LiveEntitySnapshot = live,
            r: RegistrySnapshot = registry,
            epoch: Long = 3,
            connected: Long = 3,
            config: Long = 2,
        ) = overviewSnapshotsReady(owner, l, r, epoch, connected, config)
        assertTrue(ready())
        assertFalse(ready(epoch = 4))
        assertFalse(ready(connected = 0))
        assertFalse(ready(config = 3))
        assertFalse(ready(l = live.copy(isRefreshing = true)))
        assertFalse(ready(l = live.copy(error = "failed")))
        assertFalse(ready(l = live.copy(instanceId = "another")))
        assertFalse(ready(l = live.copy(generation = 8)))
        assertFalse(ready(r = registry.copy(hasCompleted = false)))
        assertFalse(ready(r = registry.copy(connectionEpoch = 2)))
    }
}
