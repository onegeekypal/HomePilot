import Foundation
import SwiftUI
import KMPObservableViewModelSwiftUI
@preconcurrency import KMPNativeCoroutinesAsync
import shared

struct DiscoveryScreen: View {
    @StateViewModel var viewModel: DiscoveryViewModel
    @StateViewModel var appViewModel: AuthViewModel
    var onAuthenticated: () -> Void = {}
    @StateObject private var bonjourBrowser = HomeAssistantBonjourBrowser()
    @StateObject private var browser = NativeAuthorizationSession()
    @State private var manualURL = ""
    @State private var manualURLMessage: String?
    @State private var pendingHTTPServer: DiscoveredServer?
    @State private var showHTTPConsent = false
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        NavigationStack {
            Group {
                if dynamicTypeSize.isAccessibilitySize && showsEmptyState {
                    ScrollView {
                        VStack(spacing: Theme.Space.x24) {
                            connectionControls
                            emptyState(message: "Try discovery again or enter your Home Assistant URL above.")
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(.bottom, Theme.Space.x24)
                    }
                } else {
                    Group {
                        if showsEmptyState {
                            emptyState(message: "Try again, or enter your Home Assistant URL below.")
                        } else {
                            List(bonjourBrowser.servers, id: \.id) { server in
                                Button { requestAuthorization(server) } label: { DiscoveryRowView(server: server) }
                                    .buttonStyle(.plain)
                                    .accessibilityIdentifier("discoveredServer_\(server.id)")
                            }
                            .listStyle(.plain)
                        }
                    }
                    .safeAreaInset(edge: .bottom) { connectionControls }
                }
            }
            .navigationTitle("Discover Servers")
            .navigationBarTitleDisplayMode(dynamicTypeSize.isAccessibilitySize ? .inline : .automatic)
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button("Discover") { bonjourBrowser.start() }
                        .disabled(bonjourBrowser.isScanning)
                        .accessibilityIdentifier("discoverButton")
                }
            }
            .overlay { if bonjourBrowser.isScanning { ProgressView().allowsHitTesting(false) } }
            .confirmationDialog("Allow insecure HTTP?", isPresented: $showHTTPConsent, titleVisibility: .visible) {
                Button("Allow HTTP for this address") {
                    if let server = pendingHTTPServer { begin(server, approvedEndpoint: endpoint(server)) }
                    pendingHTTPServer = nil
                }
                Button("Cancel", role: .cancel) { pendingHTTPServer = nil }
            } message: {
                if let server = pendingHTTPServer {
                    Text("\(endpoint(server)) is unencrypted. Your sign-in and credentials may be exposed on the network. Continue only on a trusted network.")
                }
            }
            .onChange(of: bonjourBrowser.error) { _, value in if let value { manualURLMessage = value } }
            .task { bonjourBrowser.start() }
            .onDisappear {
                bonjourBrowser.stop()
                cancelAuthorization()
            }
        }
    }

    private var showsEmptyState: Bool {
        bonjourBrowser.servers.isEmpty && !bonjourBrowser.isScanning
    }

    private func emptyState(message: LocalizedStringKey) -> some View {
        EmptyStateView(systemImage: "network", title: "No servers found", message: message)
    }

    private var connectionControls: some View {
        VStack {
            if let candidate = appViewModel.authorization.candidate {
                VStack(alignment: .leading, spacing: Theme.Space.x8) {
                    SectionHeader("Confirm account")
                    Text("\(candidate.accountName) on \(candidate.serverName)")
                        .font(.hpBody)
                        .foregroundStyle(Color.hpText)
                    let actions = dynamicTypeSize.isAccessibilitySize
                        ? AnyLayout(VStackLayout(alignment: .leading, spacing: Theme.Space.x8))
                        : AnyLayout(HStackLayout(spacing: Theme.Space.x8))
                    actions {
                        HPButton("Cancel", variant: .secondary) { cancelAuthorization() }
                        HPButton("Use this account") {
                            Task {
                                if (try? await asyncFunction(for: appViewModel.confirmAuthorization(candidateId: candidate.id))) == true {
                                    onAuthenticated()
                                }
                            }
                        }
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(Theme.Space.x16)
                .cardSurface()
                .padding(.horizontal, Theme.Space.x16)
            }
            if let error = appViewModel.authorization.error {
                Text(error).font(.hpFootnote).foregroundStyle(Color.hpAttentionText)
            }
            if ["validating", "verifying"].contains(appViewModel.authorization.stage) {
                ProgressView("Signing in…")
                Button("Cancel") { cancelAuthorization() }
            }
            ManualServerEntryView(url: $manualURL, message: $manualURLMessage, onConnect: connectToManualServer)
        }
    }

    private func endpoint(_ server: DiscoveredServer) -> String {
        let raw = server.host.trimmingCharacters(in: CharacterSet(charactersIn: "[]"))
        let host = raw.contains(":") ? "[\(raw.replacingOccurrences(of: "%", with: "%25"))]" : raw
        return "\(server.isSecure ? "https" : "http")://\(host):\(server.port)"
    }

    private func requestAuthorization(_ server: DiscoveredServer) {
        if server.isSecure { begin(server, approvedEndpoint: nil) }
        else { pendingHTTPServer = server; showHTTPConsent = true }
    }

    private func begin(_ server: DiscoveredServer, approvedEndpoint: String?) {
        let client = (Bundle.main.object(forInfoDictionaryKey: "HomePilotOAuthClientID") as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        // Debug has no Associated Domains, so its callback is a custom URL scheme.
        #if DEBUG
        let platformPath = "ios-development"
        let setupMessage = "Sign-in is not set up in this Debug build. It needs an OAuth client ID page you host over HTTPS. See HomePilotiOS/OAUTH_DEPLOYMENT.md."
        #else
        let platformPath = "ios"
        let setupMessage = "Sign-in is unavailable. Configure the OAuth client ID and owned HTTPS callback domain in the iOS build settings."
        #endif
        let base = (Bundle.main.object(forInfoDictionaryKey: "HomePilotOAuthCallbackBase") as? String ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        guard !client.isEmpty, !base.isEmpty, !client.contains("$("), !base.contains("$(") else {
            manualURLMessage = setupMessage
            return
        }
        manualURLMessage = nil
        Task { @MainActor in
            guard let launch = try? await asyncFunction(for: appViewModel.beginAuthorization(server: server, clientId: client, callbackBase: base, platformPath: platformPath, approvedHttpEndpoint: approvedEndpoint)) else { return }
            guard let url = URL(string: launch.url), let callback = URL(string: launch.callbackUrl) else {
                manualURLMessage = "Could not open the sign-in browser. Check the OAuth configuration."
                try? await asyncFunction(for: appViewModel.cancelAuthorization())
                return
            }
            if !browser.start(url: url, callback: callback, completion: { callback in
                Task { @MainActor in
                    if let callback {
                        try? await asyncFunction(for: appViewModel.acceptAuthorizationCallback(url: callback.absoluteString))
                    } else {
                        try? await asyncFunction(for: appViewModel.cancelAuthorization())
                    }
                }
            }) {
                manualURLMessage = "Could not open the sign-in browser. Check the OAuth callback configuration."
                try? await asyncFunction(for: appViewModel.cancelAuthorization())
            }
        }
    }

    private func cancelAuthorization() {
        browser.cancel()
        Task { try? await asyncFunction(for: appViewModel.cancelAuthorization()) }
    }

    private func connectToManualServer() {
        var enteredURL = manualURL.trimmingCharacters(in: .whitespacesAndNewlines)
        if !enteredURL.contains("://") { enteredURL = "https://\(enteredURL)" }
        guard let url = URLComponents(string: enteredURL), let scheme = url.scheme?.lowercased(),
              ["http", "https"].contains(scheme), let host = url.host, !host.isEmpty,
              url.user == nil, url.password == nil, url.path.isEmpty, url.query == nil, url.fragment == nil else {
            manualURLMessage = "Enter a Home Assistant origin, for example https://home.example:8123. Local HTTP requires explicit approval."
            return
        }
        let port = url.port ?? (scheme == "https" ? 443 : 80)
        guard (1...65535).contains(port) else { manualURLMessage = "Enter a valid port."; return }
        let server = DiscoveredServer(id: "\(host):\(port)", name: "Manual server", host: host,
                                      port: Int32(port), addresses: [host], isSecure: scheme == "https", instanceUuid: nil)
        requestAuthorization(server)
    }
}

#Preview {
    DiscoveryScreen(viewModel: MockDiscoveryViewModel(), appViewModel: MockAuthViewModel())
}
