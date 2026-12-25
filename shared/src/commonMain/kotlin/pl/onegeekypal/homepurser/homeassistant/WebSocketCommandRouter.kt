package pl.onegeekypal.homepurser.homeassistant

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile

/**
 * Multiplexes Home Assistant commands over one authenticated WebSocket session.
 *
 * Home Assistant requires message ids to increase on a connection, so every id is allocated and
 * sent under one lock. Responses are matched back to their caller by id from the session's single
 * reader loop via [complete]; when the session ends, [close] fails whatever is still waiting.
 *
 * [S] is the session type (a Ktor WebSocket session in production) so the routing can be tested
 * without a socket.
 */
internal class WebSocketCommandRouter<S : Any>(
    private val nextId: suspend () -> Int,
) {
    private class Pending<S>(
        val owner: S,
        val response: CompletableDeferred<JsonObject>,
    )

    private val sendMutex = Mutex()
    private val pendingMutex = Mutex()
    private val pending = mutableMapOf<Int, Pending<S>>()

    /** The session commands are sent on, or `null` when none is authenticated. */
    @Volatile
    var active: S? = null
        private set

    suspend fun activate(session: S) {
        sendMutex.withLock { active = session }
    }

    /** Stops routing to [session] and fails its outstanding commands. Safe to call when cancelled. */
    suspend fun close(session: S) {
        withContext(NonCancellable) {
            // Under the send lock, so no command can register on this session after the failure below.
            sendMutex.withLock { if (active === session) active = null }
            val failed =
                pendingMutex.withLock {
                    val owned = pending.filterValues { it.owner === session }
                    owned.keys.forEach(pending::remove)
                    owned.values
                }
            failed.forEach { it.response.completeExceptionally(IllegalStateException("Connection closed")) }
        }
    }

    /** Sends a message that expects no routed response (such as a subscription) in id order. */
    suspend fun sendOrdered(send: suspend (id: Int) -> Unit) {
        sendMutex.withLock { send(nextId()) }
    }

    /**
     * Sends a command on [session] and waits for its `result` frame. Returns `null` when [session]
     * is no longer active, the send fails, the connection closes or [timeoutMs] passes.
     */
    suspend fun request(
        session: S,
        timeoutMs: Long,
        send: suspend (id: Int) -> Unit,
    ): JsonObject? {
        val response = CompletableDeferred<JsonObject>()
        var requestId: Int? = null
        return try {
            sendMutex.withLock {
                if (active !== session) return null
                val id = nextId()
                // Register before sending so a fast response is never missed.
                pendingMutex.withLock { pending[id] = Pending(session, response) }
                requestId = id
                send(id)
            }
            withTimeoutOrNull(timeoutMs) { response.await() }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            requestId?.let { id -> withContext(NonCancellable) { pendingMutex.withLock { pending.remove(id) } } }
        }
    }

    /**
     * Hands a `result` frame (or the `pong` answering a `ping`) to its waiting [request].
     * Returns `true` if the frame was consumed.
     */
    suspend fun complete(message: JsonObject): Boolean {
        if (message["type"]?.jsonPrimitive?.content !in RESPONSE_TYPES) return false
        val id = message["id"]?.jsonPrimitive?.content?.toIntOrNull() ?: return false
        val waiting = pendingMutex.withLock { pending.remove(id) } ?: return false
        waiting.response.complete(message)
        return true
    }

    internal suspend fun pendingCount(): Int = pendingMutex.withLock { pending.size }

    private companion object {
        val RESPONSE_TYPES = setOf("result", "pong")
    }
}
