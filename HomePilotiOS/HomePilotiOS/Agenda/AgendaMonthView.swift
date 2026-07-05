import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaMonthView — month grid with per-day event chips
//
// Layout:
//   • Mon–Sun day-of-week column headers
//   • 6-row × 7-column LazyVGrid
//   • Each cell shows: day number + up to 2 event/todo chips + "+N more" label
//   • Today's cell has an accent-filled circle behind the day number
//   • Selected day has a light accent background
//   • Cells from the previous/next month shown as faded placeholders
//   • Past day numbers are rendered at reduced opacity to signal elapsed time
//   • Tapping a cell fires onSelectDay to zoom into single-day mode
// ─────────────────────────────────────────────────────────────────────────────

private struct MonthCell {
    let year: Int; let month: Int; let day: Int
    let isToday: Bool
    let isCurrentMonth: Bool
    let isPast: Bool
    var key: String { "\(year)-\(month)-\(day)" }
}

struct AgendaMonthView: View {
    /// All items for the displayed month window.
    let items: [AgendaItem]
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    let onSelectDay: (Int, Int, Int) -> Void

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 1), count: 7)
    private let dayHeaders = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                // ── Day-of-week header row ─────────────────────────────────
                LazyVGrid(columns: columns, spacing: 0) {
                    ForEach(dayHeaders, id: \.self) { label in
                        Text(label)
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 6)
                    }
                }
                .background(Color(uiColor: .secondarySystemBackground))

                Divider()

                // ── Month day grid ─────────────────────────────────────────
                LazyVGrid(columns: columns, spacing: 1) {
                    ForEach(monthCells(), id: \.key) { cell in
                        MonthDayCell(
                            cell: cell,
                            items: itemsFor(cell),
                            isSelected: cell.year == selectedYear && cell.month == selectedMonth && cell.day == selectedDay,
                            onTap: {
                                if cell.isCurrentMonth {
                                    onSelectDay(cell.year, cell.month, cell.day)
                                }
                            }
                        )
                    }
                }
                .background(Color(uiColor: .separator).opacity(0.3))
            }
        }
    }

    // ── Cell data ─────────────────────────────────────────────────────────────

    private func monthCells() -> [MonthCell] {
        let today = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        let cal = Calendar(identifier: .iso8601)

        guard let firstDay = cal.date(from: DateComponents(year: selectedYear, month: selectedMonth, day: 1)) else {
            return []
        }

        // ISO weekday: Mon=2 … Sun=1. Convert to 0-based index (Mon=0).
        let rawWD = cal.component(.weekday, from: firstDay)
        let leadingBlanks = (rawWD + 5) % 7  // Mon=0 … Sun=6

        // How many days in the month
        let daysInMonth = cal.range(of: .day, in: .month, for: firstDay)?.count ?? 30

        var cells: [MonthCell] = []

        // Leading days from the previous month
        for i in (1...max(1, leadingBlanks)).reversed() {
            if let d = cal.date(byAdding: .day, value: -i, to: firstDay) {
                let c = cal.dateComponents([.year, .month, .day], from: d)
                cells.append(MonthCell(year: c.year!, month: c.month!, day: c.day!,
                                       isToday: false, isCurrentMonth: false, isPast: true))
            }
        }
        if leadingBlanks == 0 { /* no leading blanks */ } else { cells = Array(cells) }

        // Current month days
        for day in 1...daysInMonth {
            let isToday = day == today.day && selectedMonth == today.month && selectedYear == today.year
            let intKey  = selectedYear * 10000 + selectedMonth * 100 + day
            let todKey  = (today.year ?? 0) * 10000 + (today.month ?? 0) * 100 + (today.day ?? 0)
            cells.append(MonthCell(year: selectedYear, month: selectedMonth, day: day,
                                   isToday: isToday, isCurrentMonth: true,
                                   isPast: intKey < todKey))
        }

        // Trailing days to fill up to a full grid (multiple of 7)
        let trailing = (7 - cells.count % 7) % 7
        if trailing > 0, let lastDay = cal.date(from: DateComponents(year: selectedYear, month: selectedMonth, day: daysInMonth)) {
            for i in 1...trailing {
                if let d = cal.date(byAdding: .day, value: i, to: lastDay) {
                    let c = cal.dateComponents([.year, .month, .day], from: d)
                    cells.append(MonthCell(year: c.year!, month: c.month!, day: c.day!,
                                           isToday: false, isCurrentMonth: false, isPast: false))
                }
            }
        }

        return cells
    }

    private func itemsFor(_ cell: MonthCell) -> [AgendaItem] {
        items.filter { item in
            switch item {
            case let e as AgendaItem.Event: return e.year == cell.year && e.month == cell.month && e.day == cell.day
            case let t as AgendaItem.Todo:  return t.year == cell.year && t.month == cell.month && t.day == cell.day
            default: return false
            }
        }
    }
}

// ── Month day cell ────────────────────────────────────────────────────────────

private struct MonthDayCell: View {
    let cell: MonthCell
    let items: [AgendaItem]
    let isSelected: Bool
    let onTap: () -> Void

    // Max chips to show before "+N more"
    private let maxChips = 2

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            // Day number
            HStack {
                Text("\(cell.day)")
                    .font(.system(size: 13, weight: cell.isToday ? .bold : .regular))
                    .foregroundStyle(
                        !cell.isCurrentMonth ? Color.gray.opacity(0.35)
                        : cell.isToday ? Color.white
                        : cell.isPast ? Color.secondary
                        : Color.primary
                    )
                    .frame(width: 24, height: 24)
                    .background(
                        Group {
                            if cell.isToday { Color.accentColor }
                            else if isSelected { Color.accentColor.opacity(0.15) }
                            else { Color.clear }
                        }
                    )
                    .clipShape(Circle())
                Spacer()
            }

            // Event / todo chips
            ForEach(Array(items.prefix(maxChips)), id: \.id) { item in
                MonthEventChip(item: item, isPast: cell.isPast)
            }

            // Overflow count
            if items.count > maxChips {
                Text("+\(items.count - maxChips) more")
                    .font(.system(size: 9))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, 2)
            }

            Spacer(minLength: 0)
        }
        .padding(4)
        .frame(maxWidth: .infinity, minHeight: 70, alignment: .topLeading)
        .background(
            isSelected && cell.isCurrentMonth
                ? Color.accentColor.opacity(0.07)
                : Color(uiColor: .systemBackground)
        )
        .opacity(cell.isCurrentMonth ? 1.0 : 0.3)
        .contentShape(Rectangle())
        .onTapGesture { onTap() }
    }
}

private struct MonthEventChip: View {
    let item: AgendaItem
    let isPast: Bool

    private var color: Color {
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

    var body: some View {
        HStack(spacing: 3) {
            Circle()
                .fill(color)
                .frame(width: 6, height: 6)
            Text(title)
                .font(.system(size: 10))
                .foregroundStyle(isPast ? .secondary : .primary)
                .lineLimit(1)
        }
        .padding(.horizontal, 3)
        .padding(.vertical, 1)
        .background(color.opacity(0.12))
        .clipShape(RoundedRectangle(cornerRadius: 3))
    }
}
