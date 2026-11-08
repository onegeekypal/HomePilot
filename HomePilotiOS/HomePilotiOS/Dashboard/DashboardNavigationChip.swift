import SwiftUI

struct DashboardNavigationChip: View {
    let name: String
    let systemImage: String?
    let selected: Bool
    let maxWidth: CGFloat
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Group {
                if let systemImage {
                    Label(name, systemImage: systemImage)
                } else {
                    Text(name)
                }
            }
                .font(.body.weight(selected ? .semibold : .regular))
                .lineLimit(1)
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .frame(minHeight: 44)
                .frame(maxWidth: maxWidth)
                .contentShape(Capsule())
        }
        .buttonStyle(.plain)
        .glassEffect(
            .regular.tint(selected ? DashboardDesign.accent : .clear).interactive(),
            in: .capsule
        )
        .foregroundStyle(selected ? Color.white : .primary)
        .accessibilityLabel(name)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}
