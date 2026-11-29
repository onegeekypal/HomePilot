import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardContainerCardsView: View {
    let container: DashboardContainerUiState
    let spec: ContainerLayoutSpec
    @StateViewModel var viewModel: DashboardViewModel
    var isPreview = false
    var generatedRoomCardPresentation: DashboardDynamicCardPresentation? = nil
    @Environment(\.dashboardRoomDesign) private var roomDesign

    var body: some View {
        Group {
            if spec.flow == .vertical {
                ScrollView(.vertical) { cardContent }
                    .frame(height: viewportHeight)
            } else {
                cardContent
            }
        }
        .dashboardRoomDesign(container.roomDesign ?? roomDesign)
        .dashboardGeneratedRoomEntityCards(generatedRoomCardPresentation != nil)
        .accessibilityElement(children: .contain)
        // The region covers its reserved rows, not only the cards currently in them.
        .contentShape(.accessibility, Rectangle())
        .accessibilityIdentifier("dashboardCardRegion_\(container.id)")
    }

    @ViewBuilder
    private var cardContent: some View {
        switch spec.flow {
        case .horizontal:
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: DashboardDesign.cardGap) {
                    ForEach(container.cards, id: \.itemId) { card in
                        dashboardCard(card)
                            .containerRelativeFrame(
                                .horizontal,
                                count: Int(spec.columns),
                                spacing: DashboardDesign.cardGap
                            )
                    }
                }
                .padding(.vertical, DashboardDesign.spaceS)
            }
            .scrollClipDisabled()
        case .vertical:
            LazyVStack(spacing: DashboardDesign.cardGap) {
                ForEach(container.cards, id: \.itemId) { card in dashboardCard(card) }
            }
        case .list, .feature:
            LazyVStack(spacing: DashboardDesign.cardGap) {
                ForEach(container.cards, id: \.itemId) { card in dashboardCard(card) }
            }
        default:
            DashboardEqualGrid(
                columns: Int(spec.columns),
                spacing: DashboardDesign.cardGap,
                cellHeight: gridRowHeight,
                reservedRows: Int(spec.reservedRows),
                usesMixedRowSpans: generatedRoomCardPresentation != nil
            ) {
                ForEach(container.cards, id: \.itemId) { card in dashboardCard(card) }
            }
            // A parent Section may animate this grid's position as its height changes.
            // Keep the grid's cell placements static so the block moves as one unit.
            .transaction { transaction in
                transaction.animation = nil
            }
        }
    }

    private func dashboardCard(_ card: DashboardCard) -> some View {
        DashboardCardView(
            card: card,
            size: cardSize(for: card),
            viewModel: viewModel
        )
        .frame(height: cardSize(for: card).dashboardHeight)
        .layoutValue(key: DashboardGridRowSpanKey.self, value: cardRowSpan(for: card))
        .disabled(isPreview)
    }

    private var viewportHeight: CGFloat {
        CGFloat(container.visibleRows) * viewportRowHeight +
            CGFloat(max(0, container.visibleRows - 1)) * DashboardDesign.cardGap
    }

    private var cardHeight: CGFloat { spec.cardSize.dashboardHeight }
    private var viewportRowHeight: CGFloat {
        gridRowHeight
    }

    private var gridRowHeight: CGFloat {
        generatedRoomCardPresentation == nil ? cardHeight : DashboardCardSize.small.dashboardHeight
    }

    private func cardSize(for card: DashboardCard) -> DashboardCardSize {
        guard card.contentType == .entity, let generatedRoomCardPresentation else { return spec.cardSize }
        return generatedRoomCardPresentation.generatedRoomCardSize(for: card)
    }

    private func cardRowSpan(for card: DashboardCard) -> Int {
        switch cardSize(for: card) {
        case .small: return 1
        case .medium: return 2
        case .large: return 3
        default: return 1
        }
    }
}

#Preview("Dashboard cards") {
    let viewModel = MockDashboardViewModel()
    let container = viewModel.uiState.allContainers[0]
    DashboardContainerCardsView(
        container: container,
        spec: container.layout(for: .regular),
        viewModel: viewModel
    )
    .padding()
}
