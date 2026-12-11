import SwiftUI

/// A one-tap capsule action, used for scenes. It shows progress while pending and an attention
/// icon, with the reason as its hint, after a failure.
struct ScenePill: View {
    let title: String
    var systemImage = "sparkles"
    var isPending = false
    var errorText: String? = nil
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Theme.Space.x8) {
                if isPending {
                    ProgressView().controlSize(.small)
                } else {
                    Image(systemName: errorText == nil ? systemImage : "exclamationmark.circle")
                        .foregroundStyle(errorText == nil ? Color.accentColor : Color.hpAttentionText)
                        .accessibilityHidden(true)
                }
                Text(title).lineLimit(1)
            }
            .font(.hpLabel)
            .foregroundStyle(Color.hpText)
            .padding(.horizontal, Theme.Space.x16)
            .frame(minHeight: 44)
            .background(Color.hpCard, in: Capsule())
            .overlay { Capsule().strokeBorder(Color.hpOutline, lineWidth: 0.5) }
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityValue(isPending ? "Starting" : (errorText == nil ? "" : "Failed"))
        .accessibilityHint(errorText ?? "Activates scene")
    }
}

#Preview("ScenePill") {
    HStack {
        ScenePill(title: "Movie night") {}
        ScenePill(title: "Good morning", isPending: true) {}
        ScenePill(title: "Away", errorText: "Home Assistant did not respond") {}
    }
    .padding()
    .background(Color.hpCanvas)
}
