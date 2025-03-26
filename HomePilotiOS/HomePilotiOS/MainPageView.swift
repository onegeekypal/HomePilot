import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct MainPageView: View {
    @State private var selectedTab = 0

    var body: some View {
        TabView(selection: $selectedTab) {
            HomeView(homeViewModel: HomeViewModel())
                .tag(0)
                .tabItem {
                    Image(systemName: "house")
                    Text("Home")
                }

            Text("Search")
                .font(.largeTitle)
                .tag(1)
                .tabItem {
                    Image(systemName: "magnifyingglass")
                    Text("Search")
                }

            Text("Notifications")
                .font(.largeTitle)
                .tag(2)
                .tabItem {
                    Image(systemName: "bell")
                    Text("Notifications")
                }

            Text("Messages")
                .font(.largeTitle)
                .tag(3)
                .tabItem {
                    Image(systemName: "envelope")
                    Text("Messages")
                }

            Text("Profile")
                .font(.largeTitle)
                .tag(4)
                .tabItem {
                    Image(systemName: "person")
                    Text("Profile")
                }
        }
    }
}

#Preview {
    MainPageView()
}

