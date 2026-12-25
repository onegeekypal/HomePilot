@file:OptIn(ExperimentalTime::class)

package pl.onegeekypal.homepurser.dashboard

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

class DashboardHistoryTest {
    private val end = Instant.parse("2026-11-30T12:00:00Z")
    private val start = end - 24.hours

    private fun json(text: String): JsonArray = Json.parseToJsonElement(text).jsonArray

    @Test
    fun minimalResponsesCarryTheEntityIdDownTheList() {
        val parsed =
            HistoryShaping.parse(
                json(
                    """
                    [[{"entity_id":"sensor.t","state":"20.5","last_changed":"2026-11-29T13:00:00Z"},
                      {"state":"21","last_changed":"2026-11-30T06:00:00Z"},
                      {"state":"unavailable","last_changed":"2026-11-30T07:00:00Z"}],
                     [{"entity_id":"climate.bedroom","state":"heat","last_changed":"2026-11-29T13:00:00Z",
                       "attributes":{"current_temperature":19.5}}]]
                    """,
                ),
            )
        assertEquals(listOf(20.5, 21.0, null), parsed.getValue("sensor.t").map { it.value })
        assertEquals("unavailable", parsed.getValue("sensor.t").last().state)
        // Thermostats graph their room reading, not their mode.
        assertEquals(19.5, parsed.getValue("climate.bedroom").single().value)
    }

    @Test
    fun thermostatReadingsAreTimedByLastUpdated() {
        // The mode never changes, so last_changed stays put while the reading moves.
        val parsed =
            HistoryShaping.parse(
                json(
                    """
                    [[{"entity_id":"climate.x","state":"heat","last_changed":"2026-11-29T13:00:00Z",
                       "last_updated":"2026-11-29T13:00:00Z","attributes":{"current_temperature":18}},
                      {"entity_id":"climate.x","state":"heat","last_changed":"2026-11-29T13:00:00Z",
                       "last_updated":"2026-11-30T06:00:00Z","attributes":{"current_temperature":22}}]]
                    """,
                ),
            )
        val samples = parsed.getValue("climate.x")
        assertEquals(listOf(18.0, 22.0), samples.map { it.value })
        val history = HistoryShaping.shape(samples, start, end)
        assertEquals(18.0, history.points.first())
        assertEquals(22.0, history.points.last())
    }

    @Test
    fun shapingHoldsEachValueUntilItChangesAndFindsOnSpans() {
        val samples =
            listOf(
                HistorySample(start + 1.hours, "10", 10.0),
                HistorySample(start + 12.hours, "20", 20.0),
            )
        val history = HistoryShaping.shape(samples, start, end)
        assertEquals(HistoryShaping.BUCKETS, history.points.size)
        // The first bucket assumes the first known value; the last holds the latest.
        assertEquals(10.0, history.points.first())
        assertEquals(20.0, history.points.last())
        assertEquals(10.0, history.min)
        assertEquals(20.0, history.max)

        val door =
            HistoryShaping.shape(
                listOf(
                    HistorySample(start + 6.hours, "on", null),
                    HistorySample(start + 12.hours, "off", null),
                    HistorySample(start + 18.hours, "on", null),
                ),
                start,
                end,
            )
        assertTrue(door.points.isEmpty())
        assertEquals(listOf(HistorySpan(0.25, 0.5), HistorySpan(0.75, 1.0)), door.spans)
    }

    @Test
    fun theRepositoryCachesUntilStaleAndForgetsOnConnectionChange() =
        runTest {
            var now = end
            val calls = mutableListOf<Pair<List<String>, Boolean>>()
            val repository =
                EntityHistoryRepository(
                    fetch = { ids, _, attributes, _ ->
                        calls += ids to attributes
                        json(ids.joinToString(",", "[", "]") { """[{"entity_id":"$it","state":"1"}]""" })
                    },
                    now = { now },
                )
            val owner = ActiveConnectionOwner("a", 1)
            repository.request(setOf("sensor.t", "climate.x"), owner)
            // Thermostats need attributes, so they get their own request.
            assertEquals(listOf(listOf("climate.x") to true, listOf("sensor.t") to false), calls)
            assertEquals(setOf("sensor.t", "climate.x"), repository.histories.value.keys)

            repository.request(setOf("sensor.t"), owner)
            assertEquals(2, calls.size)
            now += 6.minutes
            repository.request(setOf("sensor.t"), owner)
            assertEquals(3, calls.size)

            repository.request(setOf("sensor.t"), ActiveConnectionOwner("b", 2))
            assertEquals(4, calls.size)
            assertEquals(setOf("sensor.t"), repository.histories.value.keys)
            repository.request(emptySet(), null)
            assertTrue(repository.histories.value.isEmpty())
        }

    @Test
    fun failedRequestsKeepWhatWasLoaded() =
        runTest {
            var now = end
            var fail = false
            val repository =
                EntityHistoryRepository(
                    fetch = { ids, _, _, _ ->
                        if (fail) error("offline")
                        json(ids.joinToString(",", "[", "]") { """[{"entity_id":"$it","state":"1"}]""" })
                    },
                    now = { now },
                )
            val owner = ActiveConnectionOwner("a", 1)
            repository.request(setOf("sensor.t"), owner)
            fail = true
            now += 10.minutes
            repository.request(setOf("sensor.t"), owner)
            assertEquals(setOf("sensor.t"), repository.histories.value.keys)
        }

    @Test
    fun aFailedRequestIsRetriedAfterTheTtlNotOnEveryUpdate() =
        runTest {
            var now = end
            var calls = 0
            val repository =
                EntityHistoryRepository(
                    fetch = { _, _, _, _ ->
                        calls++
                        error("history disabled")
                    },
                    now = { now },
                )
            val owner = ActiveConnectionOwner("a", 1)
            repository.request(setOf("sensor.new"), owner)
            repository.request(setOf("sensor.new"), owner)
            now += 1.minutes
            repository.request(setOf("sensor.new"), owner)
            assertEquals(1, calls)
            now += 5.minutes
            repository.request(setOf("sensor.new"), owner)
            assertEquals(2, calls)
        }
}
