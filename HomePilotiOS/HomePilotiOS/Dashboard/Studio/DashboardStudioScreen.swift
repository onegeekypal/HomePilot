@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardStudioScreen: View {
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var selectedBlockId: String?
    @State private var selectedContainerId: String?
    @State private var selectedCardId: String?
    @State private var widthClass: DashboardWidthClass = .narrow
    @State private var showCreateContainer = false
    @State private var addContentContainerId: String?
    @State private var createParentSectionId: String?
    @State private var showInspector = false
    @State private var deleteContainer: DashboardContainerUiState?
    @State private var confirmDiscard = false
    @State private var moveError: String?
    @State private var isMovingCard = false
    @StateObject private var dynamicDrafts = DashboardDynamicDraftCoordinator()

    var body: some View {
        NavigationStack {
            DashboardStudioWorkspaceView(
                viewModel: viewModel,
                selectedBlockId: $selectedBlockId,
                selectedContainerId: $selectedContainerId,
                selectedCardId: $selectedCardId,
                widthClass: $widthClass,
                showInspector: $showInspector,
                showCreateContainer: $showCreateContainer,
                createParentSectionId: $createParentSectionId,
                deleteContainer: $deleteContainer,
                isMovingCard: isMovingCard,
                onSelect: selectContainer,
                onMove: move,
                onMoveCard: moveCard,
                onDuplicate: duplicate,
                onSelectParent: selectParent,
                onWidthChanged: updateWidthClass
            )
            .navigationTitle("")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { toolbar }
            .safeAreaInset(edge: .bottom) {
                if dynamicDrafts.hasFailures {
                    HStack {
                        Label("Room or light settings could not be updated. Retry before saving.", systemImage: "exclamationmark.triangle.fill")
                            .font(.caption)
                        Button("Retry", action: dynamicDrafts.retryFailures)
                            .disabled(dynamicDrafts.isSaving)
                    }
                    .padding()
                    .background(.bar)
                }
            }
            .sheet(isPresented: $showCreateContainer) {
                CreateDashboardBlockSheet(
                    viewModel: viewModel,
                    parentSectionId: createParentSectionId,
                    onCreated: selectCreatedBlock
                )
            }
            .sheet(isPresented: Binding(
                get: { addContentContainerId != nil },
                set: { if !$0 { addContentContainerId = nil } }
            )) {
                if let containerId = addContentContainerId {
                    AddDashboardCardSheet(
                        containerId: containerId,
                        viewModel: viewModel,
                        onAdded: { id in
                            selectedContainerId = containerId
                            selectedBlockId = viewModel.uiState.blocks.first {
                                $0.container?.containsBlock(containerId) == true
                            }?.id
                            selectedCardId = nil
                            addContentContainerId = nil
                        }
                    )
                }
            }
            .sheet(isPresented: Binding(
                get: { selectedCardId != nil },
                set: { if !$0 { selectedCardId = nil } }
            )) {
                if let card = selectedCard, let container = selectedContainer {
                    DashboardCardEditorSheet(
                        card: card,
                        container: container,
                        allContainers: viewModel.uiState.allContainers,
                        viewModel: viewModel,
                        dismiss: { selectedCardId = nil },
                        onMoved: { targetId in
                            selectedCardId = nil
                            if let rootId = viewModel.uiState.blocks.first(where: { $0.container?.containsBlock(targetId) == true })?.id {
                                selectContainer(targetId, rootId)
                            }
                        }
                    )
                }
            }
            .confirmationDialog(
                "Remove block?",
                isPresented: Binding(get: { deleteContainer != nil }, set: { if !$0 { deleteContainer = nil } }),
                titleVisibility: .visible,
                presenting: deleteContainer
            ) { container in
                Button(deleteButtonTitle(for: container), role: .destructive) {
                    Task { try? await asyncFunction(for: viewModel.deleteContainer(containerId: container.id)) }
                    if selectedContainerId == container.id { clearSelection() }
                    deleteContainer = nil
                }
                Button("Cancel", role: .cancel) { deleteContainer = nil }
            } message: { container in
                Text(deleteMessage(for: container))
            }
            .confirmationDialog("Discard dashboard changes?", isPresented: $confirmDiscard, titleVisibility: .visible) {
                Button("Discard Changes", role: .destructive) {
                    dynamicDrafts.discard()
                    viewModel.cancelEditing()
                    dismiss()
                }
                Button("Keep Editing", role: .cancel) {}
            } message: {
                Text("Unsaved layout changes will be lost.")
            }
            .alert(
                "Fix dashboard before saving",
                isPresented: Binding(
                    get: { viewModel.editorState.saveError != nil },
                    set: { if !$0 { viewModel.dismissSaveError() } }
                )
            ) {
                Button("Cancel", role: .cancel) { viewModel.dismissSaveError() }
                Button("Discard Changes", role: .destructive) {
                    dynamicDrafts.discard()
                    viewModel.cancelEditing()
                    dismiss()
                }
            } message: {
                Text(viewModel.editorState.saveError ?? "Dashboard save failed")
            }
            .alert("Card move failed", isPresented: Binding(
                get: { moveError != nil },
                set: { if !$0 { moveError = nil } }
            )) {
                Button("OK") { moveError = nil }
            } message: {
                Text(moveError ?? "Please try again.")
            }
        }
        .environmentObject(dynamicDrafts)
        .onAppear {
            viewModel.beginEditing()
        }
        .interactiveDismissDisabled(viewModel.uiState.hasDraftChanges || viewModel.uiState.isSaving || dynamicDrafts.hasPendingChanges)
        .onChange(of: viewModel.uiState.allContainers.map(\.id)) { _, ids in
            reconcileSelectionRoot()
            dynamicDrafts.retainBlocks(ids)
        }
        .onDisappear { dynamicDrafts.discard() }
        .accessibilityIdentifier("dashboardStudio")
    }

    @ToolbarContentBuilder
    private var toolbar: some ToolbarContent {
        ToolbarItem(placement: .principal) {
            Text("Edit Dashboard")
                .font(.headline)
                .frame(maxWidth: .infinity, alignment: .leading)
                .accessibilityIdentifier("dashboardStudioTitle")
        }
        ToolbarItem(placement: .cancellationAction) {
            Button("Cancel", action: cancel)
                .disabled(viewModel.uiState.isSaving || dynamicDrafts.isSaving)
                .keyboardShortcut(.cancelAction)
                .accessibilityIdentifier("dashboardEditCancel")
        }
        ToolbarItem(placement: .topBarTrailing) {
            Button("Undo dashboard change", systemImage: "arrow.uturn.backward") {
                viewModel.undoEditingChange()
            }
            .disabled(!viewModel.uiState.canUndo || viewModel.uiState.isSaving || dynamicDrafts.hasPendingChanges)
            .accessibilityIdentifier("dashboardEditUndo")
        }
        ToolbarItem(placement: .topBarTrailing) {
            Menu {
                if let target = selectedCardDestination {
                    Button("Device or Card", systemImage: "lightbulb") {
                        addContentContainerId = target.id
                    }
                    .disabled(target.isCardCapacityReached)
                }
                Button("Section or Layout", systemImage: "rectangle.3.group") {
                    createParentSectionId = nil
                    showCreateContainer = true
                }
            } label: {
                Label("Add", systemImage: "plus")
            }
            .disabled(viewModel.uiState.isSaving)
            .accessibilityIdentifier("dashboardStudioAddBlock")
        }
        ToolbarItem(placement: .confirmationAction) {
            Button(viewModel.uiState.isSaving ? "Saving…" : "Done", action: save)
                .bold()
                .tint(DashboardDesign.accent)
                .disabled(viewModel.uiState.isSaving || dynamicDrafts.hasPendingChanges)
                .keyboardShortcut(.defaultAction)
                .accessibilityIdentifier("dashboardEditDone")
        }
    }

    private var selectedContainer: DashboardContainerUiState? {
        viewModel.uiState.allContainers.first { $0.id == selectedContainerId ?? selectedBlockId }
    }

    private var selectedCardDestination: DashboardContainerUiState? {
        guard let selectedContainer,
              selectedContainer.blockType != .heading,
              !selectedContainer.blockType.isSection else { return nil }
        return selectedContainer
    }

    private var selectedCard: DashboardCard? {
        selectedContainer?.cards.first { $0.itemId == selectedCardId }
    }

    private func selectCreatedBlock(_ id: String) {
        let rootId = viewModel.uiState.blocks.first { block in
            block.container?.containsBlock(id) == true
        }?.id ?? id
        selectContainer(id, rootId)
        createParentSectionId = nil
    }

    private func selectContainer(_ id: String, _ rootId: String) {
        selectedBlockId = rootId
        selectedContainerId = id
        selectedCardId = nil
        showInspector = widthClass == .narrow
    }

    private func updateWidthClass(for width: CGFloat) {
        let updatedWidthClass = DashboardWidthClass(width: width)
        guard updatedWidthClass != widthClass else { return }
        switch (widthClass, updatedWidthClass) {
        case (.narrow, .regular), (.narrow, .wide):
            showInspector = false
        case (.regular, .narrow), (.wide, .narrow):
            clearSelection()
        default:
            break
        }
        widthClass = updatedWidthClass
    }

    private func selectParent() {
        guard let selectedContainer, selectedContainer.id != selectedBlockId else { return }
        selectedContainerId = parentId(of: selectedContainer.id, in: viewModel.uiState.rootContainers) ?? selectedBlockId
    }

    private func move(_ blockId: String, _ parentId: String?, _ beforeBlockId: String?) -> Bool {
        guard !viewModel.uiState.isSaving else { return false }
        Task {
            try? await asyncFunction(
                for: viewModel.moveBlockToParent(
                    blockId: blockId,
                    parentId: parentId,
                    beforeBlockId: beforeBlockId
                )
            )
        }
        return true
    }

    private func moveCard(_ cardId: String, _ targetContainerId: String, _ beforeItemId: String?) -> Bool {
        guard !viewModel.uiState.isSaving else { return false }
        guard !isMovingCard else { return false }
        isMovingCard = true
        Task {
            defer { isMovingCard = false }
            do {
                let result = try await asyncFunction(
                    for: viewModel.moveItemWithResult(
                        itemId: cardId,
                        targetContainerId: targetContainerId,
                        beforeItemId: beforeItemId
                    )
                )
                if result.succeeded {
                    if selectedContainerId != targetContainerId,
                       let rootId = viewModel.uiState.blocks.first(where: { $0.container?.containsBlock(targetContainerId) == true })?.id {
                        selectContainer(targetContainerId, rootId)
                    }
                } else {
                    moveError = result.errorMessage ?? "Card could not be moved."
                }
            } catch {
                moveError = error.localizedDescription
            }
        }
        return true
    }

    private func parentId(of childId: String, in containers: [DashboardContainerUiState]) -> String? {
        for container in containers {
            if container.children.contains(where: { $0.id == childId }) { return container.id }
            if let parentId = parentId(of: childId, in: container.children) { return parentId }
        }
        return nil
    }

    private func cancel() {
        guard !dynamicDrafts.isSaving else { return }
        if viewModel.uiState.hasDraftChanges || dynamicDrafts.hasPendingChanges { confirmDiscard = true }
        else {
            viewModel.cancelEditing()
            dismiss()
        }
    }

    private func save() {
        guard !dynamicDrafts.hasPendingChanges else { return }
        Task {
            if (try? await asyncFunction(for: viewModel.saveEditing())) == true { dismiss() }
        }
    }

    private func duplicate(_ block: DashboardBlockUiState) {
        guard block.kind == .container else { return }
        Task { try? await asyncFunction(for: viewModel.duplicateContainerLayout(containerId: block.id)) }
    }

    private func clearSelection() {
        selectedBlockId = nil
        selectedContainerId = nil
        selectedCardId = nil
        showInspector = false
    }

    private func reconcileSelectionRoot() {
        guard let selectedContainerId else { return }
        selectedBlockId = viewModel.uiState.blocks.first { $0.container?.containsBlock(selectedContainerId) == true }?.id
    }

    private func deleteButtonTitle(for container: DashboardContainerUiState) -> String {
        "Remove \(container.title ?? "block"), \(container.children.count) blocks, \(container.cards.count) cards"
    }

    private func deleteMessage(for container: DashboardContainerUiState) -> String {
        "This removes the block and its descendants from the unsaved dashboard draft."
    }
}

#Preview("Dashboard Studio") {
    DashboardStudioScreen(viewModel: MockDashboardViewModel())
}
