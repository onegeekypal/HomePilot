import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardDynamicBlockView: View {
    let state: DashboardDynamicBlockUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    var isPreview = false
    var showTitle = true
    @State private var roomDetailsAreaId: String?

    var body: some View {
        Group {
            if state.definition.source.kind == .room {
                DashboardRoomDesignContainerView(design: state.definition.roomDesign) {
                    header
                } content: {
                    blockContent
                }
                .dashboardRoomDesign(state.definition.roomDesign)
            } else {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                    header
                    blockContent
                }
            }
        }
        .sheet(isPresented: Binding(get: { roomDetailsAreaId != nil }, set: { if !$0 { roomDetailsAreaId = nil } })) {
            if let areaId = roomDetailsAreaId {
                DashboardDynamicRoomDetailsSheet(
                    blockId: state.blockId,
                    areaId: areaId,
                    roomTitle: roomTitle(for: areaId),
                    widthClass: widthClass,
                    viewModel: viewModel,
                    isPreview: isPreview || viewModel.uiState.isEditing
                )
            }
        }
    }

    private var blockContent: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
            if let error = state.definition.validationError() {
                ContentUnavailableView("Invalid dynamic block", systemImage: "exclamationmark.triangle", description: Text(error))
                    .frame(maxWidth: .infinity)
            } else if let notice = viewModel.uiState.discoveryNotice, isEmpty {
                ContentUnavailableView("Room and device information", systemImage: "network", description: Text(notice))
            } else if isEmpty {
                ContentUnavailableView(emptyTitle, systemImage: emptySymbol, description: Text(emptyGuidance))
                    .frame(maxWidth: .infinity)
            } else if state.definition.source.kind == .rooms {
                DashboardDynamicRoomsContentView(
                    state: state,
                    widthClass: widthClass,
                    viewModel: viewModel,
                    isPreview: isPreview,
                    showDetails: { roomDetailsAreaId = $0 }
                )
            } else {
                ForEach(visibleGroups, id: \.id) { group in
                    DashboardDynamicGroupContentView(
                        group: group,
                        widthClass: widthClass,
                        viewModel: viewModel,
                        isPreview: isPreview,
                        showDetails: group.areaId.map { areaId in { roomDetailsAreaId = areaId } }
                    )
                }
            }
        }
    }

    private var header: some View {
        HStack(alignment: .top, spacing: DashboardDesign.spaceS) {
            VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
                    if showTitle { Text(state.title).font(DashboardDesign.section) }
                    if state.definition.source.kind == .room, let areaId = state.areaId ?? state.definition.source.areaId {
                        Button("Details", systemImage: "chevron.right") { roomDetailsAreaId = areaId }
                            .buttonStyle(.borderless)
                            .font(.subheadline)
                            .disabled(isPreview)
                    }
                }
                Text(state.summary).font(.caption).foregroundStyle(.secondary)
                if state.isStale {
                    Label("Live state may be stale", systemImage: "clock.arrow.circlepath")
                        .font(.caption).foregroundStyle(.orange)
                }
            }
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            if state.definition.source.kind == .category, state.canTurnOff {
                Button("All Off", systemImage: "power") { viewModel.turnOffDynamicLights(blockId: state.blockId) }
                    .buttonStyle(.bordered)
                    .frame(minHeight: 44)
                    .disabled(isPreview || viewModel.uiState.isEditing)
            }
        }
    }

    private var visibleGroups: [DashboardDynamicGroupUiState] {
        state.groups.filter { !$0.container.cards.isEmpty }
    }

    private var isEmpty: Bool {
        if state.definition.source.kind == .rooms {
            return state.groups.isEmpty && state.roomCompositions.isEmpty
        }
        return state.totalCount == 0
    }

    private var emptyTitle: String {
        switch state.definition.source.kind {
        case .room: "No devices in this room"
        case .rooms: "No rooms available"
        case .unassigned: "No unassigned devices selected"
        default: "No lights found"
        }
    }

    private var emptySymbol: String {
        state.definition.source.kind == .category ? "lightbulb.slash" : "rectangle.3.group"
    }

    private var emptyGuidance: String {
        state.definition.source.kind == .unassigned
            ? "Controls and sensors without a room appear here according to your visibility settings. Lights are shown separately."
            : "HomePilot will show matching devices when Home Assistant reports them."
    }

    private func roomTitle(for areaId: String) -> String {
        state.rooms.first(where: { $0.areaId == areaId })?.title
            ?? viewModel.editorState.areas.first(where: { $0.id == areaId })?.name
            ?? state.title
    }
}

private struct DashboardDynamicGroupContentView: View {
    let group: DashboardDynamicGroupUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let isPreview: Bool
    var showDetails: (() -> Void)?

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
                    HStack(alignment: .firstTextBaseline, spacing: DashboardDesign.spaceS) {
                        Text(group.title).font(.subheadline.weight(.medium)).foregroundStyle(.secondary)
                        if let showDetails {
                            Button("Details", systemImage: "chevron.right", action: showDetails)
                                .buttonStyle(.borderless)
                                .font(.caption)
                                .disabled(isPreview)
                        }
                    }
                    Text(group.summary).font(.caption).foregroundStyle(.secondary)
                }
                Spacer(minLength: 0)
            }
            DashboardContainerCardsView(
                container: group.container,
                spec: group.container.layout(for: widthClass),
                viewModel: viewModel,
                isPreview: isPreview
            )
        }
    }
}

struct DashboardDynamicRoomDetailsSheet: View {
    let blockId: String
    let areaId: String
    let roomTitle: String
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let isPreview: Bool
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let _ = viewModel.uiState
        NavigationStack {
            ScrollView {
                if let roomState = viewModel.roomDetails(blockId: blockId, areaId: areaId), roomState.totalCount > 0 {
                    LazyVStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
                        Text(roomState.summary).font(.caption).foregroundStyle(.secondary)
                        if roomState.isStale { Label("Live state may be stale", systemImage: "clock.arrow.circlepath").font(.caption).foregroundStyle(.orange) }
                        ForEach(roomState.groups, id: \.id) { content in
                            VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
                                if roomState.groups.count > 1 { Text(content.title).font(.headline) }
                                DashboardContainerCardsView(
                                    container: content.allContainer,
                                    spec: content.allContainer.layout(for: widthClass),
                                    viewModel: viewModel,
                                    isPreview: isPreview,
                                    generatedRoomCardPresentation: roomState.definition.roomOptions(areaId: areaId).cardPresentation
                                )
                            }
                        }
                    }
                    .padding(DashboardDesign.spaceM)
                } else {
                    ContentUnavailableView("No devices in this room", systemImage: "rectangle.3.group", description: Text("Devices appear here when Home Assistant reports them."))
                        .padding(DashboardDesign.spaceM)
                }
            }
            .navigationTitle(roomTitle)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
    }
}
