import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardBlockView: View {
    let block: DashboardBlockUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let addCard: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let container = block.container {
                DashboardBlockContentView(
                    container: container,
                    widthClass: widthClass,
                    viewModel: viewModel,
                    addCard: addCard
                )
            }
        }
        .accessibilityIdentifier("dashboardBlock_\(block.id)")
    }
}

#Preview("Dashboard block") {
    let viewModel = MockDashboardViewModel()
    DashboardBlockView(
        block: viewModel.uiState.blocks[0],
        widthClass: .regular,
        viewModel: viewModel,
        addCard: { _ in }
    )
    .padding()
}
