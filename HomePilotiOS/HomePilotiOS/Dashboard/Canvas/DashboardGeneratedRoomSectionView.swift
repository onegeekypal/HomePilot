@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardGeneratedRoomSectionView: View {
    let room: DashboardDynamicRoomUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let isPreview: Bool
    let showDetails: (String) -> Void
    @State private var isCollapsed = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        DashboardRoomDesignContainerView(design: room.options.roomDesign) {
            DashboardGeneratedRoomHeaderView(
                room: room,
                isCollapsed: isCollapsed,
                collapseAction: room.section.isCollapsible ? toggleCollapsed : nil,
                detailsAction: isPreview ? nil : { showDetails(room.areaId) }
            )
        } content: {
            if !room.section.isCollapsible || !isCollapsed {
                DashboardGeneratedRoomContentView(room: room, widthClass: widthClass, viewModel: viewModel, isPreview: isPreview)
                    .transition(.opacity)
            }
        }
        .dashboardRoomDesign(room.options.roomDesign)
        .task(id: "\(viewModel.uiState.activeDashboardId ?? ""):local=\(isPreview || viewModel.uiState.isEditing):room=\(room.section.id):collapsible=\(room.section.isCollapsible)") {
            guard room.section.isCollapsible, !isPreview, !viewModel.uiState.isEditing else {
                isCollapsed = false
                return
            }
            isCollapsed = (try? await asyncFunction(for: viewModel.isBlockCollapsed(blockId: room.section.id)))?.boolValue ?? false
        }
        .animation(reduceMotion ? nil : .snappy, value: isCollapsed)
        .accessibilityIdentifier("dashboardGeneratedRoom_\(room.areaId)")
    }

    private func toggleCollapsed() {
        isCollapsed.toggle()
        guard !isPreview, !viewModel.uiState.isEditing else { return }
        let collapsed = isCollapsed
        Task { try? await asyncFunction(for: viewModel.setBlockCollapsed(blockId: room.section.id, collapsed: collapsed)) }
    }
}
