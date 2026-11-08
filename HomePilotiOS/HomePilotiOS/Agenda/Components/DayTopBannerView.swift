import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct DayTopBannerView: View {
    let overdueItems: [AgendaItem.Todo]
    let allDayItems:  [AgendaItem]
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    @State private var isExpanded = false

    private var combined: [DayTopEntry] {
        overdueItems.map { DayTopEntry(id: "o-\($0.id)", item: $0, kind: .overdue) } +
        allDayItems .map { DayTopEntry(id: "a-\($0.id)", item: $0, kind: .allDay)  }
    }
    private var isCollapsible: Bool { combined.count > 2 }
    private var visible: [DayTopEntry] { isCollapsible && !isExpanded ? Array(combined.prefix(2)) : combined }
    private var hasOverdue: Bool { !overdueItems.isEmpty }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            ForEach(visible) { entry in
                HStack(spacing: 6) {
                    if let todo = entry.todo {
                        Image(systemName: todo.isCompleted ? "checkmark.square.fill" : "square")
                            .font(.system(size: 14))
                            .foregroundStyle(entry.kind == .overdue ? Color.red : Color(hex: todo.colorHex))
                            .onTapGesture { if !todo.isCompleted { onCompleteTodo(todo) } }
                    } else {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(Color(hex: entry.colorHex))
                            .frame(width: 14, height: 14)
                    }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(entry.title)
                            .font(.subheadline)
                            .strikethrough(entry.isCompleted)
                            .foregroundStyle(entry.isCompleted ? .secondary : .primary)
                        if entry.kind == .overdue, let todo = entry.todo, !todo.isAllDay {
                            Text(String(format: "%02d:%02d", todo.dueHour, todo.dueMinute))
                                .font(.caption2)
                                .foregroundStyle(.red.opacity(0.8))
                        }
                    }
                    Spacer()
                    if entry.kind == .overdue {
                        Text("overdue")
                            .font(.caption2)
                            .foregroundStyle(.red.opacity(0.7))
                    }
                }
                .padding(.horizontal, 12)
            }
            if isCollapsible {
                Button(action: { isExpanded.toggle() }) {
                    Text(isExpanded ? "Show less" : "+ \(combined.count - 2) more")
                        .font(.caption)
                        .foregroundStyle(hasOverdue ? Color.red : Color.secondary)
                }
                .padding(.horizontal, 12)
                .padding(.top, 2)
            }
        }
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(hasOverdue
            ? Color(uiColor: .systemRed).opacity(0.08)
            : Color(uiColor: .secondarySystemBackground))
    }
}

#Preview("Empty day banner") {
    DayTopBannerView(overdueItems: [], allDayItems: [], onCompleteTodo: { _ in })
}
