package pl.onegeekypal.homepurser.mainTabs.agenda

/**
 * Represents a single item on the agenda — either a timed calendar [Event] or a [Todo] task.
 *
 * Time is expressed as hour (0–23) and minute (0–59) in local time.
 * Items without a specific time set [Event.isAllDay] or [Todo.isAllDay].
 */
sealed class AgendaItem {
    abstract val id: String
    abstract val title: String
    abstract val description: String

    /**
     * A calendar event with a defined start and end time on a specific date.
     *
     * @param year       4-digit year
     * @param month      1-based month (1 = January)
     * @param day        1-based day of month
     * @param startHour  0–23
     * @param startMinute  0–59
     * @param endHour    0–23 (inclusive end)
     * @param endMinute  0–59
     * @param isAllDay   true when the event should be displayed in the all-day lane
     * @param colorHex   CSS-style hex color string, e.g. "#4A90D9"
     * @param entityId   HA calendar entity ID this event belongs to, if any
     */
    data class Event(
        override val id: String,
        override val title: String,
        override val description: String,
        val year: Int,
        val month: Int,
        val day: Int,
        val startHour: Int,
        val startMinute: Int,
        val endHour: Int,
        val endMinute: Int,
        val isAllDay: Boolean = false,
        val colorHex: String = "#4A90D9",
        val entityId: String = "",
    ) : AgendaItem()

    /**
     * A task / to-do that can optionally be pinned to a specific time.
     *
     * When [isAllDay] is true the item floats to the top of the day view regardless of hour.
     *
     * @param year        4-digit year (the due date)
     * @param month       1-based month
     * @param day         1-based day of month
     * @param dueHour     0–23, ignored when [isAllDay] is true
     * @param dueMinute   0–59, ignored when [isAllDay] is true
     * @param isAllDay    true when the task has no specific time
     * @param hasDueDate  true when the task has a concrete calendar date
     * @param isCompleted whether the task is marked done
     * @param isOverdue   true when the due date is in the past and the task is not completed
     * @param colorHex    accent color for the checkbox/card
     * @param entityId    HA entity ID this todo belongs to (e.g. "todo.shopping_list")
     * @param uid         raw HA uid; null for integrations that omit it; used to identify the
     *                    item when calling HA update/complete APIs
     */
    data class Todo(
        override val id: String,
        override val title: String,
        override val description: String,
        val year: Int,
        val month: Int,
        val day: Int,
        val dueHour: Int = 0,
        val dueMinute: Int = 0,
        val isAllDay: Boolean = false,
        val hasDueDate: Boolean = true,
        val isCompleted: Boolean = false,
        val isOverdue: Boolean = false,
        val colorHex: String = "#E8844A",
        val entityId: String = "",
        val uid: String? = null,
    ) : AgendaItem()
}
