@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardCollapsibleSectionView: View {
    let container: DashboardContainerUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    var headerLaneHeight: CGFloat? = nil
    let addCard: (String) -> Void
    var isPreview = false
    var roomDetailsAction: ((String) -> Void)? = nil
    @State private var isCollapsed = false
    @State private var isContentMounted = true
    @State private var isContentVisible = true
    @State private var isContentExpanded = true
    @State private var contentHeight: CGFloat = 0
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        layout
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("dashboardCollapsibleSection_\(container.id)")
        .task(id: "\(viewModel.uiState.activeDashboardId ?? ""):local=\(usesLocalCollapse)") {
            guard !usesLocalCollapse else { restoreCollapsedState(false); return }
            let collapsed = (try? await asyncFunction(for: viewModel.isBlockCollapsed(blockId: container.id)))?.boolValue ?? false
            restoreCollapsedState(collapsed)
        }
        .onChange(of: container.isCollapsible) { _, enabled in
            if !enabled { restoreCollapsedState(false) }
        }
    }

    @ViewBuilder private var layout: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
            header

            if isContentMounted {
                DashboardSectionChildrenView(
                    container: container,
                    widthClass: widthClass,
                    viewModel: viewModel,
                    addCard: addCard,
                    isPreview: usesLocalCollapse,
                    roomDetailsAction: roomDetailsAction
                )
                .opacity(isContentVisible ? 1 : 0)
                .offset(y: isContentVisible ? 0 : -12)
                .animation(contentAnimation, value: isContentVisible)
                .onGeometryChange(for: CGFloat.self, of: { $0.size.height }) { height in
                    guard height > 0 else { return }
                    contentHeight = height
                }
                .frame(
                    height: contentHeight == 0 ? nil : (isContentExpanded ? contentHeight : 0),
                    alignment: .top
                )
                // Preserve card shadows and gradient overflow while content is visible.
                // Clipping only applies during the collapse transition.
                .dashboardClipped(when: !isContentExpanded)
            }
        }
    }

    @ViewBuilder private var header: some View {
        DashboardCollapsibleSectionHeader(
            container: container,
            isCollapsed: isCollapsed,
            headerLaneHeight: headerLaneHeight,
            viewModel: viewModel,
            toggleCollapsed: toggleCollapsed,
            roomDetailsAction: roomDetailsAction
        )
    }

    private func restoreCollapsedState(_ collapsed: Bool) {
        isCollapsed = container.isCollapsible && collapsed
        isContentMounted = !isCollapsed
        isContentVisible = !isCollapsed
        isContentExpanded = !isCollapsed
    }

    private func toggleCollapsed() {
        let nextCollapsed = !isCollapsed
        isCollapsed = nextCollapsed
        if nextCollapsed {
            collapseContent()
        } else {
            expandContent()
        }
        let collapsed = isCollapsed
        guard !usesLocalCollapse else { return }
        Task { try? await asyncFunction(for: viewModel.setBlockCollapsed(blockId: container.id, collapsed: collapsed)) }
    }

    private func expandContent() {
        isContentMounted = true
        isContentVisible = false
        isContentExpanded = false
        guard !reduceMotion else {
            isContentVisible = true
            isContentExpanded = true
            return
        }
        Task { @MainActor in
            await Task.yield()
            guard !isCollapsed else { return }
            withAnimation(layoutAnimation) {
                isContentVisible = true
                isContentExpanded = true
            }
        }
    }

    private func collapseContent() {
        guard !reduceMotion else {
            isContentVisible = false
            isContentExpanded = false
            isContentMounted = false
            return
        }
        withAnimation(layoutAnimation, completionCriteria: .logicallyComplete) {
            isContentVisible = false
            isContentExpanded = false
        } completion: {
            guard isCollapsed else { return }
            isContentMounted = false
        }
    }

    private var contentAnimation: Animation { .snappy }
    private var layoutAnimation: Animation { .easeInOut(duration: 0.32) }
    private var usesLocalCollapse: Bool { isPreview || viewModel.uiState.isEditing }
}

private struct DashboardCollapsibleSectionHeader: View {
    let container: DashboardContainerUiState
    let isCollapsed: Bool
    let headerLaneHeight: CGFloat?
    @StateViewModel var viewModel: DashboardViewModel
    let toggleCollapsed: () -> Void
    var roomDetailsAction: ((String) -> Void)?

    var body: some View {
        if container.title != nil || !container.headerItems.isEmpty {
            DashboardBlockHeaderView(
                container: container,
                isCollapsed: isCollapsed,
                collapseAction: container.isCollapsible ? toggleCollapsed : nil,
                supplementaryAction: container.roomAreaId.flatMap { areaId in
                    roomDetailsAction.map { action in ("Room Details", { action(areaId) }) }
                },
                viewModel: viewModel
            )
            .dashboardHeaderLane(minHeight: headerLaneHeight)
        } else if let headerLaneHeight {
            Color.clear.frame(height: headerLaneHeight)
        }
    }
}

private struct DashboardSectionChildrenView: View {
    let container: DashboardContainerUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let addCard: (String) -> Void
    var isPreview = false
    var roomDetailsAction: ((String) -> Void)? = nil
    @State private var sharedHeaderLaneHeight: CGFloat = 0

    private var spec: ContainerLayoutSpec { container.layout(for: widthClass) }

    var body: some View {
        switch spec.flow {
        case .horizontal:
            ScrollView(.horizontal, showsIndicators: false) {
                // A Section must measure every block so its height follows the tallest child,
                // including children that begin outside the visible horizontal viewport.
                HStack(alignment: .top, spacing: DashboardDesign.spaceM) { childViews }
                    .fixedSize(horizontal: false, vertical: true)
                    .scrollTargetLayout()
            }
            .scrollTargetBehavior(.viewAligned)
            .scrollClipDisabled()
            .onPreferenceChange(DashboardHeaderLanePreferenceKey.self) { sharedHeaderLaneHeight = $0 }
        case .wrap:
            VStack(alignment: .leading, spacing: DashboardDesign.spaceL) {
                ForEach(Array(wrappedRows.enumerated()), id: \.offset) { _, children in
                    DashboardWrappedSectionRow(
                        children: children,
                        itemsAcross: max(Int(spec.columns), 1),
                        widthClass: widthClass,
                        viewModel: viewModel,
                        addCard: addCard,
                        isPreview: isPreview,
                        roomDetailsAction: roomDetailsAction
                    )
                }
            }
        default:
            LazyVStack(alignment: .leading, spacing: DashboardDesign.spaceL) { stackedChildViews }
        }
    }

    private var wrappedRows: [[DashboardContainerUiState]] {
        stride(from: 0, to: container.children.count, by: max(Int(spec.columns), 1)).map { start in
            Array(container.children[start..<min(start + Int(spec.columns), container.children.count)])
        }
    }

    @ViewBuilder private var childViews: some View {
        ForEach(container.children, id: \.id) { child in
            childView(child)
                .fixedSize(horizontal: false, vertical: true)
                .containerRelativeFrame(
                    .horizontal,
                    count: Int(spec.columns),
                    span: 1,
                    spacing: DashboardDesign.spaceM
                )
        }
    }

    @ViewBuilder private var stackedChildViews: some View {
        ForEach(container.children, id: \.id) { child in
            childView(child).frame(maxWidth: .infinity, alignment: .topLeading)
        }
    }

    private func childView(_ child: DashboardContainerUiState) -> DashboardBlockContentView {
        DashboardBlockContentView(
            container: child,
            widthClass: widthClass,
            viewModel: viewModel,
            addCard: addCard,
            headerLaneHeight: spec.flow == .horizontal ? sharedHeaderLaneHeight : nil,
            isPreview: isPreview,
            roomDetailsAction: roomDetailsAction
        )
    }
}

private struct DashboardWrappedSectionRow: View {
    let children: [DashboardContainerUiState]
    let itemsAcross: Int
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let addCard: (String) -> Void
    var isPreview = false
    var roomDetailsAction: ((String) -> Void)? = nil
    @State private var headerLaneHeight: CGFloat = 0

    var body: some View {
        HStack(alignment: .top, spacing: DashboardDesign.spaceM) {
            ForEach(children, id: \.id) { child in
                DashboardBlockContentView(
                    container: child,
                    widthClass: widthClass,
                    viewModel: viewModel,
                    addCard: addCard,
                    headerLaneHeight: headerLaneHeight,
                    isPreview: isPreview,
                    roomDetailsAction: roomDetailsAction
                )
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity, alignment: .topLeading)
            }
            ForEach(0..<max(itemsAcross - children.count, 0), id: \.self) { _ in
                Color.clear.frame(maxWidth: .infinity)
            }
        }
        .onPreferenceChange(DashboardHeaderLanePreferenceKey.self) { headerLaneHeight = $0 }
    }
}

#Preview("Collapsible dashboard section") {
    let viewModel = MockDashboardViewModel()
    DashboardCollapsibleSectionView(
        container: viewModel.uiState.allContainers[2],
        widthClass: .regular,
        viewModel: viewModel,
        addCard: { _ in }
    )
}
