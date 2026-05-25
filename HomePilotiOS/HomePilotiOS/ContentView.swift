import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct ContentView: View {
    @StateViewModel var homeViewModel: HomeViewModel = HomeViewModel()
    @StateViewModel var appViewModel: AuthViewModel = AuthViewModel()
    @StateViewModel var profileViewModel: ProfileViewModel = ProfileViewModel()

    var body: some View {
        MainPageView(
            selectedTab: .home,
            homeViewModel: homeViewModel,
            appViewModel: appViewModel,
            profileViewModel: profileViewModel
        )
    }
}

//#Preview {
//    ContentView()
//}
