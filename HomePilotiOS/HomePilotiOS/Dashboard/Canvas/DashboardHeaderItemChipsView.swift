import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardHeaderItemChipsView: View {
    let container: DashboardContainerUiState
    @StateViewModel var viewModel: DashboardViewModel

    var body: some View {
        if !container.headerItems.isEmpty {
            HStack(spacing: DashboardDesign.spaceXS) {
                ForEach(container.headerItems.prefix(2), id: \.id) { item in
                    headerItem(item)
                }
                if container.headerItems.count > 2 {
                    Menu("More") {
                        ForEach(container.headerItems.dropFirst(2), id: \.id) { item in
                            if item.kind == .action {
                                Button(item.label ?? item.action?.displayName ?? "Action") {
                                    viewModel.triggerHeaderItem(blockId: container.id, itemId: item.id)
                                }
                                .disabled(!viewModel.uiState.isConnected)
                            } else {
                                Text("\(item.label ?? item.entityId): \(item.displayState ?? "Unavailable")")
                            }
                        }
                    }
                    .font(.caption.weight(.semibold))
                    .frame(minHeight: 44)
                }
            }
            .accessibilityElement(children: .contain)
        }
    }

    @ViewBuilder
    private func headerItem(_ item: DashboardHeaderItemUiState) -> some View {
        if item.kind == .status {
            Text("\(item.label ?? item.entityId): \(item.displayState ?? "Unavailable")")
                .font(.caption.weight(.semibold))
                .lineLimit(1)
                .padding(.horizontal, DashboardDesign.spaceS)
                .frame(minHeight: 32)
                .background(DashboardDesign.activeSurface, in: Capsule())
        } else {
            Button(item.label ?? item.action?.displayName ?? "Action") {
                viewModel.triggerHeaderItem(blockId: container.id, itemId: item.id)
            }
            .font(.caption.weight(.semibold))
            .buttonStyle(.plain)
            .disabled(!viewModel.uiState.isConnected)
            .padding(.horizontal, DashboardDesign.spaceS)
            .frame(minHeight: 44)
            .background(DashboardDesign.accent.opacity(0.16), in: Capsule())
        }
    }
}

#Preview("Empty dashboard header chips") {
    let viewModel = MockDashboardViewModel()
    DashboardHeaderItemChipsView(container: viewModel.uiState.allContainers[0], viewModel: viewModel)
        .padding()
}
