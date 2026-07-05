import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaViewOptionsMenu — toolbar button with a mode picker and todos toggle
//
// iOS pattern: a Menu in the trailing toolbar, matching Apple Calendar.app.
// The Picker uses .inline style so modes appear as a flat list with checkmarks.
// A Divider separates the mode section from the "Show To-Dos" toggle and
// a second Divider separates that from the "Calendars…" picker entry point.
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaViewOptionsMenu: View {
    let currentMode: CalendarViewMode
    let showTodos: Bool
    let onSelectMode: (CalendarViewMode) -> Void
    let onToggleTodos: () -> Void
    let onShowCalendarPicker: () -> Void

    var body: some View {
        Menu {
            // ── View mode section ──────────────────────────────────────────
            Picker("View", selection: Binding(
                get: { currentMode },
                set: { onSelectMode($0) }
            )) {
                Label("Day",    systemImage: "rectangle.portrait")
                    .tag(CalendarViewMode.singleDay)
                Label("Week",   systemImage: "calendar.day.timeline.left")
                    .tag(CalendarViewMode.week)
                Label("Month",  systemImage: "calendar")
                    .tag(CalendarViewMode.month)
                Label("Year",   systemImage: "calendar.badge.clock")
                    .tag(CalendarViewMode.year)
                Label("Agenda", systemImage: "list.bullet.rectangle")
                    .tag(CalendarViewMode.agenda)
            }
            .pickerStyle(.inline)

            Divider()

            // ── Todos visibility toggle ────────────────────────────────────
            Button {
                onToggleTodos()
            } label: {
                Label(
                    showTodos ? "Hide To-Dos" : "Show To-Dos",
                    systemImage: showTodos ? "checkmark.square.fill" : "square"
                )
            }

            Divider()

            // ── Calendar picker ────────────────────────────────────────────
            Button {
                onShowCalendarPicker()
            } label: {
                Label("Calendars…", systemImage: "calendar")
            }
        } label: {
            Image(systemName: "line.3.horizontal.decrease")
                .font(.system(size: 17))
        }
    }
}
