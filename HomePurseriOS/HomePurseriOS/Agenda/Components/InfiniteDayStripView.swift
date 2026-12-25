import SwiftUI

/// A row of day chips, seven to a screen width, that scrolls natively and snaps to day
/// boundaries: it follows the finger with momentum, so a short swipe moves a day or two
/// and a flick moves further. When a swipe settles, the selection moves by the same
/// number of days (it keeps its place in the row), like swiping the grid. Tapping a day
/// selects it. When the selection changes elsewhere (grid swipe, Today, date picker) the
/// row scrolls to show it. In the iPhone Week view the days on the grid are banded.
struct InfiniteDayStripView: View {
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    /// Date keys ("year-month-day") of days that have at least one item.
    let itemDateKeys: Set<String>
    /// Days shown on the grid below, starting at the selected day, drawn as one band:
    /// 1 in Day view, 3 in the iPhone Week view.
    var highlightedDayCount = 1
    let onDaySelected: (Int, Int, Int) -> Void

    /// Id of the left-most visible day.
    @State private var leadingId: String?
    /// Selected day's column within the row when the user started swiping; nil while
    /// the row isn't being dragged by the user (programmatic scrolls don't select).
    @State private var swipeColumn: Int?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    fileprivate struct Day: Identifiable {
        let year: Int, month: Int, day: Int
        let weekday: String
        let isToday: Bool
        let isWeekend: Bool
        let index: Int
        var id: String { "\(year)-\(month)-\(day)" }
    }

    // ── Day list (three years either side of today, built once per day) ──────────

    private static let span = 3 * 366
    private static var cache: (todayKey: Int, days: [Day], indexById: [String: Int])?

    private static func days() -> (days: [Day], indexById: [String: Int]) {
        let cal = Calendar(identifier: .iso8601)
        let today = cal.startOfDay(for: Date())
        let todayKey = AgendaDateFormat.todayKey()
        if let cache, cache.todayKey == todayKey { return (cache.days, cache.indexById) }

        let formatter = DateFormatter()
        formatter.setLocalizedDateFormatFromTemplate("EEE")
        var days: [Day] = []
        days.reserveCapacity(2 * span + 1)
        for (index, offset) in (-span...span).enumerated() {
            guard let date = cal.date(byAdding: .day, value: offset, to: today) else { continue }
            let c = cal.dateComponents([.year, .month, .day], from: date)
            days.append(Day(
                year: c.year ?? 0, month: c.month ?? 0, day: c.day ?? 0,
                weekday: formatter.string(from: date),
                isToday: offset == 0,
                isWeekend: cal.isDateInWeekend(date),
                index: index
            ))
        }
        let indexById = Dictionary(uniqueKeysWithValues: days.map { ($0.id, $0.index) })
        cache = (todayKey, days, indexById)
        return (days, indexById)
    }

    private var selectedId: String { "\(selectedYear)-\(selectedMonth)-\(selectedDay)" }

    /// The Monday of the selected day's week: where the row rests after a jump.
    private func weekStartId(for id: String, in model: (days: [Day], indexById: [String: Int])) -> String? {
        guard let index = model.indexById[id] else { return nil }
        let cal = Calendar(identifier: .iso8601)
        let d = model.days[index]
        guard let date = cal.date(from: DateComponents(year: d.year, month: d.month, day: d.day)),
              let monday = cal.dateInterval(of: .weekOfYear, for: date)?.start else { return id }
        let c = cal.dateComponents([.year, .month, .day], from: monday)
        let mondayId = "\(c.year ?? 0)-\(c.month ?? 0)-\(c.day ?? 0)"
        return model.indexById[mondayId] != nil ? mondayId : id
    }

    var body: some View {
        let model = Self.days()
        let selectedIndex = model.indexById[selectedId]
        let highlighted: ClosedRange<Int>? = {
            guard highlightedDayCount > 0, let start = selectedIndex else { return nil }
            return start...(start + highlightedDayCount - 1)
        }()

        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                ForEach(model.days) { day in
                    InfiniteDayChip(
                        weekday: day.weekday,
                        day: day.day,
                        isSelected: highlighted == nil && day.index == selectedIndex,
                        isToday: day.isToday,
                        hasItems: itemDateKeys.contains(day.id),
                        isWeekend: day.isWeekend
                    )
                    .containerRelativeFrame(.horizontal, count: 7, spacing: 0)
                    .background { band(index: day.index, range: highlighted) }
                    .contentShape(Rectangle())
                    .onTapGesture { onDaySelected(day.year, day.month, day.day) }
                }
            }
            .scrollTargetLayout()
        }
        .scrollIndicators(.hidden)
        .scrollTargetBehavior(.viewAligned)
        // The agenda adds a bottom margin to its scroll views for the floating buttons;
        // this strip sits at the top of the card and must stay its own height.
        .contentMargins(0, for: .scrollContent)
        .scrollPosition(id: $leadingId, anchor: .leading)
        // A horizontal ScrollView takes all the height it's offered; hug the chips.
        .fixedSize(horizontal: false, vertical: true)
        .onScrollPhaseChange { _, phase in
            switch phase {
            case .tracking, .interacting:
                if swipeColumn == nil, let selectedIndex, let leading = leadingId.flatMap({ model.indexById[$0] }) {
                    swipeColumn = min(max(selectedIndex - leading, 0), 6)
                }
            case .idle:
                guard let column = swipeColumn else { return }
                swipeColumn = nil
                guard let leading = leadingId.flatMap({ model.indexById[$0] }) else { return }
                let target = min(leading + column, model.days.count - 1)
                guard target != selectedIndex else { return }
                let day = model.days[target]
                onDaySelected(day.year, day.month, day.day)
            default:
                break
            }
        }
        .onAppear {
            leadingId = weekStartId(for: selectedId, in: model)
        }
        .onChange(of: selectedId) { _, newId in
            // Only move when the selected day (and the grid's band) would be off screen.
            guard let newIndex = model.indexById[newId] else { return }
            let lastNeeded = newIndex + max(highlightedDayCount, 1) - 1
            let leading = leadingId.flatMap { model.indexById[$0] } ?? newIndex
            guard newIndex < leading || lastNeeded > leading + 6 else { return }
            withAnimation(reduceMotion ? nil : .snappy(duration: 0.35)) {
                leadingId = weekStartId(for: newId, in: model)
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("Days")
    }

    /// One continuous rounded band behind the days shown on the Week grid.
    @ViewBuilder
    private func band(index: Int, range: ClosedRange<Int>?) -> some View {
        if let range, range.contains(index) {
            let startsBand = index == range.lowerBound
            let endsBand = index == range.upperBound
            UnevenRoundedRectangle(
                topLeadingRadius: startsBand ? 14 : 0,
                bottomLeadingRadius: startsBand ? 14 : 0,
                bottomTrailingRadius: endsBand ? 14 : 0,
                topTrailingRadius: endsBand ? 14 : 0,
                style: .continuous
            )
            .fill(Color.accentColor.opacity(0.14))
        }
    }
}

#Preview("Agenda day strip") {
    VStack(spacing: Theme.Space.x24) {
        InfiniteDayStripView(
            selectedYear: 2026, selectedMonth: 12, selectedDay: 3,
            itemDateKeys: ["2026-12-3", "2026-12-4"],
            onDaySelected: { _, _, _ in }
        )
        InfiniteDayStripView(
            selectedYear: 2026, selectedMonth: 12, selectedDay: 3,
            itemDateKeys: ["2026-12-3"],
            highlightedDayCount: 3,
            onDaySelected: { _, _, _ in }
        )
    }
    .padding()
}
