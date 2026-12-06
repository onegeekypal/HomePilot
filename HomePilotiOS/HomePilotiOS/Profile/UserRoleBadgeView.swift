import SwiftUI

struct UserRoleBadgeView: View {
    let label: String

    var body: some View {
        Text(label)
            .font(.hpCaption2.weight(.semibold))
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(Color.hpText.opacity(0.08), in: Capsule())
            .foregroundStyle(Color.hpText)
    }
}

#Preview("Administrator badge") {
    UserRoleBadgeView(label: "Administrator")
        .padding()
}
