package pl.onegeekypal.homepurser.connection

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GrantRefreshFlightsTest {
    @Test
    fun sameGrantRevisionAcrossRoutesSharesOneRequest() =
        runTest {
            val flights = GrantRefreshFlights<Int>(backgroundScope)
            val key = GrantRefreshKey(ConnectionId("account"), "epoch", 1)
            val release = CompletableDeferred<Unit>()
            var calls = 0
            val first =
                async {
                    flights.run(key) {
                        calls++
                        release.await()
                        7
                    }
                }
            val second =
                async {
                    flights.run(key) {
                        calls++
                        9
                    }
                }
            runCurrent()
            assertEquals(1, calls)
            release.complete(Unit)
            assertEquals(7, first.await())
            assertEquals(7, second.await())
        }

    @Test
    fun cancelingOldRuntimeWaiterDoesNotCancelGrantRefresh() =
        runTest {
            val flights = GrantRefreshFlights<Int>(backgroundScope)
            val key = GrantRefreshKey(ConnectionId("account"), "epoch", 1)
            val release = CompletableDeferred<Unit>()
            var calls = 0
            val oldRuntime =
                async {
                    flights.run(key) {
                        calls++
                        release.await()
                        7
                    }
                }
            runCurrent()
            oldRuntime.cancel()
            val newRuntime =
                async {
                    flights.run(key) {
                        calls++
                        9
                    }
                }
            runCurrent()
            assertEquals(1, calls)
            release.complete(Unit)
            assertEquals(7, newRuntime.await())
        }

    @Test
    fun differentAccountOrGrantEpochNeverJoinsOldFlight() =
        runTest {
            val flights = GrantRefreshFlights<Int>(backgroundScope)
            val release = CompletableDeferred<Unit>()
            val first =
                async {
                    flights.run(GrantRefreshKey(ConnectionId("a"), "old", 1)) {
                        release.await()
                        1
                    }
                }
            runCurrent()
            assertEquals(2, flights.run(GrantRefreshKey(ConnectionId("a"), "new", 1)) { 2 })
            assertEquals(3, flights.run(GrantRefreshKey(ConnectionId("b"), "old", 1)) { 3 })
            release.complete(Unit)
            assertEquals(1, first.await())
        }

    @Test
    fun closureSnapshotsRegisteredWorkAndRejectsEveryOldEpochRevision() =
        runTest {
            val flights = GrantRefreshFlights<Int>(backgroundScope)
            val key = GrantRefreshKey(ConnectionId("a"), "old", 1)
            val release = CompletableDeferred<Unit>()
            val waiter =
                async {
                    flights.run(key) {
                        release.await()
                        7
                    }
                }
            runCurrent()
            val closed = flights.closeEpoch(key.connectionId, key.epoch)
            assertSame(closed, flights.closeEpoch(key.connectionId, key.epoch))
            assertEquals(1, closed.flights.size)
            assertFailsWith<GrantEpochClosed> { flights.run(key.copy(revision = 2)) { error("must not run") } }
            assertEquals(8, flights.run(key.copy(epoch = "new")) { 8 })
            assertEquals(9, flights.run(key.copy(connectionId = ConnectionId("b"))) { 9 })
            waiter.cancel()
            release.complete(Unit)
            assertEquals(7, closed.flights.single().await())
            closed.release()
            assertTrue(closed.flights.isEmpty())
        }

    @Test
    fun closureRetainsIssuedButUnpersistedResultsAndLostResponseUncertainty() =
        runTest {
            // Match the application-owned SupervisorJob: an expected deferred failure
            // must not also be reported as an uncaught backgroundScope test failure.
            supervisorScope {
                val flights = GrantRefreshFlights<Int>(this) { it == 7 }
                val key = GrantRefreshKey(ConnectionId("a"), "old", 1)
                assertEquals(7, flights.run(key) { 7 })
                assertFailsWith<IllegalStateException> { flights.run(key) { error("response lost") } }
                val closed = flights.closeEpoch(key.connectionId, key.epoch)
                assertTrue(closed.uncertain)
                assertEquals(listOf(7), closed.flights.map { it.await() })
            }
        }
}
