import SwiftUI

/// One calendar row in the toolbar menu.
struct AgendaCalendarOption: Identifiable, Hashable {
    let id: String
    let name: String
    /// Nil when no item from this calendar has loaded yet, so its colour isn't known.
    let colorHex: String?
}

// ─────────────────────────────────────────────────────────────────────────────
// AgendaViewOptionsMenu — toolbar dropdown that doubles as the calendar legend:
// each calendar is listed with its colour and toggles in place (the menu stays
// open), plus the to-dos switch. No separate sheet.
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaViewOptionsMenu: View {
    let showTodos: Bool
    let homeAssistantCalendars: [AgendaCalendarOption]
    let appleCalendars: [AgendaCalendarOption]
    let hasAppleAccess: Bool
    let hiddenIds: Set<String>
    let onToggleTodos: () -> Void
    let onToggleCalendar: (String) -> Void
    let onRequestAppleAccess: () -> Void
    let onRefresh: () -> Void
    let onManage: () -> Void

    private var hiddenCount: Int {
        (homeAssistantCalendars + appleCalendars).filter { hiddenIds.contains($0.id) }.count
    }

    var body: some View {
        Menu {
            Section {
                Toggle("To-Dos on Calendar", systemImage: "checklist", isOn: Binding(
                    get: { showTodos },
                    set: { _ in onToggleTodos() }
                ))
                .menuActionDismissBehavior(.disabled)
            }

            if !homeAssistantCalendars.isEmpty {
                Section("Home Assistant") {
                    ForEach(homeAssistantCalendars) { calendarToggle($0) }
                }
            }

            Section("On This Device") {
                if hasAppleAccess {
                    ForEach(appleCalendars) { calendarToggle($0) }
                } else {
                    Button("Show Device Calendars…", systemImage: "calendar.badge.plus", action: onRequestAppleAccess)
                }
            }

            Section {
                Button("Refresh", systemImage: "arrow.clockwise", action: onRefresh)
                Button("Manage Calendars…", systemImage: "gearshape", action: onManage)
            }
        } label: {
            // Icon only: a title wrapped onto two lines in narrower iPad widths. The style is
            // set on the label, not the menu, so the menu's items keep their names. The
            // caller supplies the glass: the nav bar, or `.buttonStyle(.glass)`.
            Label("Calendars", systemImage: hiddenCount > 0 ? "calendar.badge.minus" : "calendar")
                .labelStyle(.iconOnly)
                .accessibilityLabel(hiddenCount > 0 ? "Calendars, \(hiddenCount) hidden" : "Calendars")
        }
        .accessibilityIdentifier("agendaCalendarsMenu")
    }

    private func calendarToggle(_ calendar: AgendaCalendarOption) -> some View {
        Toggle(isOn: Binding(
            get: { !hiddenIds.contains(calendar.id) },
            set: { _ in onToggleCalendar(calendar.id) }
        )) {
            Label {
                Text(calendar.name)
            } icon: {
                // The swatch is the legend: it names what each colour on the grid means.
                Self.swatch(calendar.colorHex)
            }
        }
        .menuActionDismissBehavior(.disabled)
    }

    /// A circle pre-rendered in the calendar's colour. Menus tint SF Symbols with the
    /// label colour and ignore SwiftUI styling, so the colour is baked into the image.
    static func swatch(_ hex: String?) -> Image {
        let color = hex.map { UIColor(agendaHex: $0) } ?? UIColor(resource: .hpTextSecondary)
        let symbol = UIImage(systemName: "circle.fill")?
            .withTintColor(color, renderingMode: .alwaysOriginal)
        return symbol.map { Image(uiImage: $0) } ?? Image(systemName: "circle.fill")
    }
}

