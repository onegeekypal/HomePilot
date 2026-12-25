import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

/// Pick devices to add to a section. Devices are grouped by room, searchable, and those already
/// in the section are left out. On Room and Category pages this brings hidden devices back.
struct AddWidgetSheet: View {
    let section: DashboardPageSectionUiState
    let route: DashboardRoute
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var query = ""
    @State private var selected: Set<String> = []

    /// What this page offers (a room its devices, a category its kinds), read once when the sheet opens.
    @State private var offered: [DashboardEntityCandidate] = []

    private var candidates: [DashboardEntityCandidate] {
        let present = Set(section.widgets.map(\.card.entityId))
        return offered.filter { !present.contains($0.entityId) && matches($0) }
    }

    private var groups: [(room: String, items: [DashboardEntityCandidate])] {
        Dictionary(grouping: candidates) { $0.areaName ?? "No room" }
            .map { (room: $0.key, items: $0.value.sorted { $0.title < $1.title }) }
            .sorted { lhs, rhs in
                if lhs.room == "No room" { return false }
                if rhs.room == "No room" { return true }
                return lhs.room < rhs.room
            }
    }

    var body: some View {
        NavigationStack {
            List {
                if groups.isEmpty {
                    ContentUnavailableView(
                        query.isEmpty ? "Everything is already here" : "No matching devices",
                        systemImage: query.isEmpty ? "checkmark.circle" : "magnifyingglass",
                        description: Text(query.isEmpty ? "All matching devices are already on this page." : "Try another name or room.")
                    )
                }
                ForEach(groups, id: \.room) { group in
                    Section(group.room) {
                        ForEach(group.items, id: \.entityId) { candidate in
                            row(candidate)
                        }
                    }
                }
            }
            .searchable(text: $query, prompt: "Devices and rooms")
            .navigationTitle("Add Devices")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel", action: dismiss.callAsFunction)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(selected.isEmpty ? "Add" : "Add \(selected.count)") {
                        viewModel.addWidgets(sectionId: section.id, entityIds: Array(selected))
                        dismiss()
                    }
                    .disabled(selected.isEmpty)
                    .accessibilityIdentifier("addWidgetsConfirm")
                }
            }
        }
        .accessibilityIdentifier("addWidgetSheet")
        .onAppear { offered = viewModel.addCandidates() }
    }

    private func row(_ candidate: DashboardEntityCandidate) -> some View {
        let isSelected = selected.contains(candidate.entityId)
        return Button {
            if isSelected { selected.remove(candidate.entityId) } else { selected.insert(candidate.entityId) }
        } label: {
            HStack(spacing: Theme.Space.x12) {
                Image(systemName: symbol(for: candidate))
                    .font(.hpBody.weight(.semibold))
                    .foregroundStyle(Color.accentColor)
                    .frame(width: 32, height: 32)
                    .background(Color.accentColor.opacity(0.12), in: Circle())
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 2) {
                    Text(candidate.title).foregroundStyle(Color.hpText)
                    Text(candidate.deviceType).font(.hpCaption).foregroundStyle(Color.hpTextSecondary)
                }
                Spacer()
                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(isSelected ? Color.accentColor : Color.hpTextSecondary)
                    .accessibilityHidden(true)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityIdentifier("addCandidate_\(candidate.entityId)")
    }

    private func matches(_ candidate: DashboardEntityCandidate) -> Bool {
        let text = query.trimmingCharacters(in: .whitespaces)
        guard !text.isEmpty else { return true }
        return candidate.title.localizedCaseInsensitiveContains(text) ||
            (candidate.areaName ?? "").localizedCaseInsensitiveContains(text)
    }

    private func symbol(for candidate: DashboardEntityCandidate) -> String {
        switch candidate.domain {
        case "light": "lightbulb"
        case "switch", "input_boolean": "switch.2"
        case "fan": "fan"
        case "cover": "blinds.horizontal.closed"
        case "climate": "thermometer.medium"
        case "lock": "lock"
        case "binary_sensor": "sensor"
        default: "gauge.with.dots.needle.50percent"
        }
    }
}
