import SwiftUI
import shared

/// What the Agenda offers from the keyboard, published by `AgendaScreen` while it's the
/// focused scene's content.
struct AgendaCommandActions {
    let selectMode: (CalendarViewMode) -> Void
    let goToToday: () -> Void
    let newEvent: () -> Void
    let refresh: () -> Void
}

extension FocusedValues {
    @Entry var agendaCommands: AgendaCommandActions?
}

/// The Agenda's keyboard shortcuts as a real menu: on iPad holding ⌘ lists them, and
/// they work whichever control has focus. Disabled when the Agenda isn't on screen.
struct AgendaCommands: Commands {
    @FocusedValue(\.agendaCommands) private var actions

    var body: some Commands {
        CommandMenu("Agenda") {
            Group {
                Button("New Event") { actions?.newEvent() }
                    .keyboardShortcut("n")
                Button("Go to Today") { actions?.goToToday() }
                    .keyboardShortcut("t")
                Button("Refresh") { actions?.refresh() }
                    .keyboardShortcut("r")
                Divider()
                ForEach(AgendaViewPicker.options) { option in
                    Button(option.title) { actions?.selectMode(option.mode) }
                        .keyboardShortcut(option.key)
                }
            }
            .disabled(actions == nil)
        }
    }
}
