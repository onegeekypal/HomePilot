@file:OptIn(ExperimentalTime::class)

package pl.onegeekypal.homepurser.dashboard

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import pl.onegeekypal.homepurser.Logger
import pl.onegeekypal.homepurser.homeassistant.ActiveConnectionOwner
import pl.onegeekypal.homepurser.homeassistant.HomeAssistantRepository
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * The last 24 hours of one device, ready to draw. Times are fractions of the window (0 = 24 h ago,
 * 1 = now), so platforms never deal with dates.
 */
data class WidgetHistory(
    /** Evenly spaced readings across the window; empty when there is nothing numeric to draw. */
    val points: List<Double>,
    val min: Double?,
    val max: Double?,
    /** Periods the device was on, open or detected, as window fractions. */
    val spans: List<HistorySpan>,
)

data class HistorySpan(
    val start: Double,
    val end: Double,
)

/** One recorded state. [value] is the numeric reading when there is one. */
internal data class HistorySample(
    val time: Instant,
    val state: String,
    val value: Double?,
)

internal object HistoryShaping {
    const val BUCKETS = 48
    private val activeStates = setOf("on", "open", "opening", "unlocked", "detected", "home")

    /**
     * Parses Home Assistant's `/api/history/period` response. The minimal form only names the
     * entity on its first state, so the ID is carried down each list. Thermostats read their
     * temperature from the `current_temperature` attribute.
     */
    fun parse(response: JsonArray): Map<String, List<HistorySample>> {
        val result = mutableMapOf<String, List<HistorySample>>()
        response.forEach { list ->
            val states = list as? JsonArray ?: return@forEach
            var entityId: String? = null
            val samples = mutableListOf<HistorySample>()
            states.forEach { element ->
                val state = element as? JsonObject ?: return@forEach
                state.text("entity_id")?.let { entityId = it }
                val raw = state.text("state") ?: return@forEach
                // A thermostat's reading is an attribute: it moves `last_updated`, not `last_changed`.
                val climate = entityId?.startsWith("climate.") == true
                val stamp =
                    if (climate) {
                        state.text("last_updated") ?: state.text("last_changed")
                    } else {
                        state.text("last_changed") ?: state.text("last_updated")
                    }
                val time = stamp?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return@forEach
                val attribute =
                    ((state["attributes"] as? JsonObject)?.get("current_temperature") as? JsonPrimitive)
                        ?.contentOrNull
                        ?.toDoubleOrNull()
                val value = if (climate) attribute else raw.toDoubleOrNull()
                samples += HistorySample(time, raw, value?.takeIf { it.isFinite() })
            }
            val id = entityId ?: return@forEach
            result[id] = samples.sortedBy { it.time }
        }
        return result
    }

    /**
     * Shapes samples into [BUCKETS] points (the value in force at each bucket's end, so steps stay
     * steps) and on-spans. Before the first sample, the first known value is assumed.
     */
    fun shape(
        samples: List<HistorySample>,
        start: Instant,
        end: Instant,
    ): WidgetHistory {
        val total = (end - start).inWholeMilliseconds.coerceAtLeast(1).toDouble()

        fun fraction(time: Instant) = ((time - start).inWholeMilliseconds / total).coerceIn(0.0, 1.0)

        val numeric = samples.filter { it.value != null }
        val points =
            if (numeric.isEmpty()) {
                emptyList()
            } else {
                var index = 0
                var current = numeric.first().value!!
                (1..BUCKETS).map { bucket ->
                    val bucketEnd = start + (end - start) * (bucket.toDouble() / BUCKETS)
                    while (index < numeric.size && numeric[index].time <= bucketEnd) {
                        current = numeric[index].value!!
                        index++
                    }
                    current
                }
            }
        val spans = mutableListOf<HistorySpan>()
        var openedAt: Double? = null
        samples.forEach { sample ->
            val active = sample.state in activeStates
            if (active && openedAt == null) openedAt = fraction(sample.time)
            if (!active && openedAt != null) {
                spans += HistorySpan(openedAt, fraction(sample.time))
                openedAt = null
            }
        }
        openedAt?.let { spans += HistorySpan(it, 1.0) }
        val readings = numeric.mapNotNull { it.value }
        return WidgetHistory(points, readings.minOrNull(), readings.maxOrNull(), spans.filter { it.end > it.start })
    }
}

/**
 * 24-hour history for dashboard graphs, cached per connection for [ttl].
 *
 * Only what a visible widget draws is requested, in at most two calls per page (thermostats need
 * attributes, everything else uses the minimal response). A connection change drops the cache.
 */
internal class EntityHistoryRepository(
    private val fetch: suspend (
        entityIds: List<String>,
        start: Instant,
        withAttributes: Boolean,
        owner: ActiveConnectionOwner,
    ) -> JsonArray?,
    private val now: () -> Instant = { Clock.System.now() },
    private val ttl: kotlin.time.Duration = 5.minutes,
) {
    internal constructor(repository: HomeAssistantRepository) : this(
        fetch = { ids, start, attributes, owner -> repository.fetchHistory(ids, start, attributes, owner) },
    )

    private class Entry(
        val history: WidgetHistory,
        val fetchedAt: Instant,
    )

    private val mutex = Mutex()
    private var owner: ActiveConnectionOwner? = null
    private val entries = mutableMapOf<String, Entry>()

    /** When a request last failed for an entity, so it is retried after the TTL, not on every update. */
    private val failedAt = mutableMapOf<String, Instant>()
    private val _histories = MutableStateFlow<Map<String, WidgetHistory>>(emptyMap())
    val histories: StateFlow<Map<String, WidgetHistory>> = _histories.asStateFlow()

    /** Fetches history for [entityIds] that are missing or older than the TTL. */
    internal suspend fun request(
        entityIds: Set<String>,
        expected: ActiveConnectionOwner?,
    ) {
        mutex.withLock {
            if (expected != owner) {
                owner = expected
                entries.clear()
                failedAt.clear()
                _histories.value = emptyMap()
            }
            if (expected == null || entityIds.isEmpty()) return
            val time = now()
            // An entity is due when it has never loaded, or its data or last failure is older than the TTL.
            val stale =
                entityIds.filter { id ->
                    val last =
                        maxOf(
                            entries[id]?.fetchedAt ?: Instant.DISTANT_PAST,
                            failedAt[id] ?: Instant.DISTANT_PAST,
                        )
                    time - last >= ttl
                }
            if (stale.isEmpty()) return
            val start = time - 24.hours
            val (climates, others) = stale.sorted().partition { it.startsWith("climate.") }
            listOf(climates to true, others to false).forEach { (ids, attributes) ->
                if (ids.isEmpty()) return@forEach
                try {
                    val response = fetch(ids, start, attributes, expected) ?: return
                    if (owner != expected) return
                    val parsed = HistoryShaping.parse(response)
                    ids.forEach { id ->
                        entries[id] = Entry(HistoryShaping.shape(parsed[id].orEmpty(), start, time), time)
                        failedAt.remove(id)
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // Graphs are optional: keep what we had and try again after the TTL, not on every update.
                    Logger.d("EntityHistoryRepository", "History request failed for ${ids.size} entities")
                    ids.forEach { id -> failedAt[id] = time }
                }
                // Publish each batch as it lands, so a later cancellation never hides loaded data.
                _histories.value = entries.mapValues { it.value.history }
            }
        }
    }
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
