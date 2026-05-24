import KMPObservableViewModelSwiftUI
import SwiftUI
import shared

struct MainPageView: View {
    enum Tab: Int, CaseIterable, Identifiable {
        case home, registries, messages, profile
        var id: Int { rawValue }
        var title: LocalizedStringKey {
            switch self {
            case .home: return "Home"
            case .registries: return "Registries"
            case .messages: return "Messages"
            case .profile: return "Profile"
            }
        }
        var systemImage: String {
            switch self {
            case .home: return "house"
            case .registries: return "square.grid.2x2"
            case .messages: return "envelope"
            case .profile: return "person"
            }
        }
        var accessibilityLabel: String {
            switch self {
            case .home: return "Home Tab"
            case .registries: return "Registries Tab"
            case .messages: return "Messages Tab"
            case .profile: return "Profile Tab"
            }
        }
    }
    @State var selectedTab: Tab
    @StateViewModel var homeViewModel: HomeViewModel
    @StateViewModel var appViewModel: AuthViewModel

    // Re-auth state — separate DiscoveryViewModel so the re-auth sheet is independent
    // of the one in ProfileSettingsView.
    @StateViewModel private var reauthDiscoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @State private var showReauthAlert = false
    @State private var showReauthDiscovery = false

    private var tabViews: [Tab: AnyView] {
        [
            .home: AnyView(HomeView(homeViewModel: homeViewModel)),
            .registries: AnyView(RegistriesView(homeViewModel: homeViewModel)),
            .messages: AnyView(
                Group {
                    if homeViewModel.isConfigured {
                        Text("Messages").font(.largeTitle)
                    } else {
                        NotConfiguredView()
                    }
                }
            ),
            .profile: AnyView(ProfileSettingsView(homeViewModel: homeViewModel, appViewModel: appViewModel)),
        ]
    }


    var body: some View {
        Group {
            if #available(iOS 18.0, *) {
                TabView(selection: $selectedTab) {
                    ForEach(Tab.allCases) { tab in
                        tabViews[tab]
                            .tag(tab)
                            .tabItem {
                                Image(systemName: tab.systemImage)
                                Text(tab.title)
                            }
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
                    }
                }
                .tabViewStyle(.automatic)
            }
        }
        // ── Session-expired alert ──────────────────────────────────────────
        // Shown from any tab so the user is never blocked by an invisible dialog.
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
    }
}

struct MainPageView_Previews: PreviewProvider {
    static var previews: some View {
        Group {
            MainPageView(selectedTab: .home, homeViewModel: MockHomeViewModel(), appViewModel: MockAuthViewModel())
            MainPageView(selectedTab: .registries, homeViewModel: MockHomeViewModel(), appViewModel: MockAuthViewModel())
            MainPageView(selectedTab: .messages, homeViewModel: MockHomeViewModel(), appViewModel: MockAuthViewModel())
            MainPageView(selectedTab: .profile, homeViewModel: MockHomeViewModel(), appViewModel: MockAuthViewModel())
        }
    }
}

private struct ProfileSettingsView: View {
    @StateViewModel var homeViewModel: HomeViewModel
    @StateViewModel var appViewModel: AuthViewModel
    @StateViewModel private var discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @State private var isPresentingDiscovery = false
    @State private var showLogoutConfirmation = false

    private var connectionStatus: String {
        switch homeViewModel.connectionState {
        case is ConnectionState.Connected:    return "Connected"
        case is ConnectionState.Connecting:   return "Connecting…"
        case is ConnectionState.DataLoading:  return "Loading data…"
        case is ConnectionState.Error:        return "Connection error"
        default:                              return "Disconnected"
        }
    }

    var body: some View {
        NavigationStack {
            List {
                if homeViewModel.isConfigured {
                    // ── Configured state ──────────────────────────────────
                    Section("Home Assistant") {
                        Label("Integration connected", systemImage: "checkmark.circle.fill")
                            .foregroundStyle(.green)

                        LabeledContent("Status", value: connectionStatus)

                        Button("Reconnect") {
                            homeViewModel.restartSession()
                        }

                        Button("Reconfigure") {
                            isPresentingDiscovery = true
                        }
                    }

                    Section {
                        Button("Remove Integration", role: .destructive) {
                            showLogoutConfirmation = true
                        }
                    } footer: {
                        Text("Removes all saved credentials. You will need to set up the integration again.")
                    }
                } else {
                    // ── Not configured state ──────────────────────────────
                    Section("Home Assistant") {
                        Label("Not configured", systemImage: "exclamationmark.triangle.fill")
                            .foregroundStyle(.secondary)

                        Button("Set Up Home Assistant") {
                            isPresentingDiscovery = true
                        }
                        .accessibilityIdentifier("profileSetupConnectionButton")
                    }
                }
            }
            .navigationTitle("Profile")
        }
        .confirmationDialog(
            "Remove Integration?",
            isPresented: $showLogoutConfirmation,
            titleVisibility: .visible
        ) {
            Button("Remove", role: .destructive) {
                appViewModel.logout()
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This will disconnect from Home Assistant and delete all saved credentials.")
        }
        .sheet(isPresented: $isPresentingDiscovery) {
            // showsAuthInfoSheet is false: we handle the authenticated callback
            // ourselves and don't want DiscoveryScreen trying to push its own
            // debug sheet while this parent sheet is being dismissed.
            DiscoveryScreen(
                viewModel: discoveryViewModel,
                showsAuthInfoSheet: false
            ) { server, token in
                // 1. Dismiss the sheet first so SwiftUI can complete the
                //    dismiss animation without a competing sheet open attempt.
                isPresentingDiscovery = false
                // 2. Defer configure() to a new Task so Kotlin StateFlow
                //    emissions don't race with the active dismiss animation.
                let capturedServer = server
                let capturedToken = token
                Task { @MainActor in
                    appViewModel.configure(server: capturedServer, token: capturedToken)
                }
            }
        }
    }
}
