import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardGeneratedRoomContentView: View {
    let room: DashboardDynamicRoomUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let isPreview: Bool

    var body: some View {
        if visibleChildren.isEmpty {
            DashboardGeneratedRoomEmptyStateView(summary: room.summary)
        } else {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                ForEach(visibleChildren, id: \.id) { child in
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                        if visibleChildren.count > 1, let title = child.title, !title.isEmpty {
                            Text(title)
                                .font(.caption.weight(.medium))
                                .foregroundStyle(.secondary)
                        }
                        DashboardContainerCardsView(
                            container: child,
                            spec: child.layout(for: widthClass),
                            viewModel: viewModel,
                            isPreview: isPreview || viewModel.uiState.isEditing,
                            generatedRoomCardPresentation: room.options.cardPresentation
                        )
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
            }
        }
    }

    private var visibleChildren: [DashboardContainerUiState] {
        room.section.children.filter { !$0.cards.isEmpty }
    }

}
