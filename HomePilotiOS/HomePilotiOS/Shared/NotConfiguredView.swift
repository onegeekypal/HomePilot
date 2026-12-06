import SwiftUI

/// Full-screen placeholder shown on any tab when Home Assistant is not yet configured.
struct NotConfiguredView: View {
    @ScaledMetric(relativeTo: .largeTitle) private var placeholderIconSize: CGFloat = 52
    var body: some View {
        VStack(spacing: Theme.Space.x16) {
            Image(systemName: "house.slash")
                .font(.system(size: placeholderIconSize))
                .foregroundStyle(Color.hpTextSecondary)

            Text("Home Assistant not configured")
                .font(.title3.weight(.semibold))

            Text("Set up the integration from the **Profile** tab to get started.")
                .font(.subheadline)
                .foregroundStyle(Color.hpTextSecondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 40)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

#Preview {
    NotConfiguredView()
}
