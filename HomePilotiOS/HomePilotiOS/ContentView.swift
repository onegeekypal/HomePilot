import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct ContentView: View {
    @StateViewModel var homeViewModel: HomeViewModel = HomeViewModel()
    @StateViewModel var appViewModel: AuthViewModel = AuthViewModel()

    var body: some View {
        MainPageView(
            selectedTab: .home,
            homeViewModel: homeViewModel,
            appViewModel: appViewModel
        )
    }
}

//#Preview {
//    ContentView()
//}
