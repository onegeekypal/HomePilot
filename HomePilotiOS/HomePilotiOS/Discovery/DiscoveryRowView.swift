import SwiftUI
import shared

struct DiscoveryRowView: View {
    let server: shared.DiscoveredServer

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text(server.name ?? "Unknown Server")
                    .font(.headline)
                Text(server.host)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                Text("Port \(String(server.port))")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 12)
            Label("Connect", systemImage: "chevron.right")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.tint)
        }
        .padding(.vertical, 6)
        .frame(maxWidth: .infinity, alignment: .leading)
        .contentShape(Rectangle())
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
