import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardBlockHeaderView: View {
    let container: DashboardContainerUiState
    var isCollapsed = false
    var collapseAction: (() -> Void)?
    var supplementaryAction: (title: String, action: () -> Void)?
    @StateViewModel var viewModel: DashboardViewModel
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
            if let collapseAction, let title = container.title {
                Button(action: collapseAction) {
                    VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                        Text(title).font(container.headingSize.dashboardFont)
                        if let subtitle = container.subtitle, !subtitle.isEmpty {
                            Text(subtitle).font(.subheadline).foregroundStyle(.secondary)
                        }
                    }
                }
                .buttonStyle(.plain)
                .frame(minHeight: 44, alignment: .leading)
                .accessibilityHint(isCollapsed ? "Expands section" : "Collapses section")
                .accessibilityIdentifier("dashboardCollapseTitle_\(container.id)")
            } else {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                    if let title = container.title {
                        Text(title).font(container.headingSize.dashboardFont)
                    }
                    if let subtitle = container.subtitle, !subtitle.isEmpty {
                        Text(subtitle).font(.subheadline).foregroundStyle(.secondary)
                    }
                }
            }
            if let collapseAction, container.title != nil {
                Button(action: collapseAction) {
                    Label(
                        isCollapsed ? "Expand" : "Collapse",
                        systemImage: isCollapsed ? "chevron.down" : "chevron.up"
                    )
                    .labelStyle(.iconOnly)
                    .contentTransition(reduceMotion ? .identity : .symbolEffect(.replace))
                }
                .frame(minWidth: 44, minHeight: 44)
                .accessibilityLabel(
                    isCollapsed ? "Expand \(container.title ?? "block")" : "Collapse \(container.title ?? "block")"
                )
            }
            Spacer(minLength: 0)
            if let supplementaryAction {
                Button(supplementaryAction.title, systemImage: "chevron.right", action: supplementaryAction.action)
                    .buttonStyle(.borderless)
                    .frame(minHeight: 44)
            }
            DashboardHeaderItemChipsView(container: container, viewModel: viewModel)
        }
    }
}

#Preview("Dashboard block header") {
    let viewModel = MockDashboardViewModel()
    DashboardBlockHeaderView(
        container: viewModel.uiState.allContainers[0],
        isCollapsed: false,
        collapseAction: {},
        viewModel: viewModel
    )
    .padding()
}
