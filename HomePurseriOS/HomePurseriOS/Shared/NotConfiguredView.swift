import SwiftUI

/// Full-screen placeholder shown on any tab when Home Assistant is not yet configured.
struct NotConfiguredView: View {
    var body: some View {
        EmptyStateView(
            systemImage: "house.slash",
            title: "Home Assistant not configured",
            message: "Set up the integration from the **Profile** tab to get started."
        )
    }
}

#Preview {
    NotConfiguredView()
}
