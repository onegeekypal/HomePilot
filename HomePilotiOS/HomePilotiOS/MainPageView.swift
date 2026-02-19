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
    
    private var tabViews: [Tab: AnyView] {
        [
            .home: AnyView(HomeView(homeViewModel: HomeViewModel())),
            .registries: AnyView(RegistriesView(homeViewModel: HomeViewModel())),
            .servers: AnyView(DiscoveryScreen(viewModel: DiscoveryViewModel(repository: DiscoveryRepositoryImpl(service: MdnsDiscoveryServiceImpl()), scanDurationMillis: 12000))),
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
            MainPageView(selectedTab: .home)
            MainPageView(selectedTab: .registries)
            MainPageView(selectedTab: .servers)
            MainPageView(selectedTab: .messages)
            MainPageView(selectedTab: .profile)
        }
    }
}
