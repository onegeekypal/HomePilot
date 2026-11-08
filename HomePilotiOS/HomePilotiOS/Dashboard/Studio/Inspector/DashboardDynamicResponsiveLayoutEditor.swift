import SwiftUI
import shared

struct DashboardDynamicResponsiveLayoutEditor: View {
    let title: String
    let layout: DashboardResponsiveLayout
    var followBlockDefaults: (() -> Void)? = nil
    let arrangement: (DashboardWindowClass, DashboardDynamicLayout) -> Void
    let columns: (DashboardWindowClass, Int32) -> Void
    let follow: (DashboardWindowClass) -> Void
    let followArrangement: (DashboardWindowClass) -> Void
    let followColumns: (DashboardWindowClass) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
            Text(title).font(.subheadline.weight(.medium))
            row(for: .narrow)
            row(for: .regular)
            row(for: .wide)
            Text("Screen size follows available window width, including rotation and split view.")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .contain)
    }

    private func row(for windowClass: DashboardWindowClass) -> some View {
        let current = layout.resolved(windowClass: windowClass)
        let source = windowClass == .regular ? "Phone" : "Small Tablet"
        return Menu {
            if let followBlockDefaults {
                Button("Follow block defaults", action: followBlockDefaults)
                Divider()
            }
            if windowClass != .narrow {
                Button("Follow \(source)") { follow(windowClass) }
                Divider()
            }
            Menu("Arrangement") {
                if windowClass != .narrow { Button("Follow \(source) arrangement") { followArrangement(windowClass) } }
                Button("Grid") { arrangement(windowClass, .grid) }
                Button("Horizontal Scroll") { arrangement(windowClass, .horizontalscroll) }
                Button("List") { arrangement(windowClass, .list) }
            }
            if current.flow != .stack {
                Menu("Columns") {
                    if windowClass != .narrow { Button("Follow \(source) columns") { followColumns(windowClass) } }
                    ForEach(1...maxColumns(for: windowClass), id: \.self) { count in
                        Button("\(count) per row") { columns(windowClass, Int32(count)) }
                    }
                }
            }
        } label: {
            LabeledContent(windowClass.displayName, value: description(for: current))
                .frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(Rectangle())
        }
        .accessibilityLabel("\(title), \(windowClass.displayName)")
        .accessibilityValue(description(for: current))
    }

    private func description(for breakpoint: DashboardBreakpointLayout) -> String {
        switch breakpoint.flow {
        case .wrap: "Grid • \(breakpoint.itemsAcross) per row"
        case .horizontalscroll: "Horizontal Scroll • \(breakpoint.itemsAcross) visible"
        default: "List"
        }
    }

    private func maxColumns(for windowClass: DashboardWindowClass) -> Int {
        switch windowClass {
        case .narrow: 2
        case .regular: 4
        default: 6
        }
    }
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
