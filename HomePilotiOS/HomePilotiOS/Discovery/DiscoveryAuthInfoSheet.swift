import SwiftUI
import shared

struct DiscoveryAuthInfoSheet: View {
    let token: HAOAuthToken
    let server: DiscoveredServer?

    var body: some View {
        NavigationStack {
            List {
                if let server {
                    Section("Connected Server") {
                        DiscoveryInfoRow(label: "Name", value: server.name ?? "Unknown")
                        DiscoveryInfoRow(label: "Host", value: server.host)
                        DiscoveryInfoRow(label: "Port", value: String(server.port))
                        DiscoveryInfoRow(label: "Secure", value: server.isSecure ? "Yes" : "No")
                    }
                }

                Section("Token") {
                    DiscoveryInfoRow(label: "Type", value: token.tokenType)
                    if let exp = token.expiresIn {
                        DiscoveryInfoRow(label: "Expires in", value: "\(exp) s")
                    }
                    if let type = token.haAuthProviderType {
                        DiscoveryInfoRow(label: "Provider type", value: type)
                    }
                    if let id = token.haAuthProviderId {
                        DiscoveryInfoRow(label: "Provider ID", value: id)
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

#Preview("Authorization information") {
    DiscoveryAuthInfoSheet(
        token: HAOAuthToken(
            accessToken: "preview-access-token",
            tokenType: "Bearer",
            expiresIn: 3600,
            refreshToken: nil,
            haAuthProviderType: "homeassistant",
            haAuthProviderId: "local"
        ),
        server: nil
    )
}
