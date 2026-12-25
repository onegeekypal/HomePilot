package pl.onegeekypal.homepurser.connection

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class GrantRefreshKey(
    val connectionId: ConnectionId,
    val epoch: String,
    val revision: Long,
)

internal data class GrantEpochKey(
    val connectionId: ConnectionId,
    val epoch: String,
)

internal class GrantEpochClosed : Exception("Grant is closing")

/** References only old-epoch work; awaiting this handle never owns/cancels that work. */
internal class ClosedGrantFlights<T>(
    flights: List<Deferred<T>>,
    val uncertain: Boolean,
) {
    var flights = flights
        private set

    fun release() {
        flights = emptyList()
    }
}

/** A route/client lifetime never owns a grant refresh: canceling a waiter cannot cancel it. */
internal class GrantRefreshFlights<T>(
    private val scope: CoroutineScope,
    private val retainCompleted: (T) -> Boolean = { false },
) {
    private val mutex = Mutex()
    private val flights = mutableMapOf<GrantRefreshKey, Deferred<T>>()
    private val retained = mutableMapOf<GrantEpochKey, MutableList<Deferred<T>>>()
    private val uncertain = mutableSetOf<GrantEpochKey>()
    private val closed = mutableMapOf<GrantEpochKey, ClosedGrantFlights<T>>()

    suspend fun closeEpoch(
        connectionId: ConnectionId,
        epoch: String,
    ): ClosedGrantFlights<T> =
        mutex.withLock {
            val owner = GrantEpochKey(connectionId, epoch)
            closed.getOrPut(owner) {
                val keys = flights.keys.filter { it.connectionId == connectionId && it.epoch == epoch }
                ClosedGrantFlights(
                    retained.remove(owner).orEmpty() + keys.mapNotNull { flights.remove(it) },
                    uncertain.remove(owner),
                )
            }
        }

    suspend fun run(
        key: GrantRefreshKey,
        operation: suspend () -> T,
    ): T {
        val epoch = GrantEpochKey(key.connectionId, key.epoch)
        val flight =
            mutex.withLock {
                if (epoch in closed) throw GrantEpochClosed()
                flights.getOrPut(key) { scope.async(start = CoroutineStart.LAZY) { operation() } }
            }
        return try {
            flight.await()
        } finally {
            withContext(NonCancellable) {
                mutex.withLock {
                    if (flight.isCompleted && flights[key] === flight) {
                        flights.remove(key)
                        if (epoch !in closed) {
                            try {
                                if (retainCompleted(flight.await())) {
                                    retained.getOrPut(epoch) { mutableListOf() }.add(flight)
                                }
                            } catch (_: Exception) {
                                // A failed/lost response can conceal server-side rotation.
                                uncertain.add(epoch)
                            }
                        }
                    }
                }
            }
        }
    }
}
