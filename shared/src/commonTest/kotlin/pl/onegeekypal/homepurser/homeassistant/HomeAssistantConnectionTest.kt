package pl.onegeekypal.homepurser.homeassistant

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class HomeAssistantConnectionTest {
    @Test
    fun connectionSupervisorUsesFiveRetriesThenStops() =
        runTest {
            var attempts = 0
            val waits = mutableListOf<Long>()

            superviseHomeAssistantConnection(
                connect = {
                    attempts += 1
                    false
                },
                shouldContinue = { true },
                wait = { waits += it },
            )

            assertEquals(6, attempts)
            assertEquals(HomeAssistantWebSocketApi.RECONNECT_DELAYS_MS, waits)
        }

    @Test
    fun successfulConnectionResetsRetryBudget() =
        runTest {
            val results = ArrayDeque(listOf(false, true, false, false))
            val waits = mutableListOf<Long>()

            superviseHomeAssistantConnection(
                connect = { results.removeFirst() },
                shouldContinue = { results.isNotEmpty() },
                retryDelaysMs = listOf(1L, 2L),
                wait = { waits += it },
            )

            assertEquals(listOf(1L, 1L, 2L), waits)
        }

    @Test
    fun disconnectStopsPendingRetry() =
        runTest {
            var keepConnected = true
            var attempts = 0

            superviseHomeAssistantConnection(
                connect = {
                    attempts += 1
                    false
                },
                shouldContinue = { keepConnected },
                wait = { keepConnected = false },
            )

            assertEquals(1, attempts)
        }

    @Test
    fun serviceCallFailsBeforeDispatchWhenOffline() =
        runTest {
            val repository = HomeAssistantRepository(CoroutineScope(SupervisorJob()), skipSessionRestore = true)

            val error =
                assertFailsWith<IllegalStateException> {
                    repository.executeService(ServiceCall("light", "turn_on", buildJsonObject {}))
                }

            assertEquals("Home Assistant is offline", error.message)
        }

    @Test
    fun heartbeatClosesTheConnectionOnceOnTheFirstUnansweredPing() =
        runTest {
            val answers = ArrayDeque(listOf(true, true, false, true))
            val waits = mutableListOf<Long>()
            var dead = 0

            superviseHeartbeat(
                ping = { answers.removeFirst() },
                onDead = { dead += 1 },
                wait = { waits += it },
            )

            assertEquals(1, dead)
            assertEquals(List(3) { HomeAssistantWebSocketApi.HEARTBEAT_INTERVAL_MS }, waits)
            assertEquals(listOf(true), answers.toList())
        }

    @Test
    fun aSlowPongIsNotDeathWhileTheSocketIsStillDelivering() {
        // Answered in time.
        assertEquals(true, heartbeatShowsLife(answered = true, framesBefore = 5, framesAfter = 5, otherPending = 0))
        // Pong queued behind other frames that did arrive during the wait.
        assertEquals(true, heartbeatShowsLife(answered = false, framesBefore = 5, framesAfter = 9, otherPending = 0))
        // Pong queued behind a large result that is still downloading.
        assertEquals(true, heartbeatShowsLife(answered = false, framesBefore = 5, framesAfter = 5, otherPending = 1))
        // Nothing arrived and nothing is outstanding: the connection is half-open.
        assertEquals(false, heartbeatShowsLife(answered = false, framesBefore = 5, framesAfter = 5, otherPending = 0))
    }
}
