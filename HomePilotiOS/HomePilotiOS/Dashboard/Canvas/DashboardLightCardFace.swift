import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardLightCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel

    var body: some View {
        VStack(spacing: 8) {
            if size == .large {
                Image(systemName: card.dashboardIsActive ? "lightbulb.fill" : "lightbulb")
                    .font(.largeTitle).foregroundStyle(card.dashboardControlTint)
                    .frame(height: 56).accessibilityHidden(true)
            }
            if !card.displayState.isEmpty { Text(card.dashboardStateLabel).font(.subheadline).foregroundStyle(.secondary) }
            DashboardCardControlsView(card: card, size: size, viewModel: viewModel)
        }
    }
}
