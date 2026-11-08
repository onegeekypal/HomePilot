import SwiftUI
import shared

struct DashboardGeneratedRoomHeaderView: View {
    let room: DashboardDynamicRoomUiState
    let isCollapsed: Bool
    var collapseAction: (() -> Void)?
    var detailsAction: (() -> Void)?

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
                    Image(systemName: room.icon.flatMap(DashboardRoomSummaryMetadata.sfSymbol(mdiIcon:)) ?? "house")
                        .foregroundStyle(.secondary)
                    Text(room.title).font(.headline)
                    if let detailsAction {
                        Button("Details", systemImage: "chevron.right", action: detailsAction)
                            .buttonStyle(.borderless)
                             .font(.subheadline)
                            .frame(minHeight: 44)
                    }
                }
                Text(DashboardRoomSummaryMetadata.status(for: room)).font(.caption).foregroundStyle(.secondary).lineLimit(2)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if let collapseAction {
                Button(isCollapsed ? "Expand room" : "Collapse room", systemImage: isCollapsed ? "chevron.down" : "chevron.up", action: collapseAction)
                    .labelStyle(.iconOnly)
                    .frame(minWidth: 44, minHeight: 44)
            }
        }
    }
}
