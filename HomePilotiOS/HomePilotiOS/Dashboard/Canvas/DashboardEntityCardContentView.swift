import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardEntityCardContentView: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @StateViewModel var viewModel: DashboardViewModel
    var openControls: () -> Void = {}
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        if size == .small {
            DashboardSmallCardFace(card: card)
        } else {
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: DashboardDesign.spaceS) {
                    Button(action: openControls) {
                        DashboardCardIdentityView(card: card, showsState: true)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityHint("Opens controls")
                    Button(action: openControls) {
                        Image(systemName: "ellipsis")
                            .font(.body.weight(.semibold))
                            .foregroundStyle(card.dashboardTint)
                            .frame(width: 36, height: 36)
                            .background(Color.primary.opacity(0.06), in: Circle())
                            .frame(width: 44, height: 44)
                            .contentShape(Rectangle())
                    }
                        .buttonStyle(.plain)
                        .accessibilityLabel("More Controls")
                        .accessibilityIdentifier("dashboardCardMore_\(card.itemId)")
                }
                ViewThatFits(in: .vertical) {
                    if !dynamicTypeSize.isAccessibilitySize { family }
                    compact
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                DashboardCommandFeedbackView(card: card, viewModel: viewModel)
            }
            .padding(DashboardDesign.cardGap)
        }
    }

    @ViewBuilder private var family: some View {
        switch card.kind {
        case .light: DashboardLightCardFace(card: card, size: size, viewModel: viewModel)
        case .toggle: DashboardSwitchCardFace(card: card, size: size, viewModel: viewModel)
        case .climate: DashboardClimateCardFace(card: card, size: size, viewModel: viewModel)
        case .fan: DashboardFanCardFace(card: card, size: size, viewModel: viewModel)
        case .cover: DashboardCoverCardFace(card: card, size: size, viewModel: viewModel)
        case .lock: DashboardLockCardFace(card: card, size: size, viewModel: viewModel)
        default: DashboardSensorCardFace(card: card, size: size)
        }
    }

    private var compact: some View {
        VStack(alignment: .leading, spacing: 4) {
            if !card.displayState.isEmpty {
                if let climate = card.entityCard?.climate, climate.supportsRange {
                    Text("\(climate.low?.doubleValue.formatted() ?? "—")–\(climate.high?.doubleValue.formatted() ?? "—") \(card.unit ?? "°")").font(.title2.bold())
                    Text("Target range").font(.caption).foregroundStyle(.secondary)
                } else { Text(card.dashboardStateLabel).font(.headline).lineLimit(1) }
            }
            if [.light, .toggle, .fan, .cover, .lock].contains(card.kind) {
                DashboardCardControlsView(card: card, size: size, viewModel: viewModel, primaryOnly: true)
            } else {
                Button("Open controls", action: openControls).frame(minHeight: 44).tint(card.dashboardTint)
            }
        }
    }
}
