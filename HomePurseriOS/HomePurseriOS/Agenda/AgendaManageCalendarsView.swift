import SwiftUI

/// "Manage Calendars…": every calendar the agenda can show, with its colour, plus
/// device-calendar access and display options. A popover on iPad, a sheet on iPhone;
/// the place for agenda settings as they grow. The toolbar menu keeps the quick toggles.
struct AgendaManageCalendarsView: View {
    let showTodos: Bool
    let homeAssistantCalendars: [AgendaCalendarOption]
    let appleCalendars: [AgendaCalendarOption]
    let hasAppleAccess: Bool
    let hiddenIds: Set<String>
    let onToggleTodos: () -> Void
    let onToggleCalendar: (String) -> Void
    let onRequestAppleAccess: () -> Void

    var body: some View {
        List {
            Section {
                if homeAssistantCalendars.isEmpty {
                    Text("No calendars found in Home Assistant.")
                        .foregroundStyle(Color.hpTextSecondary)
                } else {
                    ForEach(homeAssistantCalendars) { calendarRow($0) }
                }
            } header: {
                Text("Home Assistant")
            }

            Section {
                if hasAppleAccess {
                    if appleCalendars.isEmpty {
                        Text("No calendars on this device.")
                            .foregroundStyle(Color.hpTextSecondary)
                    } else {
                        ForEach(appleCalendars) { calendarRow($0) }
                    }
                } else {
                    Button("Allow Calendar Access", systemImage: "calendar.badge.plus", action: onRequestAppleAccess)
                }
            } header: {
                Text("On This Device")
            } footer: {
                if !hasAppleAccess {
                    Text("Shows your iCloud and other device calendars next to Home Assistant's. They stay on this device.")
                }
            }

            Section("Display") {
                Toggle("To-Dos on Calendar", systemImage: "checklist", isOn: Binding(
                    get: { showTodos },
                    set: { _ in onToggleTodos() }
                ))
            }
        }
        .listStyle(.insetGrouped)
        .navigationTitle("Calendars")
        .navigationBarTitleDisplayMode(.inline)
    }

    private func calendarRow(_ calendar: AgendaCalendarOption) -> some View {
        Toggle(isOn: Binding(
            get: { !hiddenIds.contains(calendar.id) },
            set: { _ in onToggleCalendar(calendar.id) }
        )) {
            Label {
                Text(calendar.name)
            } icon: {
                Image(systemName: "circle.fill")
                    .foregroundStyle(calendar.colorHex.map { Color(hex: $0) } ?? .hpTextSecondary)
                    .accessibilityHidden(true)
            }
        }
    }
}

#Preview("Manage calendars") {
    NavigationStack {
        AgendaManageCalendarsView(
            showTodos: true,
            homeAssistantCalendars: [
                AgendaCalendarOption(id: "calendar.family", name: "Family", colorHex: "#FF9500"),
                AgendaCalendarOption(id: "calendar.work", name: "Work", colorHex: "#007AFF"),
            ],
            appleCalendars: [],
            hasAppleAccess: false,
            hiddenIds: ["calendar.work"],
            onToggleTodos: {},
            onToggleCalendar: { _ in },
            onRequestAppleAccess: {}
        )
    }
}
