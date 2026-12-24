import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

#Preview {
    NavigationStack {
        AgendaScreen(viewModel: MockAgendaViewModel())
            .navigationBarTitleDisplayMode(.inline)
            .containerBackground(for: .navigation) { HomeBackgroundView() }
    }
}
