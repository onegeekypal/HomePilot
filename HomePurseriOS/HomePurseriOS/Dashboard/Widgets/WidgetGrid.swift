import SwiftUI
import shared

/// The footprint a subview occupies in a `WidgetGrid`.
struct WidgetSizeKey: LayoutValueKey {
    static let defaultValue: WidgetSize = .small
}

extension View {
    func widgetSize(_ size: WidgetSize) -> some View {
        layoutValue(key: WidgetSizeKey.self, value: size)
    }
}

/// The one grid every dashboard page uses. Columns and packing come from the shared
/// `DashboardGridEngine`; rows grow with Dynamic Type so larger text never clips.
struct WidgetGrid<Content: View>: View {
    @ViewBuilder let content: Content
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        WidgetGridPlacement(rowScale: rowScale) { content }
    }

    /// Row height relative to the square grid unit.
    private var rowScale: CGFloat {
        switch dynamicTypeSize {
        case .xSmall, .small, .medium, .large: 1.0
        case .xLarge: 1.08
        case .xxLarge: 1.16
        case .xxxLarge: 1.24
        case .accessibility1: 1.45
        case .accessibility2: 1.65
        case .accessibility3: 1.85
        default: 2.1
        }
    }
}

/// Places widgets where the engine packs them. Columns keep the square unit; rows use
/// `unit × rowScale`, so shapes stay proportional at default text sizes.
struct WidgetGridPlacement: Layout {
    var rowScale: CGFloat = 1

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width.flatMap { $0.isFinite && $0 > 0 ? $0 : nil } ?? 370
        let layout = gridLayout(width: width, subviews: subviews)
        let rows = CGFloat(layout.rowCount)
        let height = rows == 0 ? 0 : rows * rowHeight(layout) + (rows - 1) * CGFloat(layout.gap)
        return CGSize(width: width, height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let layout = gridLayout(width: bounds.width, subviews: subviews)
        let gap = CGFloat(layout.gap)
        let row = rowHeight(layout)
        for placement in layout.placements {
            let index = Int(placement.index)
            guard subviews.indices.contains(index) else { continue }
            let rows = CGFloat(placement.rows)
            subviews[index].place(
                at: CGPoint(
                    x: bounds.minX + CGFloat(layout.xOf(placement: placement)),
                    y: bounds.minY + CGFloat(placement.row) * (row + gap)
                ),
                anchor: .topLeading,
                proposal: ProposedViewSize(
                    width: CGFloat(layout.widthOf(placement: placement)),
                    height: rows * row + (rows - 1) * gap
                )
            )
        }
    }

    private func rowHeight(_ layout: WidgetGridLayout) -> CGFloat {
        CGFloat(layout.unit) * rowScale
    }

    private func gridLayout(width: CGFloat, subviews: Subviews) -> WidgetGridLayout {
        DashboardGridEngine.shared.layout(
            sizes: subviews.map { $0[WidgetSizeKey.self] },
            availableWidth: Double(width)
        )
    }
}
