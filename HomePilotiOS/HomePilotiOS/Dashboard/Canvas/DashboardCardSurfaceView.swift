import SwiftUI
import shared

struct DashboardCardSurfaceView<Content: View>: View {
    let card: DashboardCard
    let size: DashboardCardSize
    @ViewBuilder let content: Content
    @Environment(\.dashboardRoomDesign) private var roomDesign
    @Environment(\.dashboardGeneratedRoomEntityCards) private var generatedRoomEntityCards

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 12, style: .continuous)

        content
            .frame(
                maxWidth: .infinity,
                minHeight: size.dashboardHeight,
                maxHeight: size.dashboardHeight,
                alignment: .topLeading
            )
            .background {
                if generatedRoomEntityCards || roomDesign == .devicegrid {
                    shape.fill(card.isActive ? Color.accentColor.opacity(0.12) : DashboardDesign.surface)
                }
            }
            .clipShape(shape)
            .overlay {
                if generatedRoomEntityCards {
                    shape.strokeBorder(DashboardDesign.cardOutline, lineWidth: 1)
                }
            }
            .overlay(alignment: .bottom) {
                if roomDesign == .ledger && !generatedRoomEntityCards { Divider() }
            }
    }
}
