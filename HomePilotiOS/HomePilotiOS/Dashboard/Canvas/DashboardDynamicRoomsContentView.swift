import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardDynamicRoomsContentView: View {
    let state: DashboardDynamicBlockUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let isPreview: Bool
    let showDetails: (String) -> Void

    var body: some View {
        if state.definition.presentation == .roomsummaries {
            roomSummaries
        } else {
            roomSections
        }
    }

    @ViewBuilder private var roomSections: some View {
        let layout = state.definition.resolvedRoomLayout().resolved(windowClass: windowClass)
        switch layout.flow {
        case .horizontalscroll:
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: DashboardDesign.cardGap) {
                    ForEach(state.roomCompositions, id: \.id) { room in
                        DashboardGeneratedRoomSectionView(room: room, widthClass: widthClass, viewModel: viewModel, isPreview: isPreview, showDetails: showDetails)
                            .dashboardRoomDesign(room.options.roomDesign)
                            .containerRelativeFrame(.horizontal, count: max(Int(layout.itemsAcross), 1), spacing: DashboardDesign.cardGap)
                    }
                }
                .padding(.vertical, DashboardDesign.spaceS)
            }
            .scrollClipDisabled()
        case .wrap:
            LazyVGrid(
                columns: Array(repeating: GridItem(.flexible(), spacing: DashboardDesign.cardGap, alignment: .topLeading), count: max(Int(layout.itemsAcross), 1)),
                alignment: .leading,
                spacing: DashboardDesign.cardGap
            ) {
                ForEach(state.roomCompositions, id: \.id) { room in
                    DashboardGeneratedRoomSectionView(room: room, widthClass: widthClass, viewModel: viewModel, isPreview: isPreview, showDetails: showDetails)
                        .dashboardRoomDesign(room.options.roomDesign)
                }
            }
        default:
            LazyVStack(alignment: .leading, spacing: DashboardDesign.cardGap) {
                ForEach(state.roomCompositions, id: \.id) { room in
                    DashboardGeneratedRoomSectionView(room: room, widthClass: widthClass, viewModel: viewModel, isPreview: isPreview, showDetails: showDetails)
                        .dashboardRoomDesign(room.options.roomDesign)
                }
            }
        }
    }

    @ViewBuilder private var roomSummaries: some View {
        let layout = state.definition.resolvedRoomLayout().resolved(windowClass: windowClass)
        switch layout.flow {
        case .horizontalscroll:
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: DashboardDesign.cardGap) {
                    ForEach(state.roomCompositions, id: \.id) { room in
                        DashboardRoomSummaryCard(room: room, isPreview: isPreview, action: { showDetails(room.areaId) })
                            .dashboardRoomDesign(room.options.roomDesign)
                            .containerRelativeFrame(.horizontal, count: max(Int(layout.itemsAcross), 1), spacing: DashboardDesign.cardGap)
                    }
                }
                .padding(.vertical, DashboardDesign.spaceS)
            }
            .scrollClipDisabled()
        case .wrap:
            LazyVGrid(
                columns: Array(repeating: GridItem(.flexible(), spacing: DashboardDesign.cardGap, alignment: .topLeading), count: max(Int(layout.itemsAcross), 1)),
                alignment: .leading,
                spacing: DashboardDesign.cardGap
            ) {
                ForEach(state.roomCompositions, id: \.id) { room in
                    DashboardRoomSummaryCard(room: room, isPreview:  isPreview, action: { showDetails(room.areaId) })
                        .dashboardRoomDesign(room.options.roomDesign)
                }
            }
        default:
            LazyVStack(alignment: .leading, spacing: DashboardDesign.cardGap) {
                ForEach(state.roomCompositions, id: \.id) { room in
                    DashboardRoomSummaryCard(room: room, isPreview: isPreview, action: { showDetails(room.areaId) })
                        .dashboardRoomDesign(room.options.roomDesign)
                }
            }
        }
    }

    private var windowClass: DashboardWindowClass {
        switch widthClass {
        case .narrow: .narrow
        case .regular: .regular
        case .wide: .wide
        }
    }

}
