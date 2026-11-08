import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct InfiniteDayStripView: View {
    let selectedYear: Int
    let selectedMonth: Int
    let selectedDay: Int
    /// Date keys ("year-month-day") of days that have at least one item.
    let itemDateKeys: Set<String>
    let onDaySelected: (Int, Int, Int) -> Void

    // ±365 days centred on today
    private static let range = -365...365
    private let todayDate = Calendar.current.startOfDay(for: Date())

    private var selectedId: String { "iday-\(selectedYear)-\(selectedMonth)-\(selectedDay)" }

    private func date(for offset: Int) -> Date {
        Calendar.current.date(byAdding: .day, value: offset, to: todayDate) ?? todayDate
    }

    private func components(for offset: Int) -> (year: Int, month: Int, day: Int, weekday: String) {
        let d = date(for: offset)
        let cal = Calendar.current
        let c = cal.dateComponents([.year, .month, .day], from: d)
        let fmt = DateFormatter()
        fmt.dateFormat = "EEE"
        return (c.year ?? 0, c.month ?? 0, c.day ?? 0, fmt.string(from: d))
    }

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 4) {
                    ForEach(Self.range, id: \.self) { offset in
                        let c = components(for: offset)
                        let isSelected = c.year == selectedYear && c.month == selectedMonth && c.day == selectedDay
                        let isToday = offset == 0
                        let dateKey = "\(c.year)-\(c.month)-\(c.day)"
                        let hasItems = itemDateKeys.contains(dateKey)

                        InfiniteDayChip(
                            weekday: c.weekday,
                            day: c.day,
                            isSelected: isSelected,
                            isToday: isToday,
                            hasItems: hasItems
                        )
                        .id("iday-\(c.year)-\(c.month)-\(c.day)")
                        .onTapGesture { onDaySelected(c.year, c.month, c.day) }
                    }
                }
                .padding(.horizontal, 8)
            }
            .frame(height: 72)
            .onAppear {
                proxy.scrollTo(selectedId, anchor: .center)
            }
            .onChange(of: selectedId) { _, newId in
                withAnimation(.easeInOut(duration: 0.25)) {
                    proxy.scrollTo(newId, anchor: .center)
                }
            }
        }
    }
}

#Preview("Agenda day strip") {
    InfiniteDayStripView(
        selectedYear: 2026,
        selectedMonth: 8,
        selectedDay: 20,
        itemDateKeys: ["2026-8-20"],
        onDaySelected: { _, _, _ in }
    )
}
