import SwiftUI
import shared

struct DiscoveryRowView: View {
    let server: shared.DiscoveredServer

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(server.name ?? "Unknown Server")
                .font(.headline)
            Text(server.host)
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Text("Port \(server.port)")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
        .padding(.vertical, 6)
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
            isSecure: false
        )
    )
    .padding()
}
