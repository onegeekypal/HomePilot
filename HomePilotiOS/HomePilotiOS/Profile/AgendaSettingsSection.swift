import SwiftUI
import shared

struct AgendaSettingsSection: View {
    let viewModel: AgendaSettingsViewModel

    private let viewModeOptions: [(label: String, key: String)] = [
        ("Day", "SINGLE_DAY"), ("Week", "WEEK"), ("Month", "MONTH"),
        ("Year", "YEAR"), ("Agenda", "AGENDA"),
    ]

    private func viewModeTag(_ prefs: AgendaPreferences) -> String {
        prefs.persistViewMode ? "PERSIST" : prefs.defaultViewModeKey
    }

    private func showTodosTag(_ prefs: AgendaPreferences) -> String {
        prefs.persistShowTodos ? "PERSIST" : (prefs.defaultShowTodos ? "true" : "false")
    }

    private var prefs: AgendaPreferences { viewModel.preferences }

    var body: some View {
        Section {
            Picker("Default view", selection: Binding(
                get: { viewModeTag(prefs) },
                set: { tag in
                    if tag == "PERSIST" { viewModel.setPersistViewMode() }
                    else { viewModel.setDefaultViewMode(modeKey: tag) }
                }
            )) {
                ForEach(viewModeOptions, id: \.key) { option in
                    Text(option.label).tag(option.key)
                }
                Divider()
                Label("Remember last", systemImage: "arrow.counterclockwise").tag("PERSIST")
            }

            Picker("Show To-Dos", selection: Binding(
                get: { showTodosTag(prefs) },
                set: { tag in
                    if tag == "PERSIST" { viewModel.setPersistShowTodos() }
                    else { viewModel.setDefaultShowTodos(value: tag == "true") }
                }
            )) {
                Text("Always on").tag("true")
                Text("Always off").tag("false")
                Divider()
                Label("Remember last", systemImage: "arrow.counterclockwise").tag("PERSIST")
            }
        } header: {
            Text("Agenda")
        } footer: {
            Text("These preferences apply the next time you open the app.")
                .font(.hpFootnote)
        }
    }
}
