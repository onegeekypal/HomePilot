import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct MainPageView: View {
    enum Tab: Int, CaseIterable, Identifiable {
        case home, registries, servers, messages, profile
        var id: Int { rawValue }
        var title: LocalizedStringKey {
            switch self {
            case .home: return "Home"
            case .registries: return "Registries"
            case .servers: return "Servers"
            case .messages: return "Messages"
            case .profile: return "Profile"
            }
        }
        var systemImage: String {
            switch self {
            case .home: return "house"
            case .registries: return "square.grid.2x2"
            case .servers: return "antenna.radiowaves.left.and.right"
            case .messages: return "envelope"
            case .profile: return "person"
            }
        }
        var accessibilityLabel: String {
            switch self {
            case .home: return "Home Tab"
            case .registries: return "Registries Tab"
            case .servers: return "Servers Tab"
            case .messages: return "Messages Tab"
            case .profile: return "Profile Tab"
            }
        }
    }
    @State var selectedTab: Tab
    @StateViewModel var homeViewModel: HomeViewModel
    @StateViewModel var discoveryViewModel: DiscoveryViewModel

    private var tabViews: [Tab: AnyView] {
        [
            .home: AnyView(HomeView(homeViewModel: homeViewModel)),
            .registries: AnyView(RegistriesView(homeViewModel: homeViewModel)),
            .servers: AnyView(DiscoveryScreen(viewModel: discoveryViewModel)),
            .messages: AnyView(Text("Messages").font(.largeTitle)),
            .profile: AnyView(Text("Profile").font(.largeTitle))
        ]
    }
    

    var body: some View {
        if #available(iOS 18.0, *) {
            TabView(selection: $selectedTab) {
                ForEach(Tab.allCases) { tab in
                    tabViews[tab]
                        .tag(tab)
                        .tabItem {
                            Image(systemName: tab.systemImage)
                            Text(tab.title)
                        }
                        .accessibilityLabel(tab.accessibilityLabel)
                }
            }
            .tabViewStyle(.sidebarAdaptable)
        } else {
            TabView(selection: $selectedTab) {
                ForEach(Tab.allCases) { tab in
                    tabViews[tab]
                        .tag(tab)
                        .tabItem {
                            Image(systemName: tab.systemImage)
                            Text(tab.title)
                        }
                        .accessibilityLabel(tab.accessibilityLabel)
                }
            }
            .tabViewStyle(.automatic)
        }
    }
}

struct MainPageView_Previews: PreviewProvider {
    static var previews: some View {
        Group {
            MainPageView(selectedTab: .home, homeViewModel: MockHomeViewModel(), discoveryViewModel: MockDiscoveryViewModel())
            MainPageView(selectedTab: .registries, homeViewModel: MockHomeViewModel(), discoveryViewModel: MockDiscoveryViewModel())
            MainPageView(selectedTab: .servers, homeViewModel: MockHomeViewModel(), discoveryViewModel: MockDiscoveryViewModel())
            MainPageView(selectedTab: .messages, homeViewModel: MockHomeViewModel(), discoveryViewModel: MockDiscoveryViewModel())
            MainPageView(selectedTab: .profile, homeViewModel: MockHomeViewModel(), discoveryViewModel: MockDiscoveryViewModel())
        }
    }
}
