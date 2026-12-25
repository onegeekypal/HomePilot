package pl.onegeekypal.homepurser.homeassistant

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebSocketCommandRouterTest {
    private class FakeSession(
        val name: String,
    )

    private fun router(): WebSocketCommandRouter<FakeSession> {
        var next = 1
        val lock = Mutex()
        return WebSocketCommandRouter { lock.withLock { next++ } }
    }

    private fun result(
        id: Int,
        success: Boolean = true,
    ): JsonObject =
        buildJsonObject {
            put("id", id)
            put("type", "result")
            put("success", success)
        }

    @Test
    fun responsesAreMatchedToTheirRequestById() =
        runTest {
            val router = router()
            val session = FakeSession("main")
            router.activate(session)
            val sent = mutableListOf<Int>()

            val first = async { router.request(session, 1_000) { sent += it } }
            val second = async { router.request(session, 1_000) { sent += it } }
            runCurrent()
            assertEquals(2, sent.size)

            // Answer out of order: each caller must get its own response.
            assertTrue(router.complete(result(sent[1])))
            assertTrue(router.complete(result(sent[0])))
            assertEquals(sent[0].toString(), first.await()?.get("id").toString())
            assertEquals(sent[1].toString(), second.await()?.get("id").toString())
            assertEquals(0, router.pendingCount())
        }

    @Test
    fun pongAnswersAPendingPing() =
        runTest {
            val router = router()
            val session = FakeSession("main")
            router.activate(session)
            var pingId = -1

            val ping = async { router.request(session, 1_000) { pingId = it } }
            runCurrent()

            assertTrue(
                router.complete(
                    buildJsonObject {
                        put("id", pingId)
                        put("type", "pong")
                    },
                ),
            )
            val type =
                ping
                    .await()
                    ?.get("type")
                    ?.toString()
                    ?.trim('"')
            assertEquals("pong", type)
        }

    @Test
    fun framesThatAreNotPendingResultsAreLeftForTheEventHandler() =
        runTest {
            val router = router()
            router.activate(FakeSession("main"))

            assertFalse(router.complete(result(99)))
            assertFalse(
                router.complete(
                    buildJsonObject {
                        put("id", 1)
                        put("type", "event")
                    },
                ),
            )
        }

    @Test
    fun closingTheSessionFailsOutstandingRequestsImmediately() =
        runTest {
            val router = router()
            val session = FakeSession("main")
            router.activate(session)

            val waiting = async { router.request(session, 60_000) { } }
            runCurrent()
            assertEquals(1, router.pendingCount())

            router.close(session)
            assertNull(waiting.await())
            assertNull(router.active)
            assertEquals(0, router.pendingCount())
        }

    @Test
    fun requestTimesOutAndForgetsItsId() =
        runTest {
            val router = router()
            val session = FakeSession("main")
            router.activate(session)
            var sentId = -1

            val waiting = async { router.request(session, 5_000) { sentId = it } }
            runCurrent()
            advanceTimeBy(5_001)

            assertNull(waiting.await())
            assertEquals(0, router.pendingCount())
            // A late response for the timed-out id is no longer consumed.
            assertFalse(router.complete(result(sentId)))
        }

    @Test
    fun requestOnASessionThatIsNoLongerActiveIsNotSent() =
        runTest {
            val router = router()
            val old = FakeSession("old")
            val current = FakeSession("current")
            router.activate(old)
            router.activate(current)
            var sent = false

            assertNull(router.request(old, 1_000) { sent = true })
            assertFalse(sent)
            assertEquals(0, router.pendingCount())
        }

    @Test
    fun closingAnOlderSessionLeavesTheActiveOneRouting() =
        runTest {
            val router = router()
            val old = FakeSession("old")
            val current = FakeSession("current")
            router.activate(current)

            router.close(old)

            assertEquals(current, router.active)
        }

    @Test
    fun failedSendReturnsNullAndDoesNotLeakThePendingEntry() =
        runTest {
            val router = router()
            val session = FakeSession("main")
            router.activate(session)

            assertNull(router.request(session, 1_000) { error("socket closed") })
            assertEquals(0, router.pendingCount())
        }

    @Test
    fun concurrentSendersEmitIdsInIncreasingOrder() =
        runTest {
            val router = router()
            val session = FakeSession("main")
            router.activate(session)
            val wire = mutableListOf<Int>()

            val subscriptions = List(10) { async { router.sendOrdered { wire += it } } }
            val commands = List(10) { async { router.request(session, 1_000) { wire += it } } }
            runCurrent()

            assertEquals(20, wire.size)
            assertEquals(wire.sorted(), wire)
            subscriptions.awaitAll()
            wire.forEach { router.complete(result(it)) }
            assertEquals(10, commands.awaitAll().count { it != null })
        }
}
