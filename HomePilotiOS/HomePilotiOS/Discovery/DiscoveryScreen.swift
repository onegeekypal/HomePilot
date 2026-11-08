import Foundation
import Network
import Darwin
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
                        .contentShape(Rectangle())
                        .accessibilityIdentifier("discoveredServer_\(server.id)")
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
                        .allowsHitTesting(false)
                }
            }
            .safeAreaInset(edge: .bottom) {
                ManualServerEntryView(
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
                    DiscoveryAuthInfoSheet(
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
        print("[Discovery] Starting OAuth server=\(server.host):\(server.port) url=\(urlString)")
        guard let url = URL(string: urlString) else {
            print("[Discovery] OAuth URL rejected by Foundation server=\(server.host):\(server.port) url=\(urlString)")
            manualURLMessage = "Could not open the authorization page for \(server.host)."
            return
        }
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
            isSecure: scheme == "https",
            instanceUuid: nil
        )
        manualURLMessage = nil
        startOAuth(for: server)
    }
}

#Preview {
    DiscoveryScreen(viewModel: MockDiscoveryViewModel())
}
