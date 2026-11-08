import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaWeekView — 7-column timeline window used by the fluid week canvas
//
// Layout:
//   • Fixed left column (50 pt) shows hour labels (00:00 … 23:00)
//   • 7 equal-width day columns to the right
//   • Each column header shows the weekday abbreviation + day number chip;
//     today gets a filled accent circle, the selected-anchor day gets a
//     softly tinted chip.
//   • An all-day row sits between the headers and the time grid; it shows
//     all-day to-do items per column, collapsed to 1 row by default.
//   • Past hours (before now on today; all hours on past days) are covered
//     by a subtle gray tint drawn behind the grid lines.
//   • A red horizontal "now" line is drawn across all day columns.
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaWeekView: View {
    /// All items for the current week window (from agendaListItems).
    let items: [AgendaItem]
    /// The first visible day in the seven-day timeline window.
    let weekStart: LocalDate_
    /// The currently selected date (used to highlight the anchor column).
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    var highlightsSelectedDay = true
    /// Horizontal offset supplied by the parent swipe canvas. Positive reveals earlier days.
    var dragOffset: CGFloat = 0
    /// Called when the user taps a day header to jump to single-day mode.
    let onSelectDay: (Int, Int, Int) -> Void
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    @Binding var isPinching: Bool

    @State private var hourHeight: CGFloat = 64
    private let minimumHourHeight: CGFloat = 32
    private let maximumHourHeight: CGFloat = 128
    static let timeColWidth: CGFloat = 50
    private let bufferDays = 14
    // Apple Calendar-style cascade constants for the week view.
    // Smaller step than day view because each day column is only ~1/7 of screen width.
    private let weekCascadeStep: CGFloat = 6
    private let weekMaxCascadeLevels: Int = 3
    // Cascade is safe only when event B's top clears event A's title zone.
    // With hourHeight = 60 pt and title area ~14 pt (2 pt padding + ~12 pt for 10-pt font):
    //   ceil(14 × 60 / 60) = 14 min → round up to 15 for a comfortable margin.
    private let concurrentThreshold = 15

    // Current time for past-tint calculation; refreshed every minute.
    @State private var currentTime = Date()
    @State private var scrollPosition = ScrollPosition()
    @State private var scrollOffset: CGFloat = 0
    @State private var scrollViewportHeight: CGFloat = 0
    @GestureState private var isPinchGestureActive = false
    @State private var pinchStartHourHeight: CGFloat?
    @State private var pinchStartScrollOffset: CGFloat = 0
    @State private var pinchAnchorY: CGFloat = 0

    // ── Item grouping helpers ─────────────────────────────────────────────────

    private func timedItemsForDay(_ slot: WeekDaySlot) -> [AgendaItem] {
        items.filter { item in
            switch item {
            case let e as AgendaItem.Event:
                return !e.isAllDay && e.year == slot.year && e.month == slot.month && e.day == slot.day
            case let t as AgendaItem.Todo:
                return !t.isAllDay && t.year == slot.year && t.month == slot.month && t.day == slot.day
            default:
                return false
            }
        }
    }

    private func allDayItemsForDay(_ slot: WeekDaySlot) -> [AgendaItem] {
        items.filter { item in
            switch item {
            case let e as AgendaItem.Event:
                return e.isAllDay && e.year == slot.year && e.month == slot.month && e.day == slot.day
            case let t as AgendaItem.Todo:
                return t.isAllDay && t.year == slot.year && t.month == slot.month && t.day == slot.day
            default:
                return false
            }
        }
    }

    // ── Past-time overlay geometry ────────────────────────────────────────────

    private var nowComponents: (hour: Int, minute: Int) {
        let c = Calendar.current.dateComponents([.hour, .minute], from: currentTime)
        return (c.hour ?? 0, c.minute ?? 0)
    }

    private var nowOffset: CGFloat {
        CGFloat(nowComponents.hour * 60 + nowComponents.minute) * hourHeight / 60
    }

    // ── Body ──────────────────────────────────────────────────────────────────

    var body: some View {
        GeometryReader { geo in
            let dayStripWidth = max(1, geo.size.width - Self.timeColWidth)
            let dayColWidth = dayStripWidth / 7.0
            let slots = timelineDaySlots()
            let todayColumnIndex = slots.firstIndex { $0.isToday }
            let stripOffset = -CGFloat(bufferDays) * dayColWidth + dragOffset
            let visibleSlots = visibleDaySlots(slots)
            let hasAnyAllDay = visibleSlots.contains { !allDayItemsForDay($0).isEmpty }

            VStack(spacing: 0) {
                ZStack(alignment: .leading) {
                    HStack(spacing: 0) {
                        ForEach(slots, id: \.key) { slot in
                            WeekDayHeaderCell(
                                slot: slot,
                                width: dayColWidth,
                                onTap: { onSelectDay(slot.year, slot.month, slot.day) }
                            )
                        }
                    }
                    .offset(x: stripOffset)
                }
                .frame(width: dayStripWidth, height: 58, alignment: .leading)
                .background(.regularMaterial)
                .clipped()
                .padding(.leading, Self.timeColWidth)

                Rectangle()
                    .fill(Color(uiColor: .separator).opacity(0.18))
                    .frame(height: 0.5)

                if hasAnyAllDay {
                    WeekAllDayRow(
                        slots: slots,
                        allDayItems: { allDayItemsForDay($0) },
                        dayColWidth: dayColWidth,
                        stripOffset: stripOffset,
                        visibleWidth: dayStripWidth,
                        onCompleteTodo: onCompleteTodo
                    )
                    .padding(.leading, Self.timeColWidth)
                    Rectangle()
                        .fill(Color(uiColor: .separator).opacity(0.16))
                        .frame(height: 0.5)
                }

                ScrollViewReader { proxy in
                    ScrollView(.vertical) {
                        HStack(alignment: .top, spacing: 0) {
                            WeekHourRail(hourHeight: hourHeight, width: Self.timeColWidth)
                                .frame(minHeight: 25 * hourHeight, alignment: .top)

                            ZStack(alignment: .topLeading) {
                                HStack(spacing: 0) {
                                    ForEach(slots, id: \.key) { slot in
                                        WeekDayGridColumn(
                                            slot: slot,
                                            nowOffset: nowOffset,
                                            hourHeight: hourHeight,
                                            width: dayColWidth
                                        )
                                    }
                                }
                                .offset(x: stripOffset)

                                VStack(spacing: 0) {
                                    ForEach(0..<24, id: \.self) { _ in
                                        Spacer().frame(height: hourHeight)
                                        Rectangle()
                                            .fill(Color(uiColor: .separator).opacity(0.16))
                                            .frame(height: 0.5)
                                    }
                                }

                                ForEach(Array(slots.enumerated()), id: \.element.key) { colIdx, slot in
                                    let colItems = timedItemsForDay(slot)
                                    let layouts = weekColumnLayouts(colItems)
                                    let colAvail = dayColWidth - 2
                                    let colX = stripOffset + CGFloat(colIdx) * dayColWidth

                                    ForEach(colItems, id: \.id) { item in
                                        let config = WeekItemConfig(from: item, hourHeight: hourHeight)
                                        let layout = layouts[item.id] ?? (col: 0, total: 1, useCascade: false)
                                        let pos = weekCascadePosition(depth: layout.col, total: layout.total, availableWidth: colAvail, useCascade: layout.useCascade)

                                        WeekItemCard(
                                            config: config,
                                            xOffset: colX + 1 + pos.offsetX,
                                            width: pos.width,
                                            onCompleteTodo: onCompleteTodo
                                        )
                                        .zIndex(layout.useCascade ? Double(layout.col) : 0)
                                    }
                                }

                                if let todayColumnIndex {
                                    NowIndicatorLine(
                                        hourHeight: hourHeight,
                                        xOffset: stripOffset + CGFloat(todayColumnIndex) * dayColWidth,
                                        width: dayColWidth
                                    )
                                }
                            }
                            .frame(width: dayStripWidth, alignment: .topLeading)
                            .frame(minHeight: 25 * hourHeight, alignment: .topLeading)
                            .background(Color(uiColor: .systemBackground))
                            .clipped()

                        }
                        .frame(minHeight: 25 * hourHeight)
                        .id("grid")
                    }
                    .scrollPosition($scrollPosition)
                    .onScrollGeometryChange(for: CGFloat.self, of: { geometry in
                        geometry.contentOffset.y + geometry.contentInsets.top
                    }, action: { _, offset in
                        scrollOffset = offset
                    })
                    .onScrollGeometryChange(for: CGSize.self, of: { geometry in
                        geometry.containerSize
                    }, action: { _, size in
                        scrollViewportHeight = size.height
                    })
                    .simultaneousGesture(weekZoomGesture())
                    .onChange(of: isPinchGestureActive) { _, isPinchGestureActive in
                        if !isPinchGestureActive, pinchStartHourHeight != nil {
                            endPinch()
                        }
                    }
                    .onAppear {
                        let h = Calendar.current.component(.hour, from: Date())
                        proxy.scrollTo("grid", anchor: UnitPoint(x: 0, y: CGFloat(max(0, h - 1)) / 25.0))
                    }
                }
            }
        }
        .onReceive(Timer.publish(every: 60, on: .main, in: .common).autoconnect()) { date in
            currentTime = date
        }
    }

    private func weekZoomGesture() -> some Gesture {
        MagnifyGesture()
            .updating($isPinchGestureActive) { _, state, _ in
                state = true
            }
            .onChanged { value in
                isPinching = true
                if pinchStartHourHeight == nil {
                    pinchStartHourHeight = hourHeight
                    pinchStartScrollOffset = scrollOffset
                    pinchAnchorY = value.startAnchor.y * scrollViewportHeight
                }

                guard let startHourHeight = pinchStartHourHeight else { return }
                let zoomedHourHeight = min(
                    max(startHourHeight * value.magnification, minimumHourHeight),
                    maximumHourHeight
                )
                let timeAtPinch = pinchStartScrollOffset + pinchAnchorY

                hourHeight = zoomedHourHeight
                scrollPosition.scrollTo(
                    y: max(0, timeAtPinch * zoomedHourHeight / startHourHeight - pinchAnchorY)
                )
            }
            .onEnded { _ in
                endPinch()
            }
    }

    private func resetPinch() {
        pinchStartHourHeight = nil
        pinchStartScrollOffset = 0
        pinchAnchorY = 0
    }

    private func endPinch() {
        resetPinch()
        isPinching = false
    }

    // ── Slot builder ──────────────────────────────────────────────────────────

    private func timelineDaySlots() -> [WeekDaySlot] {
        let cal = Calendar.current
        let todayComps = cal.dateComponents([.year, .month, .day], from: currentTime)
        let todayKey = (todayComps.year ?? 0) * 10000 + (todayComps.month ?? 0) * 100 + (todayComps.day ?? 0)

        return (-bufferDays..<(7 + bufferDays)).map { offset in
            let date = weekStart.plus(offset)
            let dateKey = Int(date.year) * 10000 + Int(date.monthNumber) * 100 + Int(date.dayOfMonth)
            let isToday = dateKey == todayKey
            let isSelected = highlightsSelectedDay &&
                             Int(date.year) == selectedYear &&
                             Int(date.monthNumber) == selectedMonth &&
                             Int(date.dayOfMonth) == selectedDay
            return WeekDaySlot(
                year: Int(date.year),
                month: Int(date.monthNumber),
                day: Int(date.dayOfMonth),
                dayLabel: date.shortWeekdayName,
                isToday: isToday,
                isSelected: isSelected,
                isPastDay: dateKey < todayKey
            )
        }
    }

    private func visibleDaySlots(_ slots: [WeekDaySlot]) -> [WeekDaySlot] {
        let startIndex = min(max(bufferDays, 0), max(0, slots.count - 1))
        let endIndex = min(startIndex + 7, slots.count)
        guard startIndex < endIndex else { return [] }
        return Array(slots[startIndex..<endIndex])
    }

    // ── Overlap layout ────────────────────────────────────────────────────────

    // Cascade position helper for week view.
    private struct WeekCascadePosition { let offsetX: CGFloat; let width: CGFloat }

    private func weekCascadePosition(depth: Int, total: Int, availableWidth: CGFloat, useCascade: Bool) -> WeekCascadePosition {
        guard useCascade else {
            let colW = (availableWidth - 1) / CGFloat(total)
            return WeekCascadePosition(offsetX: CGFloat(depth) * colW, width: colW - 1)
        }

        let levels     = min(total - 1, weekMaxCascadeLevels)
        let totalShift = CGFloat(levels) * weekCascadeStep
        let sharedW    = availableWidth - totalShift - 1

        if total <= weekMaxCascadeLevels + 1 {
            return WeekCascadePosition(offsetX: CGFloat(depth) * weekCascadeStep, width: sharedW)
        }
        let extraCount = total - weekMaxCascadeLevels
        let splitW     = sharedW / CGFloat(extraCount)
        if depth < weekMaxCascadeLevels {
            return WeekCascadePosition(offsetX: CGFloat(depth) * weekCascadeStep, width: sharedW)
        } else {
            let extraIndex = depth - weekMaxCascadeLevels
            return WeekCascadePosition(offsetX: totalShift + CGFloat(extraIndex) * splitW, width: splitW)
        }
    }

    private func weekColumnLayouts(_ items: [AgendaItem]) -> [String: (col: Int, total: Int, useCascade: Bool)] {
        struct Entry { let id: String; let start: Int; let end: Int }
        let entries: [Entry] = items.compactMap { item in
            switch item {
            case let e as AgendaItem.Event:
                let s = Int(e.startHour) * 60 + Int(e.startMinute)
                let en = max(s + 30, Int(e.endHour) * 60 + Int(e.endMinute))
                return Entry(id: e.id, start: s, end: en)
            case let t as AgendaItem.Todo:
                let s = Int(t.dueHour) * 60 + Int(t.dueMinute)
                return Entry(id: t.id, start: s, end: s + 30)
            default: return nil
            }
        }.sorted { $0.start < $1.start }

        var clusters: [[Entry]] = []
        for entry in entries {
            if let idx = clusters.firstIndex(where: { c in c.contains { $0.end > entry.start } }) {
                clusters[idx].append(entry)
            } else {
                clusters.append([entry])
            }
        }

        var result: [String: (col: Int, total: Int, useCascade: Bool)] = [:]
        for cluster in clusters {
            // Step 1: greedy column assignment.
            var colEnds: [Int] = []
            var assigns: [String: Int] = [:]
            for e in cluster.sorted(by: { $0.start < $1.start }) {
                let col: Int
                if let free = colEnds.firstIndex(where: { $0 <= e.start }) {
                    colEnds[free] = e.end; col = free
                } else {
                    colEnds.append(e.end); col = colEnds.count - 1
                }
                assigns[e.id] = col
            }
            let total = colEnds.count

            // Step 2: cascade only if every adjacent depth pair is spread far
            // enough that the upper card's top clears the lower card's title zone.
            var useCascade = true
            if total > 1 {
                var startsByCol: [Int: [Int]] = [:]
                for e in cluster { startsByCol[assigns[e.id] ?? 0, default: []].append(e.start) }
                outer: for d in 0 ..< total - 1 {
                    let startsD  = startsByCol[d]   ?? []
                    let startsD1 = startsByCol[d+1] ?? []
                    for s1 in startsD1 {
                        for s0 in startsD where (s1 - s0) < concurrentThreshold {
                            useCascade = false
                            break outer
                        }
                    }
                }
            }

            for (id, col) in assigns { result[id] = (col: col, total: total, useCascade: useCascade) }
        }
        return result
    }
}

// ── Supporting types ──────────────────────────────────────────────────────────

// Plain Swift date-value type used as the week anchor; avoids importing kotlinx-datetime in Swift.
struct LocalDate_ {
    let year: Int32
    let monthNumber: Int32
    let dayOfMonth: Int32

    init(year: Int32, monthNumber: Int32, dayOfMonth: Int32) {
        self.year = year
        self.monthNumber = monthNumber
        self.dayOfMonth = dayOfMonth
    }

    /// Returns a new LocalDate_ offset by `days` using Foundation Calendar.
    func plus(_ days: Int) -> LocalDate_ {
        let cal = Calendar(identifier: .iso8601)
        var comps = DateComponents()
        comps.year  = Int(year)
        comps.month = Int(monthNumber)
        comps.day   = Int(dayOfMonth)
        guard let base = cal.date(from: comps),
              let next = cal.date(byAdding: .day, value: days, to: base) else {
            return self
        }
        let out = cal.dateComponents([.year, .month, .day], from: next)
        return LocalDate_(year: Int32(out.year ?? Int(year)),
                          monthNumber: Int32(out.month ?? Int(monthNumber)),
                          dayOfMonth: Int32(out.day ?? Int(dayOfMonth)))
    }

    /// Short 3-letter weekday name (Mon, Tue…) computed via Foundation.
    var shortWeekdayName: String {
        let cal = Calendar(identifier: .iso8601)
        var comps = DateComponents()
        comps.year  = Int(year)
        comps.month = Int(monthNumber)
        comps.day   = Int(dayOfMonth)
        guard let date = cal.date(from: comps) else { return "?" }
        let formatter = DateFormatter()
        formatter.dateFormat = "EEE"
        return formatter.string(from: date)
    }
}

private struct WeekDaySlot {
    let year: Int; let month: Int; let day: Int
    let dayLabel: String
    let isToday: Bool
    let isSelected: Bool
    let isPastDay: Bool
    var key: String { "\(year)-\(month)-\(day)" }
}

private struct WeekItemConfig {
    let id: String
    let title: String
    let colorHex: String
    let isEvent: Bool
    let isCompleted: Bool
    let sourceTodo: AgendaItem.Todo?
    let topOffset: CGFloat
    let cardHeight: CGFloat

    init(from item: AgendaItem, hourHeight: CGFloat) {
        switch item {
        case let e as AgendaItem.Event:
            id = e.id; title = e.title; colorHex = e.colorHex; isEvent = true; isCompleted = false; sourceTodo = nil
            let start = Int(e.startHour) * 60 + Int(e.startMinute)
            let end   = max(start + 30, Int(e.endHour) * 60 + Int(e.endMinute))
            topOffset  = CGFloat(start) * hourHeight / 60
            cardHeight = max(20, CGFloat(end - start) * hourHeight / 60)
        case let t as AgendaItem.Todo:
            id = t.id; title = t.title; colorHex = t.colorHex; isEvent = false
            isCompleted = t.isCompleted; sourceTodo = t
            let start = Int(t.dueHour) * 60 + Int(t.dueMinute)
            topOffset  = CGFloat(start) * hourHeight / 60
            cardHeight = max(20, 30 * hourHeight / 60)
        default:
            id = UUID().uuidString; title = ""; colorHex = "#4A90D9"
            isEvent = true; isCompleted = false; sourceTodo = nil
            topOffset = 0; cardHeight = 20
        }
    }
}

// ── Sub-views ─────────────────────────────────────────────────────────────────

private struct WeekDayHeaderCell: View {
    let slot: WeekDaySlot
    let width: CGFloat
    let onTap: () -> Void

    var body: some View {
        VStack(spacing: 4) {
            Text(slot.dayLabel.uppercased())
                .font(.system(size: 10, weight: .semibold))
                .foregroundStyle(slot.isToday || slot.isSelected ? Color.accentColor : .secondary)

            Text("\(slot.day)")
                .font(.system(size: 18, weight: slot.isToday || slot.isSelected ? .bold : .medium))
                .foregroundStyle(slot.isToday ? .white : slot.isSelected ? Color.accentColor : .primary)
                .frame(width: 34, height: 32)
                .background {
                    if slot.isToday {
                        Circle().fill(Color.accentColor)
                    } else if slot.isSelected {
                        RoundedRectangle(cornerRadius: 10)
                            .fill(Color.accentColor.opacity(0.14))
                    }
                }
        }
        .frame(width: width)
        .contentShape(Rectangle())
        .onTapGesture { onTap() }
    }
}

// ── All-day row ───────────────────────────────────────────────────────────────

private struct WeekAllDayRow: View {
    let slots: [WeekDaySlot]
    let allDayItems: (WeekDaySlot) -> [AgendaItem]
    let dayColWidth: CGFloat
    let stripOffset: CGFloat
    let visibleWidth: CGFloat
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    var body: some View {
        ZStack(alignment: .leading) {
            HStack(spacing: 0) {
                ForEach(slots, id: \.key) { slot in
                    WeekAllDayCell(
                        items: allDayItems(slot),
                        width: dayColWidth,
                        onCompleteTodo: onCompleteTodo
                    )
                }
            }
            .offset(x: stripOffset)
        }
        .frame(width: visibleWidth, alignment: .leading)
        .frame(minHeight: 32)
        .padding(.vertical, 5)
        .background(.regularMaterial)
        .clipped()
    }
}

private struct WeekAllDayCell: View {
    let items: [AgendaItem]
    let width: CGFloat
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            ForEach(items.prefix(2), id: \.id) { item in
                let todo = item as? AgendaItem.Todo
                let event = item as? AgendaItem.Event
                let colorHex = todo?.colorHex ?? event?.colorHex ?? "#4A90D9"
                HStack(spacing: 4) {
                    Circle()
                        .fill(Color(hex: colorHex))
                        .frame(width: 5, height: 5)
                    Text(todo?.title ?? event?.title ?? "")
                        .font(.system(size: 9, weight: .semibold))
                        .foregroundStyle(todo?.isCompleted == true ? .secondary : .primary)
                        .lineLimit(1)
                }
                .padding(.horizontal, 5)
                .padding(.vertical, 3)
                .background(Color(hex: colorHex).opacity(0.12))
                .clipShape(RoundedRectangle(cornerRadius: 5))
                .contentShape(Rectangle())
                .onTapGesture {
                    if let todo, !todo.isCompleted {
                        onCompleteTodo(todo)
                    }
                }
            }
            if items.count > 2 {
                Text("+\(items.count - 2)")
                    .font(.system(size: 8, weight: .semibold))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 5)
                    .padding(.vertical, 2)
            }
        }
        .frame(width: width, alignment: .leading)
        .overlay(
            Rectangle()
                .fill(Color(uiColor: .separator).opacity(0.16))
                .frame(width: 0.5),
            alignment: .leading
        )
    }
}

// ── Grid column ───────────────────────────────────────────────────────────────

private struct WeekDayGridColumn: View {
    let slot: WeekDaySlot
    let nowOffset: CGFloat
    let hourHeight: CGFloat
    let width: CGFloat

    var body: some View {
        ZStack(alignment: .topLeading) {
            if slot.isPastDay {
                Rectangle()
                    .fill(Color.primary.opacity(0.025))
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .allowsHitTesting(false)
            } else if slot.isToday {
                Rectangle()
                    .fill(Color.primary.opacity(0.04))
                    .frame(maxWidth: .infinity)
                    .frame(height: nowOffset)
                    .frame(maxHeight: .infinity, alignment: .top)
                    .allowsHitTesting(false)
            }

            VStack(spacing: 0) {
                ForEach(0..<24, id: \.self) { _ in
                    Rectangle()
                        .fill(Color(uiColor: .separator).opacity(0.10))
                        .frame(width: 0.5, height: hourHeight)
                        .frame(maxWidth: .infinity, maxHeight: hourHeight, alignment: .leading)
                }
                Spacer().frame(height: hourHeight)
            }
        }
        .frame(width: width)
        .background(Color(uiColor: .systemBackground))
        .overlay(
            Rectangle()
                .fill(Color(uiColor: .separator).opacity(0.16))
                .frame(width: 0.5),
            alignment: .leading
        )
    }
}

// ── Hour rail ────────────────────────────────────────────────────────────────

private struct WeekHourRail: View {
    let hourHeight: CGFloat
    let width: CGFloat

    var body: some View {
        VStack(spacing: 0) {
            ForEach(0..<24, id: \.self) { hour in
                WeekHourLabel(hour: hour, hourHeight: hourHeight, width: width)
            }
            Spacer().frame(height: hourHeight)
        }
        .frame(width: width, alignment: .topTrailing)
        .background(Color(uiColor: .systemBackground))
        .overlay(
            Rectangle()
                .fill(Color(uiColor: .separator).opacity(0.16))
                .frame(width: 0.5),
            alignment: .trailing
        )
    }
}

// ── Hour label ────────────────────────────────────────────────────────────────

private struct WeekHourLabel: View {
    let hour: Int; let hourHeight: CGFloat; let width: CGFloat
    var body: some View {
        Text(String(format: "%02d", hour))
            .font(.system(size: 10, weight: .medium))
            .foregroundStyle(.tertiary)
            .frame(width: width, height: hourHeight, alignment: .topTrailing)
            .padding(.trailing, 7)
            .offset(y: -6)
    }
}

// ── Item card ─────────────────────────────────────────────────────────────────

private struct WeekItemCard: View {
    let config: WeekItemConfig
    let xOffset: CGFloat
    let width: CGFloat
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 4) {
            RoundedRectangle(cornerRadius: 2)
                .fill(Color(hex: config.colorHex))
                .frame(width: 3)

            if !config.isEvent, let todo = config.sourceTodo {
                Image(systemName: config.isCompleted ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 10, weight: .semibold))
                    .foregroundStyle(Color(hex: config.colorHex))
                    .padding(.top, 4)
                    .onTapGesture { if !config.isCompleted { onCompleteTodo(todo) } }
            }

            Text(config.title)
                .font(.system(size: 10, weight: .semibold))
                .foregroundStyle(config.isCompleted ? .secondary : .primary)
                .strikethrough(config.isCompleted)
                .lineLimit(2)
                .padding(.top, 4)
                .padding(.bottom, 4)

            Spacer(minLength: 0)
        }
        .padding(.trailing, 4)
        .frame(width: width, height: config.cardHeight, alignment: .top)
        .background(
            ZStack {
                Color(uiColor: .systemBackground)
                Color(hex: config.colorHex).opacity(0.13)
            }
        )
        .overlay(
            RoundedRectangle(cornerRadius: 7)
                .stroke(Color(hex: config.colorHex).opacity(0.18), lineWidth: 0.5)
        )
        .clipShape(RoundedRectangle(cornerRadius: 7))
        .shadow(color: .black.opacity(0.04), radius: 2, x: 0, y: 1)
        .offset(x: xOffset, y: config.topOffset)
    }
}

// ── Now indicator ─────────────────────────────────────────────────────────────

private struct NowIndicatorLine: View {
    let hourHeight: CGFloat
    let xOffset: CGFloat
    let width: CGFloat

    private var nowOffset: CGFloat {
        let comps = Calendar.current.dateComponents([.hour, .minute], from: Date())
        let total = CGFloat((comps.hour ?? 0) * 60 + (comps.minute ?? 0))
        return total * hourHeight / 60
    }

    var body: some View {
        HStack(spacing: 0) {
            Circle()
                .fill(Color.red)
                .frame(width: 8, height: 8)
            Rectangle()
                .fill(Color.red)
                .frame(width: max(0, width - 4), height: 1)
        }
        .offset(x: xOffset - 4, y: nowOffset)
        .allowsHitTesting(false)
    }
}
