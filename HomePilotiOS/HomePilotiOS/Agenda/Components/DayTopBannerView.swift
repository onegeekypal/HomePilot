import SwiftUI
import shared

/// Overdue todos and all-day items above the Day timeline, as tinted bars in an adaptive grid.
struct DayTopBannerView: View {
    let overdueItems: [AgendaItem.Todo]
    let allDayItems:  [AgendaItem]
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    var onSelectItem: (AgendaItem) -> Void = { _ in }

    @State private var isExpanded = false

    private let collapsedCount = 4

    private var combined: [DayTopEntry] {
        overdueItems.map { DayTopEntry(id: "o-\($0.id)", item: $0, kind: .overdue) } +
        allDayItems .map { DayTopEntry(id: "a-\($0.id)", item: $0, kind: .allDay)  }
    }
    private var isCollapsible: Bool { combined.count > collapsedCount }
    private var visible: [DayTopEntry] {
        isCollapsible && !isExpanded ? Array(combined.prefix(collapsedCount)) : combined
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 6) {
                if !overdueItems.isEmpty {
                    Label("\(overdueItems.count) overdue", systemImage: "exclamationmark.circle.fill")
                        .foregroundStyle(AgendaDesign.overdue)
                }
                if !allDayItems.isEmpty {
                    Text("All day").foregroundStyle(.secondary)
                }
                Spacer()
                if isCollapsible {
                    Button(isExpanded ? "Show less" : "+\(combined.count - collapsedCount) more") {
                        withAnimation(.snappy(duration: 0.2)) { isExpanded.toggle() }
                    }
                    .buttonStyle(.borderless)
                }
            }
            .font(.caption.weight(.semibold))

            LazyVGrid(columns: [GridItem(.adaptive(minimum: 180), spacing: 6, alignment: .leading)], spacing: 6) {
                ForEach(visible) { entry in
                    AgendaAllDayChip(
                        item: entry.item,
                        hueHex: entry.kind == .overdue ? AgendaDesign.overdueHex : nil,
                        font: .subheadline,
                        onCompleteTodo: onCompleteTodo,
                        onSelect: onSelectItem
                    )
                }
            }
        }
        .padding(.horizontal, DashboardDesign.spaceM)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

#Preview("Empty day banner") {
    DayTopBannerView(overdueItems: [], allDayItems: [], onCompleteTodo: { _ in })
}
