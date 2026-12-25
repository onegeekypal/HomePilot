import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaMonthView — Apple Calendar-style month grid
//
//   • Mon–Sun header, then a hairline grid that fills the card (scrolls if too short)
//   • Day number top-left: today = filled accent circle, selected = tinted circle
//   • All-day items are tinted bars; timed items are "● 10:00 Title" text lines
//   • Lines that fit the cell height are shown, then "+N more"
//   • Days outside the month show a dimmed number only
//   • Tapping a line opens its details; tapping the rest of a cell opens that day
// ─────────────────────────────────────────────────────────────────────────────

private struct MonthCell {
    let year: Int; let month: Int; let day: Int
    let isToday: Bool
    let isCurrentMonth: Bool
    let isPast: Bool
    let isWeekend: Bool
    var key: Int { year * 10000 + month * 100 + day }
}

struct AgendaMonthView: View {
    /// All items for the displayed month window.
    let items: [AgendaItem]
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    let onSelectDay: (Int, Int, Int) -> Void
    var onSelectItem: (AgendaItem) -> Void = { _ in }

    @Environment(\.horizontalSizeClass) private var sizeClass

    private let headerHeight: CGFloat = 30
    private let columns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 7)
    private let dayHeaders: [String] = {
        // ISO order (Mon first) to match the grid, in the user's language.
        let symbols = Calendar.current.shortWeekdaySymbols
        return Array(symbols[1...]) + [symbols[0]]
    }()

    var body: some View {
        let cells = monthCells()
        let itemsByDay = Dictionary(grouping: items, by: \.agendaDateKey)
        let rows = max(1, cells.count / 7)

        GeometryReader { geo in
            let minRow: CGFloat = sizeClass == .compact ? 64 : 96
            let rowHeight = max(minRow, (geo.size.height - headerHeight) / CGFloat(rows))

            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    ForEach(dayHeaders, id: \.self) { label in
                        Text(label)
                            .font(.hpCaption.weight(.semibold))
                            .foregroundStyle(Color.hpTextSecondary)
                            .frame(maxWidth: .infinity)
                    }
                }
                .frame(height: headerHeight)
                .overlay(alignment: .bottom) {
                    Rectangle().fill(AgendaDesign.hourLine).frame(height: 0.5)
                }

                ScrollView {
                    LazyVGrid(columns: columns, spacing: 0) {
                        ForEach(cells, id: \.key) { cell in
                            MonthDayCell(
                                cell: cell,
                                items: cell.isCurrentMonth ? itemsByDay[cell.key] ?? [] : [],
                                isSelected: cell.year == selectedYear && cell.month == selectedMonth && cell.day == selectedDay,
                                height: rowHeight,
                                showsTimes: sizeClass != .compact,
                                onTap: {
                                    if cell.isCurrentMonth { onSelectDay(cell.year, cell.month, cell.day) }
                                },
                                onSelectItem: onSelectItem
                            )
                        }
                    }
                }
                .scrollBounceBehavior(.basedOnSize)
            }
        }
    }

    // ── Cell data ─────────────────────────────────────────────────────────────

    private func monthCells() -> [MonthCell] {
        let todayKey = AgendaDateFormat.todayKey()
        let cal = Calendar(identifier: .iso8601)
        guard let firstDay = cal.date(from: DateComponents(year: selectedYear, month: selectedMonth, day: 1)) else {
            return []
        }
        // ISO weekday: Sun=1 … Sat=7 → Mon-based index (Mon=0 … Sun=6).
        let leadingBlanks = (cal.component(.weekday, from: firstDay) + 5) % 7
        let daysInMonth = cal.range(of: .day, in: .month, for: firstDay)?.count ?? 30
        let total = Int((Double(leadingBlanks + daysInMonth) / 7).rounded(.up)) * 7

        return (0..<total).compactMap { index in
            guard let date = cal.date(byAdding: .day, value: index - leadingBlanks, to: firstDay) else { return nil }
            let c = cal.dateComponents([.year, .month, .day], from: date)
            let year = c.year ?? 0, month = c.month ?? 0, day = c.day ?? 0
            let key = year * 10000 + month * 100 + day
            return MonthCell(
                year: year, month: month, day: day,
                isToday: key == todayKey,
                isCurrentMonth: month == selectedMonth && year == selectedYear,
                isPast: key < todayKey,
                isWeekend: cal.isDateInWeekend(date)
            )
        }
    }
}

// ── Month day cell ────────────────────────────────────────────────────────────

private struct MonthDayCell: View {
    let cell: MonthCell
    let items: [AgendaItem]
    let isSelected: Bool
    let height: CGFloat
    let showsTimes: Bool
    let onTap: () -> Void
    let onSelectItem: (AgendaItem) -> Void

    @ScaledMetric(relativeTo: .footnote) private var circle: CGFloat = 26
    @ScaledMetric(relativeTo: .caption2) private var lineHeight: CGFloat = 18

    /// Lines that fit under the day number; one is kept for "+N more" when needed.
    private var maxLines: Int {
        let available = Int((height - circle - 10) / lineHeight)
        guard items.count > available else { return max(0, available) }
        return max(0, available - 1)
    }

    private var numberColor: Color {
        if cell.isToday { return .hpOnAccent }
        if !cell.isCurrentMonth { return Color.hpTextSecondary.opacity(0.45) }
        if isSelected { return Color.accentColor }
        return cell.isPast || cell.isWeekend ? Color.hpTextSecondary : Color.hpText
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text("\(cell.day)")
                .font(.hpFootnote.weight(cell.isToday || isSelected ? .bold : .medium).monospacedDigit())
                .foregroundStyle(numberColor)
                .frame(minWidth: circle, minHeight: circle)
                .background {
                    if cell.isToday {
                        Circle().fill(Color.accentColor)
                    } else if isSelected && cell.isCurrentMonth {
                        Circle().fill(Color.accentColor.opacity(0.14))
                    }
                }

            ForEach(items.prefix(maxLines), id: \.id) { item in
                if item.agendaIsAllDay {
                    AgendaAllDayChip(item: item, font: .hpCaption2, isPast: cell.isPast, onSelect: onSelectItem)
                        .frame(height: lineHeight - 2)
                } else {
                    MonthTimedLine(item: item, isPast: cell.isPast, showsTime: showsTimes)
                        .frame(height: lineHeight - 2)
                        .contentShape(Rectangle())
                        .onTapGesture { onSelectItem(item) }
                }
            }

            if items.count > maxLines {
                Text("+\(items.count - maxLines) more")
                    .font(.hpCaption2.weight(.semibold))
                    .foregroundStyle(Color.hpTextSecondary)
                    .padding(.horizontal, Theme.Space.x4)
            }

            Spacer(minLength: 0)
        }
        .padding(Theme.Space.x4)
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .frame(height: height, alignment: .top)
        .background(cell.isWeekend && cell.isCurrentMonth ? AgendaDesign.weekendTint : .clear)
        .overlay(alignment: .top) { Rectangle().fill(AgendaDesign.gridLine).frame(height: 0.5) }
        .overlay(alignment: .leading) { Rectangle().fill(AgendaDesign.gridLine).frame(width: 0.5) }
        .contentShape(Rectangle())
        .onTapGesture { onTap() }
        .accessibilityElement(children: .contain)
        .accessibilityLabel("\(cell.day)\(cell.isToday ? ", today" : ""), \(items.count) items")
    }
}

/// "● 10:00 Title" — Apple Calendar's month line for timed events and todos.
private struct MonthTimedLine: View {
    let item: AgendaItem
    let isPast: Bool
    let showsTime: Bool

    var body: some View {
        HStack(spacing: Theme.Space.x4) {
            Circle()
                .fill(item.agendaColor)
                .frame(width: 6, height: 6)
            if showsTime {
                Text(AgendaDateFormat.time(item.agendaStartMinutes / 60, item.agendaStartMinutes % 60))
                    .font(.hpCaption2.monospacedDigit())
                    .foregroundStyle(Color.hpTextSecondary)
            }
            Text(item.title)
                .font(.hpCaption2.weight(.medium))
                .strikethrough(item.agendaIsCompleted)
                .foregroundStyle(isPast || item.agendaIsCompleted ? Color.hpTextSecondary : Color.hpText)
                .lineLimit(1)
        }
        .padding(.horizontal, Theme.Space.x4)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(item.title), \(item.agendaTimeLabel)")
        .accessibilityAddTraits(.isButton)
    }
}
