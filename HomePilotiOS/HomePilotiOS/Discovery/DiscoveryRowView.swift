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
