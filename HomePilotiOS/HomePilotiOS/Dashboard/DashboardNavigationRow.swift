import SwiftUI
import shared

struct DashboardNavigationRow: View {
    let dashboards: [DashboardSummary]
    let activeDashboardId: String?
    let onSelect: (String) -> Void
    let onManage: () -> Void
    @State private var chipPosition = ScrollPosition(idType: String.self)
    @State private var viewportWidth: CGFloat = 220
    @ScaledMetric(relativeTo: .body) private var maxChipWidth = 220.0

    var body: some View {
        HStack(spacing: 8) {
            ScrollView(.horizontal) {
                HStack(spacing: 8) {
                    ForEach(dashboards, id: \.id) { dashboard in
                        DashboardNavigationChip(
                            name: dashboard.name,
                            systemImage: nil,
                            selected: dashboard.id == activeDashboardId,
                            maxWidth: min(maxChipWidth, viewportWidth),
                            action: { onSelect(dashboard.id) }
                        )
                        .id(dashboard.id)
                        .accessibilityIdentifier("dashboardChip-\(dashboard.id)")
                    }
                    DashboardNavigationChip(
                        name: "Manage",
                        systemImage: "gearshape",
                        selected: false,
                        maxWidth: min(maxChipWidth, viewportWidth),
                        action: onManage
                    )
                    .accessibilityLabel("Manage Dashboards")
                    .accessibilityIdentifier("dashboardManage")
                }
                .scrollTargetLayout()
            }
            .scrollPosition($chipPosition)
            .scrollIndicators(.hidden)
            .scrollClipDisabled()
            .onChange(of: activeDashboardId, initial: true) { _, id in
                if let id { chipPosition.scrollTo(id: id, anchor: .center) }
            }
            .onChange(of: dashboards.map { "\($0.id):\($0.name)" }) { _, _ in
                if let activeDashboardId { chipPosition.scrollTo(id: activeDashboardId, anchor: .center) }
            }
            .onGeometryChange(for: CGSize.self) { $0.size } action: { _, size in
                viewportWidth = max(44, size.width)
                if let activeDashboardId { chipPosition.scrollTo(id: activeDashboardId, anchor: .center) }
            }
        }
    }
}
