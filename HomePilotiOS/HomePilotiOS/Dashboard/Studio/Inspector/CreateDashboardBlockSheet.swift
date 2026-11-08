@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct CreateDashboardBlockSheet: View {
    @StateViewModel var viewModel: DashboardViewModel
    let parentSectionId: String?
    let onCreated: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var showDynamicBlock = false

    var body: some View {
        NavigationStack {
            List {
                if parentSectionId == nil {
                    Section("Home overview") {
                        Button("Home at a glance") { createOverview(.homeataglance) }
                        Button("Needs attention") { createOverview(.needsattention) }
                        Button("Favourites") { createOverview(.favourites) }
                    }
                    Section("Predefined Blocks") {
                        Button("Rooms, Lights, or Unassigned Devices", systemImage: "rectangle.3.group") { showDynamicBlock = true }
                    }
                }
                Section("Layouts") {
                ForEach(availableCases, id: \.name) { blockType in
                Button {
                    create(blockType)
                } label: {
                    VStack(alignment: .leading, spacing: 5) {
                        Label(blockType.displayName, systemImage: blockType.symbolName).font(.headline)
                        Text(blockType.blockDescription).font(.caption).foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .disabled(isSectionFull)
            }
                }
            }
            .navigationTitle(parentSectionId == nil ? "Add Section or Layout" : "Add Layout to Section")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
        }
        .sheet(isPresented: $showDynamicBlock) {
            DashboardDynamicBlockEditorSheet(blockId: nil, viewModel: viewModel) { id in
                dismiss()
                onCreated(id)
            }
        }
    }

    private func createOverview(_ kind: DashboardOverviewKind) {
        Task {
            if let id = try? await asyncFunction(for: viewModel.createOverviewSection(kind: kind)), !id.isEmpty {
                dismiss()
                onCreated(id)
            }
        }
    }

    private func create(_ type: DashboardBlockType) {
        guard !isSectionFull else { return }
        Task {
            let id: String?
            if let parentSectionId {
                id = try? await asyncFunction(for: viewModel.createSectionBlock(sectionId: parentSectionId, type: type))
            } else {
                id = try? await asyncFunction(for: viewModel.createDashboardBlock(type: type))
            }
            if let id, !id.isEmpty {
                dismiss()
                onCreated(id)
            }
        }
    }

    private var availableCases: [DashboardBlockType] {
        DashboardBlockType.dashboardCases
    }

    private var isSectionFull: Bool {
        guard let parentSectionId,
              let section = viewModel.uiState.allContainers.first(where: { $0.id == parentSectionId })
        else { return false }
        return section.isSectionChildCapacityReached
    }
}

#Preview("Add dashboard block") {
    CreateDashboardBlockSheet(
        viewModel: MockDashboardViewModel(),
        parentSectionId: nil,
        onCreated: { _ in }
    )
}
