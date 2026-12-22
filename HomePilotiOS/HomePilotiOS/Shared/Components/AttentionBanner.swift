import SwiftUI

/// One line in an `AttentionBanner`.
struct AttentionItem: Identifiable {
    enum Severity {
        /// Smoke, gas, a leak, an unlocked door: attention red.
        case safety
        /// A low battery, offline, presence: a quiet card with icon and text, no colour.
        case notice
    }

    let id: String
    let systemImage: String
    let title: String
    let message: String
    let severity: Severity
}

/// A stacked list of things that need action, shown only while there are any. Any safety item
/// turns the whole banner attention red; notices alone stay on a quiet card (DESIGN.md, Red).
struct AttentionBanner: View {
    let items: [AttentionItem]
    @ScaledMetric(relativeTo: .body) private var disc: CGFloat = 32

    @ViewBuilder var body: some View {
        if !items.isEmpty { banner }
    }

    private var banner: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(items.enumerated()), id: \.element.id) { index, item in
                if index > 0 { Divider().padding(.leading, disc + Theme.Space.x24) }
                HStack(spacing: Theme.Space.x12) {
                    let isSafety = item.severity == .safety
                    Image(systemName: item.systemImage)
                        .font(.hpBody.weight(.semibold))
                        .foregroundStyle(isSafety ? Color.hpOnGlyph : text)
                        .frame(width: disc, height: disc)
                        .background(isSafety ? Color.hpAttentionGlyph : text.opacity(0.08), in: Circle())
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: Theme.Space.x4) {
                        Text(item.title).font(.hpLabel)
                        Text(item.message).font(.hpFootnote).foregroundStyle(hasSafety ? text : Color.hpTextSecondary)
                    }
                    Spacer(minLength: 0)
                }
                .padding(.horizontal, Theme.Space.x12)
                .padding(.vertical, Theme.Space.x12)
                .accessibilityElement(children: .combine)
            }
        }
        .foregroundStyle(text)
        .background(hasSafety ? Color.hpAttentionFill : .hpCard, in: shape)
        .overlay { shape.strokeBorder(hasSafety ? Color.hpAttentionGlyph.opacity(0.35) : .hpOutline, lineWidth: 1) }
    }

    private var shape: RoundedRectangle { RoundedRectangle(cornerRadius: Theme.Radius.lg, style: .continuous) }
    private var hasSafety: Bool { items.contains { $0.severity == .safety } }
    private var text: Color { hasSafety ? .hpAttentionInk : .hpText }
}

#Preview("AttentionBanner") {
    VStack(spacing: Theme.Space.x16) {
        AttentionBanner(items: [
            AttentionItem(id: "1", systemImage: "drop.fill", title: "Bathroom sensor", message: "Leak detected", severity: .safety),
            AttentionItem(id: "2", systemImage: "battery.25percent", title: "Hall motion", message: "Battery low", severity: .notice),
        ])
        AttentionBanner(items: [
            AttentionItem(id: "3", systemImage: "battery.25percent", title: "Hall motion", message: "Battery low", severity: .notice),
        ])
    }
    .padding()
    .background(Color.hpCanvas)
}
