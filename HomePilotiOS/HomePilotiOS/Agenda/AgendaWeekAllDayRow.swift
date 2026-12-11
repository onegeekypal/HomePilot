import SwiftUI
import shared

// The all-day row between the day headers and the Day/Week time grid. Each column shows
// up to two chips and a "+N more" button that opens the day.

struct WeekAllDayRow: View {
    let slots: [WeekDaySlot]
    let allDayItems: (WeekDaySlot) -> [AgendaItem]
    let dayColWidth: CGFloat
    let stripOffset: CGFloat
    let visibleWidth: CGFloat
    let onSelectDay: (Int, Int, Int) -> Void
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onSelectItem: (AgendaItem) -> Void

    var body: some View {
        ZStack(alignment: .topLeading) {
            HStack(alignment: .top, spacing: 0) {
                ForEach(slots, id: \.key) { slot in
                    WeekAllDayCell(
                        items: allDayItems(slot),
                        width: dayColWidth,
                        isPast: slot.isPastDay,
                        onShowDay: { onSelectDay(slot.year, slot.month, slot.day) },
                        onCompleteTodo: onCompleteTodo,
                        onSelectItem: onSelectItem
                    )
                }
            }
            .offset(x: stripOffset)
        }
        .frame(width: visibleWidth, alignment: .leading)
        .frame(minHeight: 28)
        .padding(.vertical, Theme.Space.x8)
        .clipped()
    }
}

private struct WeekAllDayCell: View {
    let items: [AgendaItem]
    let width: CGFloat
    let isPast: Bool
    let onShowDay: () -> Void
    let onCompleteTodo: (AgendaItem.Todo) -> Void
    let onSelectItem: (AgendaItem) -> Void

    private let maxVisible = 2

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            ForEach(items.prefix(maxVisible), id: \.id) { item in
                AgendaAllDayChip(
                    item: item,
                    font: .hpCaption2,
                    isPast: isPast,
                    onCompleteTodo: onCompleteTodo,
                    onSelect: onSelectItem
                )
            }
            if items.count > maxVisible {
                Button("+\(items.count - maxVisible) more", action: onShowDay)
                    .font(.hpCaption2.weight(.semibold))
                    .foregroundStyle(Color.hpTextSecondary)
                    .buttonStyle(.borderless)
                    .padding(.horizontal, Theme.Space.x8)
                    .accessibilityHint("Opens this day")
            }
        }
        .padding(.horizontal, 2)
        .frame(width: width, alignment: .leading)
    }
}
