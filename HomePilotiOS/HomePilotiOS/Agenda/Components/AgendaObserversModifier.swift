import KMPNativeCoroutinesAsync
import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AgendaObserversModifier: ViewModifier {
    let viewModel:          AgendaViewModel
    let appleService:       AppleCalendarService
    @Binding var calendarEntityIds:  [String]
    @Binding var todoEntityIds:      [String]
    @Binding var hiddenCalendarIds:  Set<String>
    @Binding var latchedCreateError: String?
    let onRefreshApple: () -> Void
    let onUpdateMerged: () -> Void

    private var createErrorPresented: Binding<Bool> {
        Binding(
            get: { latchedCreateError != nil },
            set: { isPresented in
                if !isPresented {
                    latchedCreateError = nil
                    viewModel.clearCreateError()
                }
            }
        )
    }

    func body(content: Content) -> some View {
        content
            .onAppear {
                calendarEntityIds = viewModel.calendarEntityIds
                todoEntityIds     = viewModel.todoEntityIds
                hiddenCalendarIds = Set(viewModel.hiddenCalendarIds)
                onRefreshApple()
            }
            .onChange(of: viewModel.createError) { _, newValue in
                if let msg = newValue { latchedCreateError = msg }
            }
            .onChange(of: viewModel.calendarEntityIds) { _, ids in calendarEntityIds = ids }
            .onChange(of: viewModel.todoEntityIds)     { _, ids in todoEntityIds     = ids }
            .onChange(of: viewModel.hiddenCalendarIds)  { _, ids in hiddenCalendarIds = Set(ids) }
            .onChange(of: viewModel.selectedYear)      { _, _ in onRefreshApple() }
            .onChange(of: viewModel.selectedMonth)     { _, _ in onRefreshApple() }
            .onChange(of: viewModel.selectedDay)       { _, _ in onRefreshApple() }
            .onChange(of: viewModel.viewMode)          { _, _ in onRefreshApple() }
            .onChange(of: hiddenCalendarIds)           { _, _ in onRefreshApple() }
            .onChange(of: viewModel.agendaItems)       { _, _ in onUpdateMerged() }
            .onChange(of: viewModel.agendaListItems)   { _, _ in onUpdateMerged() }
            .onChange(of: appleService.authorizationStatus) { _, status in
                if appleService.hasAccess { onRefreshApple() }
            }
            .alert(
                "Could not complete action",
                isPresented: createErrorPresented,
                presenting: latchedCreateError
            ) { _ in
                Button("OK") { latchedCreateError = nil; viewModel.clearCreateError() }
            } message: { msg in
                Text(msg)
            }
    }
}

// ── Year mode wrapper (adds prev/next year nav above the grid) ─────────────────
