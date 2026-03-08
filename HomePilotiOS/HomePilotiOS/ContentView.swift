import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct ContentView: View {
    @StateViewModel var homeViewModel: HomeViewModel = HomeViewModel()
    @StateViewModel var discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()

    var body: some View {
        MainPageView(
            selectedTab: .home,
            homeViewModel: homeViewModel,
            discoveryViewModel: discoveryViewModel
        )
    }
}

//#Preview {
//    ContentView()
//}
