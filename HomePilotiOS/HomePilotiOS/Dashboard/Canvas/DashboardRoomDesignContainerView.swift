import SwiftUI
import shared

struct DashboardRoomDesignContainerView<Header: View, Content: View>: View {
    let design: DashboardRoomDesign
    @ViewBuilder let header: Header
    @ViewBuilder let content: Content

    var body: some View {
        switch design {
        case .ledger:
            VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                header
                Divider()
                content
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        case .panels:
            VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                header
                content
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(DashboardDesign.spaceM)
            .background(DashboardDesign.surface, in: RoundedRectangle(cornerRadius: DashboardDesign.controlRadius, style: .continuous))
        case .devicegrid:
            VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                header
                content
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        default:
            EmptyView()
        }
    }
}
