import SwiftUI
import shared

/// Day · Week · Month · Year · List as a segmented control: in the iPad control row or
/// nav bar, full width under the nav bar on iPhone. ⌘1–⌘5 come from `AgendaCommands`.
struct AgendaViewPicker: View {
    let mode: CalendarViewMode
    let onSelect: (CalendarViewMode) -> Void

    struct Option: Identifiable {
        let mode: CalendarViewMode
        let title: String
        let key: KeyEquivalent
        var id: String { title }
    }

    static let options: [Option] = [
        Option(mode: .singleDay, title: "Day", key: "1"),
        Option(mode: .week, title: "Week", key: "2"),
        Option(mode: .month, title: "Month", key: "3"),
        Option(mode: .year, title: "Year", key: "4"),
        Option(mode: .agenda, title: "List", key: "5"),
    ]

    var body: some View {
        Picker("View", selection: Binding(get: { mode }, set: onSelect)) {
            ForEach(Self.options) { option in
                Text(option.title).tag(option.mode)
            }
        }
        .pickerStyle(.segmented)
        .accessibilityIdentifier("agendaViewPicker")
    }
}

#Preview("Agenda view picker") {
    AgendaViewPicker(mode: .week, onSelect: { _ in })
        .padding()
}
