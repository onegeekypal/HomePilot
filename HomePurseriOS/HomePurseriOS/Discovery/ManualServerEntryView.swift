import SwiftUI

struct ManualServerEntryView: View {
    @Binding var url: String
    @Binding var message: String?
    let onConnect: () -> Void
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Space.x8) {
            SectionHeader("Connect manually")
            let entry = dynamicTypeSize.isAccessibilitySize
                ? AnyLayout(VStackLayout(alignment: .leading, spacing: Theme.Space.x8))
                : AnyLayout(HStackLayout(spacing: Theme.Space.x8))
            entry {
                TextField("http://192.168.x.x:8123", text: $url)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .keyboardType(.URL)
                    .textFieldStyle(.roundedBorder)
                HPButton("Connect", action: onConnect)
                    .disabled(url.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }
            if let message {
                Text(message)
                    .font(.hpCaption)
                    .foregroundStyle(Color.hpTextSecondary)
            }
        }
        .padding(.horizontal, Theme.Space.x16)
        .padding(.vertical, Theme.Space.x12)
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
