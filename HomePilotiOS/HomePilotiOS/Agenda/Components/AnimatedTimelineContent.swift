import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AnimatedTimelineContent: View {
    let key: String
    let swipeForward: Bool
    let agendaItems: [AgendaItem]
    let overdueItems: [AgendaItem.Todo]
    let selectedYear: Int32
    let selectedMonth: Int32
    let selectedDay: Int32
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    var body: some View {
        ZStack {
            TimelineWithOverdue(
                agendaItems: agendaItems,
                overdueItems: overdueItems,
                selectedYear: selectedYear,
                selectedMonth: selectedMonth,
                selectedDay: selectedDay,
                onCompleteTodo: onCompleteTodo
            )
            .id(key)
            .transition(.asymmetric(
                insertion: .move(edge: swipeForward ? .trailing : .leading),
                removal:   .move(edge: swipeForward ? .leading  : .trailing)
            ))
        }
        .clipped()
    }
}

#Preview("Empty animated timeline") {
    AnimatedTimelineContent(
        key: "empty",
        swipeForward: true,
        agendaItems: [],
        overdueItems: [],
        selectedYear: 2026,
        selectedMonth: 8,
        selectedDay: 20,
        onCompleteTodo: { _ in }
    )
}
