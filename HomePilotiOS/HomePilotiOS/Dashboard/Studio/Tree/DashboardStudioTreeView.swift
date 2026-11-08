import SwiftUI
import shared

struct DashboardStudioTreeView: View {
    let blocks: [DashboardBlockUiState]
    let selectedContainerId: String?
    let isSaving: Bool
    let draggedCardId: String?
    let onSelect: (String, String) -> Void
    let onMove: (String, String?, String?) -> Bool
    let onMoveCard: (String, String, String?) -> Bool
    let onDelete: (DashboardContainerUiState) -> Void
    let onAddSectionBlock: (String) -> Void
    @State private var draggedBlockId: String?
    @State private var activeTreeCardId: String?
    @State private var cardDropTargetId: String?
    @State private var expandedCardContainerIds: Set<String> = []

    private var rootContainers: [DashboardContainerUiState] {
        blocks.compactMap(\.container).filter { $0.dynamicOwnerBlockId == nil }
    }
    private var allContainers: [DashboardContainerUiState] { rootContainers.flatMap(flatten) }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                ForEach(rootContainers) { container in
                    DashboardStudioTreeInsertionDropSlot(
                        parentId: nil,
                        beforeBlockId: container.id,
                        depth: 0,
                        isSaving: isSaving,
                        draggedBlockId: draggedBlockId,
                        canAcceptDraggedBlock: { _ in true },
                        onMove: onMove
                    )
                    DashboardStudioTreeNode(
                        container: container,
                        siblings: rootContainers,
                        allContainers: allContainers,
                        parentId: nil,
                        rootId: container.id,
                        depth: 0,
                        selectedContainerId: selectedContainerId,
                        isSaving: isSaving,
                        draggedBlockId: draggedBlockId,
                        draggedCardId: effectiveDraggedCardId,
                        expandedCardTargetId: cardDropTargetId,
                        expandedCardContainerIds: expandedCardContainerIds,
                        onSelect: onSelect,
                        onMove: onMove,
                        onMoveCard: onMoveCard,
                        onCardDropTargeted: updateCardDropTarget,
                        onToggleCards: toggleCards,
                        onTreeCardDragSessionUpdated: updateTreeCardDragSession,
                        onDragStart: { draggedBlockId = $0 },
                        onDelete: onDelete,
                        onAddSectionBlock: onAddSectionBlock
                    )
                }
                DashboardStudioTreeInsertionDropSlot(
                    parentId: nil,
                    beforeBlockId: nil,
                    depth: 0,
                    isSaving: isSaving,
                    draggedBlockId: draggedBlockId,
                    canAcceptDraggedBlock: { _ in true },
                    onMove: onMove
                )
            }
            .padding(.horizontal, DashboardDesign.spaceM)
            .padding(.vertical, DashboardDesign.spaceS)
        }
        .background(DashboardDesign.canvas)
        .onChange(of: effectiveDraggedCardId) { _, cardId in
            if cardId == nil, cardDropTargetId != nil {
                cardDropTargetId = nil
            }
        }
    }

    private func flatten(_ container: DashboardContainerUiState) -> [DashboardContainerUiState] {
        guard container.dynamicOwnerBlockId == nil else { return [] }
        return [container] + container.children.flatMap(flatten)
    }

    private func updateCardDropTarget(_ containerId: String, isTargeted: Bool) {
        if isTargeted {
            if cardDropTargetId != containerId {
                cardDropTargetId = containerId
            }
        }
    }

    private var effectiveDraggedCardId: String? { draggedCardId ?? activeTreeCardId }

    private func toggleCards(_ containerId: String) {
        if expandedCardContainerIds.contains(containerId) {
            expandedCardContainerIds.remove(containerId)
        } else {
            expandedCardContainerIds.insert(containerId)
        }
    }

    private func updateTreeCardDragSession(_ itemId: String, isActive: Bool) {
        if isActive {
            if activeTreeCardId != itemId {
                activeTreeCardId = itemId
            }
        } else if activeTreeCardId == itemId {
            activeTreeCardId = nil
        }
    }
}

#Preview("Dashboard Studio tree") {
    let viewModel = MockDashboardViewModel()
    DashboardStudioTreeView(
        blocks: viewModel.uiState.blocks,
        selectedContainerId: viewModel.uiState.allContainers[0].id,
        isSaving: false,
        draggedCardId: nil,
        onSelect: { _, _ in },
        onMove: { _, _, _ in true },
        onMoveCard: { _, _, _ in true },
        onDelete: { _ in },
        onAddSectionBlock: { _ in }
    )
}
