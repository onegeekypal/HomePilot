import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardStudioTreeNode: View {
    let container: DashboardContainerUiState
    let siblings: [DashboardContainerUiState]
    let allContainers: [DashboardContainerUiState]
    let parentId: String?
    let rootId: String
    let depth: Int
    let selectedContainerId: String?
    let isSaving: Bool
    let draggedBlockId: String?
    let draggedCardId: String?
    let expandedCardTargetId: String?
    let expandedCardContainerIds: Set<String>
    let onSelect: (String, String) -> Void
    let onMove: (String, String?, String?) -> Bool
    let onMoveCard: (String, String, String?) -> Bool
    let onCardDropTargeted: (String, Bool) -> Void
    let onToggleCards: (String) -> Void
    let onTreeCardDragSessionUpdated: (String, Bool) -> Void
    let onDragStart: (String) -> Void
    let onDelete: (DashboardContainerUiState) -> Void
    let onAddSectionBlock: (String) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var content: some View {
        VStack(alignment: .leading, spacing: 0) {
            DashboardStudioTreeRow(
                container: container,
                siblings: siblings,
                allContainers: allContainers,
                parentId: parentId,
                rootId: rootId,
                depth: depth,
                selectedContainerId: selectedContainerId,
                isSaving: isSaving,
                draggedCardId: draggedCardId,
                areCardsExpanded: cardsAreExpanded,
                onSelect: onSelect,
                onMove: onMove,
                onMoveCard: onMoveCard,
                onCardDropTargeted: onCardDropTargeted,
                onToggleCards: onToggleCards,
                onDragStart: onDragStart,
                onDelete: onDelete,
                onAddSectionBlock: onAddSectionBlock
            )
            if showsCards {
                cardRows
            }
            if container.blockType.canContainStudioBlocks {
                ForEach(studioChildren) { child in
                    DashboardStudioTreeInsertionDropSlot(
                        parentId: container.id,
                        beforeBlockId: child.id,
                        depth: depth + 1,
                        isSaving: isSaving,
                        draggedBlockId: draggedBlockId,
                        canAcceptDraggedBlock: { blockId in canAcceptBlock(blockId) },
                        onMove: onMove
                    )
                    DashboardStudioTreeNode(
                        container: child,
                        siblings: studioChildren,
                        allContainers: allContainers,
                        parentId: container.id,
                        rootId: rootId,
                        depth: depth + 1,
                        selectedContainerId: selectedContainerId,
                        isSaving: isSaving,
                        draggedBlockId: draggedBlockId,
                        draggedCardId: draggedCardId,
                        expandedCardTargetId: expandedCardTargetId,
                        expandedCardContainerIds: expandedCardContainerIds,
                        onSelect: onSelect,
                        onMove: onMove,
                        onMoveCard: onMoveCard,
                        onCardDropTargeted: onCardDropTargeted,
                        onToggleCards: onToggleCards,
                        onTreeCardDragSessionUpdated: onTreeCardDragSessionUpdated,
                        onDragStart: onDragStart,
                        onDelete: onDelete,
                        onAddSectionBlock: onAddSectionBlock
                    )
                }
                DashboardStudioTreeInsertionDropSlot(
                    parentId: container.id,
                    beforeBlockId: nil,
                    depth: depth + 1,
                    isSaving: isSaving,
                    draggedBlockId: draggedBlockId,
                    canAcceptDraggedBlock: { blockId in canAcceptBlock(blockId) },
                    onMove: onMove
                )
            }
        }
    }

    private func canAcceptBlock(_ blockId: String) -> Bool {
        !container.isSectionChildCapacityReached || studioChildren.contains { $0.id == blockId }
    }

    private var studioChildren: [DashboardContainerUiState] {
        container.children.filter { $0.dynamicOwnerBlockId == nil }
    }

    private var canShowCardDropTarget: Bool {
        guard container.blockType.acceptsStudioCards, !isSaving, draggedCardId != nil else { return false }
        return !container.isCardCapacityReached || container.cards.contains { $0.itemId == draggedCardId }
    }

    private var cardsAreExpanded: Bool {
        expandedCardContainerIds.contains(container.id) || temporarilyExpandedForCardDrop
    }

    private var temporarilyExpandedForCardDrop: Bool {
        canShowCardDropTarget && expandedCardTargetId == container.id
    }

    private var showsCards: Bool { container.blockType.acceptsStudioCards && cardsAreExpanded }

    private var cardRows: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(container.cards.enumerated()), id: \.element.itemId) { index, card in
                if canShowCardDropTarget, card.itemId != draggedCardId {
                    DashboardStudioTreeCardInsertionDropSlot(
                        targetContainerId: container.id,
                        beforeItemId: card.itemId,
                        label: "Insert before \(index + 1): \(card.title)",
                        depth: depth + 1,
                        isSaving: isSaving,
                        onMoveCard: onMoveCard,
                        onTargeted: { onCardDropTargeted(container.id, $0) }
                    )
                }
                DashboardStudioTreeCardRow(
                    card: card,
                    depth: depth + 1,
                    isSaving: isSaving,
                    onDragSessionUpdated: onTreeCardDragSessionUpdated
                )
            }
            if canShowCardDropTarget {
                DashboardStudioTreeCardInsertionDropSlot(
                    targetContainerId: container.id,
                    beforeItemId: nil,
                    label: "Insert at end",
                    depth: depth + 1,
                    isSaving: isSaving,
                    onMoveCard: onMoveCard,
                    onTargeted: { onCardDropTargeted(container.id, $0) }
                )
            }
        }
    }
}

private struct DashboardStudioTreeCardRow: View {
    let card: DashboardCard
    let depth: Int
    let isSaving: Bool
    let onDragSessionUpdated: (String, Bool) -> Void

    var body: some View {
        HStack(spacing: DashboardDesign.spaceS) {
            DashboardStudioTreeBranch(depth: depth)
            Image(systemName: "rectangle.on.rectangle")
                .foregroundStyle(.secondary)
            Text(card.title.isEmpty ? "Untitled card" : card.title)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .lineLimit(1)
            Spacer(minLength: 0)
        }
        .padding(.vertical, DashboardDesign.spaceXS)
        .frame(minHeight: 44)
        .contentShape(Rectangle())
        .draggable(DashboardStudioCardDragPayload(itemId: card.itemId))
        .allowsHitTesting(!isSaving)
        .onDragSessionUpdated { session in
            switch session.phase {
            case .active:
                onDragSessionUpdated(card.itemId, true)
            case .ended, .dataTransferCompleted:
                onDragSessionUpdated(card.itemId, false)
            default:
                break
            }
        }
        .accessibilityLabel("Drag \(card.title.isEmpty ? "Untitled card" : card.title)")
        .accessibilityHint("Drag to reorder or move to another block")
    }
}

private struct DashboardStudioTreeCardInsertionDropSlot: View {
    let targetContainerId: String
    let beforeItemId: String?
    let label: String
    let depth: Int
    let isSaving: Bool
    let onMoveCard: (String, String, String?) -> Bool
    let onTargeted: (Bool) -> Void
    @State private var isTargeted = false

    var body: some View {
        HStack(spacing: DashboardDesign.spaceS) {
            DashboardStudioTreeBranch(depth: depth)
            Capsule(style: .continuous)
                .fill(isTargeted ? DashboardDesign.accent : DashboardDesign.editorSeparator)
                .frame(height: isTargeted ? 2 : 1)
            Text(label)
                .font(.caption)
                .foregroundStyle(isTargeted ? DashboardDesign.accent : .secondary)
            Spacer(minLength: 0)
        }
        .frame(minHeight: 44)
        .contentShape(Rectangle())
        .dropDestination(for: DashboardStudioCardDragPayload.self) { payloads, _ in
            guard !isSaving, let payload = payloads.first else { return false }
            return onMoveCard(payload.itemId, targetContainerId, beforeItemId)
        } isTargeted: { targeted in
            isTargeted = targeted
            onTargeted(targeted)
        }
        .accessibilityLabel(label)
        .accessibilityHint("Drop card here")
    }
}

#Preview("Dashboard Studio tree node") {
    let viewModel = MockDashboardViewModel()
    DashboardStudioTreeNode(
        container: viewModel.uiState.allContainers[2],
        siblings: viewModel.uiState.rootContainers,
        allContainers: viewModel.uiState.allContainers,
        parentId: nil,
        rootId: viewModel.uiState.allContainers[2].id,
        depth: 0,
        selectedContainerId: viewModel.uiState.allContainers[2].id,
        isSaving: false,
        draggedBlockId: nil,
        draggedCardId: nil,
        expandedCardTargetId: nil,
        expandedCardContainerIds: [],
        onSelect: { _, _ in },
        onMove: { _, _, _ in true },
        onMoveCard: { _, _, _ in true },
        onCardDropTargeted: { _, _ in },
        onToggleCards: { _ in },
        onTreeCardDragSessionUpdated: { _, _ in },
        onDragStart: { _ in },
        onDelete: { _ in },
        onAddSectionBlock: { _ in }
    )
    .padding()
}
