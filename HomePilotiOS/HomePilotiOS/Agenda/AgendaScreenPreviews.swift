import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

#Preview {
    NavigationStack {
        AgendaScreen(viewModel: MockAgendaViewModel())
            .navigationTitle("Agenda")
            .navigationBarTitleDisplayMode(.large)
    }
}
