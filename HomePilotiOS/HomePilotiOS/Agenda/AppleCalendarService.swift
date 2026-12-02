@preconcurrency import EventKit
import Foundation
import SwiftUI

// ─────────────────────────────────────────────────────────────────────────────
// AppleCalendarService
//
// Wraps EventKit. Provides:
//   • authorizationStatus  – current EKAuthorizationStatus (published)
//   • availableCalendars   – sorted list of EKCalendar objects (published)
//   • requestAccess()      – async permission request
//   • events(from:to:)     – reads EventKit off the main actor
//
// EventKit reads are local and fast, so there is no cache of our own: the shared
// AgendaViewModel holds the merged items (see AgendaDeviceCalendarFeed).
// ─────────────────────────────────────────────────────────────────────────────

// One EventKit occurrence on one day (multi-day events are split per day), converted to
// the shared `AgendaItem.Event` by `AgendaDeviceCalendarFeed`.
struct AppleCalendarEvent: Identifiable, Equatable, Sendable {
    let id: String
    let title: String
    let calendarId: String       // EKCalendar.calendarIdentifier
    let calendarTitle: String
    let colorHex: String         // derived from EKCalendar.cgColor
    let year: Int
    let month: Int
    let day: Int
    let startHour: Int
    let startMinute: Int
    let endHour: Int
    let endMinute: Int
    let isAllDay: Bool
}

struct AppleCalendarInfo: Identifiable, Equatable, Sendable {
    let id: String
    let title: String
    let colorHex: String
}

@MainActor
final class AppleCalendarService: ObservableObject {

    @Published private(set) var authorizationStatus: EKAuthorizationStatus =
        EKEventStore.authorizationStatus(for: .event)

    @Published private(set) var availableCalendars: [AppleCalendarInfo] = []
    @Published private(set) var isLoadingCalendars = false

    /// EventKit only posts `.EKEventStoreChanged` while a store instance is alive, so one
    /// is kept for the service's lifetime. Fetches still use their own off-main stores.
    private let observedStore = EKEventStore()

    var hasAccess: Bool {
        Self.hasCalendarAccess(authorizationStatus)
    }

    // ── Init ──────────────────────────────────────────────────────────────────

    init() {
        refreshAuthorizationStatus()
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /// Requests full calendar access. Returns `true` if access was granted.
    func requestAccess() async -> Bool {
        let granted = await Task.detached(priority: .userInitiated) {
            let store = EKEventStore()
            do {
                return try await store.requestFullAccessToEvents()
            } catch {
                return false
            }
        }.value
        refreshAuthorizationStatus()
        if granted {
            // A store made before access was granted sees no calendars until reset.
            observedStore.reset()
            await loadCalendars(force: true)
        }
        return granted
    }

    func loadCalendarsIfNeeded() async {
        guard Self.hasCalendarAccess(authorizationStatus) else {
            availableCalendars = []
            isLoadingCalendars = false
            return
        }
        guard availableCalendars.isEmpty else { return }
        await loadCalendars(force: false)
    }

    /// Every device event in [start, end), from all calendars: show/hide is applied in
    /// shared code, so toggling a calendar doesn't need a new read.
    func events(from start: Date, to end: Date) async -> [AppleCalendarEvent] {
        guard Self.hasCalendarAccess(authorizationStatus) else { return [] }
        return await Task.detached(priority: .utility) {
            Self.fetchEventsOffMain(from: start, to: end)
        }.value
    }

    /// Asks EventKit to pull from iCloud/CalDAV/Exchange now instead of on its own schedule.
    /// Anything new arrives later through `.EKEventStoreChanged`.
    func refreshSources() {
        guard hasAccess else { return }
        observedStore.refreshSourcesIfNecessary()
    }

    func refreshCalendars() {
        Task {
            refreshAuthorizationStatus()
            await loadCalendars(force: true)
        }
    }

    // ── Private ───────────────────────────────────────────────────────────────

    nonisolated private static func fetchEventsOffMain(from start: Date, to end: Date) -> [AppleCalendarEvent] {
        guard hasCalendarAccess(EKEventStore.authorizationStatus(for: .event)) else { return [] }

        let store = EKEventStore()
        let calendars = store.calendars(for: .event)
        guard !calendars.isEmpty else { return [] }

        let predicate = store.predicateForEvents(withStart: start, end: end, calendars: calendars)
        let rawEvents = store.events(matching: predicate)
        let mapped = rawEvents.flatMap { event in
            mapEvent(event)
        }
        return mapped
    }

    private func refreshAuthorizationStatus() {
        authorizationStatus = EKEventStore.authorizationStatus(for: .event)
        if !Self.hasCalendarAccess(authorizationStatus) {
            availableCalendars = []
        }
    }

    private func loadCalendars(force: Bool) async {
        guard Self.hasCalendarAccess(authorizationStatus) else {
            availableCalendars = []
            isLoadingCalendars = false
            return
        }
        if isLoadingCalendars { return }
        if !force && !availableCalendars.isEmpty { return }

        isLoadingCalendars = true
        let calendars = await Task.detached(priority: .utility) {
            Self.fetchCalendarsOffMain()
        }.value
        availableCalendars = calendars
        isLoadingCalendars = false
    }

    nonisolated private static func fetchCalendarsOffMain() -> [AppleCalendarInfo] {
        guard hasCalendarAccess(EKEventStore.authorizationStatus(for: .event)) else { return [] }
        let store = EKEventStore()
        let calendars = store
            .calendars(for: .event)
            .sorted { $0.title.localizedCompare($1.title) == .orderedAscending }
            .map {
                AppleCalendarInfo(
                    id: $0.calendarIdentifier,
                    title: $0.title,
                    colorHex: hexColor(from: $0.cgColor)
                )
            }
        return calendars
    }

    nonisolated private static func mapEvent(_ ev: EKEvent) -> [AppleCalendarEvent] {
        let cal = Calendar.current
        let baseId = ev.eventIdentifier ?? UUID().uuidString
        let colorHex = hexColor(from: ev.calendar.cgColor)

        if ev.isAllDay {
            let startDay = cal.startOfDay(for: ev.startDate)
            let rawEndDay = cal.startOfDay(for: ev.endDate)
            let endExclusive: Date
            if rawEndDay > startDay {
                endExclusive = rawEndDay
            } else {
                endExclusive = cal.date(byAdding: .day, value: 1, to: startDay) ?? startDay
            }
            var events: [AppleCalendarEvent] = []
            var current = startDay

            while current < endExclusive {
                let comps = cal.dateComponents([.year, .month, .day], from: current)
                events.append(
                    AppleCalendarEvent(
                        id: current == startDay ? baseId : "\(baseId)_\(Int(current.timeIntervalSince1970))",
                        title: ev.title ?? "",
                        calendarId: ev.calendar.calendarIdentifier,
                        calendarTitle: ev.calendar.title,
                        colorHex: colorHex,
                        year: comps.year ?? 1970,
                        month: comps.month ?? 1,
                        day: comps.day ?? 1,
                        startHour: 0,
                        startMinute: 0,
                        endHour: 23,
                        endMinute: 59,
                        isAllDay: true
                    )
                )

                guard let next = cal.date(byAdding: .day, value: 1, to: current) else { break }
                current = next
            }

            return events
        }

        guard ev.endDate > ev.startDate else { return [] }

        let startDay = cal.startOfDay(for: ev.startDate)
        let rawEndDay = cal.startOfDay(for: ev.endDate)
        let endComps = cal.dateComponents([.hour, .minute], from: ev.endDate)
        let endsAtStartOfDay = rawEndDay > startDay && (endComps.hour ?? 0) == 0 && (endComps.minute ?? 0) == 0
        let endDay: Date
        if endsAtStartOfDay {
            endDay = cal.date(byAdding: .day, value: -1, to: rawEndDay) ?? rawEndDay
        } else {
            endDay = rawEndDay
        }
        let startComps = cal.dateComponents([.hour, .minute], from: ev.startDate)
        var events: [AppleCalendarEvent] = []
        var current = startDay

        while current <= endDay {
            let isFirstDay = current == startDay
            let isLastDay = current == endDay
            let comps = cal.dateComponents([.year, .month, .day], from: current)

            events.append(
                AppleCalendarEvent(
                    id: isFirstDay ? baseId : "\(baseId)_\(Int(current.timeIntervalSince1970))",
                    title: ev.title ?? "",
                    calendarId: ev.calendar.calendarIdentifier,
                    calendarTitle: ev.calendar.title,
                    colorHex: colorHex,
                    year: comps.year ?? 1970,
                    month: comps.month ?? 1,
                    day: comps.day ?? 1,
                    startHour: isFirstDay ? (startComps.hour ?? 0) : 0,
                    startMinute: isFirstDay ? (startComps.minute ?? 0) : 0,
                    endHour: isLastDay && !endsAtStartOfDay ? (endComps.hour ?? 0) : 23,
                    endMinute: isLastDay && !endsAtStartOfDay ? (endComps.minute ?? 0) : 59,
                    isAllDay: false
                )
            )

            guard let next = cal.date(byAdding: .day, value: 1, to: current) else { break }
            current = next
        }

        return events
    }

    nonisolated private static func hasCalendarAccess(_ status: EKAuthorizationStatus) -> Bool {
        switch status {
        case .authorized, .fullAccess:
            return true
        default:
            return false
        }
    }

    /// Converts a CGColor to a CSS hex string like "#4A90D9".
    /// Falls back to a neutral blue on any conversion failure.
    nonisolated private static func hexColor(from cgColor: CGColor?) -> String {
        guard
            let cgColor,
            let converted = cgColor.converted(
                to: CGColorSpaceCreateDeviceRGB(),
                intent: .defaultIntent,
                options: nil
            ),
            let comps = converted.components,
            comps.count >= 3
        else { return "#4A90D9" }

        let r = Int((comps[0] * 255).rounded())
        let g = Int((comps[1] * 255).rounded())
        let b = Int((comps[2] * 255).rounded())
        return String(format: "#%02X%02X%02X", r, g, b)
    }
}
