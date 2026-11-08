import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardFanCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.scenePhase) private var scenePhase
    @State private var visible = false

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                Image(systemName: "fan.fill")
                    .font(size == .large ? .largeTitle : .title2)
                    .symbolEffect(.rotate, options: .repeating.speed(0.3), isActive: visible && scenePhase == .active && card.dashboardIsActive && !reduceMotion)
                    .accessibilityHidden(true)
                if !card.displayState.isEmpty { Text(card.dashboardStateLabel).font(.subheadline) }
                Spacer()
            }.foregroundStyle(card.dashboardTint)
            DashboardCardControlsView(card: card, size: size, viewModel: viewModel)
        }
        .onScrollVisibilityChange(threshold: 0.01) { visible = $0 }
        .onDisappear { visible = false }
    }
}
