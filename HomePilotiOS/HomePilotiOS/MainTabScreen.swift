import KMPObservableViewModelSwiftUI
@preconcurrency import KMPNativeCoroutinesAsync
import Foundation
import SwiftUI
@preconcurrency import shared

struct MainTabScreen: View {
    enum Tab: Int, CaseIterable, Identifiable {
        case dashboard, agenda, registries, messages
        var id: Int { rawValue }
        var title: LocalizedStringKey {
            switch self {
            case .dashboard:   return "Dashboard"
            case .agenda:      return "Agenda"
            case .registries:  return "Registries"
            case .messages:    return "Messages"
            }
        }
        var systemImage: String {
            switch self {
            case .dashboard:   return "rectangle.3.group"
            case .agenda:      return "calendar"
            case .registries:  return "square.grid.2x2"
            case .messages:    return "envelope"
            }
        }
        var accessibilityLabel: String {
            switch self {
            case .dashboard:   return "Dashboard Tab"
            case .agenda:      return "Agenda Tab"
            case .registries:  return "Registries Tab"
            case .messages:    return "Messages Tab"
            }
        }
    }

    @State var selectedTab: Tab
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @StateViewModel var dashboardViewModel: DashboardViewModel
    @StateViewModel var appViewModel: AuthViewModel
    @StateViewModel var profileViewModel: ProfileViewModel

    // Re-auth state — separate DiscoveryViewModel so the re-auth sheet is independent
    // of the one in UserProfileSheet.
    @StateViewModel private var reauthDiscoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @State private var showReauthAlert = false
    @State private var showReauthDiscovery = false
    @State private var showProfileSheet = false
    @State private var confirmReauthDashboardChanges = false

    // Resolved avatar URL — sourced from the shared ViewModel to avoid duplicating
    // the base-URL + entity-picture-path construction logic.
    private var avatarUrl: URL? {
        profileViewModel.avatarUrl.flatMap { URL(string: $0) }
    }

    // One stable account item contains profile and connection controls.
    @ToolbarContentBuilder
    private var avatarToolbarItem: some ToolbarContent {
        connectionToolbarItem
        ToolbarItem(placement: .topBarTrailing) {
            ProfileAvatarButton(
                name: profileViewModel.currentUser?.name,
                imageUrl: avatarUrl,
                size: 34,
                action: { showProfileSheet = true }
            )
        }
    }

    private var connectionToolbarItem: some ToolbarContent {
        ToolbarItem(placement: .topBarLeading) {
            Button("Connections") { showProfileSheet = true }
                .accessibilityHint("Choose a saved account or local and remote address")
        }
    }

    var body: some View {
        TabView(selection: $selectedTab) {
                    // ── Dashboard ──────────────────────────────────────────
                    NavigationStack {
                        Group {
                            if homeAssistantViewModel.isConfigured {
                                DashboardPagesScreen(
                                    dashboardViewModel: dashboardViewModel,
                                    profileName: profileViewModel.currentUser?.name,
                                    profileAvatarUrl: avatarUrl,
                                    connectionState: homeAssistantViewModel.connectionState,
                                    onReconnect: { homeAssistantViewModel.reconnect() },
                                    onShowProfile: { showProfileSheet = true }
                                )
                            } else if homeAssistantViewModel.hasCompletedSessionRestore {
                                NotConfiguredView()
                            } else {
                                ProgressView("Loading dashboard…")
                                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                                    .accessibilityIdentifier("dashboardLoading")
                            }
                        }
                            .toolbar {
                                if homeAssistantViewModel.isConfigured { connectionToolbarItem }
                                if !homeAssistantViewModel.isConfigured {
                                    avatarToolbarItem
                                }
                            }
                            .toolbarBackground(.hidden, for: .navigationBar)
                            .containerBackground(for: .navigation) { AppBackgroundView() }
                    }
                    .tag(Tab.dashboard)
                    .tabItem {
                        Image(systemName: Tab.dashboard.systemImage)
                        Text(Tab.dashboard.title)
                    }

                    // ── Agenda ─────────────────────────────────────────────
                    NavigationStack {
                        Group {
                            if selectedTab == .agenda {
                                AgendaTabScreen(
                                    profileName: profileViewModel.currentUser?.name,
                                    profileAvatarUrl: avatarUrl,
                                    connectionState: homeAssistantViewModel.connectionState,
                                    onShowProfile: { showProfileSheet = true }
                                )
                            } else {
                                Color.clear
                            }
                        }
                        .navigationTitle("Agenda")
                        .toolbar { connectionToolbarItem }
                        .navigationBarTitleDisplayMode(.inline)
                        .toolbarBackground(.hidden, for: .navigationBar)
                        .containerBackground(for: .navigation) { AppBackgroundView() }
                    }
                    .tag(Tab.agenda)
                    .tabItem {
                        Image(systemName: Tab.agenda.systemImage)
                        Text(Tab.agenda.title)
                    }

                    // ── Registries ─────────────────────────────────────────
                    NavigationStack {
                        RegistriesView(homeAssistantViewModel: homeAssistantViewModel)
                            .navigationTitle("Registries")
                            .navigationBarTitleDisplayMode(.large)
                            .toolbarBackground(.hidden, for: .navigationBar)
                            .containerBackground(for: .navigation) { AppBackgroundView() }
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
                            if homeAssistantViewModel.isConfigured {
                                Text("Messages").font(.largeTitle)
                            } else {
                                NotConfiguredView()
                            }
                        }
                        .navigationTitle("Messages")
                        .navigationBarTitleDisplayMode(.large)
                        .toolbarBackground(.hidden, for: .navigationBar)
                        .containerBackground(for: .navigation) { AppBackgroundView() }
                        .toolbar { avatarToolbarItem }
                    }
                    .tag(Tab.messages)
                    .tabItem {
                        Image(systemName: Tab.messages.systemImage)
                        Text(Tab.messages.title)
                    }
                    }
                    .tabViewStyle(.sidebarAdaptable)
        .ignoresSafeArea(edges: .bottom)
        .onChange(of: homeAssistantViewModel.connectionState) { _, state in
            guard state is ConnectionState.Connected else { return }
            Task {
                let _ = try? await asyncFunction(for: profileViewModel.loadProfile())
            }
        }
        // ── Hydrate profile first, then let HA data loading start ───────────
        .task {
            let _ = try? await asyncFunction(for: profileViewModel.hydrateCachedProfile())
            await MainActor.run {
                homeAssistantViewModel.startSessionRestore()
            }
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
                if dashboardViewModel.pageState.isEditing && dashboardViewModel.pageState.canUndo {
                    confirmReauthDashboardChanges = true
                } else {
                    dashboardViewModel.cancelPageEditing()
                    openReauthDiscovery()
                }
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
        .confirmationDialog(
            "Save dashboard changes?",
            isPresented: $confirmReauthDashboardChanges,
            titleVisibility: .visible
        ) {
            Button("Save and Continue") {
                Task {
                    let saved = (try? await asyncFunction(for: dashboardViewModel.finishPageEditing())) == true
                    if saved {
                        confirmReauthDashboardChanges = false
                        openReauthDiscovery()
                    }
                }
            }
            Button("Discard and Continue", role: .destructive) {
                dashboardViewModel.cancelPageEditing()
                confirmReauthDashboardChanges = false
                openReauthDiscovery()
            }
            Button("Keep Editing", role: .cancel) {
                confirmReauthDashboardChanges = false
            }
        } message: {
            Text(
                dashboardViewModel.pageState.error
                    ?? "Finish dashboard editing before logging in again."
            )
        }
        // ── Re-auth discovery sheet ────────────────────────────────────────
        .sheet(isPresented: $showReauthDiscovery) {
            DiscoveryScreen(viewModel: reauthDiscoveryViewModel, appViewModel: appViewModel) {
                showReauthDiscovery = false
            }
        }
        // ── Profile sheet ──────────────────────────────────────────────────
        .sheet(isPresented: $showProfileSheet) {
            UserProfileSheet(
                profileViewModel: profileViewModel,
                homeAssistantViewModel: homeAssistantViewModel,
                appViewModel: appViewModel,
                dashboardViewModel: dashboardViewModel
            )
        }
    }

    private func openReauthDiscovery() {
        appViewModel.clearReauthRequired()
        showReauthDiscovery = true
    }
}
