import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardBlockContentView: View {
    let container: DashboardContainerUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let addCard: (String) -> Void
    var headerLaneHeight: CGFloat? = nil
    var isPreview = false
    var roomDetailsAction: ((String) -> Void)? = nil

    var body: some View {
        switch container.blockType {
        case .heading:
            DashboardBlockHeaderView(container: container, viewModel: viewModel)
                .dashboardHeaderLane(minHeight: headerLaneHeight)
        case .verticalsection, .horizontalsection, .blockgroup, .collapsibleheadersection:
            DashboardCollapsibleSectionView(
                container: container,
                widthClass: widthClass,
                viewModel: viewModel,
                headerLaneHeight: headerLaneHeight,
                addCard: addCard,
                isPreview: isPreview,
                roomDetailsAction: roomDetailsAction
            )
        default:
            DashboardContainerContentView(
                container: container,
                widthClass: widthClass,
                viewModel: viewModel,
                addCard: addCard,
                headerLaneHeight: headerLaneHeight,
                isPreview: isPreview,
                roomDetailsAction: roomDetailsAction
            )
        }
    }
}

#Preview("Dashboard block content") {
    let viewModel = MockDashboardViewModel()
    DashboardBlockContentView(
        container: viewModel.uiState.allContainers[0],
        widthClass: .regular,
        viewModel: viewModel,
        addCard: { _ in }
    )
}
