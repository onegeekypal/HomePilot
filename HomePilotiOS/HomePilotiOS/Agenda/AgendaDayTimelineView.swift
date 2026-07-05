import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaDayTimelineView — scrollable hour-by-hour timeline for a single day
// ─────────────────────────────────────────────────────────────────────────────

// ── Column layout helpers ─────────────────────────────────────────────────────

private struct ItemColumnInfo {
    let columnIndex: Int
    let totalColumns: Int
    /// true  → Apple Calendar-style cascade (staggered start times)
    /// false → equal-width side-by-side columns (concurrent / similar start times)
    let useCascade: Bool
}

/// Minimum start-time spread (in minutes) before a cluster uses cascade layout
/// instead of side-by-side columns.
///
/// Cascade is only visually correct when event B's top edge clears event A's
/// title zone. With hourHeight = 64 pt and a title area of ~20 pt (4 pt padding
/// + ~16 pt for .caption text), the minimum safe stagger is:
///   ceil(titleAreaPt × 60 / hourHeight) = ceil(20 × 60 / 64) = 19 min
/// We round up to 20 for a comfortable margin.
private let concurrentThreshold = 20

/// Assigns column positions to timed items.
///
/// Algorithm:
///  1. Group items into overlap clusters (connected components).
///  2. Per cluster decide layout mode:
///     • "concurrent"  → all starts within concurrentThreshold → equal-width columns
///     • "staggered"   → starts spread out → Apple Calendar cascade
///  3. Greedy column assignment (same as before).
private func computeColumnLayouts(_ items: [TimedItemConfig]) -> [String: ItemColumnInfo] {
    struct Entry {
        let config: TimedItemConfig
        let startMin: Int
        let endMin: Int
    }

    let entries = items.map { config -> Entry in
        let s = config.startHour * 60 + config.startMinute
        let e = s + config.durationMinutes
        return Entry(config: config, startMin: s, endMin: e)
    }.sorted { $0.startMin < $1.startMin }

    // Build overlap clusters
    var clusters: [[Entry]] = []
    for entry in entries {
        if let idx = clusters.firstIndex(where: { cluster in cluster.contains { $0.endMin > entry.startMin } }) {
            clusters[idx].append(entry)
        } else {
            clusters.append([entry])
        }
    }

    var result: [String: ItemColumnInfo] = [:]
    for cluster in clusters {
        // Step 1: greedy column assignment (depth-first, earliest start).
        var columnEnds: [Int] = []
        var assignments: [String: Int] = [:]
        for entry in cluster.sorted(by: { $0.startMin < $1.startMin }) {
            let col: Int
            if let free = columnEnds.firstIndex(where: { $0 <= entry.startMin }) {
                columnEnds[free] = entry.endMin
                col = free
            } else {
                columnEnds.append(entry.endMin)
                col = columnEnds.count - 1
            }
            assignments[entry.config.id] = col
        }
        let total = columnEnds.count

        // Step 2: decide cascade vs side-by-side.
        // Cascade is only visually correct when event B (depth d) starts late
        // enough that its top edge clears event A's (depth d-1) title zone.
        // Check every pair that will be adjacent in the cascade stack.
        var useCascade = true
        if total > 1 {
            // Build a map: depth → starts of events assigned to that column.
            var startsByCol: [Int: [Int]] = [:]
            for entry in cluster {
                let col = assignments[entry.config.id] ?? 0
                startsByCol[col, default: []].append(entry.startMin)
            }
            // For each adjacent pair (col d, col d+1), check whether any event
            // at col d+1 starts within concurrentThreshold of any event at col d
            // that it overlaps with (i.e. the col-d event hasn't ended yet).
            outer: for d in 0 ..< total - 1 {
                let startsD   = startsByCol[d]   ?? []
                let startsD1  = startsByCol[d+1] ?? []
                for s1 in startsD1 {
                    for s0 in startsD {
                        if (s1 - s0) < concurrentThreshold {
                            useCascade = false
                            break outer
                        }
                    }
                }
            }
        }

        for (id, col) in assignments {
            result[id] = ItemColumnInfo(columnIndex: col, totalColumns: total, useCascade: useCascade)
        }
    }
    return result
}

// ─────────────────────────────────────────────────────────────────────────────

struct AgendaDayTimelineView: View {
    let agendaItems: [AgendaItem]
    let selectedYear: Int32
    let selectedMonth: Int32
    let selectedDay: Int32
    /// Called when the user taps the checkbox on a to-do item. Ignored for completed items.
    var onCompleteTodo: (AgendaItem.Todo) -> Void = { _ in }
    /// When false the all-day banner is suppressed (caller handles it via DayTopBannerView).
    var showAllDayBanner: Bool = true

    private let hourHeight: CGFloat = 64
    private let timeColumnWidth: CGFloat = 52
    private let columnGap: CGFloat = 4

    // Apple Calendar-style cascade constants.
    // Each overlapping event is nudged right by cascadeStep.
    // Beyond maxCascadeLevels events in a cluster the cards start sharing width
    // so every event remains fully visible.
    private let cascadeStep: CGFloat = 10
    private let maxCascadeLevels: Int = 3

    // Refreshed every minute to keep the past-tint boundary accurate.
    @State private var currentTime = Date()

    // ── Past-tint helpers ─────────────────────────────────────────────────────

    private enum DayKind { case past, today, future }

    private var dayKind: DayKind {
        let cal = Calendar.current
        let today = cal.dateComponents([.year, .month, .day], from: currentTime)
        let selKey = Int(selectedYear) * 10000 + Int(selectedMonth) * 100 + Int(selectedDay)
        let todKey = (today.year ?? 0) * 10000 + (today.month ?? 0) * 100 + (today.day ?? 0)
        if selKey < todKey { return .past }
        if selKey == todKey { return .today }
        return .future
    }

    private var nowOffset: CGFloat {
        let c = Calendar.current.dateComponents([.hour, .minute], from: currentTime)
        return CGFloat((c.hour ?? 0) * 60 + (c.minute ?? 0)) * hourHeight / 60
    }

    private var allDayItems: [AgendaItem] {
        agendaItems.filter { item in
            switch item {
            case let e as AgendaItem.Event: return e.isAllDay
            case let t as AgendaItem.Todo:  return t.isAllDay
            default: return false
            }
        }
    }

    private var timedConfigs: [TimedItemConfig] {
        agendaItems
            .filter { item in
                if let event = item as? AgendaItem.Event { return !event.isAllDay }
                if let todo = item as? AgendaItem.Todo { return !todo.isAllDay }
                return false
            }
            .map { TimedItemConfig(from: $0, hourHeight: hourHeight) }
    }

    // ── Cascade layout helper ──────────────────────────────────────────────────

    private struct CascadePosition { let offsetX: CGFloat; let width: CGFloat }

    /// Returns the x-offset (relative to the card area's left edge) and card width
    /// for an event at `depth` within a cluster of `total` overlapping events.
    ///
    /// Strategy:
    ///  • The first `maxCascadeLevels` events each shift right by `cascadeStep`,
    ///    all sharing the same (near full) width.
    ///  • If the cluster has more than `maxCascadeLevels` events, the excess events
    ///    split the remaining width equally so every event stays fully visible.
    ///  • When `useCascade` is false (concurrent events) every event gets an equal
    ///    side-by-side column slice instead.
    private func cascadePosition(depth: Int, total: Int, availableWidth: CGFloat, useCascade: Bool) -> CascadePosition {
        guard useCascade else {
            // Side-by-side: equal slices, no overlap.
            let colW = (availableWidth - columnGap) / CGFloat(total)
            return CascadePosition(offsetX: CGFloat(depth) * colW, width: colW - 2)
        }

        let levels     = min(total - 1, maxCascadeLevels)
        let totalShift = CGFloat(levels) * cascadeStep
        let sharedW    = availableWidth - totalShift - columnGap

        if total <= maxCascadeLevels + 1 {
            // Simple case: all events fit within the cascade cap.
            return CascadePosition(offsetX: CGFloat(depth) * cascadeStep, width: sharedW)
        }
        // Overflow case: first maxCascadeLevels events cascade normally;
        // the rest split the same shared area side-by-side.
        let extraCount = total - maxCascadeLevels
        let splitW     = sharedW / CGFloat(extraCount)
        if depth < maxCascadeLevels {
            return CascadePosition(offsetX: CGFloat(depth) * cascadeStep, width: sharedW)
        } else {
            let extraIndex = depth - maxCascadeLevels
            return CascadePosition(offsetX: totalShift + CGFloat(extraIndex) * splitW, width: splitW)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            // ── All-day banner ─────────────────────────────────────────────
            if showAllDayBanner && !allDayItems.isEmpty {
                AllDayBannerView(items: allDayItems, onCompleteTodo: onCompleteTodo)
                Divider()
            }

            // ── Scrollable hourly grid ─────────────────────────────────────
            GeometryReader { geo in
                let columnLayouts = computeColumnLayouts(timedConfigs)
                let cardAreaWidth = geo.size.width - timeColumnWidth - 4 - 8  // margins

                ScrollViewReader { proxy in
                    ScrollView {
                        ZStack(alignment: .topLeading) {
                            // ── Past-time gray tint ────────────────────────────
                            // Past day: tint the entire column.
                            // Today: tint only hours before now.
                            // Future day: no tint.
                            let tintHeight: CGFloat = {
                                switch dayKind {
                                case .past:   return CGFloat(25) * hourHeight
                                case .today:  return nowOffset
                                case .future: return 0
                                }
                            }()
                            if tintHeight > 0 {
                                Rectangle()
                                    .fill(Color.primary.opacity(0.04))
                                    .frame(maxWidth: .infinity)
                                    .frame(height: tintHeight)
                                    .frame(maxHeight: .infinity, alignment: .top)
                                    .padding(.leading, timeColumnWidth)
                                    .allowsHitTesting(false)
                            }

                            // Hour grid lines
                            VStack(spacing: 0) {
                                ForEach(0..<24, id: \.self) { hour in
                                    HourRowView(hour: hour, hourHeight: hourHeight, timeColumnWidth: timeColumnWidth)
                                        .id(hour)
                                }
                                Spacer().frame(height: hourHeight)
                            }

                            // Timed items — cascade for staggered events, side-by-side for concurrent.
                            ForEach(timedConfigs, id: \.id) { config in
                                let layout = columnLayouts[config.id] ?? ItemColumnInfo(columnIndex: 0, totalColumns: 1, useCascade: false)
                                let pos = cascadePosition(depth: layout.columnIndex, total: layout.totalColumns, availableWidth: cardAreaWidth, useCascade: layout.useCascade)

                                TimedItemCardView(
                                    config: config,
                                    xOffset: timeColumnWidth + 4 + pos.offsetX,
                                    width: pos.width,
                                    onCompleteTodo: onCompleteTodo
                                )
                                .zIndex(layout.useCascade ? Double(layout.columnIndex) : 0)
                            }
                        }
                        .frame(minHeight: 25 * hourHeight)
                    }
                    .onAppear {
                        let currentHour = Calendar.current.component(.hour, from: Date())
                        proxy.scrollTo(max(0, currentHour - 1), anchor: .top)
                    }
                    .onChange(of: selectedDay) { _, _ in
                        proxy.scrollTo(8, anchor: .top)
                    }
                }
            }
        }
        .onReceive(Timer.publish(every: 60, on: .main, in: .common).autoconnect()) { date in
            currentTime = date
        }
    }
}

// ── All-day banner ─────────────────────────────────────────────────────────────

private struct AllDayBannerView: View {
    let items: [AgendaItem]
    var onCompleteTodo: (AgendaItem.Todo) -> Void = { _ in }

    @State private var isExpanded = false

    private var isCollapsible: Bool { items.count > 2 }
    private var visible: [AgendaItem] { isCollapsible && !isExpanded ? Array(items.prefix(2)) : items }

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("All day")
                .font(.caption2)
                .foregroundStyle(.secondary)
                .padding(.horizontal, 12)

            ForEach(visible, id: \.id) { item in
                let todo = item as? AgendaItem.Todo
                let event = item as? AgendaItem.Event
                let colorHex = todo?.colorHex ?? event?.colorHex ?? "#4A90D9"
                HStack(spacing: 6) {
                    if let todo {
                        Image(systemName: todo.isCompleted ? "checkmark.square.fill" : "square")
                            .font(.system(size: 14))
                            .foregroundStyle(Color(hex: todo.colorHex))
                            .onTapGesture {
                                if !todo.isCompleted { onCompleteTodo(todo) }
                            }
                    } else {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(Color(hex: colorHex))
                            .frame(width: 14, height: 14)
                    }
                    Text(todo?.title ?? event?.title ?? "")
                        .font(.subheadline)
                        .strikethrough(todo?.isCompleted == true)
                        .foregroundStyle(todo?.isCompleted == true ? .secondary : .primary)
                    Spacer()
                }
                .padding(.horizontal, 12)
            }
            if isCollapsible {
                Button(action: { isExpanded.toggle() }) {
                    Text(isExpanded ? "Show less" : "+ \(items.count - 2) more")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .padding(.horizontal, 12)
                .padding(.top, 2)
            }
        }
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(uiColor: .secondarySystemBackground))
    }
}

// ── Hour row (grid line + label) ───────────────────────────────────────────────

private struct HourRowView: View {
    let hour: Int
    let hourHeight: CGFloat
    let timeColumnWidth: CGFloat

    var body: some View {
        HStack(alignment: .top, spacing: 0) {
            Text(String(format: "%02d:00", hour))
                .font(.caption2)
                .foregroundStyle(.secondary)
                .frame(width: timeColumnWidth, alignment: .trailing)
                .padding(.trailing, 8)
                .offset(y: -7)

            Rectangle()
                .fill(Color(uiColor: .separator).opacity(0.4))
                .frame(maxWidth: .infinity)
                .frame(height: 0.5)
        }
        .frame(height: hourHeight, alignment: .top)
    }
}

// ── Timed item config ─────────────────────────────────────────────────────────

private struct TimedItemConfig {
    let id: String
    let title: String
    let description: String
    let startHour: Int
    let startMinute: Int
    let durationMinutes: Int
    let colorHex: String
    let isEvent: Bool
    let isCompleted: Bool
    let hourHeight: CGFloat
    /// The original todo, kept so the completion callback can pass it back. Nil for events.
    let sourceTodo: AgendaItem.Todo?

    var topOffset: CGFloat {
        CGFloat(startHour) * hourHeight + CGFloat(startMinute) * hourHeight / 60.0
    }

    var cardHeight: CGFloat {
        max(32, CGFloat(durationMinutes) * hourHeight / 60.0)
    }

    init(from item: AgendaItem, hourHeight: CGFloat) {
        self.hourHeight = hourHeight
        switch item {
        case let e as AgendaItem.Event:
            id = e.id
            title = e.title
            description = e.description
            startHour = Int(e.startHour)
            startMinute = Int(e.startMinute)
            let dur = (Int(e.endHour) - Int(e.startHour)) * 60 + (Int(e.endMinute) - Int(e.startMinute))
            durationMinutes = max(30, dur)
            colorHex = e.colorHex
            isEvent = true
            isCompleted = false
            sourceTodo = nil
        case let t as AgendaItem.Todo:
            id = t.id
            title = t.title
            description = t.description
            startHour = Int(t.dueHour)
            startMinute = Int(t.dueMinute)
            durationMinutes = 30
            colorHex = t.colorHex
            isEvent = false
            isCompleted = t.isCompleted
            sourceTodo = t
        default:
            id = UUID().uuidString
            title = ""
            description = ""
            startHour = 0
            startMinute = 0
            durationMinutes = 30
            colorHex = "#4A90D9"
            isEvent = true
            isCompleted = false
            sourceTodo = nil
        }
    }
}

// ── Timed item card view ───────────────────────────────────────────────────────

private struct TimedItemCardView: View {
    let config: TimedItemConfig
    let xOffset: CGFloat
    let width: CGFloat
    var onCompleteTodo: (AgendaItem.Todo) -> Void = { _ in }

    var body: some View {
        HStack(alignment: .top, spacing: 6) {
            // Left accent border
            Rectangle()
                .fill(Color(hex: config.colorHex))
                .frame(width: 3)

            // Content — pinned to the top of the card
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 4) {
                    if !config.isEvent {
                        Image(systemName: config.isCompleted ? "checkmark.square.fill" : "square")
                            .font(.system(size: 12))
                            .foregroundStyle(Color(hex: config.colorHex))
                            .onTapGesture {
                                if !config.isCompleted, let todo = config.sourceTodo {
                                    onCompleteTodo(todo)
                                }
                            }
                    }
                    Text(config.title)
                        .font(.caption)
                        .fontWeight(.semibold)
                        .strikethrough(config.isCompleted)
                        .foregroundStyle(config.isCompleted ? .secondary : .primary)
                        .lineLimit(2)
                }

                if !config.description.isEmpty && config.cardHeight >= 50 {
                    Text(config.description)
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }
            .padding(.top, 4)
            .padding(.bottom, 4)
            .padding(.trailing, 4)

            Spacer(minLength: 0)
        }
        .frame(width: width, height: config.cardHeight, alignment: .top)
        // Opaque background: system card color + subtle tint so cascaded cards
        // fully occlude the one beneath and titles never bleed through.
        .background(
            ZStack {
                Color(uiColor: .systemBackground)
                Color(hex: config.colorHex).opacity(0.12)
            }
        )
        .clipShape(RoundedRectangle(cornerRadius: 6))
        .offset(x: xOffset, y: config.topOffset)
    }
}

// ── Color(hex:) extension ─────────────────────────────────────────────────────

extension Color {
    init(hex: String) {
        let cleaned = hex.trimmingCharacters(in: .init(charactersIn: "#"))
        let value = UInt64(cleaned, radix: 16) ?? 0x4A90D9
        let r = Double((value >> 16) & 0xFF) / 255
        let g = Double((value >> 8)  & 0xFF) / 255
        let b = Double( value        & 0xFF) / 255
        self.init(red: r, green: g, blue: b)
    }
}
