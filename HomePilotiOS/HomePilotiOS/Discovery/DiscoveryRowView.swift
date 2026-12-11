import SwiftUI
import shared

struct DiscoveryRowView: View {
    let server: shared.DiscoveredServer

    var body: some View {
        HStack(spacing: Theme.Space.x12) {
            VStack(alignment: .leading, spacing: Theme.Space.x4) {
                Text(server.name ?? "Unknown Server")
                    .font(.hpHeadline)
                Text(server.host)
                    .font(.hpCallout)
                    .foregroundStyle(Color.hpTextSecondary)
                Text("Port \(String(server.port))")
                    .font(.hpCaption)
                    .foregroundStyle(Color.hpTextSecondary)
            }
            Spacer(minLength: Theme.Space.x12)
            Label("Connect", systemImage: "chevron.right")
                .font(.hpLabel)
                .foregroundStyle(.tint)
        }
        .padding(.vertical, Theme.Space.x8)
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
