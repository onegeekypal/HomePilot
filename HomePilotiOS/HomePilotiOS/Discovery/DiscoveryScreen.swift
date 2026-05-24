import SwiftUI
import KMPObservableViewModelSwiftUI
import shared

struct DiscoveryScreen: View {
    @StateViewModel var viewModel: DiscoveryViewModel
    var showsAuthInfoSheet: Bool = true
    var onAuthenticated: ((DiscoveredServer, HAOAuthToken) -> Void)? = nil
    @State private var showError = false
    @State private var oauthAuthURL: URL? = nil
    @State private var showOAuthSheet = false
    @State private var showAuthInfoSheet = false

    var body: some View {
        NavigationStack {
            Group {
                if viewModel.uiState.servers.isEmpty && !viewModel.uiState.isScanning {
                    VStack {
                        Spacer()
                        Text("No servers found")
                            .foregroundStyle(.secondary)
                        Spacer()
                    }
                } else {
                    List(viewModel.uiState.servers, id: \.id) { server in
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
                        viewModel.startScan()
                    }
                    .disabled(viewModel.uiState.isScanning)
                    .accessibilityIdentifier("discoverButton")
                }
            }
            .overlay {
                if viewModel.uiState.isScanning {
                    ProgressView()
                }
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
        }
    }

    private func startOAuth(for server: DiscoveredServer) {
        let urlString = viewModel.buildAuthorizationUrl(server: server)
        guard let url = URL(string: urlString) else { return }
        oauthAuthURL = url
        showOAuthSheet = true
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
