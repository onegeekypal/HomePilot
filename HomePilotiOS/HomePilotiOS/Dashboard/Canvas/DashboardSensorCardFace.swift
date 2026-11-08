import SwiftUI
import shared

struct DashboardSensorCardFace: View {
    let card: DashboardCard
    let size: DashboardCardSize

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if !card.displayState.isEmpty {
                if card.kind == .sensor {
                    Text(card.value?.doubleValue.formatted() ?? "—").font(.largeTitle.bold()).monospacedDigit()
                    if let unit = card.unit { Text(unit).font(.headline).foregroundStyle(.secondary) }
                } else {
                    Label(card.dashboardStateLabel, systemImage: card.dashboardIconName).font(.title2)
                }
            }
            if size == .large, let deviceClass = card.entityCard?.deviceClass {
                Text(deviceClass.capitalized).font(.subheadline).foregroundStyle(.secondary)
            }
        }
        .foregroundStyle(card.dashboardTint)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
