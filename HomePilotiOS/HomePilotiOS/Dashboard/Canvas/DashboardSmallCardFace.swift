import SwiftUI
import shared

struct DashboardSmallCardFace: View {
    let card: DashboardCard

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
            HStack(alignment: .center) {
                if card.kind == .sensor, let value = card.value?.doubleValue {
                    Text("\(value.formatted())\(card.unit ?? "")")
                        .font(DashboardDesign.value)
                        .minimumScaleFactor(0.75)
                        .lineLimit(1)
                        .foregroundStyle(card.dashboardTint)
                } else {
                    Image(systemName: card.kind == .light && !card.dashboardIsActive ? "lightbulb" : card.dashboardIconName)
                        .font(.title2)
                        .foregroundStyle(card.dashboardTint)
                        .accessibilityHidden(true)
                    Spacer(minLength: 0)
                    if let percentage = card.percentage, card.dashboardIsActive {
                        Text("\(percentage)%")
                            .font(.caption.monospacedDigit())
                            .foregroundStyle(card.dashboardTint)
                    }
                }
                if card.actionStatus == .pending {
                    ProgressView().controlSize(.mini).accessibilityLabel("Updating")
                }
            }
            .frame(height: 28)
            Spacer(minLength: 0)
            if !card.title.isEmpty {
                Text(card.title).font(DashboardDesign.cardTitle).lineLimit(1)
            }
            if !card.displayState.isEmpty, card.kind != .sensor || card.value == nil {
                Text(card.displayState)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        }
        .padding(DashboardDesign.cardGap)
    }
}
