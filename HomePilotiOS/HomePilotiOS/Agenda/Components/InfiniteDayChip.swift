import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct InfiniteDayChip: View {
    let weekday: String
    let day: Int
    let isSelected: Bool
    let isToday: Bool
    let hasItems: Bool

    var body: some View {
        VStack(spacing: 2) {
            Text(isToday ? "Today" : weekday)
                .font(.system(size: 11, weight: isToday ? .semibold : .regular))
                .foregroundStyle(isSelected ? .white : isToday ? Color.accentColor : .secondary)

            Text("\(day)")
                .font(.system(size: 18, weight: isSelected || isToday ? .bold : .regular))
                .foregroundStyle(isSelected ? .white : isToday ? Color.accentColor : .primary)

            Circle()
                .fill(
                    isSelected
                        ? (isToday || hasItems ? Color.white : Color.clear)
                        : (hasItems ? Color.accentColor : Color.clear)
                )
                .frame(width: 5, height: 5)
        }
        .frame(width: 52)
        .padding(.vertical, 6)
        .background(isSelected ? Color.accentColor : Color.clear)
        .overlay(
            RoundedRectangle(cornerRadius: 12)
                .stroke(isToday && !isSelected ? Color.accentColor : Color.clear, lineWidth: 1.25)
        )
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

#Preview("Selected day") {
    InfiniteDayChip(weekday: "Wed", day: 20, isSelected: true, isToday: true, hasItems: true)
        .padding()
}
