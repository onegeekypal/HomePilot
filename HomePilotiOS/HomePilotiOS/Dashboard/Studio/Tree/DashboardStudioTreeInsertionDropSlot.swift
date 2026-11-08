import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardStudioTreeInsertionDropSlot: View {
    let parentId: String?
    let beforeBlockId: String?
    let depth: Int
    let isSaving: Bool
    let draggedBlockId: String?
    let canAcceptDraggedBlock: (String) -> Bool
    let onMove: (String, String?, String?) -> Bool
    @State private var isTargeted = false

    var body: some View {
        Color.clear
            .frame(maxWidth: .infinity)
            .frame(height: DashboardDesign.editorDropSlotHeight)
            .contentShape(Rectangle())
            .overlay {
                if isTargeted {
                    Capsule(style: .continuous)
                        .fill(rejectsDraggedBlock ? .red : DashboardDesign.accent)
                        .frame(height: 2)
                        .padding(.leading, DashboardDesign.spaceXS + CGFloat(depth) * DashboardDesign.editorIndent)
                        .padding(.trailing, DashboardDesign.spaceS)
                        .accessibilityHidden(true)
                }
            }
            .dropDestination(for: String.self) { payloads, _ in
                guard !isSaving else { return false }
                return accept(payloads)
            } isTargeted: { isTargeted = $0 }
            .padding(.vertical, -DashboardDesign.spaceXS)
            .accessibilityHidden(true)
    }

    private func accept(_ payloads: [String]) -> Bool {
        guard case let .block(blockId)? = payloads.lazy.compactMap(DashboardStudioDragPayload.parse).first else { return false }
        guard blockId != beforeBlockId, canAcceptDraggedBlock(blockId) else { return false }
        return onMove(blockId, parentId, beforeBlockId)
    }

    private var rejectsDraggedBlock: Bool {
        guard isTargeted, let draggedBlockId else { return false }
        return !canAcceptDraggedBlock(draggedBlockId)
    }
}

#Preview("Tree insertion slot") {
    DashboardStudioTreeInsertionDropSlot(
        parentId: nil,
        beforeBlockId: nil,
        depth: 1,
        isSaving: false,
        draggedBlockId: nil,
        canAcceptDraggedBlock: { _ in true },
        onMove: { _, _, _ in true }
    )
    .padding()
}
