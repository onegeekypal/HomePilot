package pl.onegeekypal.homepurser.mainTabs.agenda

/**
 * The display mode for the Agenda / Calendar screen.
 *
 * Used by [AgendaViewModel] to determine:
 *  - the data-fetch window width
 *  - the header label format
 *  - page navigation step size (prev/next page buttons)
 *
 * Exposed as a KMP enum so both Android Compose and SwiftUI can consume it directly.
 */
enum class CalendarViewMode {
    /** Single-day 24-hour timeline (default). */
    SINGLE_DAY,

    /** Google Calendar–style 7-column × 24-row week grid. */
    WEEK,

    /** Month grid with per-day event chips. */
    MONTH,

    /** Year overview with 12 mini-month grids. */
    YEAR,

    /**
     * Chronological rolling list.
     * Fetches ±30/90 days around the anchor date; past items are styled dimmed.
     */
    AGENDA,
}
