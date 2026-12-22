import SwiftUI

/// A capsule with a glyph disc, a caption and a value: "Lights · 2 on". Tapping it opens what it
/// summarises. `filled` marks an active state: the disc takes the solid role glyph colour.
struct StatusChip: View {
    let systemImage: String
    let title: String
    let value: String
    let tint: Color
    var filled = false
    let action: () -> Void
    @ScaledMetric(relativeTo: .subheadline) private var disc: CGFloat = 28

    var body: some View {
        Button(action: action) {
            HStack(spacing: Theme.Space.x8) {
                Image(systemName: systemImage)
                    .font(.hpLabel)
                    .foregroundStyle(filled ? Color.hpOnGlyph : tint)
                    .frame(width: disc, height: disc)
                    .background(filled ? tint : tint.opacity(0.14), in: Circle())
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 0) {
                    Text(title).font(.hpCaption).foregroundStyle(Color.hpTextSecondary)
                    Text(value).font(.hpLabel).monospacedDigit().foregroundStyle(Color.hpText)
                }
            }
            .padding(.leading, Theme.Space.x8)
            .padding(.trailing, Theme.Space.x16)
            .padding(.vertical, Theme.Space.x4)
            .frame(minHeight: 44)
            .background(Color.hpCard, in: Capsule())
            .overlay { Capsule().strokeBorder(Color.hpOutline, lineWidth: 0.5) }
            .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("\(title), \(value)")
        .accessibilityHint("Opens \(title)")
    }
}

#Preview("StatusChip") {
    HStack {
        StatusChip(systemImage: "lightbulb.fill", title: "Lights", value: "2 on", tint: .hpLightsGlyph, filled: true) {}
        StatusChip(systemImage: "lock.fill", title: "Security", value: "Locked", tint: .hpSecureGlyph) {}
    }
    .padding()
    .background(Color.hpCanvas)
}
