import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaListView — rolling chronological agenda list with paging
//
// Layout:
//   • LazyVStack with pinned day headers (big day number + weekday) inside a ScrollViewReader
//   • Each day's rows sit in a rounded surface card on the app background
//   • Rows: start/end time column, colour bar, title, todo checkbox; tap opens details
//   • Scrolls to today's section on first appear
//   • Sentinel views at top/bottom trigger loading more past/future data
//   • Overdue items are an orange-tinted card at the top of today
//   • Past days are dimmed
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaListView: View {
    let items: [AgendaItem]
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onSelectDay: (Int, Int, Int) -> Void
    var onSelectItem: (AgendaItem) -> Void = { _ in }
    /// Changes when the header's "Today" is tapped.
    var scrollToTodayToken = 0
    var onLoadMorePast:   (() -> Void)? = nil
    var onLoadMoreFuture: (() -> Void)? = nil
    var isLoadingMorePast:   Bool = false
    var isLoadingMoreFuture: Bool = false

    @State private var hasScrolledToToday = false
    /// Loading more starts only once the user scrolls, so the initial jump to today
    /// doesn't trip the edge sentinels.
    @State private var pagingEnabled = false
    // Per-edge latch: set true when a load is requested, reset when loading completes.
    // Prevents the sentinel from re-firing after a layout shift triggers onAppear again.
    @State private var pastLatchFired = false
    @State private var futureLatchFired = false
    @State private var overdueExpanded = false
    /// Briefly true while jumping to today: stops momentum so the jump isn't overridden.
    @State private var isJumping = false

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
        let year: Int, month: Int, day: Int
        let dateKey: Int
        let isPast: Bool
        let isToday: Bool
        let items: [AgendaItem]
    }

    private var sections: [Section] {
        let today = todayKey
        var grouped: [(key: Int, header: String, ymd: (Int, Int, Int), isPast: Bool, isToday: Bool, items: [AgendaItem])] = []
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
                grouped.append((key: dateKey, header: header, ymd: (y, m, d), isPast: isPast, isToday: isToday, items: [item]))
            }
        }

        // Ensure today section always exists (even if empty — to host overdue items)
        if seen[today] == nil && !overdueItems.isEmpty {
            let c = Calendar.current.dateComponents([.year, .month, .day], from: Date())
            let header = formattedDate(year: c.year ?? 0, month: c.month ?? 0, day: c.day ?? 0)
            grouped.append((key: today, header: header, ymd: (c.year ?? 0, c.month ?? 0, c.day ?? 0), isPast: false, isToday: true, items: []))
            grouped.sort { $0.key < $1.key }
        }

        return grouped.map {
            Section(id: $0.key, header: $0.header, year: $0.ymd.0, month: $0.ymd.1, day: $0.ymd.2, dateKey: $0.key,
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
                                    .padding(.vertical, Theme.Space.x12)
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
                            VStack(spacing: Theme.Space.x8) {
                                // Overdue sub-group inside today's section
                                if section.isToday && !overdueItems.isEmpty {
                                    overdueSubGroup
                                }
                                if !section.items.isEmpty {
                                    rowsCard(section.items, isPast: section.isPast)
                                }
                            }
                            .padding(.horizontal, Theme.Space.x16)
                            .padding(.top, Theme.Space.x8)
                            .padding(.bottom, Theme.Space.x24)
                        } header: {
                            AgendaListSectionHeader(
                                title: section.header,
                                year: section.year,
                                month: section.month,
                                day: section.day,
                                isPast: section.isPast,
                                isToday: section.isToday,
                                onTap: { onSelectDay(section.year, section.month, section.day) }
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
                                    .padding(.vertical, Theme.Space.x12)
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
            // `.task` runs once the list has laid out, so the jump lands without a delay.
            .task {
                guard !hasScrolledToToday else { return }
                hasScrolledToToday = true
                let target = sections.first(where: { $0.dateKey >= todayKey })?.dateKey ?? todayKey
                proxy.scrollTo(target, anchor: .top)
            }
            .onScrollPhaseChange { _, phase in
                if phase == .interacting { pagingEnabled = true }
            }
            .scrollDisabled(isJumping)
            .onChange(of: scrollToTodayToken) { _, _ in
                // Today, or the first day after it when today has nothing on it.
                guard let target = sections.first(where: { $0.dateKey >= todayKey })?.dateKey
                        ?? sections.last?.dateKey else { return }
                // A list still coasting from a flick ignores programmatic scrolls; disabling
                // scrolling for a moment stops the momentum, then the jump lands.
                isJumping = true
                // The next run loop turn, once `scrollDisabled` has stopped the coasting.
                Task { @MainActor in
                    withAnimation(.snappy(duration: 0.35)) {
                        proxy.scrollTo(target, anchor: .top)
                    } completion: {
                        isJumping = false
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

    // ── Day card ──────────────────────────────────────────────────────────────

    private func rowsCard(_ items: [AgendaItem], isPast: Bool) -> some View {
        VStack(spacing: 0) {
            ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                if index > 0 {
                    Rectangle().fill(AgendaDesign.gridLine).frame(height: 0.5).padding(.leading, 101)  // aligns with the title: 16 + 52 time + 12 + 9 dot + 12
                }
                AgendaListRow(item: item, isPast: isPast, onCompleteTodo: onCompleteTodo, onSelect: onSelectItem)
            }
        }
        .agendaCard()
    }

    // ── Overdue sub-group ─────────────────────────────────────────────────────

    @ViewBuilder private var overdueSubGroup: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: Theme.Space.x8) {
                Label("Overdue", systemImage: "exclamationmark.circle.fill")
                    .font(.hpLabel)
                    .foregroundStyle(AgendaDesign.overdue)
                Spacer()
                if overdueIsCollapsible {
                    Button(overdueExpanded ? "Show less" : "+\(overdueItems.count - 2) more") {
                        withAnimation(.snappy(duration: 0.2)) { overdueExpanded.toggle() }
                    }
                    .font(.hpCaption.weight(.semibold))
                    .buttonStyle(.borderless)
                }
            }
            .padding(.horizontal, Theme.Space.x16)
            .padding(.top, 10)
            .padding(.bottom, 2)

            ForEach(visibleOverdue, id: \.id) { todo in
                AgendaListRow(item: todo, isPast: false, tint: AgendaDesign.overdue, onCompleteTodo: onCompleteTodo, onSelect: onSelectItem)
            }
        }
        .background(AgendaDesign.overdue.opacity(0.10), in: RoundedRectangle(cornerRadius: Theme.Radius.lg, style: .continuous))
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

/// Pinned day header: big day number, then "Today"/weekday over month and year.
private struct AgendaListSectionHeader: View {
    let title: String
    let year: Int, month: Int, day: Int
    let isPast: Bool
    let isToday: Bool
    let onTap: () -> Void

    private var date: Date? {
        Calendar.current.date(from: DateComponents(year: year, month: month, day: day))
    }

    /// "Today" / "Tomorrow" / "Yesterday", otherwise the weekday name.
    private var dayLabel: String {
        if ["Today", "Tomorrow", "Yesterday"].contains(title) { return title }
        return date?.formatted(.dateTime.weekday(.wide)) ?? title
    }

    var body: some View {
        Button(action: onTap) {
            HStack(alignment: .center, spacing: 10) {
                Text("\(day)")
                    .font(.system(.title2, design: .rounded).weight(.bold).monospacedDigit())
                    .foregroundStyle(isToday ? Color.accentColor : Color.hpText)
                    .frame(minWidth: 34, alignment: .trailing)
                VStack(alignment: .leading, spacing: 0) {
                    Text(dayLabel)
                        .font(.hpLabel)
                        .foregroundStyle(isToday ? Color.accentColor : Color.hpText)
                    Text(date?.formatted(.dateTime.month(.wide).year()) ?? "")
                        .font(.hpCaption)
                        .foregroundStyle(Color.hpTextSecondary)
                }
                Spacer()
            }
            .padding(.horizontal, Theme.Space.x16)
            .padding(.vertical, Theme.Space.x8)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .opacity(isPast ? AgendaDesign.pastOpacity + 0.2 : 1)
        .background(.bar)
        .accessibilityLabel(title)
        .accessibilityHint("Opens this day")
        .accessibilityAddTraits(.isHeader)
    }
}

// ── List row ──────────────────────────────────────────────────────────────────

private struct AgendaListRow: View {
    let item: AgendaItem
    let isPast: Bool
    var tint: Color? = nil
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onSelect: (AgendaItem) -> Void

    private var color: Color { tint ?? item.agendaColor }

    /// Start over end for events, due time for todos, "All day" otherwise.
    private var times: (top: String, bottom: String?) {
        switch item {
        case let e as AgendaItem.Event:
            if e.isAllDay { return ("All day", nil) }
            return (AgendaDateFormat.time(Int(e.startHour), Int(e.startMinute)), AgendaDateFormat.time(Int(e.endHour), Int(e.endMinute)))
        case let t as AgendaItem.Todo:
            if t.isAllDay { return ("All day", nil) }
            return (AgendaDateFormat.time(Int(t.dueHour), Int(t.dueMinute)), nil)
        default:
            return ("", nil)
        }
    }

    var body: some View {
        HStack(spacing: Theme.Space.x12) {
            VStack(alignment: .trailing, spacing: 1) {
                Text(times.top)
                    .font(.hpCaption.weight(.semibold).monospacedDigit())
                    .foregroundStyle(Color.hpText)
                if let bottom = times.bottom {
                    Text(bottom)
                        .font(.hpCaption.monospacedDigit())
                        .foregroundStyle(Color.hpTextSecondary)
                }
            }
            .lineLimit(1)
            .frame(width: 52, alignment: .trailing)

            // A dot, not a bar: the calendar colour without a stripe down the row.
            Circle()
                .fill(color)
                .frame(width: 9, height: 9)
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                Text(item.title)
                    .font(.subheadline.weight(.medium))
                    .strikethrough(item.agendaIsCompleted)
                    .foregroundStyle(item.agendaIsCompleted ? Color.hpTextSecondary : Color.hpText)
                if !item.agendaNotes.isEmpty {
                    Text(item.agendaNotes)
                        .font(.hpCaption)
                        .foregroundStyle(Color.hpTextSecondary)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 0)

            if let todo = item.agendaTodo {
                AgendaTodoCheck(todo: todo, color: color, font: .title3, onComplete: onCompleteTodo)
            }
        }
        .padding(.horizontal, Theme.Space.x16)
        .padding(.vertical, 10)
        .frame(minHeight: 52)
        .opacity(isPast ? AgendaDesign.pastOpacity + 0.2 : 1)
        .contentShape(Rectangle())
        .onTapGesture { onSelect(item) }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(item.title), \(item.agendaTimeLabel)")
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(named: "Mark complete") {
            if let todo = item.agendaTodo, !todo.isCompleted { onCompleteTodo(todo) }
        }
    }
}
