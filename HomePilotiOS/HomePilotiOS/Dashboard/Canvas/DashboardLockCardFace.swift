import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardLockCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel

    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: card.dashboardIconName).font(.largeTitle)
                .foregroundStyle(card.dashboardTint).accessibilityHidden(true)
            if !card.displayState.isEmpty { Text(card.dashboardStateLabel).font(.headline) }
            DashboardCardControlsView(card: card, size: size, viewModel: viewModel)
        }
    }
}
