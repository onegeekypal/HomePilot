import SwiftUI

// ─────────────────────────────────────────────────────────────────────────────
// AgendaMonthPickerSheet — compact month grid sheet for date navigation
// ─────────────────────────────────────────────────────────────────────────────
//
// Tapping a day calls onSelectDate and dismisses the sheet.
// The month/year header has prev/next arrows to navigate months.
// ─────────────────────────────────────────────────────────────────────────────

struct AgendaMonthPickerSheet: View {
    let selectedYear: Int32
    let selectedMonth: Int32
    let selectedDay: Int32
    let onSelectDate: (_ year: Int, _ month: Int, _ day: Int) -> Void

    @State private var displayYear: Int
    @State private var displayMonth: Int

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 7)
    private let weekdayLabels = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]

    init(
        selectedYear: Int32,
        selectedMonth: Int32,
        selectedDay: Int32,
        onSelectDate: @escaping (_ year: Int, _ month: Int, _ day: Int) -> Void
    ) {
        self.selectedYear = selectedYear
        self.selectedMonth = selectedMonth
        self.selectedDay = selectedDay
        self.onSelectDate = onSelectDate
        _displayYear = State(initialValue: Int(selectedYear))
        _displayMonth = State(initialValue: Int(selectedMonth))
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // ── Month navigation header ────────────────────────────────
                HStack {
                    Button {
                        stepMonth(by: -1)
                    } label: {
                        Image(systemName: "chevron.left")
                            .frame(width: 40, height: 40)
                    }

                    Spacer()

                    Text(monthYearTitle)
                        .font(.title3.weight(.semibold))

                    Spacer()

                    Button {
                        stepMonth(by: 1)
                    } label: {
                        Image(systemName: "chevron.right")
                            .frame(width: 40, height: 40)
                    }
                }
                .padding(.horizontal, Theme.Space.x12)
                .padding(.top, Theme.Space.x8)

                Divider()
                    .padding(.top, Theme.Space.x8)

                // ── Weekday labels ─────────────────────────────────────────
                HStack(spacing: 0) {
                    ForEach(weekdayLabels, id: \.self) { label in
                        Text(label)
                            .font(.hpCaption)
                            .foregroundStyle(Color.hpTextSecondary)
                            .frame(maxWidth: .infinity)
                    }
                }
                .padding(.vertical, Theme.Space.x8)

                // ── Day grid ───────────────────────────────────────────────
                LazyVGrid(columns: columns, spacing: Theme.Space.x8) {
                    // Leading blank cells to offset to the correct weekday
                    ForEach(0..<leadingBlanks, id: \.self) { _ in
                        Color.clear.frame(height: 40)
                    }

                    ForEach(1...daysInMonth, id: \.self) { d in
                        let isSelected = d == Int(selectedDay)
                            && displayMonth == Int(selectedMonth)
                            && displayYear == Int(selectedYear)
                        let isToday = isCurrentDay(day: d)

                        Button {
                            onSelectDate(displayYear, displayMonth, d)
                        } label: {
                            Text("\(d)")
                                .font(.hpCallout.weight(isSelected || isToday ? .bold : .regular))
                                .frame(width: 36, height: 36)
                                .foregroundStyle(isSelected ? Color.hpOnAccent : Color.hpText)
                                .background(
                                    Group {
                                        if isSelected {
                                            Circle().fill(Color.accentColor)
                                        } else if isToday {
                                            Circle().stroke(Color.accentColor, lineWidth: 1.5)
                                        } else {
                                            Circle().fill(Color.clear)
                                        }
                                    }
                                )
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, Theme.Space.x12)

                Spacer()
            }
            .navigationTitle("Pick a date")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") {
                        onSelectDate(Int(selectedYear), Int(selectedMonth), Int(selectedDay))
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Today") {
                        let today = Calendar.current.dateComponents([.year, .month, .day], from: Date())
                        onSelectDate(today.year ?? Int(selectedYear), today.month ?? Int(selectedMonth), today.day ?? Int(selectedDay))
                    }
                }
            }
        }
        .presentationDetents([.medium])
        .presentationDragIndicator(.visible)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private var monthYearTitle: String {
        let formatter = DateFormatter()
        formatter.dateFormat = "MMMM yyyy"
        var components = DateComponents()
        components.year = displayYear
        components.month = displayMonth
        components.day = 1
        let date = Calendar.current.date(from: components) ?? Date()
        return formatter.string(from: date)
    }

    private var daysInMonth: Int {
        var components = DateComponents()
        components.year = displayYear
        components.month = displayMonth
        guard let date = Calendar.current.date(from: components),
              let range = Calendar.current.range(of: .day, in: .month, for: date) else {
            return 30
        }
        return range.count
    }

    /// Number of blank cells before day 1 (Monday = 0, Sunday = 6).
    private var leadingBlanks: Int {
        var components = DateComponents()
        components.year = displayYear
        components.month = displayMonth
        components.day = 1
        guard let firstDate = Calendar.current.date(from: components) else { return 0 }
        var calendar = Calendar(identifier: .gregorian)
        calendar.firstWeekday = 2 // Monday
        let weekday = calendar.component(.weekday, from: firstDate)
        // weekday: 1=Sun, 2=Mon, ..., 7=Sat → we want Mon=0 … Sun=6
        return (weekday + 5) % 7
    }

    private func isCurrentDay(day: Int) -> Bool {
        let today = Calendar.current.dateComponents([.year, .month, .day], from: Date())
        return today.year == displayYear && today.month == displayMonth && today.day == day
    }

    private func stepMonth(by delta: Int) {
        var components = DateComponents()
        components.year = displayYear
        components.month = displayMonth + delta
        components.day = 1
        if let date = Calendar.current.date(from: components) {
            let c = Calendar.current.dateComponents([.year, .month], from: date)
            displayYear = c.year ?? displayYear
            displayMonth = c.month ?? displayMonth
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Previews
// ─────────────────────────────────────────────────────────────────────────────

#Preview {
    AgendaMonthPickerSheet(
        selectedYear: 2026,
        selectedMonth: 5,
        selectedDay: 30,
        onSelectDate: { _, _, _ in }
    )
}
