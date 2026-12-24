import SwiftUI

/// The title over a group of widgets, room cards or rows, with an optional trailing action.
struct SectionHeader<Trailing: View>: View {
    let title: String
    let trailing: Trailing

    init(_ title: String, @ViewBuilder trailing: () -> Trailing) {
        self.title = title
        self.trailing = trailing()
    }

    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            if !title.isEmpty {
                Text(title)
                    .font(.hpTitle)
                    .foregroundStyle(Color.hpText)
                    .accessibilityAddTraits(.isHeader)
            }
            Spacer(minLength: Theme.Space.x8)
            trailing
        }
    }
}

extension SectionHeader where Trailing == EmptyView {
    init(_ title: String) {
        self.init(title) { EmptyView() }
    }
}

#Preview("SectionHeader") {
    VStack(alignment: .leading, spacing: Theme.Space.x16) {
        SectionHeader("Rooms")
        SectionHeader("Lights") { HPButton("All Off", systemImage: "lightbulb.slash", variant: .secondary) {} }
    }
    .padding()
    .background(Color.hpCanvas)
}
