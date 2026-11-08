import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DashboardGridRowSpanKey: LayoutValueKey {
    static let defaultValue = 1
}

struct DashboardEqualGrid: Layout {
    let columns: Int
    let spacing: CGFloat
    let cellHeight: CGFloat
    let reservedRows: Int
    var usesMixedRowSpans = false

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        layout(proposal: proposal, subviews: subviews).size
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let result = layout(proposal: ProposedViewSize(width: bounds.width, height: nil), subviews: subviews)
        for item in result.items {
            item.subview.place(
                at: CGPoint(x: bounds.minX + item.frame.minX, y: bounds.minY + item.frame.minY),
                anchor: .topLeading,
                proposal: ProposedViewSize(width: item.frame.width, height: item.frame.height)
            )
        }
    }

    private func layout(proposal: ProposedViewSize, subviews: Subviews) -> GridResult {
        let count = max(1, columns)
        let intrinsicCellWidth = subviews.map { $0.sizeThatFits(.unspecified).width }.max() ?? 0
        let intrinsicWidth =
            intrinsicCellWidth * CGFloat(count) + CGFloat(count - 1) * spacing
        let proposedWidth = proposal.width.flatMap { $0.isFinite && $0 > 0 ? $0 : nil }
        let width = proposedWidth ?? intrinsicWidth
        let cellWidth = max(0, (width - CGFloat(count - 1) * spacing) / CGFloat(count))
        if usesMixedRowSpans {
            return mixedSpanLayout(width: width, cellWidth: cellWidth, subviews: subviews)
        }

        var items: [GridItemPlacement] = []
        for rowStart in stride(from: 0, to: subviews.count, by: count) {
            let row = Array(subviews[rowStart..<min(rowStart + count, subviews.count)])
            let rowIndex = rowStart / count
            for (column, subview) in row.enumerated() {
                items.append(
                    GridItemPlacement(
                        subview: subview,
                        frame: CGRect(
                            x: CGFloat(column) * (cellWidth + spacing),
                            y: CGFloat(rowIndex) * (cellHeight + spacing),
                            width: cellWidth,
                            height: cellHeight
                        )
                    )
                )
            }
        }
        let occupiedRows = Int(ceil(Double(subviews.count) / Double(count)))
        let rows = max(occupiedRows, reservedRows)
        let height = CGFloat(rows) * cellHeight + CGFloat(max(0, rows - 1)) * spacing
        return GridResult(size: CGSize(width: width, height: height), items: items)
    }

    private func mixedSpanLayout(width: CGFloat, cellWidth: CGFloat, subviews: Subviews) -> GridResult {
        let count = max(1, columns)
        var occupied: Set<Int> = []
        var items: [GridItemPlacement] = []
        var lastPlacementStart = 0
        var occupiedRows = 0

        for subview in subviews {
            let span = max(1, min(3, subview[DashboardGridRowSpanKey.self]))
            var start = lastPlacementStart
            while (0..<span).contains(where: { occupied.contains(start + $0 * count) }) {
                start += 1
            }

            for row in 0..<span { occupied.insert(start + row * count) }
            lastPlacementStart = start
            let row = start / count
            let column = start % count
            occupiedRows = max(occupiedRows, row + span)
            items.append(
                GridItemPlacement(
                    subview: subview,
                    frame: CGRect(
                        x: CGFloat(column) * (cellWidth + spacing),
                        y: CGFloat(row) * (cellHeight + spacing),
                        width: cellWidth,
                        height: CGFloat(span) * cellHeight + CGFloat(span - 1) * spacing
                    )
                )
            )
        }

        let rows = max(occupiedRows, reservedRows)
        let height = CGFloat(rows) * cellHeight + CGFloat(max(0, rows - 1)) * spacing
        return GridResult(size: CGSize(width: width, height: height), items: items)
    }
}
