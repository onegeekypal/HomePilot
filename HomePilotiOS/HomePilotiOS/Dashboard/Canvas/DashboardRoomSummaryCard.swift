import SwiftUI
import shared

struct DashboardRoomSummaryCard: View {
    let room: DashboardDynamicRoomUiState
    let isPreview: Bool
    let action: () -> Void
    @Environment(\.dashboardRoomDesign) private var roomDesign

    var body: some View {
        Button(action: action) {
            DashboardRoomDesignSummaryContentView(
                title: room.title,
                summary: DashboardRoomSummaryMetadata.status(for: room),
                icon: room.icon.flatMap(DashboardRoomSummaryMetadata.sfSymbol(mdiIcon:)) ?? "house",
                design: roomDesign
            )
                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(isPreview)
        .accessibilityHint("Open room details")
    }

}

enum DashboardRoomSummaryMetadata {
    static func status(for room: DashboardDynamicRoomUiState) -> String {
        var values: [String] = []
        if let alert = room.alert, !alert.isEmpty { values.append(alert) }
        if let temperature = room.temperature, !temperature.isEmpty { values.append(temperature) }
        if let activeLightCount = room.activeLightCount {
            let count = activeLightCount.intValue
            values.append(count == 0 ? "All lights off" : "\(count) \(count == 1 ? "light" : "lights") on")
        }
        if room.unavailableCount > 0 {
            values.append("\(room.unavailableCount) unavailable")
        }
        return values.isEmpty ? room.summary : values.joined(separator: " · ")
    }

    static func sfSymbol(mdiIcon: String) -> String? {
        switch mdiIcon.replacingOccurrences(of: "mdi:", with: "") {
        case "sofa": return "sofa"
        case "bed": return "bed.double"
        case "silverware-fork-knife": return "fork.knife"
        case "stove": return "oven"
        case "shower": return "shower"
        case "toilet": return "toilet"
        case "car": return "car"
        case "home": return "house"
        case "office-building": return "building.2"
        case "tree": return "tree"
        default: return nil
        }
    }
}
