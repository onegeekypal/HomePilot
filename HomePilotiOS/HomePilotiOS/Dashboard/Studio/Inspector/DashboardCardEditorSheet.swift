@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardCardEditorSheet: View {
    let card: DashboardCard
    let container: DashboardContainerUiState
    let allContainers: [DashboardContainerUiState]
    @StateViewModel var viewModel: DashboardViewModel
    let dismiss: () -> Void
    let onMoved: (String) -> Void
    @State private var confirmRemove = false
    @State private var moveError: String?
    @State private var isMovingCard = false
    @State private var configuring = false
    @State private var draft = DashboardCardCatalog.shared.doNewDraft(family: .entity)

    var body: some View {
        NavigationStack {
            if configuring {
                DashboardCardConfigurationView(containerId: container.id, itemId: card.itemId, draft: $draft, viewModel: viewModel) { _ in configuring = false }
                    .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Cancel") { configuring = false } } }
            } else {
            List {
                Section {
                    Button("Configure Card") {
                        if let saved = viewModel.cardDraft(itemId: card.itemId) { draft = saved; configuring = true }
                    }
                }
                Section("Display") {
                    ForEach(viewModel.supportedVariants(itemId: card.itemId), id: \.name) { variant in
                        Button {
                            Task { try? await asyncFunction(for: viewModel.changeVariant(itemId: card.itemId, variant: variant)) }
                        } label: {
                            HStack {
                                Text(variant.name)
                                Spacer()
                                if card.variant == variant { Image(systemName: "checkmark").foregroundStyle(DashboardDesign.accent) }
                            }
                        }
                    }
                }
                Section("Move") {
                    Button("Move Earlier", systemImage: "arrow.up") {
                        Task { try? await asyncFunction(for: viewModel.moveItemEarlier(itemId: card.itemId)) }
                    }
                    Button("Move Later", systemImage: "arrow.down") {
                        Task { try? await asyncFunction(for: viewModel.moveItemLater(itemId: card.itemId)) }
                    }
                    Menu {
                        ForEach(cardMoveTargets, id: \.id) { target in
                            Button(target.title ?? target.blockType.displayName) {
                                guard !isMovingCard else { return }
                                isMovingCard = true
                                Task {
                                    defer { isMovingCard = false }
                                    do {
                                        let result = try await asyncFunction(for: viewModel.moveItemWithResult(
                                            itemId: card.itemId, targetContainerId: target.id, beforeItemId: nil
                                        ))
                                        if result.succeeded { onMoved(target.id) }
                                        else { moveError = result.errorMessage ?? "Card could not be moved." }
                                    } catch {
                                        moveError = error.localizedDescription
                                    }
                                }
                            }
                            .accessibilityIdentifier("dashboardCardMoveTarget_\(target.id)")
                            .disabled(isMovingCard)
                        }
                    } label: {
                        // Without this only the text opens the menu, not the whole row.
                        Text("Move to another block")
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .contentShape(Rectangle())
                    }
                }
                Section {
                    Button(role: .destructive) { confirmRemove = true } label: {
                        Label("Remove Card", systemImage: "trash")
                            .foregroundStyle(.red)
                    }
                }
            }
            .navigationTitle(card.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Done", action: dismiss) } }
            }
        }
        .confirmationDialog("Remove \(card.title)?", isPresented: $confirmRemove, titleVisibility: .visible) {
            Button("Remove", role: .destructive) {
                Task { try? await asyncFunction(for: viewModel.removeItem(itemId: card.itemId)) }
                dismiss()
            }
            Button("Cancel", role: .cancel) {}
        }
        .alert("Card move failed", isPresented: Binding(
            get: { moveError != nil },
            set: { if !$0 { moveError = nil } }
        )) {
            Button("OK") { moveError = nil }
        } message: {
            Text(moveError ?? "Please try again.")
        }
        .accessibilityIdentifier("dashboardStudioCardEditor")
    }

    private var cardMoveTargets: [DashboardContainerUiState] {
        allContainers.filter { $0.id != container.id && $0.blockType.acceptsCards && !$0.isCardCapacityReached }
    }
}

#Preview("Dashboard card editor") {
    let viewModel = MockDashboardViewModel()
    DashboardCardEditorSheet(
        card: viewModel.uiState.cards[0],
        container: viewModel.uiState.allContainers[0],
        allContainers: viewModel.uiState.allContainers,
        viewModel: viewModel,
        dismiss: {},
        onMoved: { _ in }
    )
}
