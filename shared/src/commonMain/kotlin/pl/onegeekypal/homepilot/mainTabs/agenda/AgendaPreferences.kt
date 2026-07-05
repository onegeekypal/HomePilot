package pl.onegeekypal.homepilot.mainTabs.agenda

import kotlinx.serialization.Serializable

/**
 * Persisted agenda display preferences.
 *
 * Each setting has two modes:
 *  - **Fixed default** — the stored [defaultViewModeKey] / [defaultShowTodos] is applied on every
 *    cold start, regardless of what the user last had selected.
 *  - **Remember last** ([persistViewMode] / [persistShowTodos] = `true`) — the last value the
 *    user interacted with is written back to [lastViewModeKey] / [lastShowTodos] and restored
 *    on the next cold start.
 */
@Serializable
data class AgendaPreferences(
    /** [CalendarViewMode.name] string to apply on cold start. Ignored when [persistViewMode] is `true`. */
    val defaultViewModeKey: String = "SINGLE_DAY",
    /** When `true`, restore [lastViewModeKey] on startup instead of [defaultViewModeKey]. */
    val persistViewMode: Boolean = false,
    /** Last-used view mode; written automatically by [AgendaViewModel]. */
    val lastViewModeKey: String = "SINGLE_DAY",
    /** Whether todos are shown in the calendar by default. Ignored when [persistShowTodos] is `true`. */
    val defaultShowTodos: Boolean = true,
    /** When `true`, restore [lastShowTodos] on startup instead of [defaultShowTodos]. */
    val persistShowTodos: Boolean = false,
    /** Last-used todos toggle state; written automatically by [AgendaViewModel]. */
    val lastShowTodos: Boolean = true,
    /**
     * Set of calendar IDs that the user has chosen to hide.
     * Stores both HA entity IDs (e.g. "calendar.personal") and iOS
     * EKCalendar identifiers so the preference persists across launches.
     */
    val hiddenCalendarIds: Set<String> = emptySet(),
) {
    /** Resolves the view mode to use on startup. */
    val effectiveViewModeKey: String
        get() = if (persistViewMode) lastViewModeKey else defaultViewModeKey

    /** Resolves the todos toggle to use on startup. */
    val effectiveShowTodos: Boolean
        get() = if (persistShowTodos) lastShowTodos else defaultShowTodos
}
