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
    /// Reads device events for the view model's current window.
    let onRefreshApple: () -> Void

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
            // Window changes reach the screen through `deviceEventWindow`; here only access.
            .onChange(of: appleService.authorizationStatus) { _, _ in onRefreshApple() }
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
