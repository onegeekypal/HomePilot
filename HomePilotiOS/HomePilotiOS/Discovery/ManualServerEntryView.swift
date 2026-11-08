import SwiftUI

struct ManualServerEntryView: View {
    @Binding var url: String
    @Binding var message: String?
    let onConnect: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Connect manually")
                .font(.footnote.weight(.semibold))
            HStack {
                TextField("http://192.168.x.x:8123", text: $url)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.URL)
                    .textFieldStyle(.roundedBorder)
                Button("Connect", action: onConnect)
                    .disabled(url.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            if let message {
                Text(message)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .background(.bar)
    }
}

#Preview("Manual connection") {
    ManualServerEntryView(
        url: .constant("http://192.168.1.50:8123"),
        message: .constant("Use the address shown by your Home Assistant server."),
        onConnect: {}
    )
}
