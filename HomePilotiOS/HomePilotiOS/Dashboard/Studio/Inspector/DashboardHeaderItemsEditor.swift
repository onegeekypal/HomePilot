@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardHeaderItemsEditor: View {
    let container: DashboardContainerUiState
    @StateViewModel var viewModel: DashboardViewModel
    @State private var editingItem: DashboardHeaderItemUiState?
    @State private var itemKind = DashboardHeaderItemKind.status
    @State private var itemEntity = ""
    @State private var itemAction = DashboardHeaderActionType.toggle
    @State private var itemLabel = ""
    @State private var showItemEditor = false
    @State private var mutationInProgress = false
    @State private var mutationError: String?

    var body: some View {
        ForEach(Array(container.headerItems.enumerated()), id: \.element.id) { index, item in
            HStack(spacing: DashboardDesign.spaceS) {
                Button {
                    editingItem = item
                    itemKind = item.kind
                    itemEntity = item.entityId
                    itemAction = item.action ?? .toggle
                    itemLabel = item.label ?? ""
                    showItemEditor = true
                } label: {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(item.label ?? candidateTitle(item.entityId))
                        Text(item.kind == .status ? "Compact status" : item.action?.displayName ?? "Action")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                .buttonStyle(.plain)
                Spacer()
                Button { move(item, by: -1) } label: { Image(systemName: "arrow.up") }
                    .disabled(index == 0)
                    .accessibilityLabel("Move header item earlier")
                Button { move(item, by: 1) } label: { Image(systemName: "arrow.down") }
                    .disabled(index == container.headerItems.count - 1)
                    .accessibilityLabel("Move header item later")
                Button(role: .destructive) { remove(item) } label: { Image(systemName: "trash") }
                    .accessibilityLabel("Delete header item")
            }
            .frame(minHeight: 44)
            .disabled(mutationInProgress)
        }

        if let mutationError {
            Label(mutationError, systemImage: "exclamationmark.triangle.fill")
                .font(.caption)
                .foregroundStyle(.red)
                .accessibilityIdentifier("dashboardHeaderItemsError")
        }

        Group {
            if container.headerItems.count < 5 {
                Menu {
                    Button("Compact status") { beginNew(.status) }
                    Button("Action") { beginNew(.action) }
                } label: {
                    Label("Add item", systemImage: "plus")
                }
                .accessibilityIdentifier("dashboardHeaderItemAdd")
            } else {
                Text("Maximum of five header items")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .disabled(mutationInProgress)
        .sheet(isPresented: $showItemEditor) {
            NavigationStack {
                Form {
                    Picker("Type", selection: $itemKind) {
                        Text("Compact status").tag(DashboardHeaderItemKind.status)
                        Text("Action").tag(DashboardHeaderItemKind.action)
                    }
                    Picker("Entity", selection: $itemEntity) {
                        Text("Choose entity").tag("")
                        ForEach(viewModel.editorState.candidates.filter { itemKind == .status || $0.headerActionDomain }, id: \.entityId) { candidate in
                            Text(candidate.title).tag(candidate.entityId)
                        }
                    }
                    .onChange(of: itemEntity) { _, _ in
                        if !availableActions.contains(itemAction) {
                            itemAction = availableActions.first ?? .toggle
                        }
                    }
                    if itemKind == .action {
                        Picker("Action", selection: $itemAction) {
                            ForEach(availableActions, id: \.name) { action in
                                Text(action.displayName).tag(action)
                            }
                        }
                    }
                    TextField(itemKind == .status ? "Optional status label" : "Optional button label", text: $itemLabel)
                    if let mutationError {
                        Label(mutationError, systemImage: "exclamationmark.triangle.fill")
                            .foregroundStyle(.red)
                            .accessibilityIdentifier("dashboardHeaderItemEditorError")
                    }
                }
                .disabled(mutationInProgress)
                .interactiveDismissDisabled(mutationInProgress)
                .navigationTitle(editingItem == nil ? "Add header item" : "Edit header item")
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showItemEditor = false }.disabled(mutationInProgress) }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save") { saveItem() }
                            .disabled(itemEntity.isEmpty || mutationInProgress)
                    }
                }
            }
        }
    }

    private func beginNew(_ kind: DashboardHeaderItemKind) {
        editingItem = nil
        itemKind = kind
        itemEntity = ""
        itemAction = .toggle
        itemLabel = ""
        showItemEditor = true
    }

    private func candidateTitle(_ entityId: String) -> String {
        viewModel.editorState.candidates.first(where: { $0.entityId == entityId })?.title ?? entityId
    }

    private func saveItem() {
        let action = itemKind == .action ? itemAction : nil
        performMutation {
            if let item = editingItem {
                try await asyncFunction(for: viewModel.updateHeaderItem(blockId: container.id, itemId: item.id, entityId: itemEntity, kind: itemKind, action: action, label: itemLabel.isEmpty ? nil : itemLabel))
            } else {
                try await asyncFunction(for: viewModel.addHeaderItem(blockId: container.id, entityId: itemEntity, kind: itemKind, action: action, label: itemLabel.isEmpty ? nil : itemLabel))
            }
        } onSuccess: { showItemEditor = false }
    }

    private var availableActions: [DashboardHeaderActionType] {
        let domain = itemEntity.split(separator: ".").first.map(String.init)
        switch domain {
        case "light", "switch", "input_boolean", "fan": return [.toggle, .turnon, .turnoff]
        case "cover": return [.open, .close, .stop]
        case "lock": return [.lock, .unlock]
        default: return []
        }
    }

    private func move(_ item: DashboardHeaderItemUiState, by offset: Int32) {
        performMutation {
            try await asyncFunction(for: viewModel.moveHeaderItem(blockId: container.id, itemId: item.id, offset: offset))
        }
    }

    private func remove(_ item: DashboardHeaderItemUiState) {
        performMutation {
            try await asyncFunction(for: viewModel.removeHeaderItem(blockId: container.id, itemId: item.id))
        }
    }

    private func performMutation(_ operation: @escaping () async throws -> Void, onSuccess: @escaping () -> Void = {}) {
        guard !mutationInProgress else { return }
        mutationInProgress = true
        mutationError = nil
        Task { @MainActor in
            defer { mutationInProgress = false }
            do {
                try await operation()
                mutationError = nil
                onSuccess()
            } catch {
                mutationError = "Header item change failed. Check the entity and action, then retry. (\(error.localizedDescription))"
            }
        }
    }
}

#Preview("Empty dashboard header items") {
    let viewModel = MockDashboardViewModel()
    DashboardHeaderItemsEditor(container: viewModel.uiState.allContainers[0], viewModel: viewModel)
        .padding()
}
