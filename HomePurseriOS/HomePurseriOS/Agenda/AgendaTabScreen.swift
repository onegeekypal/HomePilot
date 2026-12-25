import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct AgendaTabScreen: View {
    @StateViewModel private var agendaViewModel: AgendaViewModel = AgendaViewModel()

    let profileName: String?
    let profileAvatarUrl: URL?
    let connectionState: ConnectionState
    let onShowProfile: () -> Void

    var body: some View {
        AgendaScreen(
            viewModel: agendaViewModel,
            profileName: profileName,
            profileAvatarUrl: profileAvatarUrl,
            connectionState: connectionState,
            onShowProfile: onShowProfile
        )
    }
}
