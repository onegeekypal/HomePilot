package pl.onegeekypal.homepurser.mainTabs.agenda

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Minutes after midnight the item starts (events) or is due (to-dos). */
val AgendaItem.startMinutes: Int
    get() =
        when (this) {
            is AgendaItem.Event -> startHour * 60 + startMinute
            is AgendaItem.Todo -> dueHour * 60 + dueMinute
        }

/**
 * Real end in minutes. Zero-length events count as 15 minutes and to-dos (a due moment)
 * as 20, so they have a time span at all; the grid adds its own visual minimum.
 */
val AgendaItem.endMinutes: Int
    get() =
        when (this) {
            is AgendaItem.Event -> max(startMinutes + 15, endHour * 60 + endMinute)
            is AgendaItem.Todo -> startMinutes + 20
        }

/** Where one item sits among those overlapping it. */
data class AgendaOverlapSlot(
    /** How many earlier, still-running groups it is nested inside. */
    val depth: Int,
    /** Position among items that start at (nearly) the same time. */
    val index: Int,
    val count: Int,
)

/** Horizontal placement of a block inside its column. */
data class AgendaOverlapFrame(
    val x: Double,
    val width: Double,
)

/**
 * Apple Calendar-style overlap, shared by the iOS and Android day and week grids.
 *
 * An item that starts while a longer one is running is drawn *inside* it, indented, as
 * long as the outer title stays visible above it. Only items starting at nearly the same
 * time (within the threshold, where the later one would cover the earlier one's title)
 * share the width side by side. The decision is made per group, so one pair of concurrent
 * meetings doesn't force every event around them into narrow columns.
 */
object AgendaOverlapLayout {
    /**
     * Slots by item id. [minimumMinutes] is how long the shortest block *looks* on the grid,
     * so a 15-minute event drawn taller than its slot still counts as overlapping the one
     * under it.
     */
    fun slots(
        items: List<AgendaItem>,
        thresholdMinutes: Int,
        minimumMinutes: Int = 0,
    ): Map<String, AgendaOverlapSlot> {
        // Longer first when starts tie, so it becomes the outer block.
        val sorted = items.sortedWith(compareBy<AgendaItem> { it.startMinutes }.thenByDescending { it.endMinutes })

        class Group(
            val start: Int,
            var end: Int,
            val depth: Int,
            val ids: MutableList<String>,
        )
        val groups = mutableListOf<Group>()

        for (item in sorted) {
            val start = item.startMinutes
            val end = max(item.endMinutes, start + minimumMinutes)
            val last = groups.lastOrNull()
            if (last != null && start - last.start < thresholdMinutes && start < last.end) {
                last.ids += item.id
                last.end = max(last.end, end)
                continue
            }
            val depth = groups.filter { it.end > start }.maxOfOrNull { it.depth + 1 } ?: 0
            groups += Group(start, end, depth, mutableListOf(item.id))
        }

        return buildMap {
            for (group in groups) {
                group.ids.forEachIndexed { index, id -> put(id, AgendaOverlapSlot(group.depth, index, group.ids.size)) }
            }
        }
    }

    /** x-offset and width inside [width] for a slot; each nesting level indents by [step]. */
    fun frame(
        slot: AgendaOverlapSlot,
        width: Double,
        step: Double,
        maxDepth: Int = 4,
    ): AgendaOverlapFrame {
        val inset = min(slot.depth, maxDepth) * step
        val share = (width - inset) / max(slot.count, 1)
        val gap = if (slot.count > 1) 2.0 else 0.0
        return AgendaOverlapFrame(inset + slot.index * share, max(0.0, share - gap))
    }

    /**
     * The smallest start-time spread at which a nested block still leaves the outer block's
     * title row (about [titleHeight] tall) visible on a grid of [hourHeight] per hour.
     */
    fun threshold(
        hourHeight: Double,
        titleHeight: Double,
    ): Int = ceil(titleHeight * 60 / max(hourHeight, 1.0)).toInt()
}
