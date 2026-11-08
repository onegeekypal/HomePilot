import KMPObservableViewModelSwiftUI
@preconcurrency import KMPNativeCoroutinesAsync
import Nuke
import NukeUI
import SwiftUI
@preconcurrency import shared
struct UserProfileSheet: View {
    private enum PendingConnectionAction {
        case reconfigure
        case remove
    }

    @StateViewModel var profileViewModel: ProfileViewModel
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @StateViewModel var appViewModel: AuthViewModel
    @StateViewModel var dashboardViewModel: DashboardViewModel
    @StateViewModel private var discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @StateViewModel private var agendaSettingsViewModel: AgendaSettingsViewModel = AgendaSettingsViewModel()

    @State private var isPresentingDiscovery = false
    @State private var showLogoutConfirmation = false
    @State private var pendingConnectionAction: PendingConnectionAction?
    @AppStorage(AppBackgroundPreference.storageKey) private var rawBackgroundPreset = ""
    @AppStorage(AppBackgroundPreference.legacyStorageKey) private var legacyBackgroundStyle = ""
    @Environment(\.dismiss) private var dismiss

    // ── Computed helpers ──────────────────────────────────────────────────────

    // Resolved avatar URL — sourced from the shared ViewModel to avoid duplicating
    // the base-URL + entity-picture-path construction logic.
    private var avatarUrl: URL? {
        profileViewModel.avatarUrl.flatMap { URL(string: $0) }
    }

    private var connectionStatus: String {
        switch homeAssistantViewModel.connectionState {
        case is ConnectionState.Connected:   return "Connected"
        case is ConnectionState.Connecting:  return "Connecting…"
        case is ConnectionState.DataLoading: return "Loading data…"
        case is ConnectionState.Error:       return "Connection error"
        default:                             return "Disconnected"
        }
    }

    private var presenceLabel: String? {
        guard let state = profileViewModel.personState?.presenceState else { return nil }
        switch state {
        case "home":     return "Home"
        case "not_home": return "Away"
        default:         return state.replacingOccurrences(of: "_", with: " ").capitalized
        }
    }

    private var presenceColor: Color {
        profileViewModel.personState?.presenceState == "home" ? .green : .secondary
    }

    // ── Body ──────────────────────────────────────────────────────────────────

    var body: some View {
        NavigationStack {
            List {
                // ── User identity section ─────────────────────────────────
                if let user = profileViewModel.currentUser {
                    Section {
                        HStack(spacing: 16) {
                            UserAvatarView(
                                name: user.name,
                                imageUrl: avatarUrl,
                                size: 64
                            )

                            VStack(alignment: .leading, spacing: 6) {
                                Text(user.name)
                                    .font(.title3.weight(.semibold))

                                // Role & MFA badges
                                HStack(spacing: 6) {
                                    if user.isOwner {
                                        UserRoleBadgeView(label: "Owner", color: .orange)
                                    }
                                    if user.isAdmin {
                                        UserRoleBadgeView(label: "Admin", color: .blue)
                                    }
                                    if user.mfaModules.contains(where: { $0.enabled }) {
                                        UserRoleBadgeView(label: "2FA", color: .green)
                                    }
                                }

                                // Presence
                                if let label = presenceLabel {
                                    HStack(spacing: 4) {
                                        Circle()
                                            .fill(presenceColor)
                                            .frame(width: 8, height: 8)
                                        Text(label)
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                }
                            }
                        }
                        .padding(.vertical, 8)
                    }

                    // Auth provider
                    if let cred = user.credentials.first {
                        Section("Account") {
                            LabeledContent(
                                "Sign-in method",
                                value: cred.authProviderType
                                    .replacingOccurrences(of: "_", with: " ")
                                    .capitalized
                            )
                        }
                    }

                } else if profileViewModel.isLoading {
                    Section {
                        HStack {
                            ProgressView()
                            Text("Loading profile…")
                                .foregroundStyle(.secondary)
                        }
                    }
                } else {
                    // Not configured / no user
                    Section {
                        Label("Not signed in", systemImage: "person.slash")
                            .foregroundStyle(.secondary)
                    }
                }

                // ── Agenda settings section ───────────────────────────────
                AgendaSettingsSection(viewModel: agendaSettingsViewModel)

                Section("Appearance") {
                    NavigationLink {
                        AppBackgroundPicker()
                    } label: {
                        LabeledContent("Background", value: selectedBackground.title)
                    }
                    .accessibilityIdentifier("profileBackgroundPicker")
                }

                // ── Home Assistant connection section ─────────────────────
                if homeAssistantViewModel.isConfigured {
                    Section("Home Assistant") {
                        Label("Integration connected", systemImage: "checkmark.circle.fill")
                            .foregroundStyle(.green)

                        LabeledContent("Status", value: connectionStatus)

                        Button("Reconnect") {
                            homeAssistantViewModel.restartSession()
                        }

                        Button("Reconfigure") {
                            requestConnectionChange(.reconfigure)
                        }
                    }

                    Section {
                        Button("Remove Integration", role: .destructive) {
                            requestConnectionChange(.remove)
                        }
                    } footer: {
                        Text("Removes all saved credentials. You will need to set up the integration again.")
                    }
                } else {
                    Section("Home Assistant") {
                        Label("Not configured", systemImage: "exclamationmark.triangle.fill")
                            .foregroundStyle(.secondary)

                        Button("Set Up Home Assistant") {
                            isPresentingDiscovery = true
                        }
                    }
                }
            }
            .navigationTitle("Profile")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .confirmationDialog(
            "Save dashboard changes?",
            isPresented: Binding(
                get: { pendingConnectionAction != nil },
                set: { if !$0 { pendingConnectionAction = nil } }
            ),
            titleVisibility: .visible
        ) {
            Button("Save and Continue") {
                guard let action = pendingConnectionAction else { return }
                Task {
                    let saved = (try? await asyncFunction(for: dashboardViewModel.saveEditing())) == true
                    if saved {
                        pendingConnectionAction = nil
                        performConnectionAction(action)
                    }
                }
            }
            Button("Discard and Continue", role: .destructive) {
                guard let action = pendingConnectionAction else { return }
                dashboardViewModel.cancelEditing()
                pendingConnectionAction = nil
                performConnectionAction(action)
            }
            Button("Keep Editing", role: .cancel) { pendingConnectionAction = nil }
        } message: {
            Text(
                dashboardViewModel.editorState.saveError
                    ?? "Finish dashboard editing before changing Home Assistant connection."
            )
        }
        .confirmationDialog(
            "Remove Integration?",
            isPresented: $showLogoutConfirmation,
            titleVisibility: .visible
        ) {
            Button("Remove", role: .destructive) {
                profileViewModel.clearProfile()
                appViewModel.logout()
                dismiss()
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("This will disconnect from Home Assistant and delete all saved credentials.")
        }
        .sheet(isPresented: $isPresentingDiscovery) {
            DiscoveryScreen(
                viewModel: discoveryViewModel,
                showsAuthInfoSheet: false
            ) { server, token in
                isPresentingDiscovery = false
                let capturedServer = server
                let capturedToken = token
                Task { @MainActor in
                    appViewModel.configure(server: capturedServer, token: capturedToken)
                }
            }
        }
    }

    private func requestConnectionChange(_ action: PendingConnectionAction) {
        if dashboardViewModel.uiState.isEditing && dashboardViewModel.uiState.hasDraftChanges {
            pendingConnectionAction = action
        } else {
            dashboardViewModel.cancelEditing()
            performConnectionAction(action)
        }
    }

    private func performConnectionAction(_ action: PendingConnectionAction) {
        switch action {
        case .reconfigure:
            isPresentingDiscovery = true
        case .remove:
            showLogoutConfirmation = true
        }
    }

    private var selectedBackground: AppBackgroundPreset {
        AppBackgroundPreference.resolve(
            rawValue: rawBackgroundPreset,
            legacyValue: legacyBackgroundStyle
        )
    }
}
