import Foundation
import shared

/// Formats the shared `AgendaDates.headerRange` in the user's locale. Which dates a label
/// covers is decided in shared code (same on Android); only the wording is per platform.
enum AgendaDateFormat {
    /// "Tue 1 Dec", "1 – 3 Dec", "28 Nov – 4 Dec", "Dec 2026", "2026" or "Upcoming".
    static func label(_ range: AgendaDateRange) -> String {
        guard let start = date(range.start), let end = date(range.end) else { return "" }
        switch range.kind {
        case .day:
            return start.formatted(.dateTime.weekday(.abbreviated).day().month(.abbreviated))
        case .days:
            let from = range.isWithinOneMonth
                ? start.formatted(.dateTime.day())
                : start.formatted(.dateTime.day().month(.abbreviated))
            return from + " – " + end.formatted(.dateTime.day().month(.abbreviated))
        case .month:
            return start.formatted(.dateTime.month(.abbreviated).year())
        case .year:
            return start.formatted(.dateTime.year())
        default:
            return "Upcoming"
        }
    }

    /// The selected day as a shared `AgendaDay`.
    static func day(year: Int32, month: Int32, day: Int32) -> AgendaDay {
        AgendaDay(year: year, month: month, day: day)
    }

    static func date(_ day: AgendaDay) -> Date? {
        Calendar.current.date(from: DateComponents(year: Int(day.year), month: Int(day.month), day: Int(day.day)))
    }
}
