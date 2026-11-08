import SwiftUI
import shared

struct DashboardCardIdentityView: View {
    let card: DashboardCard
    var showsState = true
    var stateLabel: String? = nil
    var emphasizesState = false

    var body: some View {
        HStack(alignment: .center, spacing: DashboardDesign.spaceS) {
            if showsState {
                Image(systemName: card.kind == .light && !card.dashboardIsActive ? "lightbulb" : card.dashboardIconName)
                    .font(.title3)
                    .foregroundStyle(card.dashboardIsActive ? DashboardDesign.accent : .secondary)
                    .frame(width: 28, height: 40)
                    .accessibilityHidden(true)
            }

            VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                if !card.title.isEmpty {
                    Text(card.title)
                        .font(DashboardDesign.cardTitle)
                        .foregroundStyle(.primary)
                        .lineLimit(2)
                }
                if showsState, let stateLabel = stateLabel ?? (card.displayState.isEmpty ? nil : card.dashboardStateLabel) {
                    Text(stateLabel)
                        .font(emphasizesState ? .headline.monospacedDigit() : .caption)
                        .foregroundStyle(.secondary)
                        .lineLimit(2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if card.actionStatus == .pending {
                ProgressView()
                    .controlSize(.small)
                    .accessibilityLabel("Updating")
            }
        }
    }
}
