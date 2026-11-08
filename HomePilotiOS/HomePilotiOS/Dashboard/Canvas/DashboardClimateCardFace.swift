import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardClimateCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel

    var body: some View {
        VStack(spacing: 8) {
            if !card.displayState.isEmpty {
                HStack {
                    if let current = card.entityCard?.climate?.current?.doubleValue {
                        Text("Current \(current.formatted())\(card.unit ?? "°")").font(.subheadline)
                    }
                    Spacer(minLength: 4)
                    if let activity = card.entityCard?.climate?.activity {
                        Text(activity.capitalized).font(.caption).foregroundStyle(.secondary)
                    } else if let mode = card.selectedMode {
                        Text(mode.capitalized).font(.caption).foregroundStyle(.secondary)
                    }
                }
            }
            DashboardCardControlsView(card: card, size: size, viewModel: viewModel)
        }
    }
}
