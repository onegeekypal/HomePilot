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
//   • cachedEvents(...)    – returns persisted AppleCalendarEvent structs first
//   • refreshEvents(...)   – refreshes EventKit off the main actor and updates cache
// ─────────────────────────────────────────────────────────────────────────────

// Plain Swift struct that mirrors AgendaItem.Event shape so it can be merged
// with HA events on the iOS side without importing KMM types here.
struct AppleCalendarEvent: Identifiable, Codable, Equatable, Sendable {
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

private struct CachedAppleCalendarWindow: Codable {
    let key: String
    let savedAtEpochSeconds: TimeInterval
    let events: [AppleCalendarEvent]
}

private struct AppleCalendarCacheFile: Codable {
    var entries: [CachedAppleCalendarWindow] = []
}

private actor AppleCalendarEventCache {
    static let shared = AppleCalendarEventCache()

    private let maxEntries = 24
    private let fileURL: URL
    private let decoder = JSONDecoder()
    private let encoder = JSONEncoder()

    init() {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let directory = base.appendingPathComponent("HomePilot", isDirectory: true)
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        fileURL = directory.appendingPathComponent("apple_calendar_cache.json")
        encoder.outputFormatting = [.sortedKeys]
    }

    func load(key: String) -> [AppleCalendarEvent] {
        let startedAt = appleCalendarNow()
        let cache = loadFile()
        let events = cache.entries.first { $0.key == key }?.events ?? []
        appleCalendarLog("cache load keyHash=\(key.hashValue) entries=\(cache.entries.count) events=\(events.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        return events
    }

    func save(key: String, events: [AppleCalendarEvent]) {
        let startedAt = appleCalendarNow()
        var cache = loadFile()
        cache.entries.removeAll { $0.key == key }
        cache.entries.insert(
            CachedAppleCalendarWindow(
                key: key,
                savedAtEpochSeconds: Date().timeIntervalSince1970,
                events: events
            ),
            at: 0
        )
        if cache.entries.count > maxEntries {
            cache.entries = Array(cache.entries.prefix(maxEntries))
        }
        guard let data = try? encoder.encode(cache) else { return }
        try? data.write(to: fileURL, options: [.atomic])
        appleCalendarLog("cache save keyHash=\(key.hashValue) entries=\(cache.entries.count) events=\(events.count) bytes=\(data.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
    }

    private func loadFile() -> AppleCalendarCacheFile {
        let startedAt = appleCalendarNow()
        guard
            let data = try? Data(contentsOf: fileURL),
            let cache = try? decoder.decode(AppleCalendarCacheFile.self, from: data)
        else {
            appleCalendarLog("cache file miss/unreadable elapsed=\(appleCalendarElapsedMs(startedAt))ms")
            return AppleCalendarCacheFile()
        }
        appleCalendarLog("cache file decoded bytes=\(data.count) entries=\(cache.entries.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        return cache
    }
}

@MainActor
final class AppleCalendarService: ObservableObject {

    @Published private(set) var authorizationStatus: EKAuthorizationStatus =
        EKEventStore.authorizationStatus(for: .event)

    @Published private(set) var availableCalendars: [AppleCalendarInfo] = []
    @Published private(set) var isLoadingCalendars = false

    var hasAccess: Bool {
        Self.hasCalendarAccess(authorizationStatus)
    }

    // ── Init ──────────────────────────────────────────────────────────────────

    init() {
        let startedAt = appleCalendarNow()
        appleCalendarLog("service init start")
        refreshAuthorizationStatus()
        appleCalendarLog("service init done elapsed=\(appleCalendarElapsedMs(startedAt))ms status=\(authorizationStatus.rawValue) calendars=\(availableCalendars.count)")
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /// Requests full calendar access. Returns `true` if access was granted.
    func requestAccess() async -> Bool {
        let startedAt = appleCalendarNow()
        appleCalendarLog("requestAccess start")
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
            await loadCalendars(force: true)
        }
        appleCalendarLog("requestAccess done granted=\(granted) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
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

    /// Returns all events in the given date window, optionally restricted to
    /// a subset of calendars. Hidden calendars (by EKCalendar identifier) are
    /// excluded before building the predicate.
    func cachedEvents(
        from start: Date,
        to end: Date,
        hiddenCalendarIds: Set<String> = []
    ) async -> [AppleCalendarEvent] {
        guard Self.hasCalendarAccess(authorizationStatus) else { return [] }
        let startedAt = appleCalendarNow()
        return await AppleCalendarEventCache.shared.load(
            key: cacheKey(from: start, to: end, hiddenCalendarIds: hiddenCalendarIds)
        )
        .loggingAppleCalendarResult("cachedEvents", startedAt: startedAt)
    }

    func refreshEvents(
        from start: Date,
        to end: Date,
        hiddenCalendarIds: Set<String> = []
    ) async -> [AppleCalendarEvent] {
        guard Self.hasCalendarAccess(authorizationStatus) else { return [] }
        let startedAt = appleCalendarNow()
        let key = cacheKey(from: start, to: end, hiddenCalendarIds: hiddenCalendarIds)
        let hiddenIds = hiddenCalendarIds
        appleCalendarLog("refreshEvents start window=\(start)..\(end) hidden=\(hiddenIds.count)")
        let events = await Task.detached(priority: .utility) {
            Self.fetchEventsOffMain(from: start, to: end, hiddenCalendarIds: hiddenIds)
        }.value
        appleCalendarLog("refreshEvents detached fetch done events=\(events.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        await AppleCalendarEventCache.shared.save(key: key, events: events)
        appleCalendarLog("refreshEvents done events=\(events.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        return events
    }

    func refreshCalendars() {
        let startedAt = appleCalendarNow()
        Task {
            refreshAuthorizationStatus()
            await loadCalendars(force: true)
            appleCalendarLog("refreshCalendars done elapsed=\(appleCalendarElapsedMs(startedAt))ms status=\(authorizationStatus.rawValue) calendars=\(availableCalendars.count)")
        }
    }

    nonisolated static func cacheKey(
        from start: Date,
        to end: Date,
        hiddenCalendarIds: Set<String>
    ) -> String {
        let hidden = hiddenCalendarIds.sorted().joined(separator: ",")
        return [
            "v3",
            "\(Int(start.timeIntervalSince1970))",
            "\(Int(end.timeIntervalSince1970))",
            hidden,
        ].joined(separator: "|")
    }

    // ── Private ───────────────────────────────────────────────────────────────

    private func cacheKey(
        from start: Date,
        to end: Date,
        hiddenCalendarIds: Set<String>
    ) -> String {
        Self.cacheKey(from: start, to: end, hiddenCalendarIds: hiddenCalendarIds)
    }

    nonisolated private static func fetchEventsOffMain(
        from start: Date,
        to end: Date,
        hiddenCalendarIds: Set<String>
    ) -> [AppleCalendarEvent] {
        let startedAt = appleCalendarNow()
        appleCalendarLog("fetchEventsOffMain start window=\(start)..\(end) hidden=\(hiddenCalendarIds.count)")
        guard hasCalendarAccess(EKEventStore.authorizationStatus(for: .event)) else { return [] }

        let store = EKEventStore()
        let visibleCalendars = store
            .calendars(for: .event)
            .filter { !hiddenCalendarIds.contains($0.calendarIdentifier) }
        appleCalendarLog("fetchEventsOffMain calendars visible=\(visibleCalendars.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        guard !visibleCalendars.isEmpty else { return [] }

        let predicate = store.predicateForEvents(
            withStart: start,
            end: end,
            calendars: visibleCalendars
        )
        let rawEvents = store.events(matching: predicate)
        appleCalendarLog("fetchEventsOffMain EventKit returned raw=\(rawEvents.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        let mapped = rawEvents.flatMap { event in
            mapEvent(event)
        }
        appleCalendarLog("fetchEventsOffMain mapped=\(mapped.count) total=\(appleCalendarElapsedMs(startedAt))ms")
        return mapped
    }

    private func refreshAuthorizationStatus() {
        let startedAt = appleCalendarNow()
        authorizationStatus = EKEventStore.authorizationStatus(for: .event)
        if !Self.hasCalendarAccess(authorizationStatus) {
            availableCalendars = []
        }
        appleCalendarLog("refreshAuthorizationStatus status=\(authorizationStatus.rawValue) calendars=\(availableCalendars.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
    }

    private func loadCalendars(force: Bool) async {
        guard Self.hasCalendarAccess(authorizationStatus) else {
            availableCalendars = []
            isLoadingCalendars = false
            return
        }
        if isLoadingCalendars { return }
        if !force && !availableCalendars.isEmpty { return }

        let startedAt = appleCalendarNow()
        isLoadingCalendars = true
        appleCalendarLog("loadCalendars start force=\(force)")
        let calendars = await Task.detached(priority: .utility) {
            Self.fetchCalendarsOffMain()
        }.value
        availableCalendars = calendars
        isLoadingCalendars = false
        appleCalendarLog("loadCalendars done calendars=\(calendars.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
    }

    nonisolated private static func fetchCalendarsOffMain() -> [AppleCalendarInfo] {
        let startedAt = appleCalendarNow()
        appleCalendarLog("fetchCalendarsOffMain start")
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
        appleCalendarLog("fetchCalendarsOffMain done calendars=\(calendars.count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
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

private func appleCalendarNow() -> CFAbsoluteTime {
    CFAbsoluteTimeGetCurrent()
}

private func appleCalendarElapsedMs(_ startedAt: CFAbsoluteTime) -> Int {
    Int((CFAbsoluteTimeGetCurrent() - startedAt) * 1000)
}

private func appleCalendarLog(_ message: String) {
    #if DEBUG
    NSLog("AppleCalendarService operation_event")
    #endif
}

private extension Array where Element == AppleCalendarEvent {
    func loggingAppleCalendarResult(_ label: String, startedAt: CFAbsoluteTime) -> [AppleCalendarEvent] {
        appleCalendarLog("\(label) done events=\(count) elapsed=\(appleCalendarElapsedMs(startedAt))ms")
        return self
    }
}
