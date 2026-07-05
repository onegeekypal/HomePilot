import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaListView — rolling chronological agenda list with paging
//
// Layout:
//   • LazyVStack with pinned section headers inside a ScrollViewReader
//   • Scrolls to today's section on first appear
//   • Sentinel views at top/bottom trigger loading more past/future data
//   • Overdue items are shown inline at the top of today's section
//   • Today's section header is highlighted with accent colour
//   • Past section headers use secondary + italic; future use primary
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaListView: View {
    let items: [AgendaItem]
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onSelectDay: (Int, Int, Int) -> Void
    var onLoadMorePast:   (() -> Void)? = nil
    var onLoadMoreFuture: (() -> Void)? = nil
    var isLoadingMorePast:   Bool = false
    var isLoadingMoreFuture: Bool = false

    @State private var hasScrolledToToday = false
    @State private var pagingEnabled = false   // activated after initial scroll settles
    // Per-edge latch: set true when a load is requested, reset when loading completes.
    // Prevents the sentinel from re-firing after a layout shift triggers onAppear again.
    @State private var pastLatchFired = false
    @State private var futureLatchFired = false
    @State private var overdueExpanded = false

    // ── Date helpers ──────────────────────────────────────────────────────────

    private var todayKey: Int {
        let c = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        return (c.year ?? 0) * 10000 + (c.month ?? 0) * 100 + (c.day ?? 0)
    }

    // Overdue: incomplete todos whose isOverdue flag is set.
    // Used only inside today's section.
    private var overdueItems: [AgendaItem.Todo] {
        items.compactMap { $0 as? AgendaItem.Todo }
             .filter { $0.isOverdue && !$0.isCompleted }
    }

    private var overdueIsCollapsible: Bool { overdueItems.count > 2 }
    private var visibleOverdue: [AgendaItem.Todo] {
        overdueIsCollapsible && !overdueExpanded ? Array(overdueItems.prefix(2)) : overdueItems
    }

    // ── Section builder ───────────────────────────────────────────────────────

    private struct Section: Identifiable {
        let id: Int          // dateKey
        let header: String
        let dateKey: Int
        let isPast: Bool
        let isToday: Bool
        let items: [AgendaItem]
    }

    private var sections: [Section] {
        let today = todayKey
        var grouped: [(key: Int, header: String, isPast: Bool, isToday: Bool, items: [AgendaItem])] = []
        var seen: [Int: Int] = [:]

        for item in items {
            let (y, m, d): (Int, Int, Int)
            switch item {
            case let e as AgendaItem.Event:
                (y, m, d) = (Int(e.year), Int(e.month), Int(e.day))
            case let t as AgendaItem.Todo:
                (y, m, d) = (Int(t.year), Int(t.month), Int(t.day))
            default: continue
            }
            let dateKey = y * 10000 + m * 100 + d

            // Skip overdue items — they will be embedded in today's section.
            if let todo = item as? AgendaItem.Todo, todo.isOverdue && !todo.isCompleted {
                // Still include a today section if the only date that exists is today.
                // The item itself is suppressed from section rows.
                continue
            }

            let header = formattedDate(year: y, month: m, day: d)
            let isPast = dateKey < today
            let isToday = dateKey == today

            if let idx = seen[dateKey] {
                grouped[idx].items.append(item)
            } else {
                seen[dateKey] = grouped.count
                grouped.append((key: dateKey, header: header, isPast: isPast, isToday: isToday, items: [item]))
            }
        }

        // Ensure today section always exists (even if empty — to host overdue items)
        if seen[today] == nil && !overdueItems.isEmpty {
            let c = Calendar.current.dateComponents([.year, .month, .day], from: Date())
            let header = formattedDate(year: c.year ?? 0, month: c.month ?? 0, day: c.day ?? 0)
            grouped.append((key: today, header: header, isPast: false, isToday: true, items: []))
            grouped.sort { $0.key < $1.key }
        }

        return grouped.map {
            Section(id: $0.key, header: $0.header, dateKey: $0.key,
                    isPast: $0.isPast, isToday: $0.isToday, items: $0.items)
        }
    }

    // ── Body ──────────────────────────────────────────────────────────────────

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0, pinnedViews: .sectionHeaders) {
                    // ── Load-more-past trigger ─────────────────────────────────
                    Group {
                        if isLoadingMorePast {
                            HStack {
                                Spacer()
                                ProgressView()
                                    .padding(.vertical, 12)
                                Spacer()
                            }
                        } else {
                            Color.clear
                                .frame(height: 1)
                                .onAppear {
                                    guard pagingEnabled, !pastLatchFired else { return }
                                    pastLatchFired = true
                                    onLoadMorePast?()
                                }
                        }
                    }

                    // ── Chronological sections ─────────────────────────────────
                    ForEach(sections) { section in
                        SwiftUI.Section {
                            // Overdue sub-group inside today's section
                            if section.isToday && !overdueItems.isEmpty {
                                overdueSubGroup
                            }

                            ForEach(section.items, id: \.id) { item in
                                AgendaListRow(
                                    item: item,
                                    isPast: section.isPast,
                                    onCompleteTodo: onCompleteTodo
                                )
                                .padding(.horizontal, 16)
                                .padding(.vertical, 6)

                                Divider()
                                    .padding(.leading, 36)
                            }

                            // Empty today section (only overdue)
                            if section.isToday && section.items.isEmpty && !overdueItems.isEmpty {
                                Color.clear.frame(height: 4)
                            }
                        } header: {
                            AgendaListSectionHeader(
                                title: section.header,
                                isPast: section.isPast,
                                isToday: section.isToday
                            )
                            .id(section.dateKey)
                        }
                    }

                    // ── Load-more-future trigger ───────────────────────────────
                    Group {
                        if isLoadingMoreFuture {
                            HStack {
                                Spacer()
                                ProgressView()
                                    .padding(.vertical, 12)
                                Spacer()
                            }
                        } else {
                            Color.clear
                                .frame(height: 1)
                                .onAppear {
                                    guard pagingEnabled, !futureLatchFired else { return }
                                    futureLatchFired = true
                                    onLoadMoreFuture?()
                                }
                        }
                    }
                }
            }
            .onAppear {
                guard !hasScrolledToToday else { return }
                hasScrolledToToday = true
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.05) {
                    proxy.scrollTo(todayKey, anchor: .top)
                    // Enable paging only after the initial scroll has settled
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
                        pagingEnabled = true
                    }
                }
            }
            // Reset latch once loading finishes so the next scroll-to-edge can trigger again
            .onChange(of: isLoadingMorePast) { _, loading in
                if !loading { pastLatchFired = false }
            }
            .onChange(of: isLoadingMoreFuture) { _, loading in
                if !loading { futureLatchFired = false }
            }
        }
    }

    // ── Overdue sub-group ─────────────────────────────────────────────────────

    @ViewBuilder private var overdueSubGroup: some View {
        VStack(alignment: .leading, spacing: 0) {
            // Sub-header
            HStack(spacing: 6) {
                Image(systemName: "exclamationmark.circle.fill")
                    .font(.system(size: 11))
                    .foregroundStyle(.red)
                Text("Overdue")
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(.red)
                Spacer()
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 4)

            ForEach(visibleOverdue, id: \.id) { todo in
                AgendaListRow(item: todo, isPast: true, onCompleteTodo: onCompleteTodo)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 6)
                Divider().padding(.leading, 36)
            }

            if overdueIsCollapsible {
                Button(action: { overdueExpanded.toggle() }) {
                    Text(overdueExpanded ? "Show less" : "+ \(overdueItems.count - 2) more")
                        .font(.caption)
                        .foregroundStyle(.red)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 6)
            }
        }
        .background(Color(uiColor: .systemRed).opacity(0.05))
    }

    // ── Date formatting ───────────────────────────────────────────────────────

    private func formattedDate(year: Int, month: Int, day: Int) -> String {
        let cal = Calendar(identifier: .gregorian)
        guard let date = cal.date(from: DateComponents(year: year, month: month, day: day)) else {
            return "\(day)/\(month)/\(year)"
        }
        let formatter = DateFormatter()
        formatter.dateFormat = "EEEE, d MMM yyyy"
        let today = cal.startOfDay(for: Date())
        let target = cal.startOfDay(for: date)
        let diff = cal.dateComponents([.day], from: today, to: target).day ?? 0

        switch diff {
        case 0:  return "Today"
        case 1:  return "Tomorrow"
        case -1: return "Yesterday"
        default: return formatter.string(from: date)
        }
    }
}

// ── Section header ────────────────────────────────────────────────────────────

private struct AgendaListSectionHeader: View {
    let title: String
    let isPast: Bool
    let isToday: Bool

    var body: some View {
        HStack {
            Text(title)
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(
                    isToday ? Color.accentColor
                    : isPast ? .secondary
                    :           .primary
                )
                .italic(isPast && !isToday)
            Spacer()
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 6)
        .background(
            isToday
                ? Color.accentColor.opacity(0.08)
                : Color(uiColor: .systemBackground).opacity(0.95)
        )
    }
}

// ── List row ──────────────────────────────────────────────────────────────────

private struct AgendaListRow: View {
    let item: AgendaItem
    let isPast: Bool
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    private var accentColor: Color {
        switch item {
        case let e as AgendaItem.Event: return Color(hex: e.colorHex)
        case let t as AgendaItem.Todo:  return Color(hex: t.colorHex)
        default: return .accentColor
        }
    }

    private var title: String {
        switch item {
        case let e as AgendaItem.Event: return e.title
        case let t as AgendaItem.Todo:  return t.title
        default: return ""
        }
    }

    private var timeLabel: String? {
        switch item {
        case let e as AgendaItem.Event:
            if e.isAllDay { return "All day" }
            return String(format: "%02d:%02d – %02d:%02d", e.startHour, e.startMinute, e.endHour, e.endMinute)
        case let t as AgendaItem.Todo:
            if t.isAllDay { return "All day" }
            return String(format: "%02d:%02d", t.dueHour, t.dueMinute)
        default: return nil
        }
    }

    private var isTodo: Bool { item is AgendaItem.Todo }
    private var isCompleted: Bool { (item as? AgendaItem.Todo)?.isCompleted == true }

    var body: some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 3)
                .fill(accentColor.opacity(isPast ? 0.5 : 1.0))
                .frame(width: 4, height: 40)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline)
                    .fontWeight(.medium)
                    .strikethrough(isCompleted)
                    .foregroundStyle(
                        isCompleted ? .secondary
                        : isPast    ? .secondary
                        :              .primary
                    )
                    .italic(isPast && !isCompleted)

                if let t = timeLabel {
                    Text(t)
                        .font(.caption)
                        .foregroundStyle(.tertiary)
                }
            }

            Spacer()

            if isTodo, let todo = item as? AgendaItem.Todo {
                Button {
                    if !todo.isCompleted { onCompleteTodo(todo) }
                } label: {
                    Image(systemName: todo.isCompleted ? "checkmark.circle.fill" : "circle")
                        .font(.system(size: 20))
                        .foregroundStyle(todo.isCompleted ? accentColor : .secondary)
                }
                .buttonStyle(.plain)
            }
        }
    }
}
