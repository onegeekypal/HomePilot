import SwiftUI
import shared

struct DiscoveryRowView: View {
    let server: shared.DiscoveredServer

    var body: some View {
        ListRow(
            server.name ?? "Unknown Server",
            subtitle: "\(server.host)\nPort \(server.port)"
        ) {
            Image(systemName: "chevron.right")
                .foregroundStyle(.tint)
                .accessibilityHidden(true)
        }
        .padding(.vertical, Theme.Space.x4)
        .accessibilityHint("Connect to this server")
    }
}

#Preview {
    DiscoveryRowView(
        server: DiscoveredServer(
            id: "preview_server",
            name: "Home Assistant",
            host: "192.168.1.100",
            port: 8123,
            addresses: ["192.168.1.100"],
            isSecure: false,
            instanceUuid: nil
        )
    )
    .padding()
}
