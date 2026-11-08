import SwiftUI
import shared

struct DashboardPickerMenu: View {
    let dashboards: [DashboardSummary]
    let activeDashboardId: String?
    let activeDashboardName: String
    let onSelect: (String) -> Void
    let onManage: (Bool) -> Void

    var body: some View {
        Menu {
            ForEach(dashboards, id: \.id) { dashboard in
                Button {
                    onSelect(dashboard.id)
                } label: {
                    if dashboard.id == activeDashboardId {
                        Label(dashboard.name, systemImage: "checkmark")
                    } else {
                        Text(dashboard.name)
                    }
                }
            }
            Divider()
            Button("New Dashboard", systemImage: "plus") { onManage(true) }
            Button("Manage Dashboards", systemImage: "rectangle.3.group") { onManage(false) }
        } label: {
            Text(activeDashboardName)
                .font(.headline)
                .lineLimit(1)
                .truncationMode(.tail)
                .frame(maxWidth: 220, alignment: .leading)
                .foregroundStyle(DashboardDesign.accent)
        }
        .tint(DashboardDesign.accent)
        .accessibilityLabel("Choose dashboard: \(activeDashboardName)")
        .accessibilityIdentifier("dashboardPicker")
    }
}
