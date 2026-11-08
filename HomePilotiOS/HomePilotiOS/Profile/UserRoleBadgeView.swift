import SwiftUI

struct UserRoleBadgeView: View {
    let label: String
    let color: Color

    var body: some View {
        Text(label)
            .font(.caption2.weight(.semibold))
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(color.opacity(0.15), in: Capsule())
            .foregroundStyle(color)
    }
}

#Preview("Administrator badge") {
    UserRoleBadgeView(label: "Administrator", color: .blue)
        .padding()
}
