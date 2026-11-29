import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardStudioWorkspaceView: View {
    @StateViewModel private var viewModel: DashboardViewModel
    @Binding private var selectedBlockId: String?
    @Binding private var selectedContainerId: String?
    @Binding private var selectedCardId: String?
    @Binding private var widthClass: DashboardWidthClass
    @Binding private var showInspector: Bool
    @Binding private var showCreateContainer: Bool
    @Binding private var createParentSectionId: String?
    @Binding private var deleteContainer: DashboardContainerUiState?
    private let isMovingCard: Bool

    let onSelect: (String, String) -> Void
    let onMove: (String, String?, String?) -> Bool
    let onMoveCard: (String, String, String?) -> Bool
    let onDuplicate: (DashboardBlockUiState) -> Void
    let onSelectParent: () -> Void
    let onWidthChanged: (CGFloat) -> Void
    @State private var draggedCardId: String?
    /// The card editor belongs to the studio screen, which can't present while the
    /// inspector sheet is up on narrow widths. It opens once that sheet has dismissed.
    @State private var cardAwaitingEditor: String?

    init(
        viewModel: DashboardViewModel,
        selectedBlockId: Binding<String?>,
        selectedContainerId: Binding<String?>,
        selectedCardId: Binding<String?>,
        widthClass: Binding<DashboardWidthClass>,
        showInspector: Binding<Bool>,
        showCreateContainer: Binding<Bool>,
        createParentSectionId: Binding<String?>,
        deleteContainer: Binding<DashboardContainerUiState?>,
        isMovingCard: Bool,
        onSelect: @escaping (String, String) -> Void,
        onMove: @escaping (String, String?, String?) -> Bool,
        onMoveCard: @escaping (String, String, String?) -> Bool,
        onDuplicate: @escaping (DashboardBlockUiState) -> Void,
        onSelectParent: @escaping () -> Void,
        onWidthChanged: @escaping (CGFloat) -> Void
    ) {
        _viewModel = StateViewModel(wrappedValue: viewModel)
        _selectedBlockId = selectedBlockId
        _selectedContainerId = selectedContainerId
        _selectedCardId = selectedCardId
        _widthClass = widthClass
        _showInspector = showInspector
        _showCreateContainer = showCreateContainer
        _createParentSectionId = createParentSectionId
        _deleteContainer = deleteContainer
        self.isMovingCard = isMovingCard
        self.onSelect = onSelect
        self.onMove = onMove
        self.onMoveCard = onMoveCard
        self.onDuplicate = onDuplicate
        self.onSelectParent = onSelectParent
        self.onWidthChanged = onWidthChanged
    }

    var body: some View {
        Group {
            if widthClass == .narrow {
                tree
                    .sheet(isPresented: $showInspector, onDismiss: presentAwaitingCardEditor) {
                        inspector
                        .presentationDetents([.medium, .large])
                        .presentationDragIndicator(.visible)
                    }
            } else {
                HStack(spacing: 0) {
                    tree
                        .frame(maxWidth: .infinity)
                    Divider()
                    inspector
                        .frame(maxWidth: .infinity)
                        .background(DashboardDesign.canvas)
                }
                .frame(maxWidth: .infinity)
            }
        }
        .background(DashboardDesign.canvas)
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { _, width in
            onWidthChanged(width)
        }
        .onChange(of: showInspector) { _, isShown in
            if !isShown {
                draggedCardId = nil
            }
        }
        .onChange(of: selectedContainerId) { oldValue, newValue in
            if oldValue != newValue, draggedCardId != nil { draggedCardId = nil }
        }
    }

    private func selectCard(_ cardId: String) {
        guard widthClass == .narrow else {
            selectedCardId = cardId
            return
        }
        cardAwaitingEditor = cardId
        showInspector = false
    }

    private func presentAwaitingCardEditor() {
        guard let cardId = cardAwaitingEditor else { return }
        cardAwaitingEditor = nil
        selectedCardId = cardId
    }

    private var tree: some View {
        DashboardStudioTreeView(
            blocks: viewModel.uiState.blocks,
            selectedContainerId: selectedContainerId,
            isSaving: viewModel.uiState.isSaving || isMovingCard,
            draggedCardId: draggedCardId,
            onSelect: onSelect,
            onMove: onMove,
            onMoveCard: onMoveCard,
            onDelete: { deleteContainer = $0 },
            onAddSectionBlock: { sectionId in
                createParentSectionId = sectionId
                showCreateContainer = true
            }
        )
        .accessibilityIdentifier("dashboardStudioCanvas")
    }

    @ViewBuilder
    private var inspector: some View {
        if let container = selectedContainer {
            DashboardStudioInspectorView(
                container: container,
                viewModel: viewModel,
                onSelectContainer: { id in onSelect(id, selectedBlockId ?? id) },
                onSelectCard: selectCard,
                onMoveCard: onMoveCard,
                onAddSectionBlock: { sectionId in
                    createParentSectionId = sectionId
                    showCreateContainer = true
                },
                onCardDragStart: { cardId in
                    if draggedCardId != cardId { draggedCardId = cardId }
                },
                onCardDragEnd: {
                    if draggedCardId != nil { draggedCardId = nil }
                },
                onDuplicate: {
                    if let selectedBlock {
                        onDuplicate(selectedBlock)
                    }
                },
                onDelete: { deleteContainer = container },
                onBack: onSelectParent,
                canManageTopLevel: selectedBlockId == container.id,
                widthClass: widthClass,
                isMovingCard: isMovingCard
            )
        } else {
            ContentUnavailableView("Select a Block", systemImage: "cursorarrow.click")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(DashboardDesign.canvas)
                .accessibilityIdentifier("dashboardStudioInspector")
        }
    }

    private var selectedBlock: DashboardBlockUiState? {
        viewModel.uiState.blocks.first { $0.id == selectedBlockId }
    }

    private var selectedContainer: DashboardContainerUiState? {
        viewModel.uiState.allContainers.first { $0.id == selectedContainerId ?? selectedBlockId }
    }
}
