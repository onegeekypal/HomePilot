import Foundation
import Network
import SwiftUI
import KMPObservableViewModelSwiftUI
import shared

struct DiscoveryScreen: View {
    @StateViewModel var viewModel: DiscoveryViewModel
    var showsAuthInfoSheet: Bool = true
    var onAuthenticated: ((DiscoveredServer, HAOAuthToken) -> Void)? = nil
    @StateObject private var bonjourBrowser = HomeAssistantBonjourBrowser()
    @State private var showError = false
    @State private var oauthAuthURL: URL? = nil
    @State private var showOAuthSheet = false
    @State private var showAuthInfoSheet = false
    @State private var manualURL = ""
    @State private var manualURLMessage: String?

    var body: some View {
        NavigationStack {
            Group {
                if bonjourBrowser.servers.isEmpty && !bonjourBrowser.isScanning {
                    VStack {
                        Spacer()
                        Text("No servers found")
                            .foregroundStyle(.secondary)
                        Text("Try again, or enter your Home Assistant URL below.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .multilineTextAlignment(.center)
                            .padding(.top, 4)
                        Spacer()
                    }
                } else {
                    List(bonjourBrowser.servers, id: \.id) { server in
                        Button {
                            startOAuth(for: server)
                        } label: {
                            DiscoveryRowView(server: server)
                        }
                        .buttonStyle(.plain)
                    }
                    .listStyle(.plain)
                }
            }
            .navigationTitle("Discover Servers")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Discover") {
                        bonjourBrowser.start()
                    }
                    .disabled(bonjourBrowser.isScanning)
                    .accessibilityIdentifier("discoverButton")
                }
            }
            .overlay {
                if bonjourBrowser.isScanning {
                    ProgressView()
                }
            }
            .safeAreaInset(edge: .bottom) {
                ManualServerEntry(
                    url: $manualURL,
                    message: $manualURLMessage,
                    onConnect: connectToManualServer
                )
            }
            // Tappable banner shown when auth succeeds
            .safeAreaInset(edge: .bottom) {
                if showsAuthInfoSheet, viewModel.uiState.authToken != nil {
                    Button {
                        showAuthInfoSheet = true
                    } label: {
                        Label("Authenticated — tap to view details", systemImage: "checkmark.shield.fill")
                            .font(.footnote.weight(.medium))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                            .frame(maxWidth: .infinity)
                            .background(Color.green, in: RoundedRectangle(cornerRadius: 10))
                            .padding(.horizontal, 16)
                            .padding(.bottom, 8)
                    }
                }
            }
            .alert("Error", isPresented: $showError, presenting: viewModel.uiState.error) { _ in
                Button("OK", role: .cancel) { showError = false }
            } message: { error in
                Text(error)
            }
            .onChange(of: viewModel.uiState.error) { _, newValue in
                showError = newValue != nil
            }
            .onChange(of: bonjourBrowser.error) { _, newValue in
                if let newValue {
                    manualURLMessage = newValue
                }
            }
            // Auth sheet — WKWebView login
            .sheet(isPresented: $showOAuthSheet, onDismiss: {
                if viewModel.uiState.pendingAuthServer != nil {
                    viewModel.cancelOAuth()
                }
            }) {
                if let url = oauthAuthURL,
                   let redirectURL = URL(string: viewModel.oAuthRedirectUri) {
                    HAOAuthWebView(
                        url: url,
                        redirectURL: redirectURL,
                        onCode: { code, state in
                            showOAuthSheet = false
                            viewModel.onOAuthCodeReceived(code: code, state: state)
                        },
                        onCancel: {
                            showOAuthSheet = false
                            viewModel.cancelOAuth()
                        }
                    )
                }
            }
            // Auth info debug sheet
            .sheet(isPresented: $showAuthInfoSheet) {
                if showsAuthInfoSheet, let token = viewModel.uiState.authToken {
                    AuthInfoView(
                        token: token,
                        server: viewModel.uiState.authenticatedServer
                    )
                }
            }
            // Auto-open info sheet after successful login
            .onChange(of: viewModel.uiState.authToken) { _, token in
                if let token, let server = viewModel.uiState.authenticatedServer {
                    onAuthenticated?(server, token)
                }
                if showsAuthInfoSheet, token != nil {
                    showAuthInfoSheet = true
                }
            }
            .task {
                bonjourBrowser.start()
            }
            .onDisappear {
                bonjourBrowser.stop()
            }
        }
    }

    private func startOAuth(for server: DiscoveredServer) {
        let urlString = viewModel.buildAuthorizationUrl(server: server)
        guard let url = URL(string: urlString) else { return }
        oauthAuthURL = url
        showOAuthSheet = true
    }

    private func connectToManualServer() {
        var enteredURL = manualURL.trimmingCharacters(in: .whitespacesAndNewlines)
        if !enteredURL.contains("://") {
            enteredURL = "http://\(enteredURL)"
        }
        guard let url = URLComponents(string: enteredURL),
              let scheme = url.scheme?.lowercased(),
              ["http", "https"].contains(scheme),
              let host = url.host, !host.isEmpty else {
            manualURLMessage = "Enter a complete Home Assistant URL, for example http://192.168.0.165:8123."
            return
        }

        let port = url.port ?? (scheme == "https" ? 443 : 80)
        let server = DiscoveredServer(
            id: "\(host):\(port)",
            name: "Manual server",
            host: host,
            port: Int32(port),
            addresses: [host],
            isSecure: scheme == "https"
        )
        manualURLMessage = nil
        startOAuth(for: server)
    }
}

private struct ManualServerEntry: View {
    @Binding var url: String
    @Binding var message: String?
    let onConnect: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Connect manually")
                .font(.footnote.weight(.semibold))
            HStack {
                TextField("http://192.168.x.x:8123", text: $url)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.URL)
                    .textFieldStyle(.roundedBorder)
                Button("Connect", action: onConnect)
                    .disabled(url.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            if let message {
                Text(message)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.bar)
    }
}

#Preview {
    DiscoveryScreen(viewModel: MockDiscoveryViewModel())
}

// MARK: - Auth info debug view

private struct AuthInfoView: View {
    let token: HAOAuthToken
    let server: DiscoveredServer?

    var body: some View {
        NavigationStack {
            List {
                if let server {
                    Section("Connected Server") {
                        InfoRow(label: "Name", value: server.name ?? "Unknown")
                        InfoRow(label: "Host", value: server.host)
                        InfoRow(label: "Port", value: "\(server.port)")
                        InfoRow(label: "Secure", value: server.isSecure ? "Yes" : "No")
                    }
                }

                Section("Token") {
                    InfoRow(label: "Type", value: token.tokenType)
                    if let exp = token.expiresIn {
                        InfoRow(label: "Expires in", value: "\(exp) s")
                    }
                    if let type = token.haAuthProviderType {
                        InfoRow(label: "Provider type", value: type)
                    }
                    if let id = token.haAuthProviderId {
                        InfoRow(label: "Provider ID", value: id)
                    }
                }

                Section("Access Token (first 20 chars)") {
                    Text(String(token.accessToken.prefix(20)) + "…")
                        .font(.system(.footnote, design: .monospaced))
                        .foregroundStyle(.secondary)
                        .textSelection(.enabled)
                }
            }
            .navigationTitle("Auth Info")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

private struct InfoRow: View {
    let label: String
    let value: String

    var body: some View {
        LabeledContent(label, value: value)
    }
}

@MainActor
private final class HomeAssistantBonjourBrowser: ObservableObject {
    @Published private(set) var servers: [DiscoveredServer] = []
    @Published private(set) var isScanning = false
    @Published private(set) var error: String?

    private var browser: NWBrowser?
    private var resolutionConnections: [NWEndpoint: NWConnection] = [:]
    private let queue = DispatchQueue(label: "pl.onegeekypal.homepilot.discovery")

    func start() {
        stop()
        error = nil
        isScanning = true

        #if targetEnvironment(simulator)
        addServer(
            host: "localhost",
            port: 8123,
            name: "Home Assistant (Simulator)",
            isSecure: false
        )
        #endif

        let browser = NWBrowser(
            for: .bonjour(type: "_home-assistant._tcp", domain: nil),
            using: .tcp
        )
        browser.stateUpdateHandler = { [weak self] state in
            Task { @MainActor in
                guard let self else { return }
                switch state {
                case .ready:
                    self.isScanning = false
                case .failed(let failure):
                    self.error = "Unable to browse the local network: \(failure.localizedDescription)"
                    self.isScanning = false
                case .cancelled:
                    self.isScanning = false
                default:
                    break
                }
            }
        }
        browser.browseResultsChangedHandler = { [weak self] results, _ in
            for result in results {
                Task { @MainActor in
                    self?.resolve(result.endpoint)
                }
            }
        }
        self.browser = browser
        browser.start(queue: queue)
    }

    func stop() {
        browser?.cancel()
        browser = nil
        resolutionConnections.values.forEach { $0.cancel() }
        resolutionConnections.removeAll()
        isScanning = false
    }

    private func resolve(_ endpoint: NWEndpoint) {
        guard resolutionConnections[endpoint] == nil else { return }

        let connection = NWConnection(to: endpoint, using: .tcp)
        resolutionConnections[endpoint] = connection
        connection.stateUpdateHandler = { [weak self, weak connection] state in
            guard case .ready = state, let connection else { return }
            guard case let .hostPort(host, port)? = connection.currentPath?.remoteEndpoint else {
                connection.cancel()
                return
            }
            let displayName: String?
            if case let .service(name, _, _, _) = endpoint {
                displayName = name
            } else {
                displayName = nil
            }
            Task { @MainActor in
                self?.addServer(
                    host: String(describing: host),
                    port: Int(port.rawValue),
                    name: displayName,
                    isSecure: false
                )
            }
            connection.cancel()
        }
        connection.start(queue: queue)
    }

    private func addServer(host: String, port: Int, name: String?, isSecure: Bool) {
        let server = DiscoveredServer(
            id: "\(host):\(port)",
            name: name,
            host: host,
            port: Int32(port),
            addresses: [host],
            isSecure: isSecure
        )
        if let index = servers.firstIndex(where: { $0.host == host && $0.port == server.port }) {
            servers[index] = server
        } else {
            servers.append(server)
        }
    }
}
