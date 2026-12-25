import SwiftUI

struct DiscoveryInfoRow: View {
    let label: String
    let value: String

    var body: some View {
        LabeledContent(label, value: value)
    }
}

#Preview("Discovery information") {
    DiscoveryInfoRow(label: "Server", value: "Home Assistant")
        .padding()
}
