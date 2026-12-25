package pl.onegeekypal.homepurser.homeassistant

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import pl.onegeekypal.homepurser.connection.ConnectionGrant
import pl.onegeekypal.homepurser.connection.ConnectionId
import pl.onegeekypal.homepurser.connection.RouteId
import pl.onegeekypal.homepurser.connection.RuntimeSession
import pl.onegeekypal.homepurser.discovery.DiscoveredServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GrantPublicationTest {
    private fun session(revision: Long): RuntimeSession =
        RuntimeSession(
            ConnectionId("connection"),
            RouteId("local"),
            DiscoveredServer("ha", "Home", "ha.local", 8123, emptyList(), false),
            ConnectionGrant(
                ConnectionId("connection"),
                "epoch",
                revision,
                "https://client.example/",
                "access-$revision",
                "refresh",
                "Bearer",
            ),
        )

    @Test
    fun delayedOlderRefreshCannotOverwriteNewerPublication() =
        runTest {
            var active = session(0)
            val lock = Mutex()
            val newerPublished = CompletableDeferred<Unit>()
            val older = session(1)
            val newer = session(2)
            val delayed =
                launch {
                    newerPublished.await()
                    lock.withLock { active = active.withRefreshedGrant(older)!! }
                }
            lock.withLock { active = active.withRefreshedGrant(newer)!! }
            newerPublished.complete(Unit)
            delayed.join()
            assertEquals(2L, active.grant.revision)
            assertEquals("access-2", active.grant.accessToken)
        }

    @Test
    fun refreshPreservesActiveRouteAndRejectsOtherEpochOrConnection() {
        val active = session(1)
        val remote = session(2).copy(routeId = RouteId("remote"))
        assertEquals(active.routeId, active.withRefreshedGrant(remote)?.routeId)
        assertEquals(active, active.withRefreshedGrant(session(1)))
        assertNull(active.withRefreshedGrant(remote.copy(grant = remote.grant.copy(epoch = "replacement"))))
        assertNull(active.withRefreshedGrant(remote.copy(connectionId = ConnectionId("other"))))
    }
}
