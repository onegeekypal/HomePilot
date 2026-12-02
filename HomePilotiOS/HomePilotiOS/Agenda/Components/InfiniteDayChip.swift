import SwiftUI

/// One day in the Day view's strip: weekday over a number. The selected day gets a filled
/// accent circle, today an accent-coloured number, and a dot marks days with items.
struct InfiniteDayChip: View {
    let weekday: String
    let day: Int
    let isSelected: Bool
    let isToday: Bool
    let hasItems: Bool
    var isWeekend = false

    @ScaledMetric(relativeTo: .body) private var circle: CGFloat = 36

    private var numberColor: Color {
        if isSelected { return .white }
        if isToday { return DashboardDesign.accent }
        return isWeekend ? .secondary : .primary
    }

    var body: some View {
        VStack(spacing: 4) {
            Text(weekday.uppercased())
                .font(AgendaDesign.weekday)
                .foregroundStyle(isToday ? DashboardDesign.accent : .secondary)

            Text("\(day)")
                .font(AgendaDesign.dayNumber.monospacedDigit())
                .foregroundStyle(numberColor)
                .frame(width: circle, height: circle)
                .background {
                    if isSelected {
                        Circle().fill(isToday ? AgendaDesign.nowLine : DashboardDesign.accent)
                    }
                }

            Circle()
                .fill(hasItems ? Color.secondary.opacity(0.6) : .clear)
                .frame(width: 5, height: 5)
        }
        .frame(minWidth: 40, maxWidth: .infinity)
        .padding(.vertical, 4)
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(weekday) \(day)\(isToday ? ", today" : "")\(hasItems ? ", has events" : "")")
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
    }
}

#Preview("Selected day") {
    HStack {
        InfiniteDayChip(weekday: "Wed", day: 20, isSelected: true, isToday: true, hasItems: true)
        InfiniteDayChip(weekday: "Thu", day: 21, isSelected: false, isToday: false, hasItems: true)
        InfiniteDayChip(weekday: "Sat", day: 23, isSelected: false, isToday: false, hasItems: false, isWeekend: true)
    }
    .padding()
}
