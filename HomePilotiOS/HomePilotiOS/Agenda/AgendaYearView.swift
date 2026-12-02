import SwiftUI
import shared

// ─────────────────────────────────────────────────────────────────────────────
// AgendaYearView — the year at a glance, sized to the screen
//
//   • iPad: 4×3 months in landscape, 3×4 in portrait, filling the viewport;
//     iPhone: 2 columns, scrolling
//   • No card chrome: months are separated by space, not boxes
//   • Each day is shaded by how many items it has (three warm amber steps), so busy
//     weeks and trips show up; today keeps the blue accent circle, so the two never
//     read as the same thing
//   • Tapping a month opens Month mode for it
// ─────────────────────────────────────────────────────────────────────────────

private struct MiniCell {
    let day: Int?        // nil for blanks outside the month
    let isToday: Bool
    let isPast: Bool
    let isWeekend: Bool
    let busyLevel: Int   // 0 = nothing, 1…3 = busier
}

/// Item count → shading step. Most days have one or two recurring items, so the
/// steps start above that to keep ordinary days quiet.
private func busyLevel(for count: Int) -> Int {
    switch count {
    case 0: return 0
    case 1...2: return 1
    case 3...5: return 2
    default: return 3
    }
}

/// Warm amber from the dashboard card palette ("CardAmber"), in three strengths.
private let busyHeat = Color("CardAmber")

private func busyFill(_ level: Int) -> Color {
    switch level {
    case 1: return busyHeat.opacity(0.22)
    case 2: return busyHeat.opacity(0.42)
    case 3: return busyHeat.opacity(0.68)
    default: return .clear
    }
}

/// Day numbers on the heatmap. The busiest step is light amber in dark mode, where white
/// text drops to ~3.4:1, so it switches to black there (~6:1); every other pair is ≥ 6:1.
private func busyTextColor(_ level: Int, isPast: Bool, isWeekend: Bool) -> Color {
    if level == 3 { return Color(uiColor: UIColor { $0.userInterfaceStyle == .dark ? .black : .label }) }
    if level > 0 { return .primary }
    return isPast || isWeekend ? .secondary : .primary
}

struct AgendaYearView: View {
    let items: [AgendaItem]
    let selectedYear: Int
    let onSelectMonth: (Int, Int) -> Void  // (year, month)

    @Environment(\.horizontalSizeClass) private var sizeClass

    private let gap = DashboardDesign.spaceL

    var body: some View {
        let counts = items.reduce(into: [Int: Int]()) { $0[$1.agendaDateKey, default: 0] += 1 }

        GeometryReader { geo in
            let isCompact = sizeClass == .compact
            let columnCount = isCompact ? 2 : (geo.size.width > geo.size.height ? 4 : 3)
            let rowCount = 12 / columnCount
            let keyHeight: CGFloat = 28
            let available = geo.size.height - keyHeight - gap * CGFloat(rowCount)
            let monthHeight = isCompact ? 0 : max(0, available / CGFloat(rowCount))

            ScrollView {
                VStack(alignment: .trailing, spacing: DashboardDesign.spaceS) {
                    LazyVGrid(
                        columns: Array(repeating: GridItem(.flexible(), spacing: gap, alignment: .top), count: columnCount),
                        spacing: gap
                    ) {
                        ForEach(1...12, id: \.self) { month in
                            MiniMonthView(year: selectedYear, month: month, counts: counts) {
                                onSelectMonth(selectedYear, month)
                            }
                            .frame(minHeight: monthHeight, alignment: .top)
                        }
                    }
                    BusyKey().frame(height: keyHeight)
                }
                .padding(.horizontal, DashboardDesign.spaceM)
                .padding(.bottom, DashboardDesign.spaceS)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
    }
}

/// "Quieter ○ ◔ ◑ ● Busier": what the day shading means.
private struct BusyKey: View {
    var body: some View {
        HStack(spacing: 6) {
            Text("Quieter")
            ForEach(1...3, id: \.self) { level in
                RoundedRectangle(cornerRadius: 4, style: .continuous)
                    .fill(busyFill(level))
                    .overlay {
                        RoundedRectangle(cornerRadius: 4, style: .continuous)
                            .strokeBorder(AgendaDesign.gridLine, lineWidth: 0.5)
                    }
                    .frame(width: 14, height: 14)
            }
            Text("Busier")
        }
        .font(.caption)
        .foregroundStyle(.secondary)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Darker days have more events and to-dos")
    }
}

// ── Mini month ────────────────────────────────────────────────────────────────

private struct MiniMonthView: View {
    let year: Int
    let month: Int
    let counts: [Int: Int]
    let onTap: () -> Void

    private let cellColumns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 7)

    private var isCurrentMonth: Bool {
        let now = Calendar.current.dateComponents([.year, .month], from: Date())
        return now.year == year && now.month == month
    }

    private var monthName: String {
        Calendar.current.standaloneMonthSymbols[month - 1]
    }

    private var dayInitials: [String] {
        let symbols = Calendar.current.veryShortStandaloneWeekdaySymbols
        return Array(symbols[1...]) + [symbols[0]]
    }

    var body: some View {
        let cells = miniCells()
        VStack(alignment: .leading, spacing: DashboardDesign.spaceS) {
            Text(monthName)
                .font(.system(.title3, design: .rounded).weight(.bold))
                .foregroundStyle(isCurrentMonth ? DashboardDesign.accent : .primary)

            LazyVGrid(columns: cellColumns, spacing: 3) {
                ForEach(Array(dayInitials.enumerated()), id: \.offset) { _, label in
                    Text(label)
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
                ForEach(Array(cells.enumerated()), id: \.offset) { _, cell in
                    MiniDayCell(cell: cell)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .topLeading)
        .contentShape(Rectangle())
        .onTapGesture { onTap() }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText(cells))
        .accessibilityHint("Opens this month")
        .accessibilityAddTraits(.isButton)
    }

    private func accessibilityText(_ cells: [MiniCell]) -> String {
        let busy = cells.filter { $0.busyLevel >= 2 }.count
        let base = "\(monthName) \(String(year))"
        return busy > 0 ? "\(base), \(busy) busy days" : base
    }

    private func miniCells() -> [MiniCell] {
        let todayKey = AgendaDesign.todayKey()
        let cal = Calendar(identifier: .iso8601)
        guard let firstDay = cal.date(from: DateComponents(year: year, month: month, day: 1)) else { return [] }
        let leadingBlanks = (cal.component(.weekday, from: firstDay) + 5) % 7
        let daysInMonth = cal.range(of: .day, in: .month, for: firstDay)?.count ?? 30

        var cells = Array(
            repeating: MiniCell(day: nil, isToday: false, isPast: false, isWeekend: false, busyLevel: 0),
            count: leadingBlanks
        )
        for day in 1...daysInMonth {
            let key = year * 10000 + month * 100 + day
            let weekdayIndex = (leadingBlanks + day - 1) % 7  // Mon=0 … Sun=6
            cells.append(MiniCell(
                day: day,
                isToday: key == todayKey,
                isPast: key < todayKey,
                isWeekend: weekdayIndex >= 5,
                busyLevel: busyLevel(for: counts[key] ?? 0)
            ))
        }
        return cells
    }
}

// ── Mini day ──────────────────────────────────────────────────────────────────

private struct MiniDayCell: View {
    let cell: MiniCell

    @ScaledMetric(relativeTo: .caption) private var size: CGFloat = 26

    var body: some View {
        Text(cell.day.map(String.init) ?? "")
            .font(.caption.weight(cell.isToday ? .bold : .medium).monospacedDigit())
            .foregroundStyle(
                cell.isToday ? Color.white
                : busyTextColor(cell.busyLevel, isPast: cell.isPast, isWeekend: cell.isWeekend)
            )
            .frame(width: size, height: size)
            .background {
                if cell.isToday {
                    Circle().fill(DashboardDesign.accent)
                } else if cell.busyLevel > 0 {
                    RoundedRectangle(cornerRadius: 6, style: .continuous).fill(busyFill(cell.busyLevel))
                }
            }
            .frame(maxWidth: .infinity)
    }
}
