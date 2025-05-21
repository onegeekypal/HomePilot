import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct MainPageView: View {
    @State private var selectedTab = 0
    
    private func tabItems() -> some View {
        Group {
            HomeView(homeViewModel: HomeViewModel())
                .tag(0)
                .tabItem {
                    Image(systemName: "house")
                    Text("Home")
                }

            Text("Notifications")
                .font(.largeTitle)
                .tag(1)
                .tabItem {
                    Image(systemName: "bell")
                    Text("Notifications")
                }

            Text("Messages")
                .font(.largeTitle)
                .tag(2)
                .tabItem {
                    Image(systemName: "envelope")
                    Text("Messages")
                }

            Text("Profile")
                .font(.largeTitle)
                .tag(3)
                .tabItem {
                    Image(systemName: "person")
                    Text("Profile")
                }
        }
    }
    


    var body: some View {
        if #available(iOS 18.0, *) {
            TabView(selection: $selectedTab) {
               tabItems()
            }
            .tabViewStyle(.sidebarAdaptable)
        } else {
            TabView(selection: $selectedTab) {
                tabItems()
            }
            .tabViewStyle(.automatic)
        }
    }
}

#Preview {
    MainPageView()
}
