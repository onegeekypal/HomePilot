import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaYearView — 12 mini-month overview
//
// Layout:
//   • ScrollView with a 2-column LazyVGrid of 12 mini-month blocks
//   • Each mini-month:
//       - Month name header
//       - Mon–Sun weekday abbreviation row
//       - 6×7 grid of small day cells
//       - Days that have items show a small accent dot
//       - Today's cell has an accent-filled circle
//       - Past day numbers are at reduced opacity
//   • Tapping a month navigates to Month mode for that month
// ─────────────────────────────────────────────────────────────────────────────

// Shared across MiniMonthView and MiniDayCell
private struct MiniCell {
    let year: Int; let month: Int; let day: Int
    let isCurrentMonth: Bool; let isToday: Bool; let isPast: Bool
    var key: String { "\(year)-\(month)-\(day)" }
}

struct AgendaYearView: View {
    /// All items for the full year window.
    let items: [AgendaItem]
    let selectedYear: Int
    let onSelectMonth: (Int, Int) -> Void  // (year, month)

    private let outerColumns = Array(repeating: GridItem(.flexible(), spacing: 16), count: 2)

    private let monthNames = ["January", "February", "March", "April", "May", "June",
                               "July", "August", "September", "October", "November", "December"]

    var body: some View {
        ScrollView {
            LazyVGrid(columns: outerColumns, spacing: 20) {
                ForEach(1...12, id: \.self) { month in
                    MiniMonthView(
                        year: selectedYear,
                        month: month,
                        monthName: monthNames[month - 1],
                        items: items,
                        onTap: { onSelectMonth(selectedYear, month) }
                    )
                }
            }
            .padding(16)
        }
    }
}

// ── Mini-month block ──────────────────────────────────────────────────────────

private struct MiniMonthView: View {
    let year: Int
    let month: Int
    let monthName: String
    let items: [AgendaItem]
    let onTap: () -> Void

    private let dayAbbrevs = ["M", "T", "W", "T", "F", "S", "S"]
    private let cellColumns = Array(repeating: GridItem(.flexible(), spacing: 2), count: 7)

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            // Month name
            Text(monthName)
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(.primary)
                .padding(.bottom, 2)

            // Day-of-week abbreviations
            HStack(spacing: 0) {
                ForEach(Array(dayAbbrevs.enumerated()), id: \.offset) { _, label in
                    Text(label)
                        .font(.system(size: 9))
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity)
                }
            }

            // Day grid
            LazyVGrid(columns: cellColumns, spacing: 2) {
                ForEach(miniCells(), id: \.key) { cell in
                    MiniDayCell(cell: cell, hasItems: hasItems(cell))
                }
            }
        }
        .padding(10)
        .background(Color(uiColor: .secondarySystemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .contentShape(RoundedRectangle(cornerRadius: 12))
        .onTapGesture { onTap() }
    }

    // ── Cell generation ───────────────────────────────────────────────────────

    private func miniCells() -> [MiniCell] {
        let today = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        let cal = Calendar(identifier: .iso8601)

        guard let firstDay = cal.date(from: DateComponents(year: year, month: month, day: 1)) else {
            return []
        }

        let rawWD = cal.component(.weekday, from: firstDay)
        let leadingBlanks = (rawWD + 5) % 7
        let daysInMonth = cal.range(of: .day, in: .month, for: firstDay)?.count ?? 30

        var cells: [MiniCell] = []

        // Leading blanks from prev month
        if leadingBlanks > 0 {
            for i in (1...leadingBlanks).reversed() {
                if let d = cal.date(byAdding: .day, value: -i, to: firstDay) {
                    let c = cal.dateComponents([.year, .month, .day], from: d)
                    cells.append(MiniCell(year: c.year!, month: c.month!, day: c.day!,
                                          isCurrentMonth: false, isToday: false, isPast: true))
                }
            }
        }

        // Current month
        for day in 1...daysInMonth {
            let isToday = day == today.day && month == today.month && year == today.year
            let dateKey  = year * 10000 + month * 100 + day
            let todayKey = (today.year ?? 0) * 10000 + (today.month ?? 0) * 100 + (today.day ?? 0)
            cells.append(MiniCell(year: year, month: month, day: day,
                                  isCurrentMonth: true, isToday: isToday, isPast: dateKey < todayKey))
        }

        // Trailing blanks
        let trailing = (7 - cells.count % 7) % 7
        if trailing > 0, let lastDay = cal.date(from: DateComponents(year: year, month: month, day: daysInMonth)) {
            for i in 1...trailing {
                if let d = cal.date(byAdding: .day, value: i, to: lastDay) {
                    let c = cal.dateComponents([.year, .month, .day], from: d)
                    cells.append(MiniCell(year: c.year!, month: c.month!, day: c.day!,
                                          isCurrentMonth: false, isToday: false, isPast: false))
                }
            }
        }

        return cells
    }

    private func hasItems(_ cell: MiniCell) -> Bool {
        guard cell.isCurrentMonth else { return false }
        return items.contains { item in
            switch item {
            case let e as AgendaItem.Event: return e.year == cell.year && e.month == cell.month && e.day == cell.day
            case let t as AgendaItem.Todo:  return t.year == cell.year && t.month == cell.month && t.day == cell.day
            default: return false
            }
        }
    }
}

// ── Mini day cell ─────────────────────────────────────────────────────────────

private struct MiniDayCell: View {
    let cell: MiniCell
    let hasItems: Bool

    var body: some View {
        VStack(spacing: 1) {
            Text(cell.isCurrentMonth ? "\(cell.day)" : "")
                .font(.system(size: 10, weight: cell.isToday ? .bold : .regular))
                .foregroundStyle(
                    !cell.isCurrentMonth ? Color.clear
                    : cell.isToday ? Color.white
                    : cell.isPast ? Color.gray.opacity(0.4)
                    : Color.primary
                )
                .frame(width: 18, height: 18)
                .background(
                    cell.isToday ? Color.accentColor : Color.clear
                )
                .clipShape(Circle())

            Circle()
                .fill(hasItems ? Color.accentColor : Color.clear)
                .frame(width: 4, height: 4)
        }
    }
}
