import SwiftUI

struct DashboardGeneratedRoomEmptyStateView: View {
    let summary: String

    var body: some View {
        Text(message)
            .font(.subheadline)
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, DashboardDesign.spaceS)
    }

    private var hasAssignedDevices: Bool { summary != "No devices assigned" }
    private var message: String {
        hasAssignedDevices
            ? "Select dashboard controls to show devices in this room."
            : "Assign devices to this room in Home Assistant."
    }
}
