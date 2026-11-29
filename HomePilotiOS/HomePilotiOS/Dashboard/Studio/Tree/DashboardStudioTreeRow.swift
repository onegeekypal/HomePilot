import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import Foundation
import SwiftUI
import shared

struct DashboardStudioTreeRow: View {
    let container: DashboardContainerUiState
    let siblings: [DashboardContainerUiState]
    let allContainers: [DashboardContainerUiState]
    let parentId: String?
    let rootId: String
    let depth: Int
    let selectedContainerId: String?
    let isSaving: Bool
    let draggedCardId: String?
    let areCardsExpanded: Bool
    let onSelect: (String, String) -> Void
    let onMove: (String, String?, String?) -> Bool
    let onMoveCard: (String, String, String?) -> Bool
    let onCardDropTargeted: (String, Bool) -> Void
    let onToggleCards: (String) -> Void
    let onDragStart: (String) -> Void
    let onDelete: (DashboardContainerUiState) -> Void
    let onAddSectionBlock: (String) -> Void

    private var isSelected: Bool { selectedContainerId == container.id }
    private var canAcceptCardDrop: Bool {
        guard container.dynamicBlock == nil, container.blockType.acceptsStudioCards, !isSaving, draggedCardId != nil else { return false }
        return !container.isCardCapacityReached || container.cards.contains { $0.itemId == draggedCardId }
    }

    var body: some View {
        rowContent
            .modifier(CardDropTarget(
                isEnabled: canAcceptCardDrop,
                targetContainerId: container.id,
                onMoveCard: onMoveCard,
                onTargeted: { onCardDropTargeted(container.id, $0) }
            ))
    }

    private var rowContent: some View {
        HStack(spacing: DashboardDesign.spaceS) {
            Button(action: select) {
                HStack(spacing: DashboardDesign.spaceS) {
                    DashboardStudioTreeBranch(depth: depth)
                    Image(systemName: container.blockType.treeSymbol)
                        .foregroundStyle(isSelected ? DashboardDesign.accent : .secondary)
                        .frame(width: DashboardDesign.editorIconSize, height: DashboardDesign.editorIconSize)
                        .background(
                            isSelected ? DashboardDesign.accent.opacity(0.12) : DashboardDesign.surface,
                            in: RoundedRectangle(cornerRadius: DashboardDesign.spaceS)
                        )
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                        Text(container.title?.isEmpty == false ? container.title! : container.blockType.treeTitle)
                            .font(.headline)
                            .foregroundStyle(.primary)
                        Text(summary)
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.vertical, DashboardDesign.spaceS)
                .frame(minHeight: DashboardDesign.editorRowMinHeight)
                // Inside the label so the row's empty space selects it too.
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .padding(.leading, DashboardDesign.spaceXS)
            .accessibilityAddTraits(isSelected ? .isSelected : [])
            .accessibilityIdentifier(
                parentId == nil ? "dashboardStudioBlock_\(container.id)" : "dashboardSectionChild_\(container.id)"
            )
            .accessibilityAction(named: "Move Earlier") { moveEarlier() }
            .accessibilityAction(named: "Move Later") { moveLater() }
            if container.hasBlockingWarning {
                Image(systemName: "exclamationmark.triangle.fill")
                    .foregroundStyle(.orange)
                    .accessibilityLabel("Needs attention")
                    .accessibilityIdentifier("dashboardBlockWarning_\(container.id)")
            }
            if container.dynamicBlock == nil, container.blockType.acceptsStudioCards {
                Button(action: { onToggleCards(container.id) }) {
                    Image(systemName: areCardsExpanded ? "chevron.down" : "chevron.right")
                        .frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Cards in \(containerTitle)")
                .accessibilityValue(areCardsExpanded ? "Expanded" : "Collapsed")
                .accessibilityHint(areCardsExpanded ? "Hide cards" : "Show cards")
            }
            if container.blockType.isSection {
                Button(container.isSectionChildCapacityReached ? "Full" : "Add block", systemImage: container.isSectionChildCapacityReached ? "rectangle.fill.badge.xmark" : "plus", action: addBlock)
                    .labelStyle(.iconOnly)
                    .frame(minWidth: 44, minHeight: 44)
                    .disabled(container.isSectionChildCapacityReached)
                    .accessibilityLabel(sectionCapacityLabel)
                    .accessibilityIdentifier("dashboardSectionAddBlock_\(container.id)")
            }
            Menu("Block actions", systemImage: "ellipsis.circle") {
                Button("Edit", systemImage: "slider.horizontal.3", action: select)
                Button("Move Earlier", systemImage: "arrow.up", action: moveEarlier)
                    .disabled(!canMoveEarlier)
                Button("Move Later", systemImage: "arrow.down", action: moveLater)
                    .disabled(!canMoveLater)
                if parentId != nil {
                    Button("Move to Dashboard", systemImage: "arrow.up.to.line", action: moveToDashboard)
                }
                ForEach(compatibleTargets, id: \.id) { target in
                    Button("Move into \(target.title ?? target.blockType.treeTitle)", systemImage: "arrow.right") {
                        _ = onMove(container.id, target.id, nil)
                    }
                }
                Divider()
                Button("Remove from Dashboard", systemImage: "trash", role: .destructive, action: delete)
            }
            .labelStyle(.iconOnly)
            .frame(minWidth: 44, minHeight: 44)
            .accessibilityIdentifier("dashboardStudioBlockActions_\(container.id)")
        }
        .padding(.trailing, DashboardDesign.spaceS)
        .background(isSelected ? DashboardDesign.editorSelection : Color.clear)
        .overlay(alignment: .leading) {
            if isSelected {
                Capsule()
                    .fill(DashboardDesign.accent)
                    .frame(width: 3, height: 24)
            }
        }
        .overlay(alignment: .bottom) {
            Rectangle()
                .fill(DashboardDesign.editorSeparator)
                .frame(height: 1)
                .padding(.leading, DashboardDesign.spaceM + CGFloat(depth) * DashboardDesign.editorIndent)
        }
        .onDrag {
            onDragStart(container.id)
            return NSItemProvider(object: DashboardStudioDragPayload.blockPayload(container.id) as NSString)
        }
        .opacity(isSaving ? 0.55 : 1)
    }

    private var summary: String {
        let cards = container.cards.count == 1 ? "1 card" : "\(container.cards.count) cards"
        let children = container.children.isEmpty ? nil : "\(container.children.count) blocks"
        let dropHint = canAcceptCardDrop ? "Drop cards here" : nil
        return [container.blockType.treeTitle, cards, children, dropHint].compactMap { $0 }.joined(separator: " · ")
    }

    private func select() { onSelect(container.id, rootId) }
    private var containerTitle: String {
        container.title?.isEmpty == false ? container.title! : container.blockType.treeTitle
    }
    private var orderedSiblings: [DashboardContainerUiState] { siblings.sorted { $0.rank < $1.rank } }
    private var siblingIndex: Int { orderedSiblings.firstIndex { $0.id == container.id } ?? -1 }
    private var canMoveEarlier: Bool { siblingIndex > 0 }
    private var canMoveLater: Bool { siblingIndex >= 0 && siblingIndex < orderedSiblings.count - 1 }
    private var compatibleTargets: [DashboardContainerUiState] {
        allContainers.filter { target in
            target.blockType.isSection && target.id != container.id && target.id != parentId
                && !container.containsBlock(target.id)
                && (!target.isSectionChildCapacityReached || target.children.contains { $0.id == container.id })
        }
    }
    private func moveEarlier() {
        guard canMoveEarlier else { return }
        _ = onMove(container.id, parentId, orderedSiblings[siblingIndex - 1].id)
    }
    private func moveLater() {
        guard canMoveLater else { return }
        let nextIndex = siblingIndex + 2
        let beforeId = nextIndex < orderedSiblings.count ? orderedSiblings[nextIndex].id : nil
        _ = onMove(container.id, parentId, beforeId)
    }
    private func moveToDashboard() { _ = onMove(container.id, nil, nil) }
    private func addBlock() { onAddSectionBlock(container.id) }
    private var sectionCapacityLabel: String {
        guard let capacity = container.sectionChildCapacity?.intValue else { return "Add block" }
        return container.isSectionChildCapacityReached ? "Full — \(container.children.count)/\(capacity) blocks" : "Add block"
    }
    private func delete() { onDelete(container) }

}

private struct CardDropTarget: ViewModifier {
    let isEnabled: Bool
    let targetContainerId: String
    let onMoveCard: (String, String, String?) -> Bool
    let onTargeted: (Bool) -> Void

    @ViewBuilder
    func body(content: Content) -> some View {
        if isEnabled {
            content.dropDestination(for: DashboardStudioCardDragPayload.self) { payloads, _ in
                guard let payload = payloads.first else { return false }
                return onMoveCard(payload.itemId, targetContainerId, nil)
            } isTargeted: { targeted in
                onTargeted(targeted)
            }
        } else {
            content
        }
    }
}

#Preview("Selected dashboard tree row") {
    let viewModel = MockDashboardViewModel()
    DashboardStudioTreeRow(
        container: viewModel.uiState.allContainers[0],
        siblings: viewModel.uiState.rootContainers,
        allContainers: viewModel.uiState.allContainers,
        parentId: nil,
        rootId: viewModel.uiState.allContainers[0].id,
        depth: 0,
        selectedContainerId: viewModel.uiState.allContainers[0].id,
        isSaving: false,
        draggedCardId: nil,
        areCardsExpanded: false,
        onSelect: { _, _ in },
        onMove: { _, _, _ in true },
        onMoveCard: { _, _, _ in true },
        onCardDropTargeted: { _, _ in },
        onToggleCards: { _ in },
        onDragStart: { _ in },
        onDelete: { _ in },
        onAddSectionBlock: { _ in }
    )
    .padding()
}
