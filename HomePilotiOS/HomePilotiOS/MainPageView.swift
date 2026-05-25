import KMPObservableViewModelSwiftUI
import KMPNativeCoroutinesAsync
import SwiftUI
import shared

struct MainPageView: View {
    enum Tab: Int, CaseIterable, Identifiable {
        case home, registries, messages
        var id: Int { rawValue }
        var title: LocalizedStringKey {
            switch self {
            case .home:        return "Home"
            case .registries:  return "Registries"
            case .messages:    return "Messages"
            }
        }
        var systemImage: String {
            switch self {
            case .home:        return "house"
            case .registries:  return "square.grid.2x2"
            case .messages:    return "envelope"
            }
        }
        var accessibilityLabel: String {
            switch self {
            case .home:        return "Home Tab"
            case .registries:  return "Registries Tab"
            case .messages:    return "Messages Tab"
            }
        }
    }

    @State var selectedTab: Tab
    @StateViewModel var homeViewModel: HomeViewModel
    @StateViewModel var appViewModel: AuthViewModel
    @StateViewModel var profileViewModel: ProfileViewModel

    // Re-auth state — separate DiscoveryViewModel so the re-auth sheet is independent
    // of the one in UserProfileSheet.
    @StateViewModel private var reauthDiscoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @State private var showReauthAlert = false
    @State private var showReauthDiscovery = false
    @State private var showProfileSheet = false

    // Resolved avatar URL — sourced from the shared ViewModel to avoid duplicating
    // the base-URL + entity-picture-path construction logic.
    private var avatarUrl: URL? {
        profileViewModel.avatarUrl.flatMap { URL(string: $0) }
    }

    // Toolbar content shared by every tab root — avatar button in the trailing slot.
    @ToolbarContentBuilder
    private var avatarToolbarItem: some ToolbarContent {
        ToolbarItem(placement: .navigationBarTrailing) {
            Button {
                showProfileSheet = true
            } label: {
                UserAvatarView(
                    name: profileViewModel.currentUser?.name,
                    imageUrl: avatarUrl,
                    size: 34
                )
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Profile")
        }
    }

    var body: some View {
        Group {
            if #available(iOS 18.0, *) {
                TabView(selection: $selectedTab) {
                    // ── Home ───────────────────────────────────────────────
                    NavigationStack {
                        HomeView(homeViewModel: homeViewModel)
                            .navigationTitle("Home")
                            .navigationBarTitleDisplayMode(.large)
                            .toolbarBackground(.hidden, for: .navigationBar)
                            .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.home)
                    .tabItem {
                        Image(systemName: Tab.home.systemImage)
                        Text(Tab.home.title)
                    }

                    // ── Registries ─────────────────────────────────────────
                    NavigationStack {
                        RegistriesView(homeViewModel: homeViewModel)
                            .navigationTitle("Registries")
                            .navigationBarTitleDisplayMode(.large)
                            .toolbarBackground(.hidden, for: .navigationBar)
                            .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.registries)
                    .tabItem {
                        Image(systemName: Tab.registries.systemImage)
                        Text(Tab.registries.title)
                    }

                    // ── Messages ───────────────────────────────────────────
                    NavigationStack {
                        Group {
                            if homeViewModel.isConfigured {
                                Text("Messages").font(.largeTitle)
                            } else {
                                NotConfiguredView()
                            }
                        }
                        .navigationTitle("Messages")
                        .navigationBarTitleDisplayMode(.large)
                        .toolbarBackground(.hidden, for: .navigationBar)
                        .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.messages)
                    .tabItem {
                        Image(systemName: Tab.messages.systemImage)
                        Text(Tab.messages.title)
                    }
                }
                .tabViewStyle(.sidebarAdaptable)
            } else {
                TabView(selection: $selectedTab) {
                    // ── Home ───────────────────────────────────────────────
                    NavigationStack {
                        HomeView(homeViewModel: homeViewModel)
                            .navigationTitle("Home")
                            .navigationBarTitleDisplayMode(.large)
                            .toolbarBackground(.hidden, for: .navigationBar)
                            .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.home)
                    .tabItem {
                        Image(systemName: Tab.home.systemImage)
                        Text(Tab.home.title)
                    }

                    // ── Registries ─────────────────────────────────────────
                    NavigationStack {
                        RegistriesView(homeViewModel: homeViewModel)
                            .navigationTitle("Registries")
                            .navigationBarTitleDisplayMode(.large)
                            .toolbarBackground(.hidden, for: .navigationBar)
                            .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.registries)
                    .tabItem {
                        Image(systemName: Tab.registries.systemImage)
                        Text(Tab.registries.title)
                    }

                    // ── Messages ───────────────────────────────────────────
                    NavigationStack {
                        Group {
                            if homeViewModel.isConfigured {
                                Text("Messages").font(.largeTitle)
                            } else {
                                NotConfiguredView()
                            }
                        }
                        .navigationTitle("Messages")
                        .navigationBarTitleDisplayMode(.large)
                        .toolbarBackground(.hidden, for: .navigationBar)
                        .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.messages)
                    .tabItem {
                        Image(systemName: Tab.messages.systemImage)
                        Text(Tab.messages.title)
                    }
                }
                .tabViewStyle(.automatic)
            }
        }
        .ignoresSafeArea(edges: .bottom)
        // ── Load profile eagerly so the top-bar avatar is always populated ─
        .task {
            let _ = try? await asyncFunction(for: profileViewModel.loadProfile())
        }
        // ── Session-expired alert ──────────────────────────────────────────
        .onChange(of: appViewModel.reauthRequired) { _, needsReauth in
            if needsReauth {
                showReauthAlert = true
            }
        }
        .alert("Session Expired", isPresented: $showReauthAlert) {
            Button("Log In Again") {
                showReauthAlert = false
                appViewModel.clearReauthRequired()
                showReauthDiscovery = true
            }
            Button("Dismiss", role: .cancel) {
                showReauthAlert = false
                appViewModel.clearReauthRequired()
            }
        } message: {
            Text(
                "Your session has expired or was revoked. " +
                "Please log in again to continue controlling your home."
            )
        }
        // ── Re-auth discovery sheet ────────────────────────────────────────
        .sheet(isPresented: $showReauthDiscovery) {
            DiscoveryScreen(
                viewModel: reauthDiscoveryViewModel,
                showsAuthInfoSheet: false
            ) { server, token in
                showReauthDiscovery = false
                let capturedServer = server
                let capturedToken = token
                Task { @MainActor in
                    appViewModel.configure(server: capturedServer, token: capturedToken)
                }
            }
        }
        // ── Profile sheet ──────────────────────────────────────────────────
        .sheet(isPresented: $showProfileSheet) {
            UserProfileSheet(
                profileViewModel: profileViewModel,
                homeViewModel: homeViewModel,
                appViewModel: appViewModel
            )
        }
    }
}

// MARK: - Previews

struct MainPageView_Previews: PreviewProvider {
    static var previews: some View {
        Group {
            MainPageView(
                selectedTab: .home,
                homeViewModel: MockHomeViewModel(),
                appViewModel: MockAuthViewModel(),
                profileViewModel: MockProfileViewModel()
            )
            MainPageView(
                selectedTab: .registries,
                homeViewModel: MockHomeViewModel(),
                appViewModel: MockAuthViewModel(),
                profileViewModel: MockProfileViewModel()
            )
            MainPageView(
                selectedTab: .messages,
                homeViewModel: MockHomeViewModel(),
                appViewModel: MockAuthViewModel(),
                profileViewModel: MockProfileViewModel()
            )
        }
    }
}
