import KMPObservableViewModelSwiftUI
@preconcurrency import KMPNativeCoroutinesAsync
import Nuke
import NukeUI
import SwiftUI
@preconcurrency import shared

private struct AddressRequest: Identifiable {
    let id = UUID()
    let connectionId: String
    var routeId: String? = nil
    var endpoint = ""
}

private enum ProfileModal: Identifiable {
    case discovery
    case address(AddressRequest)

    var id: String {
        switch self {
        case .discovery: return "discovery"
        case .address(let request): return request.id.uuidString
        }
    }
}

private struct ConnectionDetail: View {
    @StateViewModel var model: AuthViewModel
    let connectionId: String
    var change: (@escaping () -> Void) -> Void
    var addAddress: (AddressRequest) -> Void
    var signIn: () -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var editingName = false
    @State private var removing = false
    @State private var signingOut = false
    @State private var name = ""

    private var connection: ConnectionRecord? {
        model.connections.first { $0.id.value == connectionId }
    }

    var body: some View {
        List {
            if let connection {
                Section {
                    LabeledContent("Account", value: connection.accountName)
                    LabeledContent("Sign-in", value: connection.grant == nil ? "Needed" : "Saved")
                    Button("Rename connection") { name = connection.displayName; editingName = true }
                }
                Section {
                    ForEach(connection.routes, id: \.id.value) { route in
                        VStack(alignment: .leading, spacing: Theme.Space.x8) {
                            HStack {
                                Text(route.endpoint).textSelection(.enabled)
                                Spacer(minLength: Theme.Space.x8)
                                if model.selectedConnectionId == connectionId,
                                   connection.selectedRouteId?.value == route.id.value {
                                    Image(systemName: "checkmark.circle.fill")
                                        .foregroundStyle(.tint).accessibilityLabel("Current address")
                                }
                            }
                            if route.endpoint.hasPrefix("http://") {
                                Label("Unencrypted HTTP", systemImage: "exclamationmark.shield")
                                    .font(.hpCaption).foregroundStyle(Color.hpTextSecondary)
                            }
                            let actions = dynamicTypeSize.isAccessibilitySize
                                ? AnyLayout(VStackLayout(alignment: .leading, spacing: Theme.Space.x8))
                                : AnyLayout(HStackLayout(spacing: Theme.Space.x8))
                            actions {
                                HPButton(route.permitsCredentials() ? "Use address" : "Review address", variant: .secondary) {
                                    if route.permitsCredentials() {
                                        let routeId = route.id.value
                                        change { model.selectConnection(id: connectionId, routeId: routeId) }
                                    } else {
                                        addAddress(AddressRequest(connectionId: connectionId, routeId: route.id.value, endpoint: route.endpoint))
                                    }
                                }.disabled(connection.grant == nil)
                                HPButton("Remove", variant: .destructive) {
                                    let routeId = route.id.value
                                    change { model.removeRoute(id: connectionId, routeId: routeId) }
                                }
                            }
                        }.padding(.vertical, Theme.Space.x4)
                    }
                    HPButton("Add address", systemImage: "plus", variant: .secondary) {
                        addAddress(AddressRequest(connectionId: connectionId))
                    }
                    .disabled(connection.grant == nil)
                } header: {
                    SectionHeader("Addresses").textCase(nil)
                } footer: {
                    Text("Only one address is used at a time. Adding an address shares this account’s existing sign-in.")
                }
                Section {
                    if connection.grant == nil {
                        Button("Sign in") { change(signIn) }
                    } else {
                        Button("Sign out", role: .destructive) { signingOut = true }
                    }
                    Button("Remove connection", role: .destructive) { removing = true }
                }
                if let message = model.connectionMessage {
                    Section {
                        Text(message).font(.hpCallout)
                        Button("Dismiss message") { model.clearConnectionMessage() }
                    }
                }
            } else {
                Text("This connection is no longer saved.").foregroundStyle(Color.hpTextSecondary)
            }
        }
        .disabled(model.managingConnection)
        .navigationTitle(connection?.displayName ?? "Connection")
        .navigationBarTitleDisplayMode(.inline)
        .alert("Connection name", isPresented: $editingName) {
            TextField("Name", text: $name)
            Button("Save") { model.renameConnection(id: connectionId, name: name) }
            Button("Cancel", role: .cancel) {}
        }
        .confirmationDialog("Remove this connection?", isPresented: $removing, titleVisibility: .visible) {
            Button("Remove connection", role: .destructive) {
                change { model.removeConnection(id: connectionId) }
            }
        } message: {
            Text("Removes this saved sign-in and its addresses. Local layouts are retained. Nothing in Home Assistant is deleted.")
        }
        .confirmationDialog("Sign out of this connection?", isPresented: $signingOut, titleVisibility: .visible) {
            Button("Sign out", role: .destructive) {
                change { model.signOutConnection(id: connectionId) }
            }
        } message: {
            Text("Removes this account’s saved sign-in and private caches. Addresses and layouts are retained. Server revocation may fail offline.")
        }
    }
}

private struct AddressEditor: View {
    let request: AddressRequest
    var submit: (String, Bool) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var address: String
    @State private var local = true
    @State private var approved = false

    init(request: AddressRequest, submit: @escaping (String, Bool) -> Void) {
        self.request = request
        self.submit = submit
        _address = State(initialValue: request.endpoint)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("Home Assistant address") {
                    TextField("https://home.example:8123", text: $address)
                        .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
                        .disabled(request.routeId != nil)
                        .accessibilityIdentifier("connectionAddressField")
                        .onChange(of: address) { _, _ in approved = false }
                    Toggle("Local address", isOn: $local).disabled(request.routeId != nil)
                }
                Section {
                    Toggle("I trust this exact address", isOn: $approved)
                } footer: {
                    Text("This destination receives your existing sign-in. Approve only an address you trust for the same Home Assistant account. HTTP exposes tokens, data and commands on the network.")
                }
            }
            .navigationTitle(request.routeId == nil ? "Add address" : "Review address")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Approve") {
                        submit(address.trimmingCharacters(in: .whitespacesAndNewlines), local)
                    }.disabled(!approved || address.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
            }
        }
        .presentationDetents([.large])
    }
}

struct UserProfileSheet: View {
    private enum PendingConnectionAction {
        case reconfigure
        case operation(() -> Void)
    }

    @StateViewModel var profileViewModel: ProfileViewModel
    @StateViewModel var homeAssistantViewModel: HomeAssistantViewModel
    @StateViewModel var appViewModel: AuthViewModel
    @StateViewModel var dashboardViewModel: DashboardViewModel
    @StateViewModel private var discoveryViewModel: DiscoveryViewModel = DiscoveryViewModel()
    @StateViewModel private var agendaSettingsViewModel: AgendaSettingsViewModel = AgendaSettingsViewModel()

    @State private var modal: ProfileModal?
    @State private var afterModalDismiss: (() -> Void)?
    @State private var pendingConnectionAction: PendingConnectionAction?
    @StateViewModel private var backgroundViewModel: BackgroundViewModel = BackgroundViewModel()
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
        profileViewModel.personState?.presenceState == "home" ? .hpText : .hpTextSecondary
    }

    private var appVersion: String {
        Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
    }

    // ── Body ──────────────────────────────────────────────────────────────────

    var body: some View {
        NavigationStack {
            List {
                // ── User identity section ─────────────────────────────────
                if let user = profileViewModel.currentUser {
                    Section {
                        HStack(spacing: Theme.Space.x16) {
                            UserAvatarView(
                                name: user.name,
                                imageUrl: avatarUrl,
                                size: 64
                            )

                            VStack(alignment: .leading, spacing: Theme.Space.x8) {
                                Text(user.name)
                                    .font(.hpTitle)

                                // Role & MFA badges
                                HStack(spacing: Theme.Space.x8) {
                                    if user.isOwner {
                                        UserRoleBadgeView(label: "Owner")
                                    }
                                    if user.isAdmin {
                                        UserRoleBadgeView(label: "Admin")
                                    }
                                    if user.mfaModules.contains(where: { $0.enabled }) {
                                        UserRoleBadgeView(label: "2FA")
                                    }
                                }

                                // Presence
                                if let label = presenceLabel {
                                    HStack(spacing: Theme.Space.x4) {
                                        Circle()
                                            .fill(presenceColor)
                                            .frame(width: 8, height: 8)
                                        Text(label)
                                            .font(.hpCaption)
                                            .foregroundStyle(Color.hpTextSecondary)
                                    }
                                }
                            }
                        }
                        .padding(.vertical, Theme.Space.x8)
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
                                .foregroundStyle(Color.hpTextSecondary)
                        }
                    }
                } else {
                    // Not configured / no user
                    Section {
                        Label("Not signed in", systemImage: "person.slash")
                            .foregroundStyle(Color.hpTextSecondary)
                    }
                }

                // ── Agenda settings section ───────────────────────────────
                AgendaSettingsSection(viewModel: agendaSettingsViewModel)

                Section {
                    ForEach(appViewModel.connections, id: \.id.value) { connection in
                        NavigationLink {
                            ConnectionDetail(
                                model: appViewModel,
                                connectionId: connection.id.value,
                                change: { requestConnectionChange(.operation($0)) },
                                addAddress: { request in
                                    requestConnectionChange(.operation { modal = .address(request) })
                                },
                                signIn: { modal = .discovery }
                            )
                        } label: {
                            ListRow(
                                connection.displayName,
                                subtitle: connection.accountName + (connection.grant == nil ? " · Sign-in needed" : "")
                            ) {
                                if appViewModel.selectedConnectionId == connection.id.value {
                                    Text("Current").font(.hpCaption)
                                }
                            }
                        }
                    }
                    HPButton("Add connection", systemImage: "plus", variant: .secondary) {
                        requestConnectionChange(.reconfigure)
                    }
                    .disabled(appViewModel.managingConnection)
                } header: {
                    SectionHeader("Connections").textCase(nil)
                }
                if appViewModel.cacheCleanupPending || appViewModel.credentialCleanupPending || appViewModel.connectionMessage != nil {
                    Section("Connection notices") {
                        if appViewModel.cacheCleanupPending {
                            Text("Cached profile or agenda data may remain on this device. Unlock it and retry.")
                            Button("Retry cached data cleanup") { appViewModel.retryCacheCleanup() }
                        }
                        if appViewModel.credentialCleanupPending {
                            Text("Protected credentials may remain on this device. Unlock it and retry.")
                            Button("Retry credential cleanup") { appViewModel.retryCredentialCleanup() }
                        }
                        if let message = appViewModel.connectionMessage {
                            Text(message)
                            Button("Dismiss message") { appViewModel.clearConnectionMessage() }
                        }
                    }.disabled(appViewModel.managingConnection)
                }

                Section("Appearance") {
                    Picker("Appearance", selection: Binding(
                        get: { backgroundViewModel.state.preferences.appearance },
                        set: { backgroundViewModel.setAppearance(appearance: $0) }
                    )) {
                        ForEach([AppAppearance.system, .light, .dark], id: \.self) { option in
                            Text(option.title).tag(option)
                        }
                    }
                    .accessibilityIdentifier("profileAppearancePicker")
                    NavigationLink {
                        BackgroundSettingsScreen(viewModel: backgroundViewModel)
                    } label: {
                        LabeledContent("Background", value: backgroundViewModel.state.preferences.style.title)
                    }
                    .accessibilityIdentifier("profileBackgroundPicker")
                }

                // ── Home Assistant connection section ─────────────────────
                if homeAssistantViewModel.isConfigured {
                    Section("Home Assistant") {
                        ListRow("Integration connected", systemImage: "checkmark.circle.fill")

                        LabeledContent("Status", value: connectionStatus)

                        HPButton("Reconnect", variant: .secondary) {
                            homeAssistantViewModel.restartSession()
                        }

                    }
                } else {
                    Section("Home Assistant") {
                        ListRow("Not configured", systemImage: "exclamationmark.triangle.fill", tint: .hpTextSecondary)

                        HPButton("Set Up Home Assistant") {
                            requestConnectionChange(.reconfigure)
                        }
                    }
                }

                // ── About section ─────────────────────────────────────────
                Section("About") {
                    LabeledContent("HomePurser", value: appVersion)
                    NavigationLink("Open source licences") { OpenSourceLicencesScreen() }
                        .accessibilityIdentifier("openSourceLicencesButton")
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
        .task { appViewModel.refreshConnections() }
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
                    let saved = (try? await asyncFunction(for: dashboardViewModel.finishPageEditing())) == true
                    if saved {
                        pendingConnectionAction = nil
                        performConnectionAction(action)
                    }
                }
            }
            Button("Discard and Continue", role: .destructive) {
                guard let action = pendingConnectionAction else { return }
                dashboardViewModel.cancelPageEditing()
                pendingConnectionAction = nil
                performConnectionAction(action)
            }
            Button("Keep Editing", role: .cancel) { pendingConnectionAction = nil }
        } message: {
            Text(
                dashboardViewModel.pageState.error
                    ?? "Finish dashboard editing before changing Home Assistant connection."
            )
        }
        .sheet(item: $modal, onDismiss: {
            let action = afterModalDismiss
            afterModalDismiss = nil
            action?()
        }) { destination in
            switch destination {
            case .discovery:
                DiscoveryScreen(viewModel: discoveryViewModel, appViewModel: appViewModel) {
                    modal = nil
                }
            case .address(let request):
                AddressEditor(request: request) { endpoint, local in
                    // Snapshot the destination before any deferred dashboard-save action.
                    let action = {
                        if let routeId = request.routeId {
                            appViewModel.approveRoute(id: request.connectionId, routeId: routeId, httpConsent: true)
                        } else {
                            appViewModel.addRoute(id: request.connectionId, endpoint: endpoint, local: local, httpConsent: true)
                        }
                    }
                    afterModalDismiss = { requestConnectionChange(.operation(action)) }
                    modal = nil
                }
            }
        }
    }

    private func requestConnectionChange(_ action: PendingConnectionAction) {
        if dashboardViewModel.pageState.isEditing && dashboardViewModel.pageState.canUndo {
            pendingConnectionAction = action
        } else {
            dashboardViewModel.cancelPageEditing()
            performConnectionAction(action)
        }
    }

    private func performConnectionAction(_ action: PendingConnectionAction) {
        switch action {
        case .reconfigure:
            modal = .discovery
        case .operation(let action):
            action()
        }
    }
}
