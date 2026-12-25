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
//
// The parts live in their own files: AgendaWeekHourRail (hour labels),
// AgendaWeekDayColumn (day slot, header cell, grid column) and AgendaWeekAllDayRow.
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
    var onSelectItem: (AgendaItem) -> Void = { _ in }
    /// Columns on screen: 7 on iPad, fewer on iPhone so titles stay readable, 1 for Day.
    var visibleDays = 7
    /// Day mode puts its own week strip above the grid instead of per-column headers.
    var showsDayHeaders = true
    /// Outlined on the grid while it is shown in the iPad Day detail pane.
    var selectedItemId: String? = nil
    @Binding var isPinching: Bool

    @State private var hourHeight: CGFloat = 64
    private let minimumHourHeight: CGFloat = 32
    private let maximumHourHeight: CGFloat = 128
    static let timeColWidth: CGFloat = AgendaDesign.timeColumnWidth
    private let bufferDays = 14
    /// Nesting indent: generous in a single Day column, small in narrow Week columns.
    private var nestStep: CGFloat { visibleDays == 1 ? 18 : 8 }
    /// Narrow columns drop the notes line and tighten padding.
    private var compactBlocks: Bool { visibleDays > 2 }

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

    private var nowMinutes: Int { nowComponents.hour * 60 + nowComponents.minute }

    private var nowOffset: CGFloat {
        CGFloat(nowMinutes) * hourHeight / 60
    }

    private func isPast(_ item: AgendaItem, in slot: WeekDaySlot) -> Bool {
        slot.isPastDay || (slot.isToday && item.agendaEndMinutes <= nowMinutes)
    }

    // ── Body ──────────────────────────────────────────────────────────────────

    var body: some View {
        GeometryReader { geo in
            let dayStripWidth = max(1, geo.size.width - Self.timeColWidth)
            let dayColWidth = dayStripWidth / CGFloat(visibleDays)
            // The block title row is ~18 pt; a nested block must start below it.
            let nestThreshold = AgendaOverlapLayout.shared.threshold(hourHeight: Double(hourHeight), titleHeight: 18)
            // The shortest block's drawn height, in minutes at the current zoom.
            let visualMinimumMinutes = Int((WeekItemConfig.minimumHeight * 60 / hourHeight).rounded(.up))
            let slots = timelineDaySlots()
            let todayColumnIndex = slots.firstIndex { $0.isToday }
            let stripOffset = -CGFloat(bufferDays) * dayColWidth + dragOffset
            let visibleSlots = visibleDaySlots(slots)
            let hasAnyAllDay = visibleSlots.contains { !allDayItemsForDay($0).isEmpty }
            let showsNowPill = visibleSlots.contains { $0.isToday }

            VStack(spacing: 0) {
                if showsDayHeaders {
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
                    .frame(width: dayStripWidth, alignment: .leading)
                    .padding(.vertical, Theme.Space.x8)
                    .clipped()
                    .padding(.leading, Self.timeColWidth)

                    Rectangle()
                        .fill(AgendaDesign.hourLine)
                        .frame(height: 0.5)
                }

                if hasAnyAllDay {
                    WeekAllDayRow(
                        slots: slots,
                        allDayItems: { allDayItemsForDay($0) },
                        dayColWidth: dayColWidth,
                        stripOffset: stripOffset,
                        visibleWidth: dayStripWidth,
                        onSelectDay: onSelectDay,
                        onCompleteTodo: onCompleteTodo,
                        onSelectItem: onSelectItem
                    )
                    .padding(.leading, Self.timeColWidth)
                    Rectangle()
                        .fill(AgendaDesign.hourLine)
                        .frame(height: 0.5)
                }

                ScrollViewReader { proxy in
                    ScrollView(.vertical) {
                        HStack(alignment: .top, spacing: 0) {
                            WeekHourRail(
                                hourHeight: hourHeight,
                                width: Self.timeColWidth,
                                now: showsNowPill ? currentTime : nil
                            )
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
                                            .fill(AgendaDesign.gridLine)
                                            .frame(height: 0.5)
                                    }
                                }

                                ForEach(Array(slots.enumerated()), id: \.element.key) { colIdx, slot in
                                    let colItems = timedItemsForDay(slot)
                                    // Shared with Android: nesting vs side by side.
                                    let slotsById = AgendaOverlapLayout.shared.slots(
                                        items: colItems,
                                        thresholdMinutes: nestThreshold,
                                        minimumMinutes: Int32(visualMinimumMinutes)
                                    )
                                    let colAvail = dayColWidth - 2
                                    let colX = stripOffset + CGFloat(colIdx) * dayColWidth

                                    ForEach(colItems, id: \.id) { item in
                                        let config = WeekItemConfig(from: item, hourHeight: hourHeight)
                                        let overlap = slotsById[item.id] ?? AgendaOverlapSlot(depth: 0, index: 0, count: 1)
                                        let pos = AgendaOverlapLayout.shared.frame(
                                            slot: overlap,
                                            width: Double(colAvail),
                                            step: Double(nestStep),
                                            maxDepth: 3
                                        )

                                        AgendaEventBlock(
                                            item: item,
                                            height: config.cardHeight,
                                            isPast: isPast(item, in: slot),
                                            compact: compactBlocks,
                                            isNested: overlap.depth > 0,
                                            isSelected: item.id == selectedItemId,
                                            onCompleteTodo: onCompleteTodo,
                                            onSelect: onSelectItem
                                        )
                                        .frame(width: CGFloat(pos.width))
                                        .offset(x: colX + 1 + CGFloat(pos.x), y: config.topOffset)
                                        .zIndex(Double(overlap.depth))
                                    }
                                }

                                if let todayColumnIndex {
                                    // Widths clamp at 0: the first layout pass can be near zero wide.
                                    AgendaNowIndicator(now: currentTime, lineWidth: max(0, dayColWidth - 3.5))
                                        .frame(width: max(0, dayColWidth + 3.5), alignment: .leading)
                                        .offset(
                                            x: stripOffset + CGFloat(todayColumnIndex) * dayColWidth - 3.5,
                                            y: nowOffset - 3.5
                                        )
                                        .zIndex(100)
                                }
                            }
                            .frame(width: dayStripWidth, alignment: .topLeading)
                            .frame(minHeight: 25 * hourHeight, alignment: .topLeading)
                            .clipped()

                        }
                        .frame(minHeight: 25 * hourHeight)
                        .padding(.top, Theme.Space.x8)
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

        return (-bufferDays..<(visibleDays + bufferDays)).map { offset in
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
        let endIndex = min(startIndex + visibleDays, slots.count)
        guard startIndex < endIndex else { return [] }
        return Array(slots[startIndex..<endIndex])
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

private struct WeekItemConfig {
    let id: String
    let title: String
    let colorHex: String
    let isEvent: Bool
    let isCompleted: Bool
    let sourceTodo: AgendaItem.Todo?
    let topOffset: CGFloat
    let cardHeight: CGFloat

    /// A one-line block: enough for a caption title with its time inline.
    static let minimumHeight: CGFloat = 22
    /// Space left at the bottom of every block, so back-to-back events read as separate
    /// cards with the grid showing between them instead of one merged slab.
    static let seam: CGFloat = 2

    init(from item: AgendaItem, hourHeight: CGFloat) {
        // Real durations (no 30-minute padding): a 15-minute stand-up no longer bleeds
        // into the meeting after it.
        let start = item.agendaStartMinutes
        let height = max(Self.minimumHeight, CGFloat(item.agendaEndMinutes - start) * hourHeight / 60)
        topOffset = CGFloat(start) * hourHeight / 60
        cardHeight = height - Self.seam
        switch item {
        case let e as AgendaItem.Event:
            id = e.id; title = e.title; colorHex = e.colorHex; isEvent = true; isCompleted = false; sourceTodo = nil
        case let t as AgendaItem.Todo:
            id = t.id; title = t.title; colorHex = t.colorHex; isEvent = false
            isCompleted = t.isCompleted; sourceTodo = t
        default:
            id = UUID().uuidString; title = ""; colorHex = "#4A90D9"
            isEvent = true; isCompleted = false; sourceTodo = nil
        }
    }
}
