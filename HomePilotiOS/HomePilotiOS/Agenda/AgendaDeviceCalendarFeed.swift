import Foundation
import shared

/// Feeds the device's calendars (EventKit) into the shared `AgendaViewModel`, which merges
/// them with Home Assistant's, applies show/hide and sorting, and says which days to load
/// next (`deviceEventWindow`). Android does the same from its Calendar Provider.
@MainActor
final class AgendaDeviceCalendarFeed {
    private var task: Task<Void, Never>?

    /// Hands the calendar list to the view model (names and colours for menus and details).
    func publishCalendars(_ calendars: [AppleCalendarInfo], to viewModel: AgendaViewModel, hasAccess: Bool) {
        guard hasAccess else {
            viewModel.clearDeviceCalendars()
            return
        }
        viewModel.setDeviceCalendars(
            calendars: calendars.map { DeviceCalendar(id: $0.id, title: $0.title, colorHex: $0.colorHex) }
        )
    }

    /// Reads `window` from EventKit and hands the events to the view model.
    func load(_ window: DeviceEventWindow?, using service: AppleCalendarService, into viewModel: AgendaViewModel) {
        task?.cancel()
        guard service.hasAccess else {
            viewModel.clearDeviceCalendars()
            return
        }
        guard let window,
              let start = AgendaDateFormat.date(window.start),
              let lastDay = AgendaDateFormat.date(window.end),
              let end = Calendar.current.date(byAdding: .day, value: 1, to: lastDay) else { return }

        task = Task {
            let events = await service.events(from: start, to: end)
            guard !Task.isCancelled else { return }
            viewModel.setDeviceEvents(start: window.start, end: window.end, events: events.map(\.agendaEvent))
        }
    }

    func cancel() {
        task?.cancel()
    }
}

extension AppleCalendarEvent {
    /// As a shared agenda event. `entityId` is the device calendar, so show/hide applies.
    var agendaEvent: AgendaItem.Event {
        AgendaItem.Event(
            id: id,
            title: title,
            description: "",
            year: Int32(year),
            month: Int32(month),
            day: Int32(day),
            startHour: Int32(startHour),
            startMinute: Int32(startMinute),
            endHour: Int32(endHour),
            endMinute: Int32(endMinute),
            isAllDay: isAllDay,
            colorHex: colorHex,
            entityId: calendarId
        )
    }
}
