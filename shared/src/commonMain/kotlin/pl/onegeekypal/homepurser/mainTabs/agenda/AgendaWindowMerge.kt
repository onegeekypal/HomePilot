package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * Folds a fetch into the items already loaded instead of replacing them.
 *
 * A fetch is authoritative only for what it asked for: events of [refreshedCalendarIds]
 * dated inside [windowStart]..[windowEnd], and every to-do of [refreshedTodoIds] (to-do
 * lists are fetched whole). Everything else already loaded stays, so neighbouring days,
 * weeks and months the user has seen don't disappear when the window moves. Calendars or
 * lists whose request failed are not listed as refreshed, so their old items survive.
 *
 * Events further than [keepDays] from [keepAround] are dropped to bound memory.
 * When an item appears in both, the fetched one wins. Events match by id *and* date:
 * every occurrence of a repeating event shares one id (HA's uid, EventKit's identifier),
 * so an id alone would let this week's fetch delete last week's occurrences.
 */
internal fun mergeFetchedWindow(
    existing: List<AgendaItem>,
    fetched: List<AgendaItem>,
    windowStart: LocalDate,
    windowEnd: LocalDate,
    refreshedCalendarIds: Set<String>,
    refreshedTodoIds: Set<String>,
    keepAround: LocalDate,
    keepDays: Int = KEEP_DAYS_AROUND_CENTRE,
): List<AgendaItem> {
    val keepFrom = keepAround.minus(keepDays, DateTimeUnit.DAY)
    val keepTo = keepAround.plus(keepDays, DateTimeUnit.DAY)
    val fetchedKeys = fetched.mapTo(HashSet()) { it.mergeKey() }

    val kept =
        existing.filter { item ->
            if (item.mergeKey() in fetchedKeys) return@filter false
            when (item) {
                is AgendaItem.Event -> {
                    val date = item.date() ?: return@filter false
                    val replaced = item.entityId in refreshedCalendarIds && date in windowStart..windowEnd
                    !replaced && date in keepFrom..keepTo
                }

                is AgendaItem.Todo -> {
                    item.entityId !in refreshedTodoIds
                }
            }
        }
    return kept + fetched
}

/**
 * [items] without those of calendars or to-do lists Home Assistant no longer has
 * ([currentEntityIds]). The merge keeps whatever a fetch didn't cover, so a removed
 * calendar would otherwise keep its events on screen for the whole session.
 */
internal fun withoutRemovedEntities(
    items: List<AgendaItem>,
    currentEntityIds: Collection<String>,
): List<AgendaItem> {
    val current = currentEntityIds.toHashSet()
    return items.filter { item ->
        when (item) {
            is AgendaItem.Event -> item.entityId in current
            is AgendaItem.Todo -> item.entityId in current
        }
    }
}

/** Whether [ranges] (inclusive date windows already loaded this session) cover [start]..[end]. */
internal fun isWindowLoaded(
    ranges: List<ClosedRange<LocalDate>>,
    start: LocalDate,
    end: LocalDate,
): Boolean = ranges.any { start >= it.start && end <= it.endInclusive }

private fun AgendaItem.Event.date(): LocalDate? = runCatching { LocalDate(year, month, day) }.getOrNull()

/** One occurrence: an event's id plus its day; a to-do's id. */
private fun AgendaItem.mergeKey(): String =
    when (this) {
        is AgendaItem.Event -> "$id@$year-$month-$day"
        is AgendaItem.Todo -> id
    }

/**
 * Whether data last fetched at [lastFetchedAtMs] (0 when never fetched) should be fetched
 * again at [nowMs]: changes made outside the app appear within [staleAfterMs] of returning
 * to the agenda.
 */
internal fun isAgendaDataStale(
    nowMs: Long,
    lastFetchedAtMs: Long,
    staleAfterMs: Long = AGENDA_STALE_AFTER_MS,
): Boolean = lastFetchedAtMs == 0L || nowMs - lastFetchedAtMs >= staleAfterMs

/**
 * Whether returning to the agenda should start a refresh. Before the first Home Assistant
 * entity snapshot there is nothing to ask for (the initial fetch starts on its own once it
 * arrives), a running fetch is left to finish, and fresh data needs no refresh.
 */
internal fun shouldRefreshIfStale(
    hasEntitySnapshot: Boolean,
    fetchRunning: Boolean,
    nowMs: Long,
    lastFetchedAtMs: Long,
): Boolean = hasEntitySnapshot && !fetchRunning && isAgendaDataStale(nowMs, lastFetchedAtMs)

/** [isAgendaDataStale]'s default: two minutes. */
internal const val AGENDA_STALE_AFTER_MS = 2 * 60_000L

/** About 18 months either side: enough for a Year view and its neighbours. */
internal const val KEEP_DAYS_AROUND_CENTRE = 550
