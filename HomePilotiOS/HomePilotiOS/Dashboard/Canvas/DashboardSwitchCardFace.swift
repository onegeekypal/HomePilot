import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardSwitchCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel

    var body: some View {
        DashboardCardControlsView(card: card, size: size, viewModel: viewModel)
    }
}
