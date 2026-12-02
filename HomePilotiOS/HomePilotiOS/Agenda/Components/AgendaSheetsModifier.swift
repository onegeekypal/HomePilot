import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AgendaSheetsModifier: ViewModifier {
    @Binding var activeSheet: AgendaScreen.ActiveSheet?
    let viewModel:          AgendaViewModel
    let createItemSheet:    AgendaCreateItemSheet
    let calendarName:       (AgendaItem) -> String?
    let onCompleteTodo:     (AgendaItem.Todo) -> Void

    func body(content: Content) -> some View {
        content
            .sheet(item: $activeSheet) { sheet in
                switch sheet {
                case .monthPicker:
                    AgendaMonthPickerSheet(
                        selectedYear:  viewModel.selectedYear,
                        selectedMonth: viewModel.selectedMonth,
                        selectedDay:   viewModel.selectedDay,
                        onSelectDate: { y, m, d in
                            viewModel.selectDate(year: Int32(y), month: Int32(m), day: Int32(d))
                            activeSheet = nil
                        }
                    )
                case .createItem:
                    createItemSheet
                case .itemDetail(let item):
                    AgendaEventDetailSheet(
                        item: item,
                        calendarName: calendarName(item),
                        onCompleteTodo: onCompleteTodo
                    )
                }
            }
    }
}

// ── AgendaObserversModifier ────────────────────────────────────────────────────────────
// Holds all onChange/onAppear observers to reduce type-checker burden in body.
