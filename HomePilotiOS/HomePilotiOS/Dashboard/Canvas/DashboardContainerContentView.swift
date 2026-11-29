@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardContainerContentView: View {
    let container: DashboardContainerUiState
    let widthClass: DashboardWidthClass
    @StateViewModel var viewModel: DashboardViewModel
    let addCard: (String) -> Void
    let headerLaneHeight: CGFloat?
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
        .accessibilityIdentifier("dashboardContainer_\(container.id)")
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
                content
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
        if container.dynamicBlock == nil || container.isCollapsible || !container.headerItems.isEmpty {
            DashboardContainerHeader(
                container: container,
                isCollapsed: isCollapsed,
                headerLaneHeight: headerLaneHeight,
                viewModel: viewModel,
                toggleCollapsed: toggleCollapsed,
                roomDetailsAction: roomDetailsAction
            )
        }
    }

    private var spec: ContainerLayoutSpec {
        container.layout(for: widthClass)
    }

    @ViewBuilder private var content: some View {
        if let kind = container.overviewKind, let overview = container.overview {
            overviewContent(kind: kind, overview: overview)
        } else if let dynamicBlock = container.dynamicBlock {
            DashboardDynamicBlockView(state: dynamicBlock, widthClass: widthClass, viewModel: viewModel,
                                       isPreview: usesLocalCollapse,
                                       showTitle: !container.isCollapsible && container.headerItems.isEmpty)
        } else if container.cards.isEmpty {
            ContentUnavailableView("Empty Block", systemImage: "rectangle.dashed")
                .frame(maxWidth: .infinity)
                .frame(height: emptyBlockHeight(spec: spec))
                .background(DashboardDesign.surface)
                .clipShape(RoundedRectangle(cornerRadius: DashboardDesign.cardRadius, style: .continuous))
        } else {
            DashboardContainerCardsView(
                container: container,
                spec: spec,
                viewModel: viewModel,
                isPreview: usesLocalCollapse
            )
        }
    }

    @ViewBuilder private func overviewContent(kind: DashboardOverviewKind, overview: DashboardOverviewProjection) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if overview.loading { Text("Loading home data…") }
            if overview.stale { Text("Last known data · not live").foregroundStyle(.secondary) }
            if kind == DashboardOverviewKind.homeataglance {
                if overview.lights.supported {
                    Text("Lights on: \(overview.lights.count)\(overview.lights.incomplete ? " · incomplete" : "")")
                }
                if overview.openings.supported {
                    Text("Open reporting entities / configured pairs: \(overview.openings.count)\(overview.openings.incomplete ? " · incomplete" : "")")
                }
                ForEach(overview.temperatures, id: \.areaId) { temperature in
                    Text("\(temperature.areaName): \(temperature.value ?? temperature.unavailableReason ?? "Unavailable")\(temperature.value == nil ? "" : temperature.unit.map { " \($0)" } ?? "")")
                }
            } else if kind == DashboardOverviewKind.needsattention {
                if overview.alertsExcluded { Text("Some alerts excluded").foregroundStyle(.red) }
                if overview.attentionIncomplete { Text("Some safety or battery data is incomplete") }
                if !overview.attentionSupported && !overview.loading { Text("No supported safety or battery data") }
                ForEach(overview.issues, id: \.entityId) { issue in
                    Text("\(issue.title): \(issue.category.name)")
                }
                if viewModel.uiState.isEditing && overview.hideAttention { Text("Hidden while all included alerts are clear") }
            } else if kind == DashboardOverviewKind.favourites {
                if container.overviewFavourites.isEmpty { Text("No favourites yet. Add them in the dashboard editor.") }
                ForEach(container.overviewFavourites, id: \.identity) { favourite in
                    if let card = favourite.card {
                        DashboardCardView(card: card, size: container.cardSize, viewModel: viewModel)
                            .disabled(!favourite.available || viewModel.uiState.isEditing)
                    } else {
                        Text(favourite.title)
                        if favourite.routine {
                            Button(favourite.entityId.hasPrefix("scene.") ? "Activate" : "Run") {
                                viewModel.runOverviewRoutine(identity: favourite.identity)
                            }.disabled(!favourite.available || favourite.pending || viewModel.uiState.isEditing)
                        } else {
                            Text("Unavailable").foregroundStyle(.secondary)
                        }
                    }
                    if let feedback = favourite.feedback { Text(feedback).foregroundStyle(.secondary) }
                    if favourite.entityId.hasPrefix("script."), favourite.feedback?.contains("requirements are unknown") == true {
                        Button("Check script again") { viewModel.refreshOverviewScriptEligibility() }
                    }
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func restoreCollapsedState(_ collapsed: Bool) {
        isCollapsed = container.isCollapsible && collapsed
        isContentMounted = !isCollapsed
        isContentVisible = !isCollapsed
        isContentExpanded = !isCollapsed
    }

    private func emptyBlockHeight(spec: ContainerLayoutSpec) -> CGFloat {
        let rows = max(1, Int(spec.reservedRows))
        return CGFloat(rows) * spec.cardSize.dashboardHeight +
            CGFloat(max(0, rows - 1)) * DashboardDesign.cardGap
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

private struct DashboardContainerHeader: View {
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

#Preview("Dashboard container") {
    let viewModel = MockDashboardViewModel()
    DashboardContainerContentView(
        container: viewModel.uiState.allContainers[0],
        widthClass: .regular,
        viewModel: viewModel,
        addCard: { _ in },
        headerLaneHeight: nil
    )
}
