import SwiftUI

/// A settings or registry row: optional glyph, title, optional subtitle and a trailing view
/// (a value, a toggle, a chevron). Grows with the text instead of clipping.
struct ListRow<Trailing: View>: View {
    let title: String
    var subtitle: String? = nil
    var systemImage: String? = nil
    var tint: Color = .accentColor
    let trailing: Trailing
    @ScaledMetric(relativeTo: .body) private var glyph: CGFloat = 28

    init(
        _ title: String,
        subtitle: String? = nil,
        systemImage: String? = nil,
        tint: Color = .accentColor,
        @ViewBuilder trailing: () -> Trailing
    ) {
        self.title = title
        self.subtitle = subtitle
        self.systemImage = systemImage
        self.tint = tint
        self.trailing = trailing()
    }

    var body: some View {
        HStack(spacing: Theme.Space.x12) {
            if let systemImage {
                Image(systemName: systemImage)
                    .font(.hpBody)
                    .foregroundStyle(tint)
                    .frame(width: glyph, height: glyph)
                    .accessibilityHidden(true)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.hpBody).foregroundStyle(Color.hpText)
                if let subtitle {
                    Text(subtitle).font(.hpFootnote).foregroundStyle(Color.hpTextSecondary)
                }
            }
            Spacer(minLength: Theme.Space.x8)
            trailing
                .font(.hpBody)
                .foregroundStyle(Color.hpTextSecondary)
        }
        .frame(minHeight: 44)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

extension ListRow where Trailing == EmptyView {
    init(_ title: String, subtitle: String? = nil, systemImage: String? = nil, tint: Color = .accentColor) {
        self.init(title, subtitle: subtitle, systemImage: systemImage, tint: tint) { EmptyView() }
    }
}

#Preview("ListRow") {
    List {
        ListRow("Kitchen", subtitle: "4 devices", systemImage: "fork.knife")
        ListRow("Version", systemImage: "info.circle") { Text("2026.12") }
        ListRow("Show to-dos") { Toggle("", isOn: .constant(true)).labelsHidden() }
    }
}
