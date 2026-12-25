import SwiftUI

struct ProfileAvatarButton: View {
    let name: String?
    let imageUrl: URL?
    let size: CGFloat
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label {
                Text(name?.isEmpty == false ? name ?? "Profile" : "Profile")
            } icon: {
                UserAvatarView(name: name, imageUrl: imageUrl, size: size)
            }
            .labelStyle(.iconOnly)
        }
        .buttonStyle(.plain)
        .accessibilityLabel(name?.isEmpty == false ? name ?? "Profile" : "Profile")
        .accessibilityIdentifier("accountToolbarButton")
    }
}

#Preview("Profile button") {
    ProfileAvatarButton(name: "Ada Lovelace", imageUrl: nil, size: 34, action: {})
        .padding()
}
