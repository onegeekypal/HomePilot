import KMPObservableViewModelSwiftUI
import KMPNativeCoroutinesAsync
import Nuke
import NukeUI
import SwiftUI
import shared

// MARK: - User Avatar View

/// Circular avatar that shows an async image loaded from [url], or falls back to
/// the user's initials (or a generic person icon when no name is available).
struct UserAvatarView: View {
    let name: String?
    let imageUrl: URL?
    let size: CGFloat

    init(name: String?, imageUrl: URL?, size: CGFloat = 44) {
        self.name = name
        self.imageUrl = imageUrl
        self.size = size
    }

    private var initials: String {
        guard let name, !name.isEmpty else { return "" }
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return String(name.prefix(2)).uppercased()
    }

    var body: some View {
        ZStack {
            if let url = imageUrl {
                LazyImage(url: url) { state in
                    if let image = state.image {
                        image
                            .resizable()
                            .scaledToFill()
                    } else {
                        initialsOrIcon
                    }
                }
                .processors([ImageProcessors.Circle()])
            } else {
                initialsOrIcon
            }
        }
        .frame(width: size, height: size)
        .clipShape(Circle())
    }

    @ViewBuilder
    private var initialsOrIcon: some View {
        if initials.isEmpty {
            Circle()
                .fill(Color.hpTextSecondary.opacity(0.25))
                .overlay(
                    Image(systemName: "person")
                        .font(.system(size: size * 0.45))
                        .foregroundStyle(Color.hpTextSecondary)
                )
        } else {
            Circle()
                .fill(Color.accentColor.gradient)
                .overlay(
                    Text(initials)
                        .font(.system(size: size * 0.36, weight: .semibold, design: .rounded))
                        .foregroundStyle(Color.hpOnAccent)
                )
        }
    }
}

#Preview("User initials") {
    UserAvatarView(name: "Ada Lovelace", imageUrl: nil)
        .padding()
}
