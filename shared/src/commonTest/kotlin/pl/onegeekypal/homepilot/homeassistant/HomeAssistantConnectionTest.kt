package pl.onegeekypal.homepilot.homeassistant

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
}
