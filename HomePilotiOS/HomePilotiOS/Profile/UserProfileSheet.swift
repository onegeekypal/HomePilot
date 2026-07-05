import KMPObservableViewModelSwiftUI
import KMPNativeCoroutinesAsync
import NukeUI
import SwiftUI
import shared

// MARK: - User Avatar View

/// Circular avatar that shows an async image loaded from [url], or falls back to
/// the user's initials (or a generic person icon when no name is available).
struct UserAvatarView: View {
    let name: String?
    let imageUrl: URL?
    let size: CGFloat

    init(name: String?, imageUrl: URL?, size: CGFloat = 44) {
        self.name = name
        self.imageUrl = imageUrl
        self.size = size
    }

    private var initials: String {
        guard let name, !name.isEmpty else { return "" }
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return String(name.prefix(2)).uppercased()
    }

    var body: some View {
        ZStack {
            if let url = imageUrl {
                LazyImage(url: url) { state in
                    if let image = state.image {
                        image
                            .resizable()
                            .scaledToFill()
                    } else {
                        initialsOrIcon
                    }
                }
            } else {
                initialsOrIcon
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
    }

    @ViewBuilder
    private var initialsOrIcon: some View {
        if initials.isEmpty {
            Circle()
                .fill(Color.secondary.opacity(0.25))
                .overlay(
                    Image(systemName: "person")
                        .font(.system(size: size * 0.45))
                        .foregroundStyle(.secondary)
                )
        } else {
            Circle()
                .fill(Color.accentColor.gradient)
                .overlay(
                    Text(initials)
                        .font(.system(size: size * 0.36, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white)
                )
        }
    }
}

// MARK: - Badge View

private struct BadgeView: View {
    let label: String
    let color: Color

    var body: some View {
        Text(label)
            .font(.caption2.weight(.semibold))
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(color.opacity(0.15), in: Capsule())
            .foregroundStyle(color)
    }
}

// MARK: - User Profile Sheet

/// Bottom sheet presenting:
///   • Logged-in user identity (avatar, name, role badges)
///   • Home Assistant connection settings (moved from the old Profile tab)
struct UserProfileSheet: View {
    @StateViewModel var profileViewModel: ProfileViewModel
    @StateViewModel var homeViewModel: HomeViewModel
    @StateViewModel var appViewModel: AuthViewModel
    @StateViewModel private var discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @StateViewModel private var agendaSettingsViewModel: AgendaSettingsViewModel = AgendaSettingsViewModel()

    @State private var isPresentingDiscovery = false
    @State private var showLogoutConfirmation = false
    @Environment(\.dismiss) private var dismiss

    // ── Computed helpers ──────────────────────────────────────────────────────

    // Resolved avatar URL — sourced from the shared ViewModel to avoid duplicating
    // the base-URL + entity-picture-path construction logic.
    private var avatarUrl: URL? {
        profileViewModel.avatarUrl.flatMap { URL(string: $0) }
    }

    private var connectionStatus: String {
        switch homeViewModel.connectionState {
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
                                        BadgeView(label: "Owner", color: .orange)
                                    }
                                    if user.isAdmin {
                                        BadgeView(label: "Admin", color: .blue)
                                    }
                                    if user.mfaModules.contains(where: { $0.enabled }) {
                                        BadgeView(label: "2FA", color: .green)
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

                // ── Home Assistant connection section ─────────────────────
                if homeViewModel.isConfigured {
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
}

// MARK: - Agenda Settings Section

/// Inline settings section for agenda view and todos preferences.
private struct AgendaSettingsSection: View {
    let viewModel: AgendaSettingsViewModel

    // ── View mode selection ───────────────────────────────────────────────────

    private let viewModeOptions: [(label: String, key: String)] = [
        ("Day",    "SINGLE_DAY"),
        ("Week",   "WEEK"),
        ("Month",  "MONTH"),
        ("Year",   "YEAR"),
        ("Agenda", "AGENDA"),
    ]

    /// Returns the selection tag for the current view-mode row.
    /// "persist" maps to the sentinel value "PERSIST".
    private func viewModeTag(_ prefs: AgendaPreferences) -> String {
        prefs.persistViewMode ? "PERSIST" : prefs.defaultViewModeKey
    }

    /// Returns the selection tag for the current show-todos row.
    /// "persist" maps to "PERSIST"; otherwise "true"/"false".
    private func showTodosTag(_ prefs: AgendaPreferences) -> String {
        if prefs.persistShowTodos { return "PERSIST" }
        return prefs.defaultShowTodos ? "true" : "false"
    }

    private var prefs: AgendaPreferences { viewModel.preferences }

    var body: some View {
        Section {
            // ── Default view mode ─────────────────────────────────────────
            Picker("Default view", selection: Binding(
                get: { viewModeTag(prefs) },
                set: { tag in
                    if tag == "PERSIST" {
                        viewModel.setPersistViewMode()
                    } else {
                        viewModel.setDefaultViewMode(modeKey: tag)
                    }
                }
            )) {
                ForEach(viewModeOptions, id: \.key) { option in
                    Text(option.label).tag(option.key)
                }
                Divider()
                Label("Remember last", systemImage: "arrow.counterclockwise")
                    .tag("PERSIST")
            }

            // ── Show to-dos ───────────────────────────────────────────────
            Picker("Show To-Dos", selection: Binding(
                get: { showTodosTag(prefs) },
                set: { tag in
                    if tag == "PERSIST" {
                        viewModel.setPersistShowTodos()
                    } else {
                        viewModel.setDefaultShowTodos(value: tag == "true")
                    }
                }
            )) {
                Text("Always on").tag("true")
                Text("Always off").tag("false")
                Divider()
                Label("Remember last", systemImage: "arrow.counterclockwise")
                    .tag("PERSIST")
            }
        } header: {
            Text("Agenda")
        } footer: {
            Text("These preferences apply the next time you open the app.")
                .font(.footnote)
        }
    }
}

// MARK: - Previews

#Preview("Configured user") {
    UserProfileSheet(
        profileViewModel: MockProfileViewModel(),
        homeViewModel: MockHomeViewModel(),
        appViewModel: MockAuthViewModel()
    )
}

#Preview("Not configured") {
    UserProfileSheet(
        profileViewModel: MockProfileViewModel(),
        homeViewModel: MockHomeViewModel(),
        appViewModel: MockAuthViewModel()
    )
}
