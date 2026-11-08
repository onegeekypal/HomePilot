import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardCoverCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 8) {
            HStack {
                if !card.displayState.isEmpty { Text(card.dashboardStateLabel).font(.subheadline) }
                Spacer()
                if let position = card.percentage?.doubleValue {
                    VStack(spacing: 3) {
                        ForEach(0..<5) { _ in Capsule().fill(card.dashboardTint.opacity(0.5)) }
                    }
                    .mask(alignment: .top) { Rectangle().scaleEffect(y: 1 - min(100, max(0, position)) / 100, anchor: .top) }
                    .padding(5)
                    .overlay { RoundedRectangle(cornerRadius: 5).stroke(card.dashboardTint, lineWidth: 2) }
                    .frame(width: 44, height: size == .large ? 64 : 36)
                    .animation(reduceMotion ? nil : .easeInOut(duration: 0.2), value: position)
                    .accessibilityHidden(true)
                } else { Image(systemName: "window.vertical.closed").accessibilityHidden(true) }
            }
            DashboardCardControlsView(card: card, size: size, viewModel: viewModel)
        }
    }
}
