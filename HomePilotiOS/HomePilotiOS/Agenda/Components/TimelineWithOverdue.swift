import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct TimelineWithOverdue: View {
    let agendaItems: [AgendaItem]
    let overdueItems: [AgendaItem.Todo]
    let selectedYear: Int32
    let selectedMonth: Int32
    let selectedDay: Int32
    let onCompleteTodo: (AgendaItem.Todo) -> Void

    private var allDayItems: [AgendaItem] {
        agendaItems.filter { item in
            switch item {
            case let e as AgendaItem.Event: return e.isAllDay
            case let t as AgendaItem.Todo:  return t.isAllDay
            default: return false
            }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            if !overdueItems.isEmpty || !allDayItems.isEmpty {
                DayTopBannerView(
                    overdueItems: overdueItems,
                    allDayItems: allDayItems,
                    onCompleteTodo: onCompleteTodo
                )
                Divider()
            }
            AgendaDayTimelineView(
                agendaItems: agendaItems,
                selectedYear:  selectedYear,
                selectedMonth: selectedMonth,
                selectedDay:   selectedDay,
                onCompleteTodo: onCompleteTodo,
                showAllDayBanner: false
            )
        }
    }
}

#Preview("Empty agenda timeline") {
    TimelineWithOverdue(
        agendaItems: [],
        overdueItems: [],
        selectedYear: 2026,
        selectedMonth: 8,
        selectedDay: 20,
        onCompleteTodo: { _ in }
    )
}
