@preconcurrency import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
@preconcurrency import shared

struct DashboardResponsiveLayoutInspector: View {
    let container: DashboardContainerUiState
    @StateViewModel var viewModel: DashboardViewModel
    @State private var updateError: String?

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceM) {
            responsiveRow(for: .narrow)
            responsiveRow(for: .regular)
            responsiveRow(for: .wide)
            if let updateError {
                Label(updateError, systemImage: "exclamationmark.triangle.fill")
                    .font(.caption)
                    .foregroundStyle(.red)
                    .accessibilityIdentifier("dashboardResponsiveLayoutError")
            }
             Text("Screen size follows available window width, including rotation and split view. Content and order stay shared.")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("dashboardResponsiveLayoutInspector")
    }

    private func responsiveRow(for windowClass: DashboardWindowClass) -> some View {
        let state = rowState(for: windowClass)
        return VStack(alignment: .leading, spacing: DashboardDesign.spaceXS) {
            Menu {
                if let followLabel = state.followLabel {
                    Button(followLabel) { update(windowClass, flow: nil, itemsAcross: nil) }
                }
                if state.isMixed {
                    Button("Current settings: \(state.outcome)") {}
                        .disabled(true)
                }
                ForEach(explicitChoices(for: windowClass), id: \.title) { choice in
                    Button(choice.title) {
                        update(windowClass, flow: choice.flow, itemsAcross: choice.itemsAcross)
                    }
                }
            } label: {
                LabeledContent(windowClass.displayName, value: state.menuLabel)
            }
            .accessibilityLabel("\(windowClass.displayName) \(arrangementLabel)")
            .accessibilityValue(state.menuLabel)
            .accessibilityIdentifier("dashboardResponsiveLayout_\(windowClass.name)")

            Text("\(state.helper) \(changeScope(for: windowClass))")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }

    private var layout: DashboardResponsiveLayout { container.responsiveLayout }

    private func changeScope(for windowClass: DashboardWindowClass) -> String {
        let windows: [DashboardWindowClass] = [.narrow, .regular, .wide]
        guard let index = windows.firstIndex(of: windowClass) else { return "" }
        var followsArrangement = true
        var followsCount = true
        var affected: [String] = []
        for next in windows.dropFirst(index + 1) {
            let stored = override(for: next)
            followsArrangement = followsArrangement && stored?.flow == nil
            followsCount = followsCount && stored?.itemsAcross == nil
            if followsArrangement || followsCount {
                let properties = followsArrangement && followsCount ? "arrangement and count" : followsArrangement ? "arrangement" : "count"
                affected.append("\(next.displayName) follows its \(properties)")
            }
        }
        if affected.isEmpty {
            return "Changes here do not affect other screen sizes."
        }
        return "Changes here also affect following sizes: \(affected.joined(separator: "; "))."
    }

    private var arrangementLabel: String {
        container.blockType.isSection ? "child block arrangement" : "card arrangement"
    }

    private func override(for windowClass: DashboardWindowClass) -> DashboardBreakpointOverride? {
        switch windowClass {
        case .regular: layout.smallTablet
        case .wide: layout.largeTablet
        default: nil
        }
    }

    private func inheritedLayout(for windowClass: DashboardWindowClass) -> DashboardBreakpointLayout {
        switch windowClass {
        case .regular: layout.phone
        case .wide: layout.resolved(windowClass: .regular)
        default: layout.phone
        }
    }

    private func rowState(for windowClass: DashboardWindowClass) -> ResponsiveRowState {
        let resolved = layout.resolved(windowClass: windowClass)
        guard windowClass != .narrow else {
            return ResponsiveRowState(menuLabel: outcome(flow: resolved.flow, itemsAcross: resolved.itemsAcross), outcome: outcome(flow: resolved.flow, itemsAcross: resolved.itemsAcross), helper: "Starting layout for this block.", followLabel: nil, isMixed: false)
        }

        let stored = override(for: windowClass)
        let source = windowClass == .regular ? "Phone" : "Small Tablet"
        let inherited = inheritedLayout(for: windowClass)
        let isMixed = (stored?.flow == nil) != (stored?.itemsAcross == nil)
        let helper: String
        if isMixed {
            let flowDescription = stored?.flow == nil ? "Arrangement follows \(source)." : "Arrangement is set here."
            let countDescription = stored?.itemsAcross == nil ? "\(itemsLabel) follows \(source)." : "\(itemsLabel) is set here."
            helper = "\(flowDescription) \(countDescription) Choosing an arrangement sets both here."
        } else if stored == nil {
            helper = "Follows \(source): \(outcome(flow: inherited.flow, itemsAcross: inherited.itemsAcross))."
        } else {
            helper = "Separate settings for this size. Larger sizes may follow this setting."
        }
        return ResponsiveRowState(
            menuLabel: isMixed ? "Current settings" : (stored == nil ? "Follow \(source)" : outcome(flow: resolved.flow, itemsAcross: resolved.itemsAcross)),
            outcome: outcome(flow: resolved.flow, itemsAcross: resolved.itemsAcross),
            helper: helper,
            followLabel: "Follow \(source)",
            isMixed: isMixed
        )
    }

    private var allowedFlows: [DashboardLayoutFlow] {
        switch container.blockType {
        case .cardgrid: [.wrap]
        case .cardcollection: [.wrap, .horizontalscroll, .verticalscroll]
        case .verticalsection, .horizontalsection, .collapsibleheadersection, .blockgroup: [.stack, .wrap, .horizontalscroll]
        default: []
        }
    }

    private func explicitChoices(for windowClass: DashboardWindowClass) -> [ResponsiveChoice] {
        let counts = Array(1...maxItemsAcross(for: windowClass)).map(Int32.init)
        return allowedFlows.flatMap { flow in
            switch flow {
            case .stack, .verticalscroll:
                return [ResponsiveChoice(flow: flow, itemsAcross: 1, title: outcome(flow: flow, itemsAcross: 1))]
            default:
                return counts.map { count in
                    ResponsiveChoice(flow: flow, itemsAcross: count, title: outcome(flow: flow, itemsAcross: count))
                }
            }
        }
    }

    private func maxItemsAcross(for windowClass: DashboardWindowClass) -> Int {
        switch windowClass {
        case .narrow: 2
        case .regular: 4
        default: 6
        }
    }

    private var itemsLabel: String { container.blockType.isSection ? "Blocks across" : "Cards across" }

    private func outcome(flow: DashboardLayoutFlow, itemsAcross: Int32) -> String {
        switch flow {
        case .stack: return "One block per row"
        case .verticalscroll: return "Scroll vertically"
        case .wrap: return "\(itemsAcross) \(container.blockType.isSection ? "blocks" : "cards") per row"
        case .horizontalscroll: return "\(itemsAcross) \(container.blockType.isSection ? "blocks" : "cards") visible horizontally"
        default: return flow.name
        }
    }

    private func update(_ windowClass: DashboardWindowClass, flow: DashboardLayoutFlow?, itemsAcross: Int32?) {
        updateError = nil
        nonisolated(unsafe) let operation = viewModel.updateBreakpointLayout(
            blockId: container.id,
            windowClass: windowClass,
            flow: flow,
            itemsAcross: itemsAcross.map { KotlinInt(int: $0) }
        )
        Task {
            do {
                let didUpdate = try await asyncFunction(for: operation).boolValue
                if !didUpdate {
                    updateError = viewModel.editorState.error ?? "This arrangement could not be applied. Choose a different supported arrangement."
                }
            } catch {
                updateError = error.localizedDescription
            }
        }
    }
}

private struct ResponsiveChoice {
    let flow: DashboardLayoutFlow
    let itemsAcross: Int32
    let title: String
}

private struct ResponsiveRowState {
    let menuLabel: String
    let outcome: String
    let helper: String
    let followLabel: String?
    let isMixed: Bool
}

private extension DashboardWindowClass {
    var displayName: String {
        switch self {
        case .narrow: "Phone"
        case .regular: "Small Tablet"
        default: "Large Tablet"
        }
    }
}
